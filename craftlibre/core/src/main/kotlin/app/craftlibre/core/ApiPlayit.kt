package app.craftlibre.core

import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

/** Appels à l'API de playit.gg : liaison du téléphone, puis un tunnel par serveur. */
object ApiPlayit {
    private const val API = "https://api.playit.gg"

    enum class Liaison { ATTENTE_VISITE, ATTENTE_ACCORD, ACCEPTEE, REFUSEE, EXPIREE }

    data class Tunnel(val id: String, val nom: String, val adresse: String, val actif: Boolean, val portLocal: Int?, val jeton: String = "") {
        // Le jeton permet de prendre la place du serveur : il ne doit finir dans aucun journal.
        override fun toString() = "Tunnel($nom, $adresse)"
    }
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

    /**
     * Les tunnels du compte, lus à la source : ceux de [donnees] passent par un cache et un tunnel
     * tout juste créé peut y manquer, ce qui ferait créer des doublons.
     */
    fun tunnelsDuCompte(cle: String): List<Tunnel> =
        (appeler("/v1/tunnels/list", JSONObject(), cle) as JSONObject).getJSONArray("tunnels").objets().map { t ->
            val champs = t.optJSONObject("origin")?.optJSONObject("details")?.optJSONObject("config_data")?.optJSONArray("fields")?.objets().orEmpty()
                .associate { it.getString("name") to it.getString("value") }
            Tunnel(t.getString("id"), t.optString("name"), hote(t), t.optBoolean("user_enabled", true), champs["local_port"]?.toIntOrNull(), if (t.isNull("nethernet_token")) "" else t.optString("nethernet_token"))
        }

    /** Le nom de domaine du tunnel, sans port ; un domaine choisi par l'utilisateur passe avant le nom automatique. */
    private fun hote(t: JSONObject): String {
        val a = t.optJSONArray("connect_addresses")?.objets().orEmpty()
        fun valeur(type: String, cle: String) = a.firstOrNull { it.optString("type") == type }?.optJSONObject("value")?.optString(cle)?.ifEmpty { null }
        return (valeur("domain", "domain") ?: valeur("auto", "address") ?: "").replace(Regex(":\\d+$"), "")
    }

    /** Tunnel pour les joueurs Bedrock : Geyser s'y relie lui-même grâce au jeton, sans port local. */
    fun creerTunnelBedrock(cle: String, agentId: String, nom: String): String =
        (appeler("/v1/tunnels/create", corpsBedrock(agentId, nom), cle) as JSONObject).getString("id")

    internal fun corpsBedrock(agentId: String, nom: String): JSONObject = JSONObject()
        .put("name", nom).put("protocol", JSONObject().put("type", "tunnel-type").put("details", "nethernet"))
        .put("origin", JSONObject().put("type", "agent").put("data", JSONObject().put("agent_id", agentId).put("config", JSONObject().put("fields", JSONObject.NULL))))
        .put("endpoint", region()).put("enabled", true).put("firewall_id", JSONObject.NULL)

    fun creerTunnel(cle: String, agentId: String, nom: String, port: Int): String = try {
        appeler("/v1/tunnels/create", corpsCreation(agentId, nom, port), cle)
    } catch (e: ErreurApi) {
        // Le plugin officiel et l'agent officiel décrivent la même requête avec des noms différents.
        if (e.type != "validation") throw e
        appeler("/v1/tunnels/create", corpsCreationAgent(agentId, nom, port), cle)
    }.let { (it as JSONObject).getString("id") }

    private fun origine(agentId: String, port: Int): JSONObject {
        val champs = JSONArray()
            .put(JSONObject().put("name", "local_ip").put("value", "127.0.0.1"))
            .put(JSONObject().put("name", "local_port").put("value", port.toString()))
        return JSONObject().put("type", "agent").put("data", JSONObject().put("agent_id", agentId).put("config", JSONObject().put("fields", champs)))
    }

    private fun region() = JSONObject().put("type", "region").put("details", JSONObject().put("region", "global").put("port", JSONObject.NULL))
    private fun genre() = JSONObject().put("type", "tunnel-type").put("details", "minecraft-java")

    /** Format du plugin Minecraft officiel (playit-minecraft-plugin 1.1.2). */
    internal fun corpsCreation(agentId: String, nom: String, port: Int): JSONObject = JSONObject()
        .put("name", nom).put("protocol", genre()).put("origin", origine(agentId, port)).put("endpoint", region())
        .put("enabled", true).put("firewall_id", JSONObject.NULL)

    /** Format de la bibliothèque de l'agent officiel (playit-agent 2.1.1). */
    internal fun corpsCreationAgent(agentId: String, nom: String, port: Int): JSONObject = JSONObject()
        .put("name", nom).put("ports", genre()).put("origin", origine(agentId, port)).put("alloc", region())
        .put("enabled", true).put("firewall_id", JSONObject.NULL)

    fun supprimerTunnel(cle: String, id: String) { appeler("/tunnels/delete", JSONObject().put("tunnel_id", id), cle) }

    /** Phrase lisible pour les refus que l'utilisateur peut résoudre lui-même. */
    fun expliquer(e: Exception): String = when {
        e !is ErreurApi -> "playit.gg ne répond pas (${e.message ?: "réseau"})."
        e.detail in listOf("EmailMustBeVerified", "GuestAccountNotAllowed") -> "playit.gg demande un compte avec une adresse e-mail vérifiée pour créer un tunnel."
        e.type == "auth" -> "playit.gg ne reconnaît plus ce téléphone : il faut refaire la liaison."
        e.detail == "RequiresVerifiedAccount" -> "playit.gg demande un compte avec une adresse e-mail vérifiée pour créer un tunnel."
        e.detail in listOf("AccountTunnelLimitReached", "AccountUnassignedTunnelLimitReached", "RequiresPlayitPremium") -> "La limite de tunnels gratuits de ton compte playit.gg est atteinte : supprimes-en un sur leur site."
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
