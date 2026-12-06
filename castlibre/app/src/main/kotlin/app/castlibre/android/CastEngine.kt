package app.castlibre.android

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.net.wifi.WifiManager
import android.util.Log
import androidx.core.content.ContextCompat
import app.castlibre.core.CastException
import app.castlibre.core.CastMedia
import app.castlibre.core.CastServer
import app.castlibre.core.CoreLog
import app.castlibre.core.DeviceProbe
import app.castlibre.core.DeviceScanner
import app.castlibre.core.MediaKind
import app.castlibre.core.MediaRegistry
import app.castlibre.core.MediaSource
import app.castlibre.core.Net
import app.castlibre.core.PlayState
import app.castlibre.core.PlaybackStatus
import app.castlibre.core.ProxySource
import app.castlibre.core.ReceiverHub
import app.castlibre.core.Renderer
import app.castlibre.core.RokuRenderer
import app.castlibre.core.TvDevice
import app.castlibre.core.WebReceiverRenderer
import app.castlibre.core.YouTubeLinks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/** Destination choisie : une TV trouvée sur le Wi-Fi, ou le navigateur de n'importe quelle TV. */
sealed class Target {
    data class Tv(val device: TvDevice) : Target()
    object Browser : Target()

    val label: String get() = when (this) { is Tv -> device.name; Browser -> "Navigateur de la TV" }
}

enum class NowKind { PHOTO, VIDEO, AUDIO, YOUTUBE, WEB, MIRROR }

data class NowPlaying(val title: String, val kind: NowKind, val target: String, val protocol: String)

/** Photos (ou pages de PDF) affichées l'une après l'autre. */
class Slideshow(val title: String, val count: Int, val thumbnail: (Int) -> Any?, val source: (Int) -> MediaSource, val onClose: () -> Unit = {}) {
    val index = MutableStateFlow(0)
    val auto = MutableStateFlow(false)
    val intervalSec = MutableStateFlow(6)
}

class CastEngine(private val context: Context) {
    val server = CastServer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs = context.getSharedPreferences("castlibre", Context.MODE_PRIVATE)

    val devices = MutableStateFlow<List<TvDevice>>(emptyList())
    val scanning = MutableStateFlow(false)
    val target = MutableStateFlow<Target?>(null)
    val nowPlaying = MutableStateFlow<NowPlaying?>(null)
    val status = MutableStateFlow<PlaybackStatus?>(null)
    val busy = MutableStateFlow<String?>(null)
    val receiverClient = MutableStateFlow<ReceiverHub.Client?>(null)
    val address = MutableStateFlow("")
    val slideshow = MutableStateFlow<Slideshow?>(null)
    val mirroring = MutableStateFlow(false)
    /** Messages pour l'utilisateur (gardés tant que l'interface ne les a pas affichés). */
    val messages = Channel<String>(Channel.BUFFERED)
    /** L'interface doit ouvrir le choix de TV (action en attente d'une destination). */
    val pickerRequested = MutableStateFlow(false)

    @Volatile private var renderer: Renderer? = null
    @Volatile private var rendererFor: Any? = null
    private val castMutex = Mutex()
    private var pollJob: Job? = null
    private var slideJob: Job? = null
    private var pending: (() -> Unit)? = null
    private var scanJob: Job? = null

    fun start() {
        CoreLog.sink = { tag, msg -> Log.d("CastLibre/$tag", msg) }
        scope.launch {
            runCatching { server.start(8765) }.onFailure { say("Serveur local impossible à démarrer : ${it.message}") }
            refreshAddress()
        }
        scan()
        // Surveille la page récepteur ouverte sur une TV.
        scope.launch {
            while (isActive) {
                val c = server.receiver.activeClient()
                receiverClient.value = c
                if (c != null && target.value == null && prefs.getBoolean("last_browser", false)) target.value = Target.Browser
                refreshAddress()
                delay(2000)
            }
        }
    }

    private fun refreshAddress() {
        val ip = wifiAddress()
        server.hostAddress = ip
        if (server.port > 0) address.value = (ip ?: "?") + ":" + server.port
    }

    fun wifiAddress(): String? = Net.bestLanAddress()?.hostAddress

    fun say(msg: String) { messages.trySend(msg) }

    // ------------------------------------------------------------------ Recherche des TV

