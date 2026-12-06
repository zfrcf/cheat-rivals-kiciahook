package app.castlibre.core

import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class SsdpResponse(val headers: Map<String, String>, val from: InetAddress) {
    val location: String? get() = headers["location"]
    val st: String get() = headers["st"] ?: headers["nt"] ?: ""
}

object Ssdp {
    private val GROUP = InetAddress.getByName("239.255.255.250")
    val TARGETS = listOf(
        "urn:schemas-upnp-org:device:MediaRenderer:1",
        "urn:schemas-upnp-org:service:AVTransport:1",
        "urn:dial-multiscreen-org:service:dial:1",
        "roku:ecp",
        "ssdp:all",
    )

    fun parse(packet: String, from: InetAddress): SsdpResponse? {
        val lines = packet.split("\r\n", "\n")
        if (lines.isEmpty()) return null
        val first = lines[0].uppercase()
        if (!first.startsWith("HTTP/1.1 200") && !first.startsWith("NOTIFY")) return null
        val h = HashMap<String, String>()
        for (l in lines.drop(1)) {
            val i = l.indexOf(':')
            if (i > 0) h[l.substring(0, i).trim().lowercase()] = l.substring(i + 1).trim()
        }
        return SsdpResponse(h, from)
    }

    /** Envoie les M-SEARCH et appelle [onResponse] pour chaque réponse, pendant [timeoutMs]. */
    fun search(local: Inet4Address?, timeoutMs: Long, onResponse: (SsdpResponse) -> Unit) {
        val socket = MulticastSocket(InetSocketAddress(local ?: InetAddress.getByName("0.0.0.0"), 0))
        socket.use { s ->
            runCatching { s.timeToLive = 4 }
            if (local != null) runCatching { NetworkInterface.getByInetAddress(local)?.let { s.networkInterface = it } }
            s.soTimeout = 300
            val deadline = System.currentTimeMillis() + timeoutMs
            var nextSend = 0L
            var round = 0
            val buf = ByteArray(8192)
            while (System.currentTimeMillis() < deadline) {
                if (round < 3 && System.currentTimeMillis() >= nextSend) {
                    for (st in TARGETS) {
                        val msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: $st\r\nUSER-AGENT: Android/10 UPnP/1.1 CastLibre/1.0\r\n\r\n"
                        val data = msg.toByteArray(Charsets.US_ASCII)
                        runCatching { s.send(DatagramPacket(data, data.size, GROUP, 1900)) }
                    }
                    round++
                    nextSend = System.currentTimeMillis() + 900
                }
                val p = DatagramPacket(buf, buf.size)
                try {
                    s.receive(p)
                } catch (_: SocketTimeoutException) {
                    continue
                }
                parse(String(p.data, 0, p.length, Charsets.UTF_8), p.address)?.let(onResponse)
            }
        }
    }
}

data class MdnsService(val instance: String, val host: String, val port: Int, val txt: Map<String, String>)

/** Navigateur mDNS minimal (pour trouver les Chromecast / Google TV : _googlecast._tcp). */
object Mdns {
    private val GROUP = InetAddress.getByName("224.0.0.251")

