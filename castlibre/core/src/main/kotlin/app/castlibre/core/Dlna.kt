package app.castlibre.core

/** Service UPnP (AVTransport, RenderingControl…) d'une TV. */
data class UpnpService(val serviceType: String, val controlUrl: String)

data class UpnpDevice(
    val location: String,
    val host: String,
    val friendlyName: String,
    val manufacturer: String?,
    val modelName: String?,
    val udn: String?,
    val deviceType: String?,
    val avTransport: UpnpService?,
    val renderingControl: UpnpService?,
    /** Adresse DIAL (lancement d'applis : YouTube…), si la TV la propose. */
    val dialAppUrl: String?,
) {
    val isRenderer: Boolean get() = avTransport != null

    companion object {
        fun parse(location: String, xml: String, dialAppUrl: String?): UpnpDevice {
            val base = Xml.first(xml, "URLBase")?.takeIf { it.startsWith("http") } ?: location
            val services = Xml.blocks(xml, "service").mapNotNull { block ->
                val type = Xml.first(block, "serviceType") ?: return@mapNotNull null
                val ctl = Xml.first(block, "controlURL") ?: return@mapNotNull null
                UpnpService(type, Net.resolve(base, ctl))
            }
            val host = Net.hostOf(location) ?: ""
            return UpnpDevice(
                location = location,
                host = host,
                friendlyName = Xml.first(xml, "friendlyName")?.takeIf { it.isNotBlank() } ?: host,
                manufacturer = Xml.first(xml, "manufacturer"),
                modelName = Xml.first(xml, "modelName"),
                udn = Xml.first(xml, "UDN"),
                deviceType = Xml.first(xml, "deviceType"),
                avTransport = services.firstOrNull { it.serviceType.contains(":AVTransport:", true) },
                renderingControl = services.firstOrNull { it.serviceType.contains(":RenderingControl:", true) },
                dialAppUrl = dialAppUrl?.trim()?.takeIf { it.startsWith("http") },
            )
        }

        fun fetch(location: String): UpnpDevice? = runCatching {
            val r = Net.get(location, timeoutMs = 3500)
            if (!r.ok) return null
            parse(location, r.text, r.header("application-url"))
        }.onFailure { CoreLog.d("upnp", "description $location : $it") }.getOrNull()
    }
}

/** Pilotage d'une TV DLNA / UPnP (Samsung, LG, Sony, Philips, Panasonic, Hisense, TCL, box…). */
class DlnaRenderer(val device: UpnpDevice) : Renderer {
    override val protocol = "DLNA"
    private val av = device.avTransport ?: throw CastException("Cette TV n'accepte pas la lecture DLNA")
    @Volatile private var current: CastMedia? = null
    @Volatile private var lastState = PlayState.IDLE

