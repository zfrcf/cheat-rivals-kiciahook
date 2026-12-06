package app.castlibre.core

import org.json.JSONObject

/**
 * Serveur embarqué dans le téléphone :
 *  - /m/<id>.<ext>   médias (photos, vidéos, musique, pages de PDF) pour les TV
 *  - /               page « récepteur » à ouvrir dans le navigateur de n'importe quelle TV
 *  - /api/poll, /api/status   canal téléphone ↔ page récepteur
 *  - /mirror.mjpeg, /mirror.jpg   recopie de l'écran du téléphone
 */
class CastServer {
    val media = MediaRegistry()
    val receiver = ReceiverHub()
    val frames = FrameHub()
    private val http = MiniHttpServer(::handle)

    /** Adresse IP du téléphone sur le Wi-Fi (fournie par l'app ; sinon détectée). */
    @Volatile var hostAddress: String? = null

    val port: Int get() = http.port
    val isRunning: Boolean get() = http.isRunning

    fun start(preferredPort: Int = 8765): Int = http.start(preferredPort)
    fun stop() = http.stop()

    fun baseUrl(): String {
        val ip = hostAddress ?: Net.bestLanAddress()?.hostAddress ?: "127.0.0.1"
        return "http://$ip:$port"
    }

    /** Adresse à taper dans le navigateur de la TV (courte : pas de « http:// »). */
    fun shortAddress(): String = baseUrl().removePrefix("http://")

    fun urlFor(entry: MediaEntry): String = baseUrl() + entry.path

    fun publish(source: MediaSource, title: String, ext: String = MediaRegistry.extFor(source.mimeType)): CastMedia {
        val e = media.register(source, title, ext)
        val kind = MediaKind.fromMime(source.mimeType) ?: MediaKind.VIDEO
        return CastMedia(urlFor(e), source.mimeType, title, kind, source.length)
    }

    private fun handle(req: HttpRequest, resp: HttpResponder) {
        val p = req.path
        when {
            p == "/" || p == "/tv" || p == "/index.html" || p == "/tv/" -> page(resp)
            p == "/api/poll" -> {
                val cid = req.query["cid"] ?: "anon"
                receiver.touch(cid, req.header("user-agent") ?: "", req.remoteAddress)
                val since = req.query["since"]?.toLongOrNull() ?: -1
                val r = receiver.poll(since, 20_000)
                receiver.touch(cid, req.header("user-agent") ?: "", req.remoteAddress)
                resp.json(200, r.toString())
            }
            p == "/api/status" -> {
                val body = runCatching { JSONObject(req.bodyText.ifBlank { "{}" }) }.getOrDefault(JSONObject())
                val cid = body.optString("cid", req.query["cid"] ?: "anon")
                receiver.onStatus(cid, body, req.header("user-agent") ?: "", req.remoteAddress)
                resp.json(200, "{\"ok\":true}")
            }
            p.startsWith("/m/") -> {
                val id = p.removePrefix("/m/").substringBefore('.').substringBefore('/')
                val e = media.get(id) ?: return resp.text(404, "Média expiré : relance-le depuis le téléphone")
                MediaServing.serve(req, resp, e)
            }
            p == "/mirror.mjpeg" -> mjpeg(resp)
            p == "/mirror.jpg" -> {
                val f = frames.frame ?: return resp.text(204, "")
                resp.bytes(200, f, "image/jpeg")
            }
            p == "/ping" -> resp.text(200, "CastLibre")
            p == "/favicon.ico" -> resp.text(204, "")
            p == "/description.xml" -> resp.text(404, "")
            else -> resp.text(404, "Introuvable")
        }
    }

    private fun page(resp: HttpResponder) {
        val html = CastServer::class.java.getResourceAsStream("/castlibre/receiver.html")?.use { it.readBytes() }
            ?: "<h1>CastLibre</h1>".toByteArray()
        resp.bytes(200, html, "text/html; charset=utf-8")
    }