    /** TV vues par le service mDNS d'Android ou ajoutées à la main (par adresse IP). */
    private val extra = ConcurrentHashMap<String, TvDevice>()
    @Volatile private var lastFound: List<TvDevice> = emptyList()

    private fun publishDevices(list: List<TvDevice> = lastFound) {
        lastFound = list
        devices.value = mergeWithKnown(list)
        autoSelect()
    }

    private fun addExtra(d: TvDevice) {
        extra[d.host] = extra[d.host]?.merge(d) ?: d
        publishDevices()
    }

    fun scan() {
        if (scanJob?.isActive == true) return
        scanJob = scope.launch {
            scanning.value = true
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val lock = wifi.createMulticastLock("castlibre-scan").apply { setReferenceCounted(false) }
            try {
                lock.acquire()
                val local = Net.bestLanAddress() as? Inet4Address
                if (local == null) say("Pas de Wi-Fi : connecte le téléphone au même Wi-Fi que la TV")
                // TV ajoutées à la main : on vérifie qu'elles répondent toujours.
                val manual = manualHosts().map { ip -> launch { runCatching { DeviceProbe.probe(ip, local) }.getOrNull()?.let { addExtra(it) } } }
                // Service mDNS d'Android : plus fiable que nos paquets multicast sur certains téléphones (Honor, Huawei, Xiaomi…).
                val nsd = launch { runCatching { nsdBrowse(5000) { addExtra(it) } } }
                val scanner = DeviceScanner(local)
                scanner.scan(5000) { list -> publishDevices(list) }
                withTimeoutOrNull(4000) { (manual + nsd).joinAll() }
                publishDevices(scanner.snapshot())
            } catch (e: Exception) {
                say("Recherche impossible : ${e.message}")
            } finally {
                runCatching { lock.release() }
                scanning.value = false
            }
        }
    }

    private fun manualHosts(): Set<String> = prefs.getStringSet("manual_hosts", emptySet())?.toSet() ?: emptySet()

    /** Ajoute une TV par son adresse IP (quand la recherche automatique ne la voit pas). */
    fun addManualDevice(input: String) {
        val ip = input.trim().removePrefix("http://").removePrefix("https://").substringBefore('/').substringBefore(':')
        if (!Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matches(ip) || ip.split('.').any { it.toInt() > 255 }) {
            say("Adresse invalide : tape par exemple 192.168.1.25")
            return
        }
        scope.launch {
            busy.value = "Connexion à $ip…"
            try {
                val d = DeviceProbe.probe(ip, Net.bestLanAddress() as? Inet4Address)
                if (d == null) {
                    say("Aucune TV compatible ne répond à $ip. Vérifie l'adresse (réglages réseau de la TV) et que la TV est allumée.")
                } else {
                    prefs.edit().putStringSet("manual_hosts", manualHosts() + ip).apply()
                    addExtra(d)
                    withContext(Dispatchers.Main) { select(Target.Tv(devices.value.firstOrNull { it.host == ip } ?: d)) }
                    say("TV ajoutée : ${d.name}")
                }
            } finally {
                busy.value = null
            }
        }
    }

    // ------------------------------------------------------------------ mDNS système (NsdManager)