    fun buildQuery(service: String, unicastResponse: Boolean): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0))
        for (label in service.trimEnd('.').split('.')) {
            val b = label.toByteArray(Charsets.UTF_8)
            out.write(b.size); out.write(b)
        }
        out.write(0)
        out.write(0); out.write(12) // PTR
        out.write(if (unicastResponse) 0x80 else 0); out.write(1) // IN (+ bit QU)
        return out.toByteArray()
    }

    private class Reader(val b: ByteArray) {
        var i = 0
        fun u8() = b[i++].toInt() and 0xff
        fun u16() = (u8() shl 8) or u8()
        fun u32(): Long = (u16().toLong() shl 16) or u16().toLong()
        fun name(): String {
            val labels = mutableListOf<String>()
            var pos = i
            var jumped = false
            var guard = 0
            while (guard++ < 128) {
                val len = b[pos].toInt() and 0xff
                if (len == 0) { pos++; break }
                if (len and 0xC0 == 0xC0) {
                    val ptr = ((len and 0x3f) shl 8) or (b[pos + 1].toInt() and 0xff)
                    if (!jumped) i = pos + 2
                    jumped = true
                    pos = ptr
                    continue
                }
                labels += String(b, pos + 1, len, Charsets.UTF_8)
                pos += 1 + len
            }
            if (!jumped) i = pos
            return labels.joinToString(".")
        }
    }

    /** Décode une réponse mDNS ; renvoie les services trouvés pour [service]. */
    fun parse(data: ByteArray, from: InetAddress, service: String): List<MdnsService> = runCatching {
        val r = Reader(data)
        r.i = 4
        val qd = r.u16(); val an = r.u16(); val ns = r.u16(); val ar = r.u16()
        repeat(qd) { r.name(); r.i += 4 }
        val ptrs = mutableListOf<String>()
        val srv = HashMap<String, Pair<String, Int>>()
        val txt = HashMap<String, Map<String, String>>()
        val addrs = HashMap<String, String>()
        repeat(an + ns + ar) {
            val name = r.name()
            val type = r.u16(); r.u16(); r.u32()
            val len = r.u16()
            val start = r.i
            when (type) {
                12 -> ptrs += r.name()
                33 -> { r.u16(); r.u16(); val port = r.u16(); srv[name.lowercase()] = r.name() to port }
                16 -> {
                    val m = HashMap<String, String>()
                    var p = start
                    while (p < start + len) {
                        val l = data[p].toInt() and 0xff
                        val s = String(data, p + 1, l, Charsets.UTF_8)
                        val eq = s.indexOf('=')
                        if (eq > 0) m[s.substring(0, eq).lowercase()] = s.substring(eq + 1)
                        p += 1 + l
                    }
                    txt[name.lowercase()] = m
                }
                1 -> if (len == 4) addrs[name.lowercase()] = InetAddress.getByAddress(data.copyOfRange(start, start + 4)).hostAddress
            }
            r.i = start + len
        }
        val instances = (ptrs.filter { it.endsWith(service.trimEnd('.'), true) } + srv.keys.filter { it.endsWith(service.trimEnd('.'), true) }).map { it.lowercase() }.distinct()
        instances.mapNotNull { inst ->
            val s = srv[inst]
            val host = s?.first?.lowercase()?.let { addrs[it] } ?: from.hostAddress ?: return@mapNotNull null
            MdnsService(inst, host, s?.second ?: 8009, txt[inst] ?: emptyMap())
        }
    }.getOrDefault(emptyList())

    fun browse(local: Inet4Address?, service: String, timeoutMs: Long, onService: (MdnsService) -> Unit) {
        val legacy = DatagramSocket(InetSocketAddress(local ?: InetAddress.getByName("0.0.0.0"), 0))
        val multi = runCatching {
            MulticastSocket(null as java.net.SocketAddress?).apply {
                reuseAddress = true
                bind(InetSocketAddress(5353))
                val nif = local?.let { NetworkInterface.getByInetAddress(it) }
                if (nif != null) joinGroup(InetSocketAddress(GROUP, 5353), nif) else @Suppress("DEPRECATION") joinGroup(GROUP)
                timeToLive = 255
                soTimeout = 300
            }
        }.getOrNull()
        val pool = Executors.newFixedThreadPool(2) { r -> Thread(r, "mdns").apply { isDaemon = true } }
        val deadline = System.currentTimeMillis() + timeoutMs
        fun listen(sock: DatagramSocket) {
            sock.soTimeout = 300
            val buf = ByteArray(9000)
            while (System.currentTimeMillis() < deadline) {
                val p = DatagramPacket(buf, buf.size)
                try { sock.receive(p) } catch (_: Exception) { continue }
                parse(p.data.copyOf(p.length), p.address, service).forEach(onService)
            }
        }
        try {
            pool.execute { listen(legacy) }
            multi?.let { m -> pool.execute { listen(m) } }
            repeat(3) {
                val q1 = buildQuery(service, unicastResponse = false)
                runCatching { legacy.send(DatagramPacket(q1, q1.size, GROUP, 5353)) }
                multi?.let { m -> runCatching { m.send(DatagramPacket(q1, q1.size, GROUP, 5353)) } }
                Thread.sleep(800)
            }
            pool.shutdown()
            pool.awaitTermination(timeoutMs + 500, TimeUnit.MILLISECONDS)
        } finally {
            pool.shutdownNow()
            runCatching { legacy.close() }
            runCatching { multi?.close() }
        }
    }
}