    private fun mjpeg(resp: HttpResponder) {
        val boundary = "castlibreframe"
        resp.start(200, mapOf(
            "Content-Type" to "multipart/x-mixed-replace; boundary=$boundary",
            "Cache-Control" to "no-cache, no-store, must-revalidate",
            "Pragma" to "no-cache",
        ))
        frames.viewers.incrementAndGet()
        try {
            var last = -1L
            var idle = 0
            while (true) {
                val next = frames.awaitNext(last, 2000)
                if (next == null) {
                    if (!frames.active && ++idle > 15) break
                    // On renvoie la dernière image pour garder la connexion vivante.
                    val f = frames.frame ?: continue
                    writeFrame(resp, boundary, f)
                    continue
                }
                idle = 0
                last = next.first
                writeFrame(resp, boundary, next.second)
            }
        } finally {
            frames.viewers.decrementAndGet()
        }
    }

    private fun writeFrame(resp: HttpResponder, boundary: String, jpeg: ByteArray) {
        val head = "--$boundary\r\nContent-Type: image/jpeg\r\nContent-Length: ${jpeg.size}\r\n\r\n".toByteArray(Charsets.ISO_8859_1)
        resp.body.write(head)
        resp.body.write(jpeg)
        resp.body.write("\r\n".toByteArray())
        resp.body.flush()
    }
}

/** « TV » pilotée via sa page récepteur (navigateur de la TV) : marche avec toute TV qui a un navigateur. */
class WebReceiverRenderer(private val server: CastServer) : Renderer {
    override val protocol = "Navigateur TV"
    @Volatile private var loadedAt = 0L

    override fun load(media: CastMedia) {
        val type = when (media.kind) { MediaKind.IMAGE -> "image"; MediaKind.VIDEO -> "video"; MediaKind.AUDIO -> "audio" }
        server.receiver.show(JSONObject().put("type", type).put("url", media.url).put("title", media.title)
            .put("mime", media.mimeType).put("start", media.startSeconds))
        loadedAt = System.currentTimeMillis()
    }

    fun showYouTube(videoId: String, listId: String?) {
        server.receiver.show(JSONObject().put("type", "youtube").put("id", videoId).put("list", listId ?: ""))
        loadedAt = System.currentTimeMillis()
    }

    fun showWeb(url: String, navigate: Boolean) {
        server.receiver.show(JSONObject().put("type", if (navigate) "navigate" else "web").put("url", url))
    }

    fun showMirror() = server.receiver.show(JSONObject().put("type", "mirror"))
    fun showIdle() = server.receiver.show(JSONObject().put("type", "idle"))

    private fun control(action: String, value: Double? = null) {
        val o = JSONObject().put("type", "control").put("action", action)
        if (value != null) o.put("value", value)
        server.receiver.control(o)
    }

    override fun play() = control("play")
    override fun pause() = control("pause")
    override fun seek(seconds: Double) = control("seek", seconds)
    override fun stop() = showIdle()
    override fun setVolume(level: Float) = control("volume", level.toDouble())

    override fun status(): PlaybackStatus {
        val c = server.receiver.activeClient() ?: return PlaybackStatus(PlayState.ERROR, message = "Page CastLibre fermée sur la TV")
        val s = c.status ?: return PlaybackStatus(PlayState.LOADING)
        if (c.statusAt < loadedAt) return PlaybackStatus(PlayState.LOADING)
        val state = when (s.optString("state")) {
            "playing" -> PlayState.PLAYING
            "paused" -> PlayState.PAUSED
            "loading" -> PlayState.LOADING
            "ended" -> PlayState.STOPPED
            "error" -> PlayState.ERROR
            "showing" -> PlayState.PLAYING
            else -> PlayState.IDLE
        }
        val dur = s.optDouble("duration", 0.0).let { if (it.isNaN() || it.isInfinite()) 0.0 else it }
        return PlaybackStatus(state, s.optDouble("position", 0.0), dur, s.optDouble("volume", 1.0).toFloat(),
            s.optString("message").takeIf { it.isNotBlank() })
    }
}