    fun soap(service: UpnpService, action: String, args: List<Pair<String, String>>): String {
        val body = buildString {
            append("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
            append("<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body>")
            append("<u:").append(action).append(" xmlns:u=\"").append(service.serviceType).append("\">")
            for ((k, v) in args) append('<').append(k).append('>').append(Xml.escape(v)).append("</").append(k).append('>')
            append("</u:").append(action).append("></s:Body></s:Envelope>")
        }
        val r = Net.request(
            service.controlUrl, "POST", body.toByteArray(Charsets.UTF_8),
            mapOf(
                "Content-Type" to "text/xml; charset=\"utf-8\"",
                "SOAPACTION" to "\"${service.serviceType}#$action\"",
                "User-Agent" to "CastLibre/1.0 UPnP/1.0 DLNADOC/1.50",
            ),
            timeoutMs = 8000,
        )
        if (!r.ok) {
            val code = Xml.first(r.text, "errorCode")
            val desc = Xml.first(r.text, "errorDescription")
            throw CastException("La TV a refusé « $action » (${r.code}${code?.let { ", erreur $it" } ?: ""}${desc?.let { " : $it" } ?: ""})")
        }
        return r.text
    }

    private fun avCall(action: String, vararg args: Pair<String, String>) = soap(av, action, listOf("InstanceID" to "0") + args)

    override fun load(media: CastMedia) {
        current = media
        lastState = PlayState.LOADING
        runCatching { avCall("Stop") } // certaines TV refusent un nouveau média sans arrêt préalable
        val meta = didl(media)
        try {
            avCall("SetAVTransportURI", "CurrentURI" to media.url, "CurrentURIMetaData" to meta)
        } catch (e: CastException) {
            // Quelques TV n'aiment pas nos métadonnées : on réessaie sans.
            avCall("SetAVTransportURI", "CurrentURI" to media.url, "CurrentURIMetaData" to "")
        }
        runCatching { avCall("Play", "Speed" to "1") }.onFailure {
            // Les TV qui affichent les photos refusent parfois Play : ce n'est pas une erreur.
            if (media.kind != MediaKind.IMAGE) {
                Thread.sleep(800)
                avCall("Play", "Speed" to "1")
            }
        }
        if (media.startSeconds > 1) runCatching { seek(media.startSeconds) }
    }

    override fun play() { avCall("Play", "Speed" to "1") }
    override fun pause() { avCall("Pause") }
    override fun seek(seconds: Double) { avCall("Seek", "Unit" to "REL_TIME", "Target" to formatHms(seconds)) }
    override fun stop() { runCatching { avCall("Stop") }; current = null }

    override fun setVolume(level: Float) {
        val rc = device.renderingControl ?: throw CastException("Volume non réglable sur cette TV")
        soap(rc, "SetVolume", listOf("InstanceID" to "0", "Channel" to "Master", "DesiredVolume" to (level.coerceIn(0f, 1f) * 100).toInt().toString()))
    }

    override fun status(): PlaybackStatus {
        val t = runCatching { avCall("GetTransportInfo") }.getOrNull()
        val state = when (Xml.first(t ?: "", "CurrentTransportState")?.uppercase()) {
            "PLAYING" -> PlayState.PLAYING
            "PAUSED_PLAYBACK", "PAUSED_RECORDING" -> PlayState.PAUSED
            "TRANSITIONING" -> PlayState.LOADING
            "STOPPED" -> if (lastState == PlayState.LOADING) PlayState.LOADING else PlayState.STOPPED
            "NO_MEDIA_PRESENT" -> PlayState.IDLE
            else -> if (t == null) PlayState.ERROR else lastState
        }
        if (state == PlayState.PLAYING || state == PlayState.PAUSED) lastState = state
        val p = runCatching { avCall("GetPositionInfo") }.getOrNull() ?: ""
        val vol = device.renderingControl?.let { rc ->
            runCatching { soap(rc, "GetVolume", listOf("InstanceID" to "0", "Channel" to "Master")) }.getOrNull()
                ?.let { Xml.first(it, "CurrentVolume")?.toFloatOrNull()?.div(100f) }
        }
        return PlaybackStatus(state, parseHms(Xml.first(p, "RelTime")), parseHms(Xml.first(p, "TrackDuration")), vol,
            if (t == null) "La TV ne répond plus" else null)
    }

    companion object {
        fun didl(media: CastMedia): String {
            val cls = when (media.kind) {
                MediaKind.IMAGE -> "object.item.imageItem.photo"
                MediaKind.VIDEO -> "object.item.videoItem.movie"
                MediaKind.AUDIO -> "object.item.audioItem.musicTrack"
            }
            val protocolInfo = "http-get:*:${media.mimeType}:${MediaRegistry.dlnaFeatures(media.kind, media.mimeType)}"
            val size = if (media.sizeBytes > 0) " size=\"${media.sizeBytes}\"" else ""
            return "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\" " +
                "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\" xmlns:dlna=\"urn:schemas-dlna-org:metadata-1-0/\">" +
                "<item id=\"castlibre-1\" parentID=\"0\" restricted=\"1\">" +
                "<dc:title>${Xml.escape(media.title.ifBlank { "CastLibre" })}</dc:title>" +
                "<upnp:class>$cls</upnp:class>" +
                "<res protocolInfo=\"${Xml.escape(protocolInfo)}\"$size>${Xml.escape(media.url)}</res>" +
                "</item></DIDL-Lite>"
        }
    }
}
