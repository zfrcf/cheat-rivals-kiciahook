package app.craftlibre.core

import org.json.JSONObject

/** Un fichier à télécharger, avec son empreinte quand la source la donne. */
data class Lien(val url: String, val empreinte: String? = null, val taille: Long = -1)

/** Interroge les sources officielles : quelles versions existent, et où est le fichier. */
object Catalogue {
    private const val MOJANG = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    private const val PAPER = "https://fill.papermc.io/v3/projects/paper"
    private const val PURPUR = "https://api.purpurmc.org/v2/purpur"
    private const val FABRIC = "https://meta.fabricmc.net/v2/versions"
    private const val QUILT = "https://meta.quiltmc.org/v3/versions"
    private const val NEOFORGE = "https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge"
    private const val FORGE = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json"

    /** En dessous, le jeu parle un protocole réseau que presque plus personne n'utilise. */
    const val VERSION_MIN = "1.8"
    /** Avant la 1.17, Forge exige Java 8, qui n'existe plus pour Android. */
    private const val FORGE_MIN = "1.17"

    /** Versions jouables pour ce loader, de la plus récente à la plus ancienne. */
    fun versions(loader: Loader): List<String> {
        val brutes = when (loader) {
            Loader.VANILLA -> Http.objet(MOJANG).getJSONArray("versions").objets()
                .filter { it.getString("type") == "release" }.map { it.getString("id") }
            Loader.PAPER -> Http.objet(PAPER).getJSONObject("versions").let { o ->
                o.keys().asSequence().toList().flatMap { o.getJSONArray(it).textes() }
            }
            Loader.PURPUR -> Http.objet(PURPUR).getJSONArray("versions").textes()
            Loader.FABRIC -> Http.liste("$FABRIC/game").objets().filter { it.getBoolean("stable") }.map { it.getString("version") }
            Loader.QUILT -> Http.liste("$QUILT/game").objets().filter { it.getBoolean("stable") }.map { it.getString("version") }
            Loader.NEOFORGE -> Http.objet(NEOFORGE).getJSONArray("versions").textes().mapNotNull(::minecraftDeNeoForge).distinct()
            Loader.FORGE -> Http.objet(FORGE).getJSONObject("promos").keys().asSequence()
                .map { it.substringBeforeLast('-') }.distinct().toList()
                .filter { versionStable(it) && comparerVersions(it, FORGE_MIN) >= 0 }
        }
        return brutes.filter { versionStable(it) && comparerVersions(it, VERSION_MIN) >= 0 }
            .distinct().sortedWith { a, b -> comparerVersions(b, a) }
    }

    /** NeoForge 21.1.95 vise 1.21.1 ; 21.0.x vise 1.21 ; 26.4.1.7-beta vise 26.4.1 ; 26.4.0.9 vise 26.4. */
    internal fun minecraftDeNeoForge(v: String): String? {
        val m = v.substringBefore('-').split('.').mapNotNull { it.toIntOrNull() }
        return when {
            m.size == 3 && m[0] in 20..25 -> if (m[1] == 0) "1.${m[0]}" else "1.${m[0]}.${m[1]}"
            m.size == 4 && m[0] >= 26 -> if (m[2] == 0) "${m[0]}.${m[1]}" else "${m[0]}.${m[1]}.${m[2]}"
            else -> null
        }
    }

    /** Dernière version du loader pour cette version du jeu (stable de préférence). */
    fun versionLoader(loader: Loader, mc: String): String = when (loader) {
        Loader.VANILLA -> mc
        Loader.PAPER -> Http.liste("$PAPER/versions/$mc/builds").objets().let { builds ->
            (builds.firstOrNull { it.optString("channel") in listOf("STABLE", "RECOMMENDED") } ?: builds.first()).getInt("id").toString()
        }
        Loader.PURPUR -> Http.objet("$PURPUR/$mc").getJSONObject("builds").getString("latest")
        Loader.FABRIC -> premierStable("$FABRIC/loader/$mc")
        // La liste de Quilt n'est pas triée, et sa dernière version « stable » (2024) refuse les mods Fabric récents.
        Loader.QUILT -> Http.liste("$QUILT/loader/$mc").objets().map { it.getJSONObject("loader").getString("version") }.maxWithOrNull(::comparerLoaders)
            ?: throw ErreurClaire("Quilt n'existe pas encore pour cette version.")
        Loader.NEOFORGE -> Http.objet(NEOFORGE).getJSONArray("versions").textes().filter { minecraftDeNeoForge(it) == mc }.let { v ->
            v.lastOrNull { !it.contains('-') } ?: v.lastOrNull() ?: throw ErreurClaire("NeoForge n'existe pas pour Minecraft $mc.")
        }
        Loader.FORGE -> Http.objet(FORGE).getJSONObject("promos").let { p ->
            p.optString("$mc-recommended").ifEmpty { p.optString("$mc-latest") }.ifEmpty { throw ErreurClaire("Forge n'existe pas pour Minecraft $mc.") }
        }
    }