/** Une TV (ou box) trouvée sur le réseau, avec tout ce qu'elle sait faire. */
data class TvDevice(
    val host: String,
    val name: String,
    val manufacturer: String? = null,
    val model: String? = null,
    val upnp: UpnpDevice? = null,
    val dialUrl: String? = null,
    val castPort: Int? = null,
    val rokuPort: Int? = null,
) {
    val id: String get() = host
    val hasDlna get() = upnp?.isRenderer == true
    val hasCast get() = castPort != null
    val hasRoku get() = rokuPort != null
    val canYouTube get() = hasCast || dialUrl != null || hasRoku
    val canMedia get() = hasDlna || hasCast || hasRoku

    val protocols: List<String>
        get() = buildList {
            if (hasCast) add("Chromecast")
            if (hasDlna) add("DLNA")
            if (hasRoku) add("Roku")
            if (dialUrl != null || hasCast || hasRoku) add("YouTube")
        }

    fun merge(o: TvDevice): TvDevice {
        // Le nom le plus parlant gagne : Chromecast (nom choisi par l'utilisateur) > UPnP > reste.
        fun placeholder(n: String) = n == host || n.endsWith("($host)")
        val betterName = when {
            placeholder(name) && !placeholder(o.name) -> o.name
            placeholder(o.name) -> name
            o.castPort != null && castPort == null -> o.name
            else -> name
        }
        return TvDevice(
            host = host,
            name = betterName,
            manufacturer = manufacturer ?: o.manufacturer,
            model = model ?: o.model,
            upnp = if (upnp?.isRenderer == true) upnp else o.upnp ?: upnp,
            dialUrl = dialUrl ?: o.dialUrl,
            castPort = castPort ?: o.castPort,
            rokuPort = rokuPort ?: o.rokuPort,
        )
    }

    /** Meilleur pilote pour les photos/vidéos/musique. */
    fun mediaRenderer(): Renderer? = when {
        hasCast -> CastV2Renderer(host, castPort!!)
        hasDlna -> DlnaRenderer(upnp!!)
        hasRoku -> RokuRenderer(host, rokuPort!!)
        else -> null
    }

    /** Pilotes possibles, du meilleur au moins bon (pour réessayer en cas d'échec). */
    fun mediaRenderers(): List<() -> Renderer> = buildList {
        if (hasCast) add { CastV2Renderer(host, castPort!!) }
        if (hasDlna) add { DlnaRenderer(upnp!!) }
        if (hasRoku) add { RokuRenderer(host, rokuPort!!) }
    }

    fun playYouTube(videoId: String, listId: String?) {
        val errors = mutableListOf<String>()
        if (hasCast) runCatching { CastYouTube.play(host, castPort!!, videoId, listId); return }.onFailure { errors += it.message ?: "$it" }
        val dial = dialUrl
        if (dial != null) runCatching { Dial.playYouTube(dial, videoId, listId); return }.onFailure { errors += it.message ?: "$it" }
        if (hasRoku) runCatching { RokuRenderer.playYouTube(host, videoId); return }.onFailure { errors += it.message ?: "$it" }
        throw CastException(errors.firstOrNull() ?: "Cette TV ne permet pas de lancer YouTube à distance")
    }
}

/** Recherche des TV : SSDP (DLNA, DIAL, Roku) + mDNS (Chromecast), en parallèle. */
class DeviceScanner(private val local: Inet4Address?) {
    private val devices = ConcurrentHashMap<String, TvDevice>()

    fun scan(durationMs: Long = 5000, onUpdate: (List<TvDevice>) -> Unit) {
        val pool = Executors.newFixedThreadPool(8) { r -> Thread(r, "scan").apply { isDaemon = true } }
        val seenLocations = ConcurrentHashMap.newKeySet<String>()
        val seenRoku = ConcurrentHashMap.newKeySet<String>()
        fun publish(d: TvDevice) {
            devices.merge(d.host, d) { a, b -> a.merge(b) }
            onUpdate(snapshot())
        }
        try {
            pool.execute {
                runCatching {
                    Mdns.browse(local, "_googlecast._tcp.local", durationMs) { s ->
                        val name = s.txt["fn"]?.takeIf { it.isNotBlank() } ?: s.instance.substringBefore("._googlecast").substringBeforeLast('-')
                        publish(TvDevice(s.host, name, manufacturer = "Google Cast", model = s.txt["md"], castPort = s.port))
                    }
                }.onFailure { CoreLog.d("scan", "mDNS : $it") }
            }
            runCatching {
                Ssdp.search(local, durationMs) { r ->
                    val loc = r.location ?: return@search
                    val host = r.from.hostAddress ?: return@search
                    if (r.st.equals("roku:ecp", true) || r.headers["server"]?.contains("Roku", true) == true) {
                        if (seenRoku.add(host)) pool.execute {
                            val (name, model) = RokuRenderer.name(host) ?: ("Roku" to null)
                            publish(TvDevice(host, name, "Roku", model, rokuPort = runCatching { java.net.URL(loc).port }.getOrNull()?.takeIf { it > 0 } ?: 8060))
                        }
                        return@search
                    }
                    if (seenLocations.add(loc)) pool.execute {
                        val d = UpnpDevice.fetch(loc) ?: return@execute
                        if (!d.isRenderer && d.dialAppUrl == null) return@execute
                        publish(TvDevice(d.host.ifBlank { host }, d.friendlyName, d.manufacturer, d.modelName, upnp = d, dialUrl = d.dialAppUrl))
                    }
                }
            }.onFailure { CoreLog.d("scan", "SSDP : $it") }
            pool.shutdown()
            pool.awaitTermination(6, TimeUnit.SECONDS)
        } finally {
            pool.shutdownNow()
        }
    }

