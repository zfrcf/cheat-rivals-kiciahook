package app.castlibre.core

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

/** Journal minimal, redirigé vers Logcat par l'app Android. */
object CoreLog {
    @Volatile
    var sink: (tag: String, msg: String) -> Unit = { tag, msg -> println("[$tag] $msg") }
    fun d(tag: String, msg: String) = runCatching { sink(tag, msg) }.let { }
}

class HttpResult(
    val code: Int,
    val headers: Map<String, String>,
    val body: ByteArray,
) {
    val text: String get() = String(body, Charsets.UTF_8)
    val ok: Boolean get() = code in 200..299
    fun header(name: String): String? = headers[name.lowercase()]
}

object Net {
    /** Adresses IPv4 de réseau local (Wi-Fi, partage de connexion, Ethernet), sans VPN ni réseau mobile. */
    fun lanAddresses(): List<Pair<String, Inet4Address>> {
        val out = mutableListOf<Pair<String, Inet4Address>>()
        val ifaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList() }.getOrNull() ?: return out
        for (nif in ifaces) {
            val up = runCatching { nif.isUp && !nif.isLoopback }.getOrDefault(false)
            if (!up) continue
            val name = nif.name.lowercase()
            if (EXCLUDED_IFACES.any { name.startsWith(it) }) continue
            for (addr in nif.inetAddresses.toList()) {
                if (addr !is Inet4Address || addr.isLoopbackAddress || addr.isLinkLocalAddress) continue
                if (isCgnat(addr)) continue // Tailscale et consorts (100.64.0.0/10)
                out += name to addr
            }
        }
        return out.sortedBy { (name, addr) -> score(name, addr) }
    }

    fun bestLanAddress(): Inet4Address? = lanAddresses().firstOrNull()?.second

    private val EXCLUDED_IFACES = listOf("rmnet", "ccmni", "pdp", "tun", "tap", "ppp", "dummy", "tailscale", "utun", "ipsec", "clat", "v4-", "docker", "veth", "br-")

    private fun score(name: String, addr: Inet4Address): Int {
        var s = 50
        if (name.startsWith("wlan") || name.startsWith("swlan") || name.startsWith("ap") || name.startsWith("wl")) s -= 30
        if (name.startsWith("eth") || name.startsWith("en")) s -= 20
        if (addr.isSiteLocalAddress) s -= 10
        return s
    }

    private fun isCgnat(addr: Inet4Address): Boolean {
        val b = addr.address
        val first = b[0].toInt() and 0xff
        val second = b[1].toInt() and 0xff
        return first == 100 && second in 64..127
    }

    fun request(
        url: String,
        method: String = "GET",
        body: ByteArray? = null,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 4000,
        maxBytes: Int = 4 * 1024 * 1024,
    ): HttpResult {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = true
            conn.useCaches = false
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(body.size)
                conn.outputStream.use { it.write(body) }
            } else if (method == "POST") {
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(0)
                conn.outputStream.close()
            }
            val code = conn.responseCode
            val stream: InputStream? = if (code >= 400) conn.errorStream else runCatching { conn.inputStream }.getOrNull()
            val bytes = stream?.use { readLimited(it, maxBytes) } ?: ByteArray(0)
            val hdrs = HashMap<String, String>()
            conn.headerFields.forEach { (k, v) -> if (k != null && v != null && v.isNotEmpty()) hdrs[k.lowercase()] = v.joinToString(", ") }
            return HttpResult(code, hdrs, bytes)
        } finally {
            conn.disconnect()
        }
    }

    fun get(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 4000) =
        request(url, "GET", null, headers, timeoutMs)

    fun postForm(url: String, form: Map<String, String>, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 8000): HttpResult {
        val body = formEncode(form).toByteArray(Charsets.UTF_8)
        return request(url, "POST", body, headers + ("Content-Type" to "application/x-www-form-urlencoded"), timeoutMs)
    }

    fun readLimited(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > maxBytes) break
        }
        return out.toByteArray()
    }

    fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
    fun dec(s: String): String = runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)

    fun formEncode(form: Map<String, String>): String =
        form.entries.joinToString("&") { (k, v) -> enc(k) + "=" + enc(v) }

    fun parseQuery(q: String?): Map<String, String> {
        if (q.isNullOrEmpty()) return emptyMap()
        return q.split('&').filter { it.isNotEmpty() }.associate {
            val i = it.indexOf('=')
            if (i < 0) dec(it) to "" else dec(it.substring(0, i)) to dec(it.substring(i + 1))
        }
    }

    fun resolve(base: String, relative: String): String =
        runCatching { URL(URL(base), relative.trim()).toString() }.getOrDefault(relative)

    fun hostOf(url: String): String? = runCatching { URL(url).host }.getOrNull()

    fun localAddressFor(target: String): InetAddress? = runCatching {
        java.net.DatagramSocket().use { s ->
            s.connect(InetAddress.getByName(target), 9)
            s.localAddress
        }
    }.getOrNull()
}

object Xml {
    fun escape(s: String): String = buildString(s.length + 16) {
        for (c in s) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            else -> append(c)
        }
    }

    fun unescape(s: String): String {
        if (!s.contains('&')) return s
        val re = Regex("&(#x[0-9a-fA-F]+|#[0-9]+|amp|lt|gt|quot|apos);")
        return re.replace(s) { m ->
            val e = m.groupValues[1]
            when {
                e == "amp" -> "&"
                e == "lt" -> "<"
                e == "gt" -> ">"
                e == "quot" -> "\""
                e == "apos" -> "'"
                e.startsWith("#x") -> e.substring(2).toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: m.value
                else -> e.substring(1).toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value
            }
        }
    }

    /** Premier contenu de la balise [tag] (préfixe d'espace de noms toléré), désé-chappé. */
    fun first(xml: String, tag: String): String? {
        val re = Regex("<(?:[\\w.-]+:)?" + Regex.escape(tag) + "(?:\\s[^>]*)?>(.*?)</(?:[\\w.-]+:)?" + Regex.escape(tag) + "\\s*>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        return re.find(xml)?.groupValues?.get(1)?.trim()?.let { unescape(it) }
    }

    fun blocks(xml: String, tag: String): List<String> {
        val re = Regex("<(?:[\\w.-]+:)?" + Regex.escape(tag) + "(?:\\s[^>]*)?>(.*?)</(?:[\\w.-]+:)?" + Regex.escape(tag) + "\\s*>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        return re.findAll(xml).map { it.groupValues[1] }.toList()
    }
}