    /** 0.31.0-beta.9 < 0.31.0 ; 0.31.0-beta.2 < 0.31.0-beta.10. */
    internal fun comparerLoaders(a: String, b: String): Int {
        comparerVersions(a, b).let { if (it != 0) return it }
        fun rang(v: String) = if ('-' in v) v.substringAfterLast('.').toIntOrNull() ?: 0 else Int.MAX_VALUE
        return rang(a).compareTo(rang(b))
    }

    private fun premierStable(url: String): String {
        val l = Http.liste(url).objets().map { it.getJSONObject("loader").getString("version") }
        return l.firstOrNull { !it.contains('-') } ?: l.firstOrNull() ?: throw ErreurClaire("Ce loader n'existe pas encore pour cette version.")
    }

    private fun ficheMojang(mc: String): JSONObject {
        val v = Http.objet(MOJANG).getJSONArray("versions").objets().firstOrNull { it.getString("id") == mc }
            ?: throw ErreurClaire("La version $mc est introuvable chez Mojang.")
        return Http.objet(v.getString("url"))
    }

    /** Java nécessaire, ramené à un moteur que CraftLibre sait installer. */
    fun java(mc: String): Int {
        val demande = ficheMojang(mc).optJSONObject("javaVersion")?.optInt("majorVersion", 8) ?: 8
        return Moteurs.disponibles.firstOrNull { it >= demande }
            ?: throw ErreurClaire("Minecraft $mc demande Java $demande, que cette version de CraftLibre ne fournit pas encore.")
    }

    fun jarVanilla(mc: String): Lien {
        val s = ficheMojang(mc).getJSONObject("downloads").optJSONObject("server")
            ?: throw ErreurClaire("Mojang ne fournit pas de serveur pour la version $mc.")
        return Lien(s.getString("url"), "sha1:" + s.getString("sha1"), s.optLong("size", -1))
    }

    fun jarPaper(mc: String, build: String): Lien {
        val d = Http.objet("$PAPER/versions/$mc/builds/$build").getJSONObject("downloads").getJSONObject("server:default")
        return Lien(d.getString("url"), "sha256:" + d.getJSONObject("checksums").getString("sha256"), d.optLong("size", -1))
    }

    fun jarPurpur(mc: String, build: String) = Lien("$PURPUR/$mc/$build/download")

    fun jarFabric(mc: String, loader: String): Lien {
        val installeur = Http.liste("$FABRIC/installer").objets().first { it.getBoolean("stable") }.getString("version")
        return Lien("$FABRIC/loader/$mc/$loader/$installeur/server/jar")
    }

    fun installeurQuilt(): Lien {
        val i = Http.liste("$QUILT/installer").getJSONObject(0)
        return Lien(i.getString("url"), i.optJSONObject("hashes")?.optString("sha256")?.takeIf { it.isNotEmpty() }?.let { "sha256:$it" }, i.optLong("file_size", -1))
    }

    fun installeurNeoForge(v: String) = avecSha1("https://maven.neoforged.net/releases/net/neoforged/neoforge/$v/neoforge-$v-installer.jar")
    fun installeurForge(mc: String, v: String) = avecSha1("https://maven.minecraftforge.net/net/minecraftforge/forge/$mc-$v/forge-$mc-$v-installer.jar")

    private fun avecSha1(url: String) =
        Lien(url, runCatching { Http.texte("$url.sha1").trim().take(40) }.getOrNull()?.takeIf { it.length == 40 }?.let { "sha1:$it" })
}