    private suspend fun nsdBrowse(durationMs: Long, onFound: (TvDevice) -> Unit) {
        val nsd = context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        val found = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { found.close() }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceFound(info: NsdServiceInfo) { found.trySend(info) }
            override fun onServiceLost(info: NsdServiceInfo) {}
        }
        try {
            nsd.discoverServices("_googlecast._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (e: Exception) {
            Log.d("CastLibre", "NSD indisponible : ${e.message}")
            return
        }
        try {
            withTimeoutOrNull(durationMs) {
                for (info in found) {
                    val resolved = withTimeoutOrNull(2500) { nsdResolve(nsd, info) } ?: continue
                    nsdToDevice(resolved)?.let(onFound)
                }
            }
        } finally {
            runCatching { nsd.stopServiceDiscovery(listener) }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun nsdResolve(nsd: NsdManager, info: NsdServiceInfo): NsdServiceInfo? = suspendCancellableCoroutine { cont ->
        val l = object : NsdManager.ResolveListener {
            override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) { if (cont.isActive) cont.resume(null) }
            override fun onServiceResolved(si: NsdServiceInfo) { if (cont.isActive) cont.resume(si) }
        }
        try {
            nsd.resolveService(info, l)
            cont.invokeOnCancellation { if (Build.VERSION.SDK_INT >= 34) runCatching { nsd.stopServiceResolution(l) } }
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }

    @Suppress("DEPRECATION")
    private fun nsdToDevice(si: NsdServiceInfo): TvDevice? {
        val addr = (if (Build.VERSION.SDK_INT >= 34) si.hostAddresses.firstOrNull { it is Inet4Address } else si.host) as? Inet4Address ?: return null
        val ip = addr.hostAddress ?: return null
        val txt = runCatching { si.attributes.mapValues { (_, v) -> v?.toString(Charsets.UTF_8).orEmpty() } }.getOrDefault(emptyMap())
        val name = txt["fn"]?.takeIf { it.isNotBlank() } ?: si.serviceName ?: "Chromecast ($ip)"
        return TvDevice(ip, name, "Google Cast", txt["md"], castPort = si.port.takeIf { it > 0 } ?: 8009)
    }

    private fun mergeWithKnown(found: List<TvDevice>): List<TvDevice> {
        val byHost = LinkedHashMap<String, TvDevice>()
        found.forEach { byHost[it.host] = it }
        extra.values.forEach { e -> byHost[e.host] = byHost[e.host]?.merge(e) ?: e }
        // Une TV sélectionnée reste dans la liste même si elle n'a pas répondu cette fois.
        (target.value as? Target.Tv)?.device?.let { if (it.host !in byHost) byHost[it.host] = it }
        return byHost.values.sortedWith(compareBy({ !it.canMedia }, { it.name.lowercase() }))
    }

    private fun autoSelect() {
        if (target.value != null) {
            // Met à jour la TV choisie avec les capacités découvertes depuis.
            (target.value as? Target.Tv)?.let { t -> devices.value.firstOrNull { it.host == t.device.host }?.let { if (it != t.device) target.value = Target.Tv(it) } }
            return
        }
        val last = prefs.getString("last_host", null) ?: return
        devices.value.firstOrNull { it.host == last }?.let { target.value = Target.Tv(it) }
    }

    fun select(t: Target) {
        if (target.value != t) closeRenderer()
        target.value = t
        prefs.edit().putString("last_host", (t as? Target.Tv)?.device?.host).putBoolean("last_browser", t is Target.Browser).apply()
        pending?.let { action -> pending = null; action() }
    }

    /** Exécute [action] avec une TV choisie ; sinon ouvre le choix de TV et l'exécute après. */
    fun withTarget(action: () -> Unit) {
        if (target.value != null) action() else {
            pending = action
            pickerRequested.value = true
        }
    }

    // ------------------------------------------------------------------ Envoi de médias

    private fun closeRenderer() {
        val r = renderer
        renderer = null
        rendererFor = null
        if (r != null) scope.launch { runCatching { r.close() } }
    }

    private fun startKeepAlive() {
        val i = Intent(context, CastService::class.java).setAction(CastService.ACTION_KEEP)
        runCatching { ContextCompat.startForegroundService(context, i) }
    }

    /** Envoie un média à la TV choisie, en essayant chaque protocole de la TV si besoin. */
    private suspend fun load(media: CastMedia, kind: NowKind) {
        val t = target.value ?: throw CastException("Aucune TV choisie")
        val tvName = t.label
        when (t) {
            Target.Browser -> {
                if (server.receiver.activeClient() == null) {
                    say("Ouvre ${address.value} dans le navigateur de la TV, puis réessaie.")
                }
                val r = (renderer as? WebReceiverRenderer) ?: WebReceiverRenderer(server).also { renderer = it; rendererFor = t }
                r.load(media)
                nowPlaying.value = NowPlaying(media.title, kind, tvName, r.protocol)
            }
            is Target.Tv -> {
                val current = renderer
                if (current != null && rendererFor == t && current.supports(media.kind)) {
                    try {
                        current.load(media)
                        nowPlaying.value = NowPlaying(media.title, kind, tvName, current.protocol)
                        return
                    } catch (e: Exception) {
                        Log.w("CastLibre", "nouvel essai après : $e")
                        closeRenderer()
                    }
                }
                val factories = t.device.mediaRenderers()
                if (factories.isEmpty()) throw CastException("« ${t.device.name} » ne sait que lancer YouTube. Pour ce contenu, choisis « Navigateur de la TV » ou la recopie d'écran.")
                var lastError: Exception? = null
                for (f in factories) {
                    val r = runCatching { f() }.getOrNull() ?: continue
                    try {
                        r.load(media)
                        renderer = r
                        rendererFor = t
                        nowPlaying.value = NowPlaying(media.title, kind, tvName, r.protocol)
                        return
                    } catch (e: Exception) {
                        Log.w("CastLibre", "${r.protocol} a échoué : $e")
                        lastError = e
                        runCatching { r.close() }
                    }
                }
                throw lastError ?: CastException("La TV n'a pas accepté le média")
            }
        }
    }

    private fun launchCast(label: String, block: suspend () -> Unit) {
        scope.launch {
            busy.value = label
            try {
                castMutex.withLock { block() }
                startKeepAlive()
                startPolling()
            } catch (e: Exception) {
                Log.w("CastLibre", "échec", e)
                say(e.message ?: "Échec de l'envoi")
            } finally {
                busy.value = null
            }
        }
    }

    fun castUri(uri: Uri, mimeHint: String? = null) = withTarget {
        scope.launch {
            val info = runCatching { Sources.info(context, uri, mimeHint) }.getOrElse { say("Fichier illisible"); return@launch }
            val mime = info.mime
            when {
                mime == "application/pdf" -> withContext(Dispatchers.Main) { openPdf(uri, info.name) }
                mime.startsWith("image/") -> withContext(Dispatchers.Main) { showPhotos(listOf(uri)) }
                MediaKind.fromMime(mime) == MediaKind.VIDEO || MediaKind.fromMime(mime) == MediaKind.AUDIO -> castMediaFile(uri, info)
                else -> say("« ${info.name} » : ce type de fichier ne s'affiche pas directement. Ouvre-le sur le téléphone et utilise la recopie d'écran.")
            }
        }
    }

    private fun castMediaFile(uri: Uri, info: FileInfo) {
        stopSlideshow()
        val src = Sources.media(context, uri, info)
        val kind = if (MediaKind.fromMime(src.mimeType) == MediaKind.AUDIO) NowKind.AUDIO else NowKind.VIDEO
        launchCast("Envoi de « ${info.name} »…") {
            val m = server.publish(src, info.name.substringBeforeLast('.'), MediaRegistry.extFor(src.mimeType).let { if (it == "bin") info.name.substringAfterLast('.', "bin") else it })
            load(m, kind)
        }
    }

    // ------------------------------------------------------------------ Photos / PDF

    fun showPhotos(uris: List<Uri>, start: Int = 0) = withTarget {
        if (uris.isEmpty()) return@withTarget
        val s = Slideshow(if (uris.size == 1) "Photo" else "${uris.size} photos", uris.size,
            thumbnail = { uris[it] }, source = { Sources.photo(context, uris[it]) })
        openSlideshow(s, start)
    }

    fun openPdf(uri: Uri, name: String) = withTarget {
        val doc = runCatching { PdfDocument(context, uri) }.getOrElse { say("PDF illisible (protégé par mot de passe ?)"); return@withTarget }
        val s = Slideshow(name, doc.pageCount, thumbnail = { null }, source = { doc.page(it) }, onClose = { doc.close() })
        openSlideshow(s, 0)
    }

    private fun openSlideshow(s: Slideshow, start: Int) {
        slideshow.value?.let { it.auto.value = false; it.onClose() }
        slideshow.value = s
        showSlide(start)
    }

    fun showSlide(index: Int) {
        val s = slideshow.value ?: return
        val i = ((index % s.count) + s.count) % s.count
        s.index.value = i
        launchCast("Photo ${i + 1}/${s.count}…") {
            val src = s.source(i)
            src.length // prépare (recompression) avant d'avertir la TV
            val m = server.publish(src, if (s.count > 1) "${s.title} — ${i + 1}/${s.count}" else s.title, "jpg")
            load(m, NowKind.PHOTO)
        }
    }

    fun nextSlide() = slideshow.value?.let { showSlide(it.index.value + 1) }
    fun prevSlide() = slideshow.value?.let { showSlide(it.index.value - 1) }

    fun setAuto(on: Boolean) {
        val s = slideshow.value ?: return
        s.auto.value = on
        slideJob?.cancel()
        if (on) slideJob = scope.launch {
            while (isActive && s.auto.value && slideshow.value === s) {
                delay(s.intervalSec.value * 1000L)
                if (s.auto.value && slideshow.value === s) withContext(Dispatchers.Main) { nextSlide() }
            }
        }
    }

    fun stopSlideshow() {
        slideJob?.cancel()
        slideshow.value?.let { it.auto.value = false; it.onClose() }
        slideshow.value = null
    }

    // ------------------------------------------------------------------ YouTube

    fun castYouTube(text: String) {
        val id = YouTubeLinks.videoId(text)
        if (id == null) { say("Lien YouTube non reconnu"); return }
        val list = YouTubeLinks.playlistId(text)
        withTarget {
            stopSlideshow()
            launchCast("Ouverture de YouTube sur la TV…") {
                when (val t = target.value) {
                    Target.Browser -> {
                        val r = (renderer as? WebReceiverRenderer) ?: WebReceiverRenderer(server).also { renderer = it; rendererFor = t }
                        r.showYouTube(id, list)
                        nowPlaying.value = NowPlaying("Vidéo YouTube", NowKind.YOUTUBE, t.label, "Navigateur TV")
                    }
                    is Target.Tv -> {
                        if (!t.device.canYouTube) throw CastException("« ${t.device.name} » ne permet pas de lancer YouTube à distance. Choisis « Navigateur de la TV ».")
                        t.device.playYouTube(id, list)
                        nowPlaying.value = NowPlaying("Vidéo YouTube", NowKind.YOUTUBE, t.label, "appli YouTube de la TV")
                        say("YouTube lancé sur la TV. Pause et volume : télécommande ou appli YouTube.")
                    }
                    null -> {}
                }
            }
        }
    }

    // ------------------------------------------------------------------ Internet

    fun isDirectMedia(url: String): Boolean {
        val m = MediaRegistry.mimeFromName(url.substringBefore('#'))
        return m != null && MediaKind.fromMime(m) != null
    }

    /** Lien vers une vidéo/musique/photo en ligne : la TV la lit directement (ou via le téléphone). */
    fun castLink(url: String, title: String = "", referer: String? = null) = withTarget {
        if (YouTubeLinks.looksLikeYouTube(url) && YouTubeLinks.videoId(url) != null) { castYouTube(url); return@withTarget }
        val mime = MediaRegistry.mimeFromName(url.substringBefore('#')) ?: "video/mp4"
        val kind = MediaKind.fromMime(mime) ?: MediaKind.VIDEO
        val name = title.ifBlank { Uri.parse(url).lastPathSegment ?: "Vidéo en ligne" }
        stopSlideshow()
        launchCast("Envoi de la vidéo…") {
            val t = target.value
            val isHls = mime.contains("mpegurl")
            // Chromecast et navigateur lisent le lien directement ; les TV DLNA passent par le téléphone
            // (TLS récent, Referer, cookies…), sauf pour le HLS qu'on ne sait pas relayer.
            val direct = isHls || t == Target.Browser || (t is Target.Tv && t.device.hasCast)
            val media = if (direct) CastMedia(url, mime, name, kind) else {
                val headers = buildMap { referer?.let { put("Referer", it) } }
                server.publish(ProxySource(url, headers, mime), name, MediaRegistry.extFor(mime))
            }
            load(media, if (kind == MediaKind.AUDIO) NowKind.AUDIO else if (kind == MediaKind.IMAGE) NowKind.PHOTO else NowKind.VIDEO)
        }
    }

    /** Affiche une page web sur la TV (navigateur de la TV uniquement). */
    fun showWebPage(url: String, fullScreen: Boolean) {
        if (server.receiver.activeClient() == null) {
            say("Pour afficher un site, ouvre d'abord ${address.value} dans le navigateur de la TV (ou utilise la recopie d'écran).")
            return
        }
        if (target.value != Target.Browser) select(Target.Browser)
        val r = (renderer as? WebReceiverRenderer) ?: WebReceiverRenderer(server).also { renderer = it; rendererFor = Target.Browser }
        r.showWeb(url, fullScreen)
        nowPlaying.value = NowPlaying(Uri.parse(url).host ?: url, NowKind.WEB, Target.Browser.label, r.protocol)
    }

    // ------------------------------------------------------------------ Recopie d'écran

    fun onMirrorStarted() {
        mirroring.value = true
        if (server.receiver.activeClient() != null) {
            if (target.value != Target.Browser) select(Target.Browser)
            val r = (renderer as? WebReceiverRenderer) ?: WebReceiverRenderer(server).also { renderer = it; rendererFor = Target.Browser }
            r.showMirror()
            nowPlaying.value = NowPlaying("Recopie de l'écran", NowKind.MIRROR, Target.Browser.label, "Navigateur TV")
        } else {
            say("Recopie prête : ouvre ${address.value} dans le navigateur de la TV.")
        }
    }

    /** La recopie s'est arrêtée sans nous (écran verrouillé, « Arrêter le partage » dans la barre d'état…). */
    fun onMirrorEnded() {
        if (!mirroring.value) return
        mirroring.value = false
        say("Recopie arrêtée par Android (écran verrouillé ou partage arrêté). Relance-la si besoin.")
        if (nowPlaying.value?.kind == NowKind.MIRROR) stopAll()
    }

    fun stopMirror() {
        runCatching { context.startService(Intent(context, CastService::class.java).setAction(CastService.ACTION_STOP_MIRROR)) }
        mirroring.value = false
        if (nowPlaying.value?.kind == NowKind.MIRROR) stopAll()
    }

    // ------------------------------------------------------------------ Télécommande

    private fun act(label: String, block: (Renderer) -> Unit) {
        val r = renderer ?: return
        scope.launch {
            runCatching { block(r) }.onFailure { say("$label : ${it.message}") }
            runCatching { status.value = r.status() }
        }
    }

    fun togglePlay() = act("Lecture") { r -> if (status.value?.state == PlayState.PLAYING) r.pause() else r.play() }
    fun seekTo(sec: Double) = act("Avance") { it.seek(sec) }
    fun seekBy(delta: Double) = act("Avance") { it.seek(((status.value?.positionSec ?: 0.0) + delta).coerceAtLeast(0.0)) }

    /** Touches volume du téléphone → volume de la TV. Renvoie false si rien n'est en cours. */
    fun volumeStep(up: Boolean): Boolean {
        val r = renderer ?: return false
        if (nowPlaying.value == null) return false
        scope.launch {
            runCatching {
                if (r is RokuRenderer) r.volumeStep(up) else {
                    val v = status.value?.volume ?: r.status().volume ?: 0.5f
                    val nv = (v + if (up) 0.05f else -0.05f).coerceIn(0f, 1f)
                    r.setVolume(nv)
                    status.value = status.value?.copy(volume = nv)
                    say("Volume TV : ${(nv * 100).toInt()} %")
                }
            }.onFailure { say(it.message ?: "Volume non réglable") }
        }
        return true
    }

    fun stopAll() {
        stopSlideshow()
        pollJob?.cancel()
        val r = renderer
        nowPlaying.value = null
        status.value = null
        if (mirroring.value) runCatching { context.startService(Intent(context, CastService::class.java).setAction(CastService.ACTION_STOP_MIRROR)) }
        mirroring.value = false
        scope.launch { runCatching { r?.stop() } }
        runCatching { context.startService(Intent(context, CastService::class.java).setAction(CastService.ACTION_STOP)) }
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            var errors = 0
            while (isActive && nowPlaying.value != null) {
                val r = renderer
                val k = nowPlaying.value?.kind
                if (r != null && (k == NowKind.VIDEO || k == NowKind.AUDIO)) {
                    val st = runCatching { r.status() }.getOrNull()
                    status.value = st
                    if (st?.state == PlayState.ERROR) {
                        if (++errors == 3) say(st.message ?: "La TV signale une erreur de lecture")
                    } else errors = 0
                }
                delay(1000)
            }
        }
    }

    companion object {
        @Volatile private var instance: CastEngine? = null
        fun get(context: Context): CastEngine = instance ?: synchronized(this) {
            instance ?: CastEngine(context.applicationContext).also { instance = it; it.start() }
        }
    }
}
