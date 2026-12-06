package app.castlibre.core

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/** Message du protocole Cast v2 (protobuf « CastMessage », encodé à la main : pas de dépendance). */
data class CastMessage(val sourceId: String, val destinationId: String, val namespace: String, val payload: String)

object CastProto {
    fun encode(m: CastMessage): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x08); varint(out, 0)                 // protocol_version = CASTV2_1_0
        str(out, 0x12, m.sourceId)
        str(out, 0x1a, m.destinationId)
        str(out, 0x22, m.namespace)
        out.write(0x28); varint(out, 0)                 // payload_type = STRING
        str(out, 0x32, m.payload)
        return out.toByteArray()
    }

    fun decode(b: ByteArray): CastMessage {
        var i = 0
        var src = ""; var dst = ""; var ns = ""; var payload = ""
        fun readVarint(): Long {
            var shift = 0; var result = 0L
            while (true) {
                val x = b[i++].toInt() and 0xff
                result = result or ((x and 0x7f).toLong() shl shift)
                if (x and 0x80 == 0) return result
                shift += 7
            }
        }
        while (i < b.size) {
            val key = readVarint().toInt()
            val field = key ushr 3
            when (key and 7) {
                0 -> readVarint()
                2 -> {
                    val len = readVarint().toInt()
                    val s = String(b, i, len, Charsets.UTF_8)
                    i += len
                    when (field) { 2 -> src = s; 3 -> dst = s; 4 -> ns = s; 6 -> payload = s }
                }
                5 -> i += 4
                1 -> i += 8
                else -> throw IOException("protobuf invalide")
            }
        }
        return CastMessage(src, dst, ns, payload)
    }

    private fun varint(out: ByteArrayOutputStream, value: Long) {
        var v = value
        while (true) {
            if (v and 0x7fL.inv() == 0L) { out.write(v.toInt()); return }
            out.write(((v and 0x7f) or 0x80).toInt())
            v = v ushr 7
        }
    }

    private fun str(out: ByteArrayOutputStream, tag: Int, s: String) {
        val bytes = s.toByteArray(Charsets.UTF_8)
        out.write(tag); varint(out, bytes.size.toLong()); out.write(bytes)
    }
}

/** Connexion TLS au port 8009 d'un Chromecast / Google TV / TV avec Chromecast intégré. */
class CastV2Client(val host: String, val port: Int = 8009) : Closeable {
    companion object {
        const val NS_CONNECTION = "urn:x-cast:com.google.cast.tp.connection"
        const val NS_HEARTBEAT = "urn:x-cast:com.google.cast.tp.heartbeat"
        const val NS_RECEIVER = "urn:x-cast:com.google.cast.receiver"
        const val NS_MEDIA = "urn:x-cast:com.google.cast.media"
        const val NS_YOUTUBE = "urn:x-cast:com.google.youtube.mdx"
        const val APP_MEDIA = "CC1AD845"   // lecteur multimédia par défaut de Google
        const val APP_YOUTUBE = "233637DE"
        const val SENDER = "sender-castlibre"
        const val RECEIVER = "receiver-0"
    }

    private var socket: SSLSocket? = null
    private var out: OutputStream? = null
    private val requestId = AtomicInteger(1)
    private val waiters = ConcurrentHashMap<Int, LinkedBlockingQueue<JSONObject>>()
    val listeners = CopyOnWriteArrayList<(CastMessage, JSONObject?) -> Unit>()
    private var heartbeat: ScheduledExecutorService? = null
    private val connectedTransports = ConcurrentHashMap.newKeySet<String>()
    @Volatile var closed = false
        private set

