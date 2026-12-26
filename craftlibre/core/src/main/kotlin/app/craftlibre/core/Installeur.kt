package app.craftlibre.core

import java.io.File
import java.util.concurrent.TimeUnit

/** Réglages choisis à la création, écrits dans server.properties avant le premier lancement. */
data class Depart(
    val mode: String = "survival",
    val difficulte: String = "normal",
    val comptesOfficiels: Boolean = true,
    val graine: String = "",
    val mondePlat: Boolean = false,
    val joueursMax: Int = 10,
    val listeBlanche: Boolean = false,
)

/** Télécharge et prépare un serveur, puis sait construire sa ligne de lancement. */
class Installeur(private val dossier: File, private val serveur: Serveur, private val java: CommandeJava) {
    private val jar = File(dossier, "server.jar")

    fun installer(arret: () -> Boolean = { false }, suivi: Suivi = {}) {
        dossier.mkdirs()
        val mc = serveur.version
        val v = serveur.versionLoader
        when (serveur.loader) {
            Loader.VANILLA -> prendre(Catalogue.jarVanilla(mc), jar, "Minecraft $mc", arret, suivi)
            Loader.PAPER -> prendre(Catalogue.jarPaper(mc, v), jar, "Paper $mc", arret, suivi)
            Loader.PURPUR -> prendre(Catalogue.jarPurpur(mc, v), jar, "Purpur $mc", arret, suivi)
            Loader.FABRIC -> {
                prendre(Catalogue.jarFabric(mc, v), jar, "Fabric $v", arret, suivi)
                // Fabric cherche le jeu lui-même ; le poser d'avance évite un premier démarrage muet.
                prendre(Catalogue.jarVanilla(mc), File(dossier, ".fabric/server/$mc-server.jar"), "Minecraft $mc", arret, suivi)
            }
            Loader.QUILT -> avecInstalleur(Catalogue.installeurQuilt(), "Quilt $v", arret, suivi) { listOf("install", "server", mc, v, "--install-dir=.", "--download-server") }
            Loader.NEOFORGE -> avecInstalleur(Catalogue.installeurNeoForge(v), "NeoForge $v", arret, suivi) { listOf("--installServer") }
            Loader.FORGE -> avecInstalleur(Catalogue.installeurForge(mc, v), "Forge $v", arret, suivi) { listOf("--installServer") }
        }
        serveur.loader.dossierExtensions?.let { File(dossier, it).mkdirs() }
        corrigerLog4j(suivi)
    }

    private fun prendre(lien: Lien, cible: File, nom: String, arret: () -> Boolean, suivi: Suivi) {
        suivi(Avancement("Téléchargement de $nom", 0f))
        Http.telecharger(lien.url, cible, lien.empreinte, lien.taille, arret) { suivi(Avancement("Téléchargement de $nom", it)) }
    }

    private fun avecInstalleur(lien: Lien, nom: String, arret: () -> Boolean, suivi: Suivi, options: () -> List<String>) {
        val i = File(dossier, "installeur.jar")
        prendre(lien, i, nom, arret, suivi)
        suivi(Avancement("Installation de $nom (quelques minutes)"))
        val commande = listOf(java.binaire, "-Xmx1024M") + optionsCommunes() + listOf("-jar", i.name) + options()
        val p = ProcessBuilder(commande).directory(dossier).redirectErrorStream(true)
            .apply { environment().putAll(java.env) }.start()
        val fin = ArrayDeque<String>()
        val lecteur = Thread {
            p.inputStream.bufferedReader().forEachLine { l ->
                synchronized(fin) { fin.addLast(l); if (fin.size > 12) fin.removeFirst() }
                etapeLisible(l)?.let { suivi(Avancement(it)) }
            }
        }.apply { isDaemon = true; start() }
        while (!p.waitFor(300, TimeUnit.MILLISECONDS)) if (arret()) { p.destroy(); throw InterruptedException("annulé") }
        lecteur.join(3000)
        if (p.exitValue() != 0) throw ErreurClaire("L'installation de $nom a échoué.\n" + synchronized(fin) { fin.joinToString("\n") })
        i.delete()
        File(dossier, "installeur.jar.log").delete()
    }

    private fun etapeLisible(l: String): String? = when {
        l.contains("Downloading library", true) || l.contains("Considering library", true) -> "Bibliothèques du loader"
        l.contains("minecraft server", true) || l.contains("server jar", true) -> "Téléchargement de Minecraft"
        l.contains("Building Processors", true) || l.contains("Patching", true) -> "Assemblage du jeu (le plus long)"
        else -> null
    }

    /**
     * Les serveurs 1.8 à 1.16.5 embarquent un Log4j vulnérable (Log4Shell) : un simple message
     * de tchat suffirait à les attaquer. Mojang publie une configuration qui neutralise la faille.
     */
    private fun corrigerLog4j(suivi: Suivi) {
        val c = configLog4j() ?: return
        suivi(Avancement("Correctif de sécurité Mojang"))
        Http.telecharger(c.first, File(dossier, c.second))
    }

