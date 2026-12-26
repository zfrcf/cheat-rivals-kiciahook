package app.craftlibre.core

import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

/** Appels à l'API de playit.gg : liaison du téléphone, puis un tunnel par serveur. */
object ApiPlayit {
    private const val API = "https://api.playit.gg"

    enum class Liaison { ATTENTE_VISITE, ATTENTE_ACCORD, ACCEPTEE, REFUSEE, EXPIREE }

    data class Tunnel(val id: String, val nom: String, val adresse: String, val actif: Boolean, val portLocal: Int?)
    data class Donnees(val agentId: String, val tunnels: List<Tunnel>, val enAttente: Int, val compte: String)

    class ErreurApi(val type: String, val detail: String) : Exception("$type : $detail")

    fun nouveauCode(): String = ByteArray(5).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    fun lienLiaison(code: String) = "https://playit.gg/claim/$code"

    fun etatLiaison(code: String): Liaison = try {
        when (appeler("/claim/setup", JSONObject().put("code", code).put("agent_type", "self-managed").put("version", "CraftLibre 1.0"))) {
            "WaitingForUserVisit" -> Liaison.ATTENTE_VISITE
            "WaitingForUser" -> Liaison.ATTENTE_ACCORD
            "UserAccepted" -> Liaison.ACCEPTEE
            "UserRejected" -> Liaison.REFUSEE
            else -> Liaison.ATTENTE_VISITE
        }
    } catch (e: ErreurApi) {
        if (e.detail == "CodeExpired" || e.detail == "InvalidCode") Liaison.EXPIREE else throw e
    }

    /** À appeler une fois la liaison acceptée. Rend la clé secrète, ou null si elle n'est pas encore prête. */
    fun echanger(code: String): String? = try {
        (appeler("/claim/exchange", JSONObject().put("code", code)) as JSONObject).getString("secret_key")
    } catch (e: ErreurApi) {
        if (e.detail in listOf("NotAccepted", "NotSetup")) null else throw e
    }

    fun donnees(cle: String): Donnees {
        val d = appeler("/v1/agents/rundata", JSONObject(), cle) as JSONObject
        return Donnees(
            d.getString("agent_id"),
            d.getJSONArray("tunnels").objets().map { t ->
                val champs = t.getJSONObject("agent_config").getJSONArray("fields").objets().associate { it.getString("name") to it.getString("value") }
                Tunnel(t.getString("id"), t.optString("name"), t.optString("display_address"), t.isNull("disabled_reason"), champs["local_port"]?.toIntOrNull())
            },
            d.optJSONArray("pending")?.length() ?: 0,
            d.optJSONObject("permissions")?.optString("account_status").orEmpty(),
        )
    }

    fun creerTunnel(cle: String, agentId: String, nom: String, port: Int): String {
        val champs = JSONArray()
            .put(JSONObject().put("name", "local_ip").put("value", "127.0.0.1"))
            .put(JSONObject().put("name", "local_port").put("value", port.toString()))
        val corps = JSONObject()
            .put("ports", JSONObject().put("type", "tunnel-type").put("details", "minecraft-java"))
            .put("origin", JSONObject().put("type", "agent").put("data", JSONObject().put("agent_id", agentId).put("config", JSONObject().put("fields", champs))))
            .put("enabled", true)
            .put("alloc", JSONObject.NULL)
            .put("name", nom)
            .put("firewall_id", JSONObject.NULL)
        return (appeler("/v1/tunnels/create", corps, cle) as JSONObject).getString("id")
    }

    fun supprimerTunnel(cle: String, id: String) { appeler("/tunnels/delete", JSONObject().put("tunnel_id", id), cle) }

    /** Phrase lisible pour les refus que l'utilisateur peut résoudre lui-même. */
    fun expliquer(e: Exception): String = when {
        e !is ErreurApi -> "playit.gg ne répond pas (${e.message ?: "réseau"})."
        e.detail in listOf("EmailMustBeVerified", "GuestAccountNotAllowed") -> "playit.gg demande un compte avec une adresse e-mail vérifiée pour créer un tunnel."
        e.type == "auth" -> "playit.gg ne reconnaît plus ce téléphone : il faut refaire la liaison."
        e.detail == "RequiresVerifiedAccount" -> "playit.gg demande un compte avec une adresse e-mail vérifiée pour créer un tunnel."
        e.detail == "RequiresPlayitPremium" || e.detail == "InvalidPortCount" -> "La limite de tunnels gratuits de ton compte playit.gg est atteinte."
        else -> "playit.gg a refusé (${e.detail})."
    }

    private fun appeler(chemin: String, corps: JSONObject, cle: String? = null): Any {
        val entetes = if (cle == null) emptyMap() else mapOf("Authorization" to "Agent-Key $cle")
        val r = JSONObject(Http.texte(API + chemin, corps.toString(), entetes, accepterErreur = true))
        return when (r.optString("status")) {
            "success" -> r.opt("data") ?: JSONObject()
            "fail" -> throw ErreurApi("refus", r.opt("data").toString())
            else -> {
                val d = r.optJSONObject("data")
                throw ErreurApi(d?.optString("type") ?: "erreur", d?.opt("message")?.toString() ?: r.toString().take(200))
            }
        }
    }
}
