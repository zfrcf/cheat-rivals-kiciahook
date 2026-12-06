package app.castlibre.core

import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicInteger

class HttpRequest(
    val method: String,
    val target: String,
    val path: String,
    val query: Map<String, String>,
    /** Clés en minuscules. */
    val headers: Map<String, String>,
    val body: ByteArray,
    val remoteAddress: String,
) {
    fun header(name: String): String? = headers[name.lowercase()]
    val bodyText: String get() = String(body, Charsets.UTF_8)
}

class HttpResponder(private val raw: OutputStream, val request: HttpRequest) {
    var committed = false
        private set
    var status = 0
        private set

    val body: OutputStream get() = raw

    fun start(status: Int, headers: Map<String, String>) {
        check(!committed) { "réponse déjà envoyée" }
        committed = true
        this.status = status
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ").append(status).append(' ').append(reason(status)).append("\r\n")
        val all = LinkedHashMap<String, String>()
        all["Server"] = "CastLibre/1.0 UPnP/1.0 DLNADOC/1.50"
        all["Connection"] = "close"
        all["Access-Control-Allow-Origin"] = "*"
        all.putAll(headers)
        for ((k, v) in all) sb.append(k).append(": ").append(v).append("\r\n")
        sb.append("\r\n")
        raw.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
    }

    fun bytes(status: Int, data: ByteArray, contentType: String, extra: Map<String, String> = emptyMap()) {
        start(status, mapOf("Content-Type" to contentType, "Content-Length" to data.size.toString(), "Cache-Control" to "no-store") + extra)
        if (request.method != "HEAD") raw.write(data)
        raw.flush()
    }

    fun text(status: Int, text: String, contentType: String = "text/plain; charset=utf-8", extra: Map<String, String> = emptyMap()) =
        bytes(status, text.toByteArray(Charsets.UTF_8), contentType, extra)

    fun json(status: Int, json: String) = text(status, json, "application/json; charset=utf-8")

    companion object {
        fun reason(code: Int) = when (code) {
            200 -> "OK"; 201 -> "Created"; 204 -> "No Content"; 206 -> "Partial Content"
            301 -> "Moved Permanently"; 302 -> "Found"; 304 -> "Not Modified"
            400 -> "Bad Request"; 403 -> "Forbidden"; 404 -> "Not Found"; 405 -> "Method Not Allowed"
            416 -> "Range Not Satisfiable"; 500 -> "Internal Server Error"; 502 -> "Bad Gateway"; 503 -> "Service Unavailable"
            else -> "Status"
        }
    }
}

typealias HttpHandler = (HttpRequest, HttpResponder) -> Unit

/**
 * Petit serveur HTTP/1.1 (un fil par connexion, « Connection: close »).
 * Suffisant pour servir photos/vidéos aux TV (requêtes Range), la page récepteur et le flux MJPEG.
 */
class MiniHttpServer(private val handler: HttpHandler) {
    @Volatile
    private var socket: ServerSocket? = null
    private var pool: ExecutorService? = null

    @Volatile
    var port: Int = 0
        private set

    val isRunning: Boolean get() = socket?.isClosed == false

    @Synchronized
    fun start(preferredPort: Int = 8765): Int {
        if (isRunning) return port
        var ss: ServerSocket? = null
        for (p in listOf(preferredPort, preferredPort + 1, preferredPort + 2, 8080, 8888, 0)) {
            ss = runCatching {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(p), 64)
                }
            }.getOrNull()
            if (ss != null) break
        }
        val server = ss ?: throw IOException("Impossible d'ouvrir un port HTTP")
        socket = server
        port = server.localPort
        val counter = AtomicInteger()
        val exec = Executors.newCachedThreadPool(ThreadFactory { r ->
            Thread(r, "castlibre-http-" + counter.incrementAndGet()).apply { isDaemon = true }
        })
        pool = exec
        exec.execute {
            while (!server.isClosed) {
                val client = try { server.accept() } catch (e: IOException) { break }
                exec.execute { serve(client) }
            }
        }
        CoreLog.d("http", "serveur démarré sur le port $port")
        return port
    }

    @Synchronized
    fun stop() {
        runCatching { socket?.close() }
        socket = null
        pool?.shutdownNow()
        pool = null
    }

    private fun serve(client: Socket) {
        client.use { s ->
            try {
                s.soTimeout = 30_000
                s.tcpNoDelay = true
                val input = BufferedInputStream(s.getInputStream(), 16 * 1024)
                val out = s.getOutputStream().buffered(64 * 1024)
                val req = readRequest(input, s.inetAddress?.hostAddress ?: "?") ?: return
                val resp = HttpResponder(out, req)
                try {
                    handler(req, resp)
                    if (!resp.committed) resp.text(404, "Introuvable")
                } catch (e: SocketException) {
                    // la TV a fermé la connexion (changement de position, arrêt…) : normal
                } catch (e: IOException) {
                    // idem
                } catch (e: Throwable) {
                    CoreLog.d("http", "erreur ${req.method} ${req.path}: $e")
                    if (!resp.committed) runCatching { resp.text(500, "Erreur interne : ${e.message}") }
                }
                runCatching { out.flush() }
            } catch (_: IOException) {
            }
        }
    }

    companion object {
        private const val MAX_HEADER = 32 * 1024
        private const val MAX_BODY = 2 * 1024 * 1024

        fun readRequest(input: InputStream, remote: String): HttpRequest? {
            val requestLine = readLine(input) ?: return null
            val parts = requestLine.split(' ')
            if (parts.size < 2) return null
            val method = parts[0].uppercase()
            val target = parts[1]
            val headers = HashMap<String, String>()
            var total = requestLine.length
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                total += line.length
                if (total > MAX_HEADER) return null
                val i = line.indexOf(':')
                if (i > 0) headers[line.substring(0, i).trim().lowercase()] = line.substring(i + 1).trim()
            }
            val len = headers["content-length"]?.toIntOrNull() ?: 0
            val body = if (len in 1..MAX_BODY) {
                val b = ByteArray(len)
                var off = 0
                while (off < len) {
                    val n = input.read(b, off, len - off)
                    if (n < 0) break
                    off += n
                }
                b.copyOf(off)
            } else ByteArray(0)
            val q = target.indexOf('?')
            val rawPath = if (q >= 0) target.substring(0, q) else target
            val path = Net.dec(rawPath.replace("+", "%2B"))
            val query = Net.parseQuery(if (q >= 0) target.substring(q + 1) else null)
            return HttpRequest(method, target, path, query, headers, body, remote)
        }

        private fun readLine(input: InputStream): String? {
            val buf = ByteArrayOutputStream(128)
            while (true) {
                val c = input.read()
                if (c < 0) return if (buf.size() == 0) null else buf.toString("ISO-8859-1")
                if (c == '\n'.code) break
                if (c != '\r'.code) buf.write(c)
                if (buf.size() > MAX_HEADER) return null
            }
            return buf.toString("ISO-8859-1")
        }
    }
}
