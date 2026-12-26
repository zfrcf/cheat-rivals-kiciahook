package app.craftlibre.core

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Interroge un serveur comme le fait la liste multijoueur du jeu. Sert à prouver que
 * l'adresse publique fonctionne vraiment, en passant par Internet.
 */
object Ping {
    data class Reponse(val version: String, val enLigne: Int, val maximum: Int, val message: String, val delaiMs: Long, val protocole: Int = 0)

    /** Un serveur tout juste démarré coupe parfois la première connexion : on insiste un peu, comme un joueur. */
    fun interroger(adresse: String, delaiMax: Int = 8_000, protocole: Int = 47): Reponse {
        repeat(2) {
            try { return essayer(adresse, delaiMax, protocole) } catch (_: IOException) { Thread.sleep(1_500) }
        }
        return essayer(adresse, delaiMax, protocole)
    }

    private fun essayer(adresse: String, delaiMax: Int, protocole: Int): Reponse {
        val (hote, port) = resoudre(adresse)
        val debut = System.nanoTime()
        Socket().use { s ->
            s.connect(InetSocketAddress(hote, port), delaiMax)
            s.soTimeout = delaiMax
            s.tcpNoDelay = true
            val nom = adresse.substringBefore(':').toByteArray()
            val salut = ByteArrayOutputStream().apply {
                varint(0); varint(protocole); varint(nom.size); write(nom)
                write(port shr 8); write(port and 0xff); varint(1)
            }.toByteArray()
            s.getOutputStream().apply {
                write(ByteArrayOutputStream().apply { varint(salut.size); write(salut); varint(1); write(0) }.toByteArray())
                flush()
            }
            val e = DataInputStream(s.getInputStream())
            e.varint()
            if (e.varint() != 0) throw IOException("réponse inattendue")
            val taille = e.varint()
            if (taille !in 1..2_000_000) throw IOException("réponse inattendue")
            val o = JSONObject(ByteArray(taille).also { e.readFully(it) }.decodeToString())
            val joueurs = o.optJSONObject("players")
            return Reponse(
                o.optJSONObject("version")?.optString("name").orEmpty(),
                joueurs?.optInt("online") ?: 0,
                joueurs?.optInt("max") ?: 0,
                texteDe(o.opt("description")),
                (System.nanoTime() - debut) / 1_000_000,
                o.optJSONObject("version")?.optInt("protocol") ?: 0,
            )
        }
    }

    /** Suit l'enregistrement SRV, comme le jeu : c'est lui qui évite de taper un port. */
    fun resoudre(adresse: String): Pair<String, Int> {
        val hote = adresse.substringBefore(':').trim()
        adresse.substringAfter(':', "").trim().toIntOrNull()?.let { return hote to it }
        if (hote.matches(Regex("[0-9.]+")) || hote == "localhost") return hote to 25565
        val srv = runCatching {
            Http.objet("https://dns.google/resolve?type=SRV&name=_minecraft._tcp.${Http.coder(hote)}")
                .optJSONArray("Answer")?.objets()?.firstOrNull { it.optInt("type") == 33 }?.getString("data")?.split(' ')
        }.getOrNull()
        return if (srv != null && srv.size == 4) srv[3].trimEnd('.') to srv[2].toInt() else hote to 25565
    }

    private fun texteDe(o: Any?): String = when (o) {
        is JSONObject -> o.optString("text") + (o.optJSONArray("extra")?.let { a -> (0 until a.length()).joinToString("") { texteDe(a.get(it)) } } ?: "")
        null -> ""
        else -> o.toString()
    }.replace(Regex("\u00A7."), "")

    private fun ByteArrayOutputStream.varint(v: Int) {
        var x = v
        while (x and 0x7f.inv() != 0) { write(x and 0x7f or 0x80); x = x ushr 7 }
        write(x)
    }

    private fun DataInputStream.varint(): Int {
        var r = 0
        for (i in 0 until 5) {
            val b = read()
            if (b < 0) throw EOFException()
            r = r or ((b and 0x7f) shl (7 * i))
            if (b and 0x80 == 0) return r
        }
        throw IOException("varint trop long")
    }
}