    fun snapshot(): List<TvDevice> = devices.values.sortedWith(compareBy({ !it.canMedia }, { it.name.lowercase() }))
}

/**
 * Ajout manuel d'une TV par son adresse IP, quand la recherche automatique est bloquée
 * (Wi-Fi qui filtre le multicast, routeur « isolation des clients », surcouche Android bridée…).
 */
object DeviceProbe {
    private fun portOpen(ip: String, port: Int, timeoutMs: Int = 1500): Boolean = runCatching {
        java.net.Socket().use { it.connect(InetSocketAddress(ip, port), timeoutMs); true }
    }.getOrDefault(false)

    /** M-SEARCH envoyé directement à la TV (UPnP 1.1 « unicast »). */
    fun unicastSsdp(ip: String, local: Inet4Address?, timeoutMs: Long = 2500): List<SsdpResponse> {
        val out = mutableListOf<SsdpResponse>()
        DatagramSocket(InetSocketAddress(local ?: InetAddress.getByName("0.0.0.0"), 0)).use { s ->
            s.soTimeout = 300
            val target = InetAddress.getByName(ip)
            // HOST multicast : seul accepté par libupnp (très répandu dans les TV), même en envoi direct.
            // HOST = IP de la TV : forme « unicast » stricte d'UPnP 1.1.
            for (host in listOf("239.255.255.250:1900", "$ip:1900"))
                for (st in listOf("ssdp:all", "urn:schemas-upnp-org:device:MediaRenderer:1", "urn:dial-multiscreen-org:service:dial:1", "roku:ecp")) {
                    val msg = "M-SEARCH * HTTP/1.1\r\nHOST: $host\r\nMAN: \"ssdp:discover\"\r\nMX: 1\r\nST: $st\r\nUSER-AGENT: Android/15 UPnP/1.1 CastLibre/1.1\r\n\r\n"
                    val data = msg.toByteArray(Charsets.US_ASCII)
                    runCatching { s.send(DatagramPacket(data, data.size, target, 1900)) }
                }
            val deadline = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(8192)
            while (System.currentTimeMillis() < deadline) {
                val p = DatagramPacket(buf, buf.size)
                try { s.receive(p) } catch (_: Exception) { continue }
                Ssdp.parse(String(p.data, 0, p.length, Charsets.UTF_8), p.address)?.let { out += it }
            }
        }
        return out
    }

    fun probe(ip: String, local: Inet4Address? = null): TvDevice? {
        var result: TvDevice? = null
        fun add(d: TvDevice) { result = result?.merge(d) ?: d }
        // Google Cast
        if (portOpen(ip, 8009)) {
            val name = runCatching {
                org.json.JSONObject(Net.get("http://$ip:8008/setup/eureka_info?params=name,device_info", timeoutMs = 2000).text).optString("name")
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Chromecast ($ip)"
            add(TvDevice(ip, name, "Google Cast", castPort = 8009))
        }
        // Roku
        if (portOpen(ip, 8060)) RokuRenderer.name(ip)?.let { (name, model) -> add(TvDevice(ip, name, "Roku", model, rokuPort = 8060)) }
        // DLNA / DIAL
        val seen = HashSet<String>()
        for (r in unicastSsdp(ip, local)) {
            val loc = r.location ?: continue
            if (!seen.add(loc) || r.st.equals("roku:ecp", true)) continue
            val d = UpnpDevice.fetch(loc) ?: continue
            if (d.isRenderer || d.dialAppUrl != null) add(TvDevice(ip, d.friendlyName, d.manufacturer, d.modelName, upnp = d, dialUrl = d.dialAppUrl))
        }
        return result
    }
}
