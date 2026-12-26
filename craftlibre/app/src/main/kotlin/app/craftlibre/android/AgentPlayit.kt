package app.craftlibre.android

import app.craftlibre.core.objets
import org.json.JSONObject
import java.io.File

/** Fait tourner le petit programme qui relie le téléphone à playit.gg (un seul pour tous les serveurs). */
class AgentPlayit(private val binaire: File, private val surChangement: () -> Unit) {
    data class Tunnel(val id: String, val nom: String, val adresse: String, val actif: Boolean, val portLocal: Int)

    @Volatile var connecte = false; private set
    @Volatile var message: String? = null; private set
    @Volatile var tunnels: List<Tunnel> = emptyList(); private set
    @Volatile var enAttente = 0; private set
    @Volatile private var process: Process? = null
    @Volatile private var voulu = false
    /** Un arrêt suivi aussitôt d'un départ ne doit pas laisser deux boucles vivantes. */
    @Volatile private var tour = 0

    val enMarche get() = voulu

    @Synchronized
    fun demarrer(cle: String) {
        if (voulu) return
        voulu = true
        val mien = ++tour
        Thread({ boucle(cle, mien) }, "agent-playit").apply { isDaemon = true }.start()
    }

    @Synchronized
    fun arreter() {
        voulu = false
        process?.destroy()
        connecte = false
        surChangement()
    }

    private fun boucle(cle: String, mien: Int) {
        while (voulu && tour == mien) {
            try {
                val p = ProcessBuilder(binaire.path).redirectErrorStream(true)
                    .apply { environment()["CRAFTLIBRE_PLAYIT_CLE"] = cle }.start()
                process = p
                if (!voulu || tour != mien) p.destroy()
                p.inputStream.bufferedReader().forEachLine(::lire)
                p.waitFor()
            } catch (e: Exception) {
                message = "L'agent playit.gg n'a pas pu démarrer (${e.message})."
            }
            if (tour != mien) return
            connecte = false
            surChangement()
            if (voulu) Thread.sleep(5_000)
        }
    }

    private fun lire(ligne: String) {
        val o = runCatching { JSONObject(ligne) }.getOrNull() ?: return
        when (o.optString("etat")) {
            "connexion" -> connecte = false
            "connecte" -> { connecte = true; message = null }
            "erreur", "alerte" -> {
                val brut = o.optString("message")
                if (o.optString("etat") == "erreur") connecte = false
                message = when {
                    "InvalidAgentKey" in brut || "NoLongerValid" in brut || "InvalidApiKey" in brut -> CLE_REFUSEE
                    "TooManyRequests" in brut -> null
                    else -> "playit.gg est injoignable pour l'instant. Nouvel essai automatique."
                }
            }
            "tunnels" -> {
                tunnels = o.getJSONArray("liste").objets().map {
                    Tunnel(it.getString("id"), it.optString("nom"), it.optString("adresse"), it.optBoolean("actif"), it.optInt("port_local"))
                }
                enAttente = o.optInt("attente")
            }
        }
        surChangement()
    }

    companion object { const val CLE_REFUSEE = "playit.gg ne reconnaît plus ce téléphone. Refais la liaison." }
}
