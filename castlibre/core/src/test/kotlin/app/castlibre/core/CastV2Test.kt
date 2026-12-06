package app.castlibre.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Faux Chromecast (TLS + protobuf CastMessage) qui suit le protocole Cast v2 :
 * vérifie que CastLibre se connecte, lance le lecteur, charge le média et le pilote.
 */
class FakeChromecast : AutoCloseable {
    private val server: SSLServerSocket
    val port: Int get() = server.localPort
    @Volatile var app: String? = null
    @Volatile var volume = 1.0
    @Volatile var contentId: String? = null
    @Volatile var playerState = "IDLE"
    @Volatile var currentTime = 0.0
    val received = LinkedBlockingQueue<String>()

    init {
        val dir = File(System.getProperty("java.io.tmpdir"), "castlibre-fake-cc").apply { mkdirs() }
        val ks = File(dir, "cc.p12")
        if (!ks.exists()) {
            val p = ProcessBuilder(File(System.getProperty("java.home"), "bin/keytool").path, "-genkeypair", "-keystore", ks.path,
                "-storetype", "PKCS12", "-storepass", "secret", "-keypass", "secret", "-alias", "cc", "-keyalg", "RSA",
                "-dname", "CN=Chromecast", "-validity", "30").redirectErrorStream(true).start()
            p.inputStream.readBytes(); p.waitFor()
        }
        val store = KeyStore.getInstance("PKCS12").apply { FileInputStream(ks).use { load(it, "secret".toCharArray()) } }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(store, "secret".toCharArray()) }
        val ctx = SSLContext.getInstance("TLS").apply { init(kmf.keyManagers, null, null) }
        server = ctx.serverSocketFactory.createServerSocket(0) as SSLServerSocket
        Thread({ acceptLoop() }, "fake-cc").apply { isDaemon = true }.start()
    }

    private fun acceptLoop() {
        while (!server.isClosed) {
            val s = runCatching { server.accept() }.getOrNull() ?: break
            Thread({
                runCatching {
                    val input = DataInputStream(s.inputStream)
                    val out = DataOutputStream(s.outputStream)
                    fun reply(to: CastMessage, payload: JSONObject) {
                        val b = CastProto.encode(CastMessage(to.destinationId, to.sourceId, to.namespace, payload.toString()))
                        synchronized(out) { out.writeInt(b.size); out.write(b); out.flush() }
                    }
                    while (true) {
                        val len = input.readInt()
                        val buf = ByteArray(len); input.readFully(buf)
                        val m = CastProto.decode(buf)
                        val j = JSONObject(m.payload)
                        val type = j.optString("type")
                        received.offer("${m.namespace.substringAfterLast('.')}:$type")
                        val rid = j.optInt("requestId", 0)
                        when (m.namespace) {
                            CastV2Client.NS_HEARTBEAT -> if (type == "PING") reply(m, JSONObject().put("type", "PONG"))
                            CastV2Client.NS_RECEIVER -> {
                                when (type) {
                                    "LAUNCH" -> app = j.getString("appId")
                                    "SET_VOLUME" -> volume = j.getJSONObject("volume").getDouble("level")
                                    "STOP" -> { app = null; playerState = "IDLE" }
                                }
                                reply(m, receiverStatus(rid))
                            }
                            CastV2Client.NS_MEDIA -> {
                                when (type) {
                                    "LOAD" -> { contentId = j.getJSONObject("media").getString("contentId"); playerState = "PLAYING"; currentTime = j.optDouble("currentTime", 0.0) }
                                    "PAUSE" -> playerState = "PAUSED"
                                    "PLAY" -> playerState = "PLAYING"
                                    "SEEK" -> currentTime = j.getDouble("currentTime")
                                }
                                reply(m, mediaStatus(rid))
                            }
                            CastV2Client.NS_YOUTUBE -> if (type == "getMdxSessionStatus")
                                reply(m, JSONObject().put("type", "mdxSessionStatus").put("data", JSONObject().put("screenId", "ecran-test")))
                        }
                    }
                }
                runCatching { s.close() }
            }, "fake-cc-conn").apply { isDaemon = true }.start()
        }
    }

    private fun receiverStatus(rid: Int): JSONObject {
        val apps = JSONArray()
        app?.let { apps.put(JSONObject().put("appId", it).put("sessionId", "session-1").put("transportId", "transport-1").put("displayName", "Lecteur")) }
        return JSONObject().put("type", "RECEIVER_STATUS").put("requestId", rid)
            .put("status", JSONObject().put("applications", apps).put("volume", JSONObject().put("level", volume).put("muted", false)))
    }

    private fun mediaStatus(rid: Int) = JSONObject().put("type", "MEDIA_STATUS").put("requestId", rid).put("status", JSONArray().put(
        JSONObject().put("mediaSessionId", 7).put("playerState", playerState).put("currentTime", currentTime)
            .put("media", JSONObject().put("contentId", contentId).put("duration", 120.0))))

    override fun close() { runCatching { server.close() } }
}

class CastV2Test {
    @Test
    fun pilotageCompletDUnChromecast() {
        FakeChromecast().use { cc ->
            val r = CastV2Renderer("127.0.0.1", cc.port)
            try {
                r.load(CastMedia("http://192.168.1.10:8765/m/abc.mp4", "video/mp4", "Vacances", MediaKind.VIDEO))
                assertEquals(CastV2Client.APP_MEDIA, cc.app)
                assertEquals("http://192.168.1.10:8765/m/abc.mp4", cc.contentId)
                var st = r.status()
                assertEquals(PlayState.PLAYING, st.state)
                assertEquals(120.0, st.durationSec)
                r.pause(); st = r.status()
                assertEquals(PlayState.PAUSED, st.state)
                r.seek(30.0); r.play(); st = r.status()
                assertEquals(PlayState.PLAYING, st.state)
                assertEquals(30.0, st.positionSec)
                r.setVolume(0.4f); st = r.status()
                assertEquals(0.4f, st.volume!!, 0.001f)
                // Deuxième média : réutilise l'appli déjà lancée.
                r.load(CastMedia("http://192.168.1.10:8765/m/def.jpg", "image/jpeg", "Photo", MediaKind.IMAGE))
                assertEquals("http://192.168.1.10:8765/m/def.jpg", cc.contentId)
                assertEquals(1, cc.received.count { it == "receiver:LAUNCH" })
                r.stop()
                assertEquals(null, cc.app)
            } finally {
                r.close()
            }
            val log = cc.received.toList()
            assertTrue("connection:CONNECT" in log, log.toString())
        }
    }

    @Test
    fun youtubeObtientLIdentifiantDEcran() {
        FakeChromecast().use { cc ->
            CastV2Client("127.0.0.1", cc.port).use { c ->
                c.connect()
                val app = c.ensureApp(CastV2Client.APP_YOUTUBE)
                assertEquals("transport-1", app.transportId)
                val q = LinkedBlockingQueue<String>()
                c.listeners += { msg, json -> if (msg.namespace == CastV2Client.NS_YOUTUBE) json?.optJSONObject("data")?.optString("screenId")?.let { q.offer(it) } }
                c.send(CastV2Client.NS_YOUTUBE, app.transportId, JSONObject().put("type", "getMdxSessionStatus"))
                assertEquals("ecran-test", q.poll(3, TimeUnit.SECONDS))
            }
        }
    }
}
