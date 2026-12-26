package app.craftlibre.core

import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Client du protocole « bore » (github.com/ekzhang/bore, licence MIT), réécrit ici pour tourner
 * dans l'appli. Le relais public bore.pub ouvre un port chez lui et nous renvoie les joueurs.
 * Aucun compte, mais le port peut changer d'une fois sur l'autre.
 */
class ClientBore(
    private val portLocal: Int,
    private val relais: String = RELAIS_PUBLIC,
    private val portControle: Int = 7835,
    private val portSouhaite: Int = 0,
    private val surEtat: (EtatTunnel) -> Unit,
) {
    @Volatile private var actif = false
    @Volatile private var controle: Socket? = null
    private var dernierPort = portSouhaite

    fun demarrer() {
        if (actif) return
        actif = true
        Thread(::boucle, "bore-$portLocal").apply { isDaemon = true }.start()
    }

    fun arreter() {
        actif = false
        runCatching { controle?.close() }
    }

    private fun boucle() {
        var attente = 2_000L
        while (actif) {
            surEtat(EtatTunnel.Connexion)
            try {
                session()
                attente = 2_000L
            } catch (e: PortRefuse) {
                // Le port d'avant est pris par quelqu'un d'autre : le relais en choisira un libre.
                dernierPort = 0
                continue
            } catch (e: Exception) {
                if (actif) surEtat(EtatTunnel.Erreur("Relais $relais injoignable (${e.message ?: "coupure"}). Nouvel essai…"))
            }
            if (!actif) break
            Thread.sleep(attente)
            attente = (attente * 2).coerceAtMost(30_000)
        }
    }

    private class PortRefuse : Exception()

    private fun connecter() = Socket().apply {
        connect(InetSocketAddress(relais, portControle), 8_000)
        tcpNoDelay = true
    }

    private fun session() {
        connecter().use { s ->
            controle = s
            envoyer(s, JSONObject().put("Hello", dernierPort).toString())
            s.soTimeout = 10_000
            val entree = s.getInputStream()
            val port = when (val r = recevoir(entree)) {
                is JSONObject -> when {
                    r.has("Hello") -> r.getInt("Hello")
                    r.has("Error") -> if (dernierPort != 0) throw PortRefuse() else throw IOException(r.getString("Error"))
                    else -> throw IOException("réponse inattendue")
                }
                else -> throw IOException("réponse inattendue")
            }
            dernierPort = port
            surEtat(EtatTunnel.Ouvert("$relais:$port", port))
            // Le relais envoie un battement toutes les demi-secondes : 20 s de silence = coupé.
            s.soTimeout = 20_000
            while (actif) {
                when (val m = recevoir(entree)) {
                    is JSONObject -> {
                        m.optString("Connection").takeIf { it.isNotEmpty() }?.let { id ->
                            Thread({ relayer(id) }, "bore-joueur").apply { isDaemon = true }.start()
                        }
                        if (m.has("Error")) throw IOException(m.getString("Error"))
                    }
                    else -> Unit // "Heartbeat"
                }
            }
        }
    }

    private fun relayer(id: String) {
        var distant: Socket? = null
        var local: Socket? = null
        try {
            local = Socket().apply { connect(InetSocketAddress("127.0.0.1", portLocal), 3_000); tcpNoDelay = true }
            distant = connecter()
            envoyer(distant, JSONObject().put("Accept", id).toString())
            val (d, l) = distant to local
            val retour = Thread({ copier(l, d) }, "bore-retour").apply { isDaemon = true; start() }
            copier(d, l)
            retour.join()
        } catch (_: IOException) {
            // Joueur parti ou serveur local fermé : rien à signaler.
        } finally {
            runCatching { distant?.close() }
            runCatching { local?.close() }
        }
    }

    private fun copier(de: Socket, vers: Socket) {
        try {
            val e = de.getInputStream()
            val s = vers.getOutputStream()
            val tampon = ByteArray(16 * 1024)
            while (true) {
                val n = e.read(tampon)
                if (n < 0) break
                s.write(tampon, 0, n)
                s.flush()
            }
            vers.shutdownOutput()
        } catch (_: IOException) {
            runCatching { de.close() }
            runCatching { vers.close() }
        }
    }

    private fun envoyer(s: Socket, json: String) {
        s.getOutputStream().apply { write(json.toByteArray() + 0); flush() }
    }

    /** Messages JSON séparés par un octet nul, 256 octets au plus. */
    private fun recevoir(e: InputStream): Any {
        val b = ByteArrayOutputStream()
        while (true) {
            val c = e.read()
            if (c < 0) throw EOFException("connexion fermée")
            if (c == 0) break
            b.write(c)
            if (b.size() > 1024) throw IOException("message trop long")
        }
        return JSONTokener(b.toString("UTF-8")).nextValue()
    }

    companion object { const val RELAIS_PUBLIC = "bore.pub" }
}

sealed interface EtatTunnel {
    data object Ferme : EtatTunnel
    data object Connexion : EtatTunnel
    data class Ouvert(val adresse: String, val port: Int = 0) : EtatTunnel
    /** Il manque une action de l'utilisateur (lier le compte, par exemple). */
    data class AFaire(val message: String, val lien: String? = null) : EtatTunnel
    data class Erreur(val message: String) : EtatTunnel
}
