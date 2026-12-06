package app.castlibre.core

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoreTest {

    @Test
    fun castProtoRoundTrip() {
        val m = CastMessage("sender-0", "receiver-0", CastV2Client.NS_RECEIVER, "{\"type\":\"GET_STATUS\",\"requestId\":1,\"txt\":\"éàü ✓\"}")
        val back = CastProto.decode(CastProto.encode(m))
        assertEquals(m, back)
        // Payload long (> 127 octets) : vérifie l'encodage varint sur plusieurs octets.
        val big = m.copy(payload = "x".repeat(70000))
        assertEquals(big, CastProto.decode(CastProto.encode(big)))
    }

    @Test
    fun youtubeIds() {
        val id = "dQw4w9WgXcQ"
        listOf(
            "https://www.youtube.com/watch?v=$id",
            "https://youtube.com/watch?feature=share&v=$id&t=42",
            "https://youtu.be/$id?si=abc",
            "https://m.youtube.com/watch?v=$id",
            "https://www.youtube.com/shorts/$id",
            "https://www.youtube.com/live/$id?feature=share",
            "https://www.youtube-nocookie.com/embed/$id",
            "https://music.youtube.com/watch?v=$id&list=RDAMVM",
            "Regarde ça : https://youtu.be/$id",
            id,
        ).forEach { assertEquals(id, YouTubeLinks.videoId(it), it) }
        assertNull(YouTubeLinks.videoId("https://www.example.com/video"))
        assertEquals("PL123abc", YouTubeLinks.playlistId("https://www.youtube.com/watch?v=$id&list=PL123abc"))
    }

    @Test
    fun ranges() {
        assertEquals(0L to 99L, MediaServing.parseRange("bytes=0-", 100))
        assertEquals(10L to 19L, MediaServing.parseRange("bytes=10-19", 100))
        assertEquals(90L to 99L, MediaServing.parseRange("bytes=-10", 100))
        assertEquals(50L to 99L, MediaServing.parseRange("bytes=50-500", 100))
        assertEquals(-2L to -2L, MediaServing.parseRange("bytes=100-", 100))
        assertNull(MediaServing.parseRange("items=0-1", 100))
    }

    @Test
    fun hms() {
        assertEquals("1:02:03", formatHms(3723.4))
        assertEquals(3723.0, parseHms("1:02:03"))
        assertEquals(83.5, parseHms("00:01:23.5"))
        assertEquals(0.0, parseHms("NOT_IMPLEMENTED"))
    }

    @Test
    fun upnpDescription() {
        val xml = """<?xml version="1.0"?>
            <root xmlns="urn:schemas-upnp-org:device-1-0"><device>
              <deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType>
              <friendlyName>[TV] Salon &amp; Cuisine</friendlyName>
              <manufacturer>Samsung Electronics</manufacturer><modelName>QE55Q80</modelName>
              <UDN>uuid:1234</UDN>
              <serviceList>
                <service><serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType>
                  <controlURL>/upnp/control/RenderingControl1</controlURL></service>
                <service><serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                  <controlURL>upnp/control/AVTransport1</controlURL></service>
              </serviceList></device></root>"""
        val d = UpnpDevice.parse("http://192.168.1.20:9197/dmr", xml, "http://192.168.1.20:8080/ws/app/")
        assertEquals("[TV] Salon & Cuisine", d.friendlyName)
        assertEquals("192.168.1.20", d.host)
        assertEquals("http://192.168.1.20:9197/upnp/control/AVTransport1", d.avTransport?.controlUrl)
        assertEquals("http://192.168.1.20:9197/upnp/control/RenderingControl1", d.renderingControl?.controlUrl)
        assertTrue(d.isRenderer)
        val tv = TvDevice(d.host, d.friendlyName, upnp = d, dialUrl = d.dialAppUrl)
        assertEquals(listOf("DLNA", "YouTube"), tv.protocols)
    }

    @Test
    fun didlIsEscaped() {
        val didl = DlnaRenderer.didl(CastMedia("http://1.2.3.4/m/a.jpg?x=1&y=2", "image/jpeg", "Vacances <été>", MediaKind.IMAGE, 1234))
        assertTrue("object.item.imageItem.photo" in didl)
        assertTrue("&amp;y=2" in didl)
        assertTrue("Vacances &lt;été&gt;" in didl)
        assertTrue("size=\"1234\"" in didl)
    }

    @Test
    fun mdnsParse() {
        // Réponse synthétique : PTR + SRV + TXT + A, comme un Chromecast.
        val out = java.io.ByteArrayOutputStream()
        fun name(n: String) { for (l in n.split('.')) { val b = l.toByteArray(); out.write(b.size); out.write(b) }; out.write(0) }
        fun u16(v: Int) { out.write(v shr 8); out.write(v and 0xff) }
        fun u32(v: Int) { u16(v ushr 16); u16(v and 0xffff) }
        out.write(byteArrayOf(0, 0, 0x84.toByte(), 0, 0, 0, 0, 4, 0, 0, 0, 0))
        val inst = "Chromecast-abc._googlecast._tcp.local"
        name("_googlecast._tcp.local"); u16(12); u16(1); u32(120)
        val ptr = java.io.ByteArrayOutputStream().also { o -> for (l in inst.split('.')) { val b = l.toByteArray(); o.write(b.size); o.write(b) }; o.write(0) }.toByteArray()
        u16(ptr.size); out.write(ptr)
        name(inst); u16(33); u16(0x8001); u32(120)
        val tgt = java.io.ByteArrayOutputStream().also { o -> for (l in "abc.local".split('.')) { val b = l.toByteArray(); o.write(b.size); o.write(b) }; o.write(0) }.toByteArray()
        u16(6 + tgt.size); u16(0); u16(0); u16(8009); out.write(tgt)
        name(inst); u16(16); u16(0x8001); u32(120)
        val t1 = "fn=TV du salon".toByteArray(); val t2 = "md=Chromecast Ultra".toByteArray()
        u16(2 + t1.size + t2.size); out.write(t1.size); out.write(t1); out.write(t2.size); out.write(t2)
        name("abc.local"); u16(1); u16(0x8001); u32(120); u16(4); out.write(byteArrayOf(192.toByte(), 168.toByte(), 1, 42))
        val found = Mdns.parse(out.toByteArray(), InetAddress.getByName("192.168.1.99"), "_googlecast._tcp.local")
        assertEquals(1, found.size)
        assertEquals("192.168.1.42", found[0].host)
        assertEquals(8009, found[0].port)
        assertEquals("TV du salon", found[0].txt["fn"])
        assertTrue(Mdns.buildQuery("_googlecast._tcp.local", true).size > 20)
    }

    @Test
    fun ssdpParse() {
        val r = Ssdp.parse("HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\nLOCATION: http://192.168.1.30:8060/\r\nST: roku:ecp\r\nSERVER: Roku/9.4 UPnP/1.0\r\n\r\n", InetAddress.getByName("192.168.1.30"))
        assertNotNull(r)
        assertEquals("http://192.168.1.30:8060/", r.location)
        assertEquals("roku:ecp", r.st)
    }

    @Test
    fun serverServesRangesAndReceiverPage() {
        val server = CastServer()
        server.hostAddress = "127.0.0.1"
        server.start(18765)
        try {
            val f = File.createTempFile("castlibre", ".mp4").apply { writeBytes(ByteArray(100_000) { (it % 251).toByte() }); deleteOnExit() }
            val media = server.publish(FileSource(f, "video/mp4"), "Test")
            assertTrue(media.url.startsWith("http://127.0.0.1:${server.port}/m/"))
            // Fichier entier
            val all = URL(media.url).readBytes()
            assertEquals(100_000, all.size)
            // Requête partielle (avance rapide)
            val c = URL(media.url).openConnection() as HttpURLConnection
            c.setRequestProperty("Range", "bytes=1000-1999")
            assertEquals(206, c.responseCode)
            assertEquals("bytes 1000-1999/100000", c.getHeaderField("Content-Range"))
            assertEquals("Streaming", c.getHeaderField("transferMode.dlna.org"))
            val part = c.inputStream.readBytes()
            assertEquals(1000, part.size)
            assertEquals((1000 % 251).toByte(), part[0])
            // HEAD
            val h = URL(media.url).openConnection() as HttpURLConnection
            h.requestMethod = "HEAD"
            assertEquals(200, h.responseCode)
            assertEquals("100000", h.getHeaderField("Content-Length"))
            // Page récepteur
            val page = URL("http://127.0.0.1:${server.port}/").readText()
            assertTrue("CastLibre" in page && "/api/poll" in page)
            // Média inconnu
            val nf = URL("http://127.0.0.1:${server.port}/m/nope.mp4").openConnection() as HttpURLConnection
            assertEquals(404, nf.responseCode)
        } finally {
            server.stop()
        }
    }

    @Test
    fun receiverLongPoll() {
        val hub = ReceiverHub()
        // Page neuve : reçoit la scène courante tout de suite.
        val first = hub.poll(-1, 1000)
        assertEquals("idle", first.getJSONArray("events").getJSONObject(0).getString("type"))
        val seq = first.getLong("seq")
        // Rien de neuf : attend puis rend la main.
        val t0 = System.currentTimeMillis()
        val empty = hub.poll(seq, 300)
        assertTrue(System.currentTimeMillis() - t0 >= 250)
        assertEquals(0, empty.getJSONArray("events").length())
        // Un évènement arrive pendant l'attente.
        Thread { Thread.sleep(100); hub.show(JSONObject().put("type", "image").put("url", "http://x/a.jpg")) }.start()
        val got = hub.poll(seq, 3000)
        assertEquals("image", got.getJSONArray("events").getJSONObject(0).getString("type"))
        hub.control(JSONObject().put("type", "control").put("action", "pause"))
        val ctl = hub.poll(got.getLong("seq"), 1000)
        assertEquals("pause", ctl.getJSONArray("events").getJSONObject(0).getString("action"))
        // Une page qui revient après redémarrage du téléphone récupère la scène.
        val again = hub.poll(9999, 1000)
        assertEquals("image", again.getJSONArray("events").getJSONObject(0).getString("type"))
    }

    @Test
    fun tvBrandGuess() {
        assertEquals("TV Samsung", ReceiverHub.guessTvBrand("Mozilla/5.0 (SMART-TV; LINUX; Tizen 6.0) AppleWebKit/537.36"))
        assertEquals("TV LG", ReceiverHub.guessTvBrand("Mozilla/5.0 (Web0S; Linux/SmartTV) AppleWebKit/537.36"))
    }
}
