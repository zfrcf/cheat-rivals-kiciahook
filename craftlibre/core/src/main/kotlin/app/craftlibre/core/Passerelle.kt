package app.craftlibre.core

import org.json.JSONObject
import java.io.File

/**
 * Ouvre un serveur aux joueurs Bedrock (Switch, consoles, mobiles, Windows) avec Geyser et Floodgate.
 *
 * Depuis Bedrock 26.60, le jeu trouve les parties du réseau local par le port UDP 7551 et s'y
 * connecte en WebRTC. Geyser est donc une version corrigée (dossier passerelle/ du dépôt) et sa
 * bibliothèque WebRTC est livrée dans l'APK, compilée pour Android.
 */
class Passerelle(private val dossier: File, private val s: Serveur) {
    /** Les ports d'un serveur : deux serveurs allumés ensemble ne doivent jamais se gêner. */
    data class Ports(val jeu: Int, val webrtc: Int, val local: Int)

    private val fiche = fiche(s.loader, s.version)
    private val extensions = File(dossier, s.loader.dossierExtensions ?: "mods")
    private val jar = File(extensions, NOM_JAR)

    private val dossierConfig = when (s.loader) {
        Loader.FABRIC -> File(dossier, "config/Geyser-Fabric")
        Loader.NEOFORGE -> File(dossier, "config/Geyser-NeoForge")
        else -> File(extensions, "Geyser-Spigot")
    }
    private val temoin = File(dossier, ".passerelle")

    val ports = ports(s.port)

    fun installee() = fiche != null && jar.isFile && runCatching { temoin.readText() == fiche!!.getString("sha256") }.getOrDefault(false)

    fun installer(modrinth: Modrinth, arret: () -> Boolean = { false }, suivi: Suivi = {}) {
        val f = fiche ?: return
        val titre = "Geyser (Switch, consoles, mobiles)"
        suivi(Avancement(titre, 0f))
        Http.telecharger(manifeste.getString("base") + f.getString("fichier"), jar, "sha256:" + f.getString("sha256"), f.getLong("taille"), arret) { suivi(Avancement(titre, it)) }
        if (s.loader.dossierExtensions == "plugins") {
            // Floodgate laisse entrer les joueurs Bedrock avec leur compte Xbox, sans compte Java.
            val b = Http.objet("$GEYSERMC/floodgate/versions/latest/builds/latest")
            val d = b.getJSONObject("downloads").getJSONObject("spigot")
            Http.telecharger("$GEYSERMC/floodgate/versions/${b.getString("version")}/builds/${b.getInt("build")}/downloads/spigot", File(extensions, "floodgate.jar"), "sha256:" + d.getString("sha256"), arret = arret) {
                suivi(Avancement("Floodgate (comptes Xbox)", it))
            }
        } else modrinth.installer("floodgate", suivi)
        temoin.writeText(f.getString("sha256"))
    }

    /**
     * Écrit la configuration juste avant le démarrage. Geyser complète lui-même tout le reste.
     * [local] : un seul serveur à la fois peut répondre aux recherches de monde local (port 7551).
     * [jeton] : celui du tunnel playit.gg, pour les joueurs Bedrock venant d'Internet.
     */
    fun configurer(local: Boolean, jeton: String?) {
        dossierConfig.mkdirs()
        ecrireAtomique(File(dossierConfig, "config.yml"), config(s.nom, ports, local, jeton))
    }

    companion object {
        const val NOM_JAR = "Geyser-CraftLibre.jar"
        /** Port fixe, imposé par le jeu, où la Switch cherche les parties du réseau local. */
        const val PORT_RECHERCHE = 7551
        /** Ce que Geyser écrit quand il a fini de charger. */
        const val PRETE = "Run /geyser help"
        private const val GEYSERMC = "https://download.geysermc.org/v2/projects"

        private val manifeste by lazy {
            Passerelle::class.java.getResourceAsStream("/passerelle.json")?.let { JSONObject(it.readBytes().decodeToString()) } ?: JSONObject("""{"base":"","fichiers":[]}""")
        }

        private fun fiche(loader: Loader, version: String): JSONObject? = manifeste.getJSONArray("fichiers").objets().firstOrNull { f ->
            loader.id in f.getJSONArray("loaders").textes() && comparerVersions(version, f.getString("depuis")) >= 0 && comparerVersions(version, f.getString("jusqua")) <= 0
        }

        fun possible(loader: Loader, version: String) = fiche(loader, version) != null

        fun ports(portJava: Int): Ports {
            val base = 19132 + 10 * Math.floorMod(portJava - 25565, 400)
            return Ports(base, base + 1, base + 2)
        }

        internal fun config(nom: String, p: Ports, local: Boolean, jeton: String?): String {
            val titre = JSONObject.quote(nom)
            return """
                |# Écrit par CraftLibre à chaque démarrage : toute retouche faite ici est perdue.
                |bedrock:
                |  address: 0.0.0.0
                |  port: ${p.jeu}
                |  webrtc-port: ${p.webrtc}
                |  transport: both
                |  signaling:
                |    mode: ${if (jeton != null) "hybrid" else "builtin"}
                |    nxs:
                |      token: ${JSONObject.quote(jeton.orEmpty())}
                |      endpoint: https://nethernet.playit.gg
                |    lan-discovery:
                |      enabled: $local
                |      address: 0.0.0.0
                |      ice-port: ${p.local}
                |java:
                |  auth-type: floodgate
                |motd:
                |  primary-motd: $titre
                |  secondary-motd: CraftLibre
                |  passthrough-motd: false
                |gameplay:
                |  server-name: $titre
                |config-version: 12
                |
            """.trimMargin()
        }
    }
}
