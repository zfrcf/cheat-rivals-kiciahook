package app.castlibre.core

/** Un média à afficher sur la TV : son adresse (servie par le téléphone ou sur Internet). */
data class CastMedia(
    val url: String,
    val mimeType: String,
    val title: String,
    val kind: MediaKind,
    val sizeBytes: Long = -1,
    val startSeconds: Double = 0.0,
)

enum class PlayState { IDLE, LOADING, PLAYING, PAUSED, STOPPED, ERROR }

data class PlaybackStatus(
    val state: PlayState,
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    /** 0..1, null si inconnu. */
    val volume: Float? = null,
    val message: String? = null,
)

class CastException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Pilote d'une TV pour un protocole donné (DLNA, Chromecast, Roku, navigateur). */
interface Renderer {
    val protocol: String
    fun load(media: CastMedia)
    fun play()
    fun pause()
    fun seek(seconds: Double)
    fun stop()
    fun setVolume(level: Float)
    fun status(): PlaybackStatus
    fun close() {}
    /** Peut-il afficher ce type de média ? */
    fun supports(kind: MediaKind): Boolean = true
}

fun formatHms(seconds: Double): String {
    val s = seconds.coerceAtLeast(0.0).toLong()
    return "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}

fun parseHms(text: String?): Double {
    if (text.isNullOrBlank() || text.equals("NOT_IMPLEMENTED", true)) return 0.0
    val parts = text.trim().split(':')
    return runCatching {
        var total = 0.0
        for (p in parts) total = total * 60 + p.toDouble()
        total
    }.getOrDefault(0.0)
}