    fun connect() {
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(null, arrayOf<TrustManager>(object : X509TrustManager {
            // Les Chromecast utilisent un certificat auto-signé : on ne le vérifie pas (réseau local).
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }), SecureRandom())
        val raw = java.net.Socket()
        raw.connect(InetSocketAddress(host, port), 5000)
        val s = ctx.socketFactory.createSocket(raw, host, port, true) as SSLSocket
        s.soTimeout = 0
        s.startHandshake()
        socket = s
        out = s.outputStream
        Thread({ readLoop(s) }, "castv2-read-$host").apply { isDaemon = true }.start()
        send(NS_CONNECTION, RECEIVER, JSONObject().put("type", "CONNECT").put("origin", JSONObject()))
        heartbeat = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "castv2-ping").apply { isDaemon = true } }.also {
            it.scheduleWithFixedDelay({ runCatching { send(NS_HEARTBEAT, RECEIVER, JSONObject().put("type", "PING")) } }, 5, 5, TimeUnit.SECONDS)
        }
    }

    private fun readLoop(s: SSLSocket) {
        try {
            val input = DataInputStream(s.inputStream.buffered())
            while (!closed) {
                val len = input.readInt()
                if (len <= 0 || len > 4 * 1024 * 1024) throw IOException("trame invalide")
                val buf = ByteArray(len)
                input.readFully(buf)
                val msg = CastProto.decode(buf)
                val json = runCatching { JSONObject(msg.payload) }.getOrNull()
                if (msg.namespace == NS_HEARTBEAT && json?.optString("type") == "PING") {
                    runCatching { send(NS_HEARTBEAT, msg.sourceId, JSONObject().put("type", "PONG")) }
                    continue
                }
                if (msg.namespace == NS_CONNECTION && json?.optString("type") == "CLOSE") {
                    connectedTransports.remove(msg.sourceId)
                }
                val rid = json?.optInt("requestId", 0) ?: 0
                if (rid != 0) waiters[rid]?.offer(json!!)
                listeners.forEach { runCatching { it(msg, json) } }
            }
        } catch (e: Exception) {
            if (!closed) CoreLog.d("cast", "connexion fermée par $host : $e")
        } finally {
            closed = true
            waiters.values.forEach { it.offer(JSONObject().put("type", "__CLOSED__")) }
        }
    }

    @Synchronized
    fun send(namespace: String, destination: String, payload: JSONObject) {
        val o = out ?: throw IOException("non connecté")
        val bytes = CastProto.encode(CastMessage(SENDER, destination, namespace, payload.toString()))
        val frame = ByteArray(4 + bytes.size)
        frame[0] = (bytes.size ushr 24).toByte(); frame[1] = (bytes.size ushr 16).toByte()
        frame[2] = (bytes.size ushr 8).toByte(); frame[3] = bytes.size.toByte()
        System.arraycopy(bytes, 0, frame, 4, bytes.size)
        o.write(frame)
        o.flush()
    }

    fun request(namespace: String, destination: String, payload: JSONObject, timeoutMs: Long = 8000): JSONObject {
        val id = requestId.getAndIncrement()
        val q = LinkedBlockingQueue<JSONObject>()
        waiters[id] = q
        try {
            send(namespace, destination, payload.put("requestId", id))
            val r = q.poll(timeoutMs, TimeUnit.MILLISECONDS) ?: throw CastException("Le Chromecast ne répond pas")
            if (r.optString("type") == "__CLOSED__") throw CastException("Connexion au Chromecast perdue")
            return r
        } finally {
            waiters.remove(id)
        }
    }

    fun connectTransport(transportId: String) {
        if (connectedTransports.add(transportId)) {
            send(NS_CONNECTION, transportId, JSONObject().put("type", "CONNECT").put("origin", JSONObject()))
        }
    }

    data class AppSession(val appId: String, val sessionId: String, val transportId: String)

    fun receiverStatus(): JSONObject = request(NS_RECEIVER, RECEIVER, JSONObject().put("type", "GET_STATUS"))

    private fun findApp(status: JSONObject, appId: String): AppSession? {
        val apps = status.optJSONObject("status")?.optJSONArray("applications") ?: return null
        for (i in 0 until apps.length()) {
            val a = apps.getJSONObject(i)
            if (a.optString("appId") == appId) return AppSession(appId, a.optString("sessionId"), a.optString("transportId"))
        }
        return null
    }

    /** Lance (ou réutilise) une application sur le Chromecast et s'y connecte. */
    fun ensureApp(appId: String): AppSession {
        findApp(receiverStatus(), appId)?.let { connectTransport(it.transportId); return it }
        val r = request(NS_RECEIVER, RECEIVER, JSONObject().put("type", "LAUNCH").put("appId", appId), 20000)
        if (r.optString("type") == "LAUNCH_ERROR") throw CastException("Le Chromecast refuse de lancer l'application (${r.optString("reason")})")
        var app = findApp(r, appId)
        val deadline = System.currentTimeMillis() + 15000
        while (app == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(500)
            app = findApp(receiverStatus(), appId)
        }
        app ?: throw CastException("L'application ne démarre pas sur le Chromecast")
        connectTransport(app.transportId)
        return app
    }

    override fun close() {
        closed = true
        heartbeat?.shutdownNow()
        runCatching { send(NS_CONNECTION, RECEIVER, JSONObject().put("type", "CLOSE")) }
        runCatching { socket?.close() }
    }
}

/** Lecture de photos, vidéos et musique sur un appareil Google Cast. */
class CastV2Renderer(val host: String, val port: Int = 8009) : Renderer {
    override val protocol = "Chromecast"
    private var client: CastV2Client? = null
    private var app: CastV2Client.AppSession? = null
    @Volatile private var mediaSessionId: Int = 0
    @Volatile private var lastMedia: JSONObject? = null

    @Synchronized
    private fun ensure(): CastV2Client {
        client?.let { if (!it.closed) return it }
        val c = CastV2Client(host, port)
        c.connect()
        c.listeners += { msg, json ->
            if (msg.namespace == CastV2Client.NS_MEDIA && json?.optString("type") == "MEDIA_STATUS") {
                json.optJSONArray("status")?.optJSONObject(0)?.let { st ->
                    lastMedia = st
                    st.optInt("mediaSessionId", 0).takeIf { it != 0 }?.let { mediaSessionId = it }
                }
            }
        }
        client = c
        app = null
        return c
    }