    private fun configLog4j(): Pair<String, String>? = when {
        serveur.loader !in listOf(Loader.VANILLA, Loader.FABRIC, Loader.QUILT) -> null
        comparerVersions(serveur.version, "1.12") < 0 -> "https://launcher.mojang.com/v1/objects/4bb89a97a66f350bc9f73b3ca8509632682aea2e/log4j2_17-111.xml" to "log4j2_17-111.xml"
        comparerVersions(serveur.version, "1.17") < 0 -> "https://launcher.mojang.com/v1/objects/02937d122c86ce73319ef9975b58896fc1b491d1/log4j2_112-116.xml" to "log4j2_112-116.xml"
        else -> null
    }

    fun preparer(depart: Depart) {
        File(dossier, "eula.txt").writeText("# Accepté dans CraftLibre : https://aka.ms/MinecraftEULA\neula=true\n")
        val p = Proprietes(File(dossier, "server.properties"))
        p["motd"] = serveur.nom
        p["gamemode"] = depart.mode
        p["difficulty"] = depart.difficulte
        p["online-mode"] = depart.comptesOfficiels.toString()
        p["max-players"] = depart.joueursMax.toString()
        p["white-list"] = depart.listeBlanche.toString()
        p["enforce-whitelist"] = depart.listeBlanche.toString()
        p["level-seed"] = depart.graine
        // « flat » et « default » avant la 1.19, « minecraft:flat » ensuite : les deux sont compris partout.
        if (depart.mondePlat) p["level-type"] = "flat"
        // Un téléphone n'est pas une tour : on part sur des distances raisonnables.
        p["view-distance"] = "7"
        p["simulation-distance"] = "5"
        p["spawn-protection"] = "0"
        // Les bibliothèques réseau natives sont faites pour Linux classique, pas pour Android.
        p["use-native-transport"] = "false"
        p["sync-chunk-writes"] = "false"
        p.enregistrer()
        if (serveur.loader.dossierExtensions == "plugins") {
            // Par un tunnel, tous les joueurs arrivent de la même adresse : sans ceci, Paper refuse
            // le deuxième qui se connecte dans les quatre secondes.
            val b = File(dossier, "bukkit.yml")
            if (!b.exists()) b.writeText("settings:\n  connection-throttle: -1\n")
        }
    }

    private fun optionsCommunes(): List<String> {
        val temp = File(dossier, ".temp").apply { mkdirs() }
        return listOf("-Djava.io.tmpdir=${temp.path}", "-Duser.home=${dossier.path}", "-Djava.awt.headless=true", "-XX:-UsePerfData")
    }

    fun ligne(): List<String> {
        val ram = serveur.ramMo
        val options = buildList {
            add("-Xms${minOf(512, ram)}M"); add("-Xmx${ram}M")
            addAll(optionsCommunes())
            // Réglages mémoire de PaperMC, sans AlwaysPreTouch : il réserverait toute la RAM d'un coup.
            if (ram <= 1024) add("-XX:+UseSerialGC")
            else addAll(listOf("-XX:+UseG1GC", "-XX:+UnlockExperimentalVMOptions", "-XX:MaxGCPauseMillis=130", "-XX:G1NewSizePercent=28", "-XX:G1MaxNewSizePercent=45", "-XX:G1ReservePercent=15", "-XX:InitiatingHeapOccupancyPercent=20"))
            add("-XX:+DisableExplicitGC")
            if (serveur.java >= 25) add("-XX:+UseCompactObjectHeaders")
            if (serveur.java >= 24) add("--enable-native-access=ALL-UNNAMED")
            add("-XX:ErrorFile=${File(dossier, "plantage-java.log").path}")
            add("-Dlog4j2.formatMsgNoLookups=true")
            add("-Dterminal.jline=false"); add("-Dterminal.ansi=false")
            configLog4j()?.let { add("-Dlog4j.configurationFile=${it.second}") }
            if (serveur.loader.dossierExtensions == "plugins") add("-DPaper.IgnoreJavaVersion=true")
        }
        return listOf(java.binaire) + options + cible() + "nogui"
    }

    private fun cible(): List<String> = when (serveur.loader) {
        Loader.QUILT -> listOf("-jar", "quilt-server-launch.jar")
        Loader.FORGE, Loader.NEOFORGE -> {
            val args = File(dossier, "libraries").walkTopDown().firstOrNull { it.name == "unix_args.txt" }
                ?: throw ErreurClaire("L'installation de ${serveur.loader.nom} est incomplète. Répare le serveur depuis ses réglages.")
            listOf("@" + args.relativeTo(dossier).path)
        }
        else -> listOf("-jar", "server.jar")
    }

    /** Vrai si tous les fichiers indispensables au lancement sont là. */
    fun complet(): Boolean = when (serveur.loader) {
        Loader.QUILT -> File(dossier, "quilt-server-launch.jar").isFile
        Loader.FORGE, Loader.NEOFORGE -> File(dossier, "libraries").walkTopDown().any { it.name == "unix_args.txt" }
        else -> jar.isFile
    }
}
