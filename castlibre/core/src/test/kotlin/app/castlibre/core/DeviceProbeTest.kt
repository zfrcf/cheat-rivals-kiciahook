package app.castlibre.core

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DeviceProbeTest {
    /** Ajout par IP d'un Chromecast : port 8009 ouvert + nom lu sur 8008 (eureka_info). */
    @Test
    fun probeFindsChromecastByIp() {
        val cast = runCatching { ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(InetAddress.getLoopbackAddress(), 8009)) } }.getOrNull()
            ?: return println("port 8009 occupé : test ignoré")
        thread(isDaemon = true) { while (!cast.isClosed) runCatching { cast.accept().close() } }
        val http = MiniHttpServer { req, resp ->
            if (req.path.startsWith("/setup/eureka_info")) resp.json(200, """{"name":"Salon TV","device_info":{"model_name":"Chromecast"}}""")
            else resp.text(404, "non")
        }
        val port = http.start(8008)
        try {
            if (port != 8008) return println("port 8008 occupé : test ignoré")
            val d = assertNotNull(DeviceProbe.probe("127.0.0.1"))
            assertEquals("Salon TV", d.name)
            assertEquals(8009, d.castPort)
            assertTrue(d.canYouTube && d.canMedia)
        } finally {
            http.stop(); cast.close()
        }
    }

    @Test
    fun probeReturnsNullWhenNothingAnswers() {
        // 127.0.0.2 : rien n'écoute (ni 8009, ni 8060, ni SSDP).
        assertEquals(null, DeviceProbe.probe("127.0.0.2"))
    }

    /** Un vrai nom (DLNA, mDNS) remplace le nom provisoire « Chromecast (ip) ». */
    @Test
    fun mergeKeepsRealName() {
        val placeholder = TvDevice("10.0.0.5", "Chromecast (10.0.0.5)", "Google Cast", castPort = 8009)
        val named = TvDevice("10.0.0.5", "Salon", "Google Cast", "Chromecast", castPort = 8009)
        assertEquals("Salon", placeholder.merge(named).name)
        assertEquals("Salon", named.merge(placeholder).name)
        val roku = TvDevice("10.0.0.5", "10.0.0.5", rokuPort = 8060)
        assertEquals("Salon", roku.merge(named).name)
        assertEquals(8060, roku.merge(named).rokuPort)
    }
}
