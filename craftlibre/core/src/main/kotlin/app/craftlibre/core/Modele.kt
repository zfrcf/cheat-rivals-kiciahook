package app.craftlibre.core

import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Erreur dont le message est écrit pour être montré tel quel à l'utilisateur. */
class ErreurClaire(message: String, cause: Throwable? = null) : Exception(message, cause)

enum class Loader(
    val id: String,
    val nom: String,
    val resume: String,
    /** Dossier des extensions dans le serveur, ou null si le loader n'en accepte pas. */
    val dossierExtensions: String?,
    /** Loaders Modrinth compatibles, du plus précis au plus général. */
    val modrinth: List<String>,
) {
    PAPER("paper", "Paper", "Le plus fluide. Plugins, pas de mods.", "plugins", listOf("paper", "spigot", "bukkit")),
    PURPUR("purpur", "Purpur", "Paper avec des centaines de réglages en plus.", "plugins", listOf("purpur", "paper", "spigot", "bukkit")),
    FABRIC("fabric", "Fabric", "Mods légers et modernes.", "mods", listOf("fabric")),
    QUILT("quilt", "Quilt", "Cousin de Fabric, lit aussi ses mods.", "mods", listOf("quilt", "fabric")),
    NEOFORGE("neoforge", "NeoForge", "Les gros mods récents. Gourmand.", "mods", listOf("neoforge")),
    FORGE("forge", "Forge", "Les gros mods historiques. Gourmand.", "mods", listOf("forge")),
    VANILLA("vanilla", "Vanilla", "Le jeu d'origine, sans ajout.", null, emptyList());

    val accepteMods get() = dossierExtensions != null
    val motExtension get() = if (dossierExtensions == "plugins") "plugin" else "mod"

    companion object {
        fun parId(id: String) = entries.firstOrNull { it.id == id } ?: VANILLA
    }
}

/** Façon dont le serveur est joignable depuis Internet. */
enum class Acces(val id: String) {
    PLAYIT("playit"), BORE("bore"), WIFI("wifi");

    companion object {
        fun parId(id: String) = entries.firstOrNull { it.id == id } ?: WIFI
    }
}

data class Serveur(
    val id: String = UUID.randomUUID().toString().take(8),
    val nom: String,
    val loader: Loader,
    val version: String,
    val versionLoader: String = "",
    val java: Int = 25,
    val ramMo: Int = 1536,
    val port: Int = 25565,
    val acces: Acces = Acces.WIFI,
    val couleur: Int = 0,
    /** Dernière adresse publique connue, pour l'afficher même serveur éteint (playit : permanente). */
    val adressePublique: String = "",
    val portBore: Int = 0,
    val installe: Boolean = false,
    val relanceAuto: Boolean = true,
    /** Accepte toutes les versions de Minecraft Java (voir Compatibilite). */
    val toutesVersions: Boolean = true,
    /** Jeton du tunnel Bedrock chez playit.gg : il permet de se faire passer pour ce serveur, ne jamais l'afficher. */
    val jetonBedrock: String = "",
    val adresseBedrock: String = "",
    val creeLe: Long = System.currentTimeMillis(),
) {
    fun versJson(): JSONObject = JSONObject()
        .put("id", id).put("nom", nom).put("loader", loader.id).put("version", version)
        .put("versionLoader", versionLoader).put("java", java).put("ramMo", ramMo).put("port", port)
        .put("acces", acces.id).put("couleur", couleur).put("adressePublique", adressePublique)
        .put("portBore", portBore).put("installe", installe).put("relanceAuto", relanceAuto).put("toutesVersions", toutesVersions)
        .put("jetonBedrock", jetonBedrock).put("adresseBedrock", adresseBedrock).put("creeLe", creeLe)

    companion object {
        fun depuisJson(o: JSONObject) = Serveur(
            id = o.getString("id"),
            nom = o.getString("nom"),
            loader = Loader.parId(o.getString("loader")),
            version = o.getString("version"),
            versionLoader = o.optString("versionLoader"),
            java = o.optInt("java", 25),
            ramMo = o.optInt("ramMo", 1536),
            port = o.optInt("port", 25565),
            acces = Acces.parId(o.optString("acces")),
            couleur = o.optInt("couleur"),
            adressePublique = o.optString("adressePublique"),
            portBore = o.optInt("portBore"),
            installe = o.optBoolean("installe"),
            relanceAuto = o.optBoolean("relanceAuto", true),
            toutesVersions = o.optBoolean("toutesVersions", true),
            jetonBedrock = o.optString("jetonBedrock"),
            adresseBedrock = o.optString("adresseBedrock"),
            creeLe = o.optLong("creeLe"),
        )
    }
}

/** Range les serveurs sur le disque : un dossier par serveur, sa fiche dans craftlibre.json. */
class Etagere(val racine: File) {
    init { racine.mkdirs() }

    fun dossier(id: String) = File(racine, id)

    fun lire(): List<Serveur> = racine.listFiles().orEmpty()
        .mapNotNull { d ->
            val fiche = File(d, FICHE)
            if (!fiche.isFile) null
            else runCatching { Serveur.depuisJson(JSONObject(fiche.readText())) }.getOrNull()
        }
        .sortedBy { it.creeLe }

    @Synchronized
    fun enregistrer(s: Serveur) {
        val d = dossier(s.id).apply { mkdirs() }
        ecrireAtomique(File(d, FICHE), s.versJson().toString(1))
    }

    fun supprimer(id: String) { dossier(id).deleteRecursively() }

    /** Premier port libre à partir de 25565 : deux serveurs peuvent tourner en même temps. */
    fun portLibre(): Int {
        val pris = lire().map { it.port }.toSet()
        return generateSequence(25565) { it + 1 }.first { it !in pris }
    }

    companion object { const val FICHE = "craftlibre.json" }
}

/** Écrit à côté puis renomme : une coupure ne laisse jamais un fichier à moitié écrit. */
fun ecrireAtomique(fichier: File, texte: String) {
    val temp = File(fichier.parentFile, fichier.name + ".tmp")
    temp.writeText(texte)
    if (!temp.renameTo(fichier)) {
        fichier.writeText(texte)
        temp.delete()
    }
}

/** Compare deux versions de Minecraft : 1.21.11 > 1.21.9, 26.1 > 1.21.11. */
fun comparerVersions(a: String, b: String): Int {
    fun morceaux(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val x = morceaux(a)
    val y = morceaux(b)
    for (i in 0 until maxOf(x.size, y.size)) {
        val d = x.getOrElse(i) { 0 }.compareTo(y.getOrElse(i) { 0 })
        if (d != 0) return d
    }
    return 0
}

fun versionStable(v: String) = Regex("""\d+(\.\d+)+""").matches(v)
