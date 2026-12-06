package app.castlibre.core

import java.io.ByteArrayOutputStream
import java.io.File
import java.net.Inet4Address
import java.net.InetAddress

/**
 * Test d'intégration de bout en bout contre un vrai renderer DLNA (gmediarender) :
 * découverte SSDP → envoi d'un fichier servi par CastServer → lecture, pause, position, volume, arrêt.
 *   ./gradlew :core:runHarness --args="192.0.2.2"
 */
fun main(args: Array<String>) {
    val ip = args.firstOrNull() ?: Net.bestLanAddress()?.hostAddress ?: error("pas d'IP")
    val local = InetAddress.getByName(ip) as Inet4Address
    val server = CastServer().apply { hostAddress = ip; start(18766) }
    println("Serveur : ${server.baseUrl()}")

    val wav = File.createTempFile("castlibre-test", ".wav").apply { writeBytes(sineWav(20)); deleteOnExit() }
    val media = server.publish(FileSource(wav, "audio/wav"), "Bip de test")
    println("Média : ${media.url}")

    val scanner = DeviceScanner(local)
    val t0 = System.currentTimeMillis()
    scanner.scan(4000) { }
    val devices = scanner.snapshot()
    println("Recherche : ${devices.size} appareil(s) en ${System.currentTimeMillis() - t0} ms")
    devices.forEach { println("  - ${it.name} @ ${it.host} ${it.protocols} model=${it.model}") }
    val tv = devices.firstOrNull { it.hasDlna } ?: error("ÉCHEC : aucun renderer DLNA trouvé")

    val r = tv.mediaRenderer()!!
    println("Pilote : ${r.protocol}")
    var ok = true
    fun check(label: String, cond: Boolean) { println((if (cond) "  OK   " else "  ÉCHEC ") + label); if (!cond) ok = false }

    // Ajout manuel par adresse IP : M-SEARCH envoyé directement à la TV.
    val probed = DeviceProbe.probe(tv.host, local)
    println("Ajout par IP : ${probed?.name} ${probed?.protocols}")
    check("ajout par IP (SSDP unicast) → DLNA", probed?.hasDlna == true)

    r.load(media)
    var st = r.status()
    for (i in 0 until 20) { if (st.state == PlayState.PLAYING && st.positionSec > 0.5) break; Thread.sleep(250); st = r.status() }
    println("Après lecture : $st")
    check("lecture démarrée", st.state == PlayState.PLAYING)
    check("durée connue (~20 s)", st.durationSec in 18.0..22.0)

    r.pause(); Thread.sleep(600); st = r.status()
    println("Après pause : $st")
    check("pause", st.state == PlayState.PAUSED)

    r.seek(12.0); r.play(); Thread.sleep(1200); st = r.status()
    println("Après avance à 12 s : $st")
    check("position ≥ 12 s", st.positionSec >= 11.5)

    r.setVolume(0.3f); Thread.sleep(300); st = r.status()
    println("Après volume 30 % : $st")
    check("volume ≈ 30 %", st.volume != null && st.volume!! in 0.25f..0.35f)

    // Photo : un renderer audio/vidéo doit au moins accepter l'URI.
    r.stop(); Thread.sleep(500); st = r.status()
    println("Après arrêt : $st")
    check("arrêt", st.state == PlayState.STOPPED || st.state == PlayState.IDLE)

    server.stop()
    println(if (ok) "RÉSULTAT : tout est OK" else "RÉSULTAT : des étapes ont échoué")
    if (!ok) System.exit(1)
}

/** WAV mono 16 bits 8 kHz : un bip de 440 Hz. */
fun sineWav(seconds: Int): ByteArray {
    val rate = 8000
    val n = rate * seconds
    val data = ByteArray(n * 2)
    for (i in 0 until n) {
        val v = (Math.sin(2 * Math.PI * 440 * i / rate) * 8000).toInt()
        data[2 * i] = (v and 0xff).toByte(); data[2 * i + 1] = ((v shr 8) and 0xff).toByte()
    }
    val out = ByteArrayOutputStream()
    fun i32(v: Int) { out.write(v and 0xff); out.write((v shr 8) and 0xff); out.write((v shr 16) and 0xff); out.write((v shr 24) and 0xff) }
    fun i16(v: Int) { out.write(v and 0xff); out.write((v shr 8) and 0xff) }
    out.write("RIFF".toByteArray()); i32(36 + data.size); out.write("WAVEfmt ".toByteArray())
    i32(16); i16(1); i16(1); i32(rate); i32(rate * 2); i16(2); i16(16)
    out.write("data".toByteArray()); i32(data.size); out.write(data)
    return out.toByteArray()
}
