package app.castlibre.core

import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.LinkedHashMap

enum class MediaKind { IMAGE, VIDEO, AUDIO;
    companion object {
        fun fromMime(mime: String?): MediaKind? = when {
            mime == null -> null
            mime.startsWith("image/") -> IMAGE
            mime.startsWith("video/") -> VIDEO
            mime.startsWith("audio/") -> AUDIO
            mime == "application/x-mpegurl" || mime == "application/vnd.apple.mpegurl" -> VIDEO
            mime == "application/dash+xml" -> VIDEO
            mime == "application/ogg" -> AUDIO
            else -> null
        }
    }
}

/** Contenu servi par le téléphone. */
interface MediaSource {
    val mimeType: String
    /** -1 si inconnue. */
    val length: Long
    fun open(offset: Long): InputStream
}

class BytesSource(private val bytes: ByteArray, override val mimeType: String) : MediaSource {
    override val length: Long get() = bytes.size.toLong()
    override fun open(offset: Long): InputStream = ByteArrayInputStream(bytes, offset.toInt(), (bytes.size - offset).toInt())
}

class FileSource(private val file: File, override val mimeType: String) : MediaSource {
    override val length: Long get() = file.length()
    override fun open(offset: Long): InputStream = FileInputStream(file).also { it.channel.position(offset) }
}

/** Fichier distant relayé par le téléphone (TV trop ancienne pour le HTTPS, lien protégé par Referer…). */
class ProxySource(val url: String, val headers: Map<String, String>, override val mimeType: String) : MediaSource {
    override val length: Long get() = -1
    override fun open(offset: Long): InputStream = throw UnsupportedOperationException()
}

/** Contenu calculé à la demande (photo recompressée, page de PDF…) puis gardé en mémoire. */
class LazyBytesSource(override val mimeType: String, private val producer: () -> ByteArray) : MediaSource {
    @Volatile
    private var cached: ByteArray? = null
    private fun data(): ByteArray = cached ?: synchronized(this) { cached ?: producer().also { cached = it } }
    override val length: Long get() = data().size.toLong()
    override fun open(offset: Long): InputStream { val d = data(); return ByteArrayInputStream(d, offset.toInt(), (d.size - offset).toInt()) }
}

class MediaEntry(val id: String, val source: MediaSource, val ext: String, val title: String) {
    val path: String get() = "/m/$id.$ext"
}

class MediaRegistry(private val maxEntries: Int = 40) {
    private val random = SecureRandom()
    private val entries = object : LinkedHashMap<String, MediaEntry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MediaEntry>?) = size > maxEntries
    }

    fun register(source: MediaSource, title: String, ext: String = extFor(source.mimeType)): MediaEntry {
        val bytes = ByteArray(12).also { random.nextBytes(it) }
        val id = bytes.joinToString("") { "%02x".format(it) }
        val e = MediaEntry(id, source, ext.ifBlank { "bin" }, title)
        synchronized(entries) { entries[id] = e }
        return e
    }

    fun get(id: String): MediaEntry? = synchronized(entries) { entries[id] }

    companion object {
        fun extFor(mime: String): String = when (mime.lowercase().substringBefore(';').trim()) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/gif" -> "gif"
            "image/webp" -> "webp"
            "image/heic", "image/heif" -> "heic"
            "video/mp4" -> "mp4"
            "video/x-matroska" -> "mkv"
            "video/webm" -> "webm"
            "video/quicktime" -> "mov"
            "video/3gpp" -> "3gp"
            "video/x-msvideo", "video/avi" -> "avi"
            "video/mp2t" -> "ts"
            "audio/mpeg", "audio/mp3" -> "mp3"
            "audio/mp4", "audio/x-m4a", "audio/aac" -> "m4a"
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/ogg", "application/ogg" -> "ogg"
            "audio/wav", "audio/x-wav" -> "wav"
            "application/x-mpegurl", "application/vnd.apple.mpegurl" -> "m3u8"
            else -> "bin"
        }

        fun mimeFromName(name: String): String? = when (name.substringAfterLast('.', "").lowercase().substringBefore('?')) {
            "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"; "gif" -> "image/gif"; "webp" -> "image/webp"
            "heic", "heif" -> "image/heic"; "bmp" -> "image/bmp"
            "mp4", "m4v" -> "video/mp4"; "mkv" -> "video/x-matroska"; "webm" -> "video/webm"; "mov" -> "video/quicktime"
            "avi" -> "video/x-msvideo"; "3gp" -> "video/3gpp"; "ts" -> "video/mp2t"; "m3u8" -> "application/x-mpegurl"
            "mpd" -> "application/dash+xml"
            "mp3" -> "audio/mpeg"; "m4a", "aac" -> "audio/mp4"; "flac" -> "audio/flac"; "ogg", "oga", "opus" -> "audio/ogg"
            "wav" -> "audio/wav"
            "pdf" -> "application/pdf"
            else -> null
        }

        /** En-têtes DLNA attendus par les TV Samsung/LG/Sony pour lire un flux HTTP. */
        fun dlnaFeatures(kind: MediaKind?, mime: String? = null): String {
            // Profil DLNA explicite pour les formats sans ambiguïté (certaines TV Samsung l'exigent pour les photos).
            val pn = when (mime?.lowercase()) {
                "image/jpeg" -> "DLNA.ORG_PN=JPEG_LRG;"
                "audio/mpeg" -> "DLNA.ORG_PN=MP3;"
                else -> ""
            }
            return pn + when (kind) {
                MediaKind.IMAGE -> "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=00f00000000000000000000000000000"
                else -> "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000"
            }
        }
    }
}

