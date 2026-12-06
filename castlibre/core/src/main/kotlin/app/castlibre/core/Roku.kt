package app.castlibre.core

/** Roku / TV Roku (TCL, Hisense, Sharp…) via l'API ECP du port 8060. */
class RokuRenderer(val host: String, val port: Int = 8060) : Renderer {
    override val protocol = "Roku"
    private val base get() = "http://$host:$port"
    @Volatile private var state = PlayState.IDLE

    private fun post(path: String) {
        val r = Net.request(base + path, "POST", ByteArray(0), timeoutMs = 6000)
        if (r.code !in 200..299) throw CastException("Le Roku a refusé la commande (${r.code})")
    }

    override fun load(media: CastMedia) {
        // Chaîne « Play on Roku » (15985), présente sur tous les Roku.
        val t = when (media.kind) { MediaKind.IMAGE -> "p"; MediaKind.AUDIO -> "a"; MediaKind.VIDEO -> "v" }
        val fmt = MediaRegistry.extFor(media.mimeType)
        post("/input/15985?t=$t&u=${Net.enc(media.url)}&k=(null)&videoName=${Net.enc(media.title)}&videoFormat=$fmt")
        state = PlayState.PLAYING
    }

    private fun key(k: String) = post("/keypress/$k")
    override fun play() { key("Play"); state = PlayState.PLAYING }
    override fun pause() { key("Play"); state = PlayState.PAUSED }
    override fun seek(seconds: Double) { /* ECP ne permet pas d'aller à une position précise */ }
    override fun stop() { runCatching { key("Home") }; state = PlayState.STOPPED }
    override fun setVolume(level: Float) { throw CastException("Utilise les touches volume : réglage fin indisponible sur Roku") }
    fun volumeStep(up: Boolean) = key(if (up) "VolumeUp" else "VolumeDown")

    override fun status(): PlaybackStatus {
        val r = runCatching { Net.get("$base/query/media-player", timeoutMs = 3000) }.getOrNull()
            ?: return PlaybackStatus(PlayState.ERROR, message = "Roku injoignable")
        val xml = r.text
        val st = Regex("<player[^>]*state=\"(\\w+)\"").find(xml)?.groupValues?.get(1)
        val s = when (st) { "play" -> PlayState.PLAYING; "pause" -> PlayState.PAUSED; "buffer", "startup" -> PlayState.LOADING; "close", "stop" -> PlayState.STOPPED; else -> state }
        fun ms(tag: String) = Xml.first(xml, tag)?.filter { it.isDigit() }?.toDoubleOrNull()?.div(1000.0) ?: 0.0
        return PlaybackStatus(s, ms("position"), ms("duration"))
    }

    companion object {
        fun playYouTube(host: String, videoId: String) {
            val r = Net.request("http://$host:8060/launch/837?contentId=${Net.enc(videoId)}&mediaType=live", "POST", ByteArray(0), timeoutMs = 8000)
            if (r.code !in 200..299) throw CastException("Le Roku n'a pas lancé YouTube (${r.code})")
        }

        fun name(host: String): Pair<String, String?>? = runCatching {
            val xml = Net.get("http://$host:8060/query/device-info", timeoutMs = 3000).text
            val name = Xml.first(xml, "user-device-name")?.takeIf { it.isNotBlank() }
                ?: Xml.first(xml, "friendly-device-name") ?: Xml.first(xml, "default-device-name") ?: "Roku"
            name to Xml.first(xml, "model-name")
        }.getOrNull()
    }
}