    @Synchronized
    private fun ensureMediaApp(): Pair<CastV2Client, CastV2Client.AppSession> {
        val c = ensure()
        val a = app ?: c.ensureApp(CastV2Client.APP_MEDIA).also { app = it }
        return c to a
    }

    override fun load(media: CastMedia) {
        val (c, a) = ensureMediaApp()
        val meta = JSONObject().put("metadataType", if (media.kind == MediaKind.IMAGE) 4 else if (media.kind == MediaKind.AUDIO) 3 else 0)
            .put("title", media.title)
        val m = JSONObject()
            .put("contentId", media.url)
            .put("contentUrl", media.url)
            .put("contentType", media.mimeType)
            .put("streamType", "BUFFERED")
            .put("metadata", meta)
        val payload = JSONObject().put("type", "LOAD").put("sessionId", a.sessionId).put("media", m)
            .put("autoplay", true).put("currentTime", media.startSeconds)
        val r = c.request(CastV2Client.NS_MEDIA, a.transportId, payload, 30000)
        when (r.optString("type")) {
            "MEDIA_STATUS" -> r.optJSONArray("status")?.optJSONObject(0)?.let { st ->
                lastMedia = st
                mediaSessionId = st.optInt("mediaSessionId", mediaSessionId)
            }
            "LOAD_FAILED" -> throw CastException("Le Chromecast n'arrive pas à lire ce fichier (format non pris en charge ?)")
            "LOAD_CANCELLED" -> throw CastException("Lecture annulée par le Chromecast")
            "INVALID_REQUEST" -> throw CastException("Requête refusée par le Chromecast (${r.optString("reason")})")
        }
    }

    private fun mediaCmd(type: String, extra: JSONObject.() -> Unit = {}) {
        val (c, a) = ensureMediaApp()
        val p = JSONObject().put("type", type).put("mediaSessionId", mediaSessionId)
        p.extra()
        c.request(CastV2Client.NS_MEDIA, a.transportId, p)
    }

    override fun play() = mediaCmd("PLAY")
    override fun pause() = mediaCmd("PAUSE")
    override fun seek(seconds: Double) = mediaCmd("SEEK") { put("currentTime", seconds) }

    override fun stop() {
        val c = client ?: return
        val a = app
        runCatching { if (a != null) c.request(CastV2Client.NS_RECEIVER, CastV2Client.RECEIVER, JSONObject().put("type", "STOP").put("sessionId", a.sessionId)) }
        app = null
        mediaSessionId = 0
    }

    override fun setVolume(level: Float) {
        val c = ensure()
        c.request(CastV2Client.NS_RECEIVER, CastV2Client.RECEIVER,
            JSONObject().put("type", "SET_VOLUME").put("volume", JSONObject().put("level", level.coerceIn(0f, 1f).toDouble())))
    }

    override fun status(): PlaybackStatus {
        val c = runCatching { ensure() }.getOrElse { return PlaybackStatus(PlayState.ERROR, message = "Chromecast injoignable") }
        val rs = runCatching { c.receiverStatus() }.getOrNull()
        val vol = rs?.optJSONObject("status")?.optJSONObject("volume")?.optDouble("level")?.toFloat()
        val a = app
        var st = lastMedia
        if (a != null) {
            val r = runCatching { c.request(CastV2Client.NS_MEDIA, a.transportId, JSONObject().put("type", "GET_STATUS"), 4000) }.getOrNull()
            r?.optJSONArray("status")?.optJSONObject(0)?.let { st = it; lastMedia = it; mediaSessionId = it.optInt("mediaSessionId", mediaSessionId) }
            val stillRunning = rs?.optJSONObject("status")?.optJSONArray("applications")?.let { apps ->
                (0 until apps.length()).any { apps.getJSONObject(it).optString("appId") == CastV2Client.APP_MEDIA }
            } ?: true
            if (!stillRunning) { app = null; return PlaybackStatus(PlayState.STOPPED, volume = vol) }
        }
        val s = st ?: return PlaybackStatus(PlayState.IDLE, volume = vol)
        val state = when (s.optString("playerState")) {
            "PLAYING" -> PlayState.PLAYING
            "PAUSED" -> PlayState.PAUSED
            "BUFFERING", "LOADING" -> PlayState.LOADING
            "IDLE" -> if (s.optString("idleReason") == "ERROR") PlayState.ERROR else PlayState.STOPPED
            else -> PlayState.IDLE
        }
        val dur = s.optJSONObject("media")?.optDouble("duration", 0.0)?.takeIf { !it.isNaN() } ?: 0.0
        return PlaybackStatus(state, s.optDouble("currentTime", 0.0), dur, vol,
            if (state == PlayState.ERROR) "Le Chromecast n'a pas pu lire ce média" else null)
    }

    override fun close() {
        runCatching { client?.close() }
        client = null
        app = null
    }
}