/** Envoi d'un média avec prise en charge des requêtes Range (indispensable pour l'avance rapide sur TV). */
object MediaServing {
    fun serve(req: HttpRequest, resp: HttpResponder, entry: MediaEntry) {
        val src = entry.source
        if (src is ProxySource) return proxy(req, resp, src)
        val mime = src.mimeType
        val kind = MediaKind.fromMime(mime)
        val total = src.length
        val base = linkedMapOf(
            "Content-Type" to mime,
            "Accept-Ranges" to if (total >= 0) "bytes" else "none",
            "transferMode.dlna.org" to if (kind == MediaKind.IMAGE) "Interactive" else "Streaming",
            "contentFeatures.dlna.org" to MediaRegistry.dlnaFeatures(kind, mime),
            "Cache-Control" to "no-cache",
        )
        val range = req.header("range")?.let { parseRange(it, total) }
        if (range == INVALID) {
            resp.start(416, base + mapOf("Content-Range" to "bytes */$total", "Content-Length" to "0"))
            return
        }
        val (start, end) = (range ?: if (total >= 0) (0L to total - 1) else (0L to -1L))
        val status = if (range != null) 206 else 200
        val headers = LinkedHashMap(base)
        if (total >= 0) {
            headers["Content-Length"] = (end - start + 1).toString()
            if (range != null) headers["Content-Range"] = "bytes $start-$end/$total"
        }
        resp.start(status, headers)
        if (req.method == "HEAD") return
        src.open(start).use { input ->
            copy(input, resp.body, if (total >= 0) end - start + 1 else Long.MAX_VALUE)
        }
        resp.body.flush()
    }

    private val INVALID = -2L to -2L

    /** Retourne (début, fin) inclusifs, null si pas de Range exploitable, INVALID si hors limites. */
    fun parseRange(header: String, total: Long): Pair<Long, Long>? {
        if (total < 0) return null
        val h = header.trim()
        if (!h.startsWith("bytes=", ignoreCase = true)) return null
        val spec = h.substring(6).split(',').first().trim()
        val dash = spec.indexOf('-')
        if (dash < 0) return null
        val a = spec.substring(0, dash).trim()
        val b = spec.substring(dash + 1).trim()
        if (total == 0L) return INVALID
        return when {
            a.isEmpty() && b.isNotEmpty() -> {
                val n = b.toLongOrNull() ?: return null
                if (n <= 0) INVALID else (maxOf(0L, total - n) to total - 1)
            }
            a.isNotEmpty() -> {
                val s = a.toLongOrNull() ?: return null
                val e = if (b.isEmpty()) total - 1 else minOf(b.toLongOrNull() ?: return null, total - 1)
                if (s >= total || s > e) INVALID else (s to e)
            }
            else -> null
        }
    }

    fun copy(input: InputStream, out: java.io.OutputStream, limit: Long) {
        val buf = ByteArray(64 * 1024)
        var remaining = limit
        while (remaining > 0) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
            if (n < 0) break
            out.write(buf, 0, n)
            remaining -= n
        }
    }

    private fun proxy(req: HttpRequest, resp: HttpResponder, src: ProxySource) {
        val conn = URL(src.url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8000
            conn.readTimeout = 20000
            conn.instanceFollowRedirects = true
            conn.requestMethod = if (req.method == "HEAD") "HEAD" else "GET"
            conn.setRequestProperty("User-Agent", src.headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36")
            src.headers.forEach { (k, v) -> if (!k.equals("User-Agent", true)) conn.setRequestProperty(k, v) }
            req.header("range")?.let { conn.setRequestProperty("Range", it) }
            val code = conn.responseCode
            val headers = LinkedHashMap<String, String>()
            val upstreamType = conn.contentType
            headers["Content-Type"] = if (upstreamType.isNullOrBlank() || upstreamType.startsWith("application/octet-stream")) src.mimeType else upstreamType
            conn.getHeaderField("Content-Length")?.let { headers["Content-Length"] = it }
            conn.getHeaderField("Content-Range")?.let { headers["Content-Range"] = it }
            headers["Accept-Ranges"] = conn.getHeaderField("Accept-Ranges") ?: "bytes"
            val kind = MediaKind.fromMime(src.mimeType)
            headers["transferMode.dlna.org"] = if (kind == MediaKind.IMAGE) "Interactive" else "Streaming"
            headers["contentFeatures.dlna.org"] = MediaRegistry.dlnaFeatures(kind, src.mimeType)
            val status = if (code == 206 || code == 200 || code == 416) code else if (code in 200..299) 200 else 502
            resp.start(status, headers)
            if (req.method == "HEAD" || status == 502) return
            (if (code >= 400) conn.errorStream else conn.inputStream)?.use { copy(it, resp.body, Long.MAX_VALUE) }
            resp.body.flush()
        } finally {
            conn.disconnect()
        }
    }
}
