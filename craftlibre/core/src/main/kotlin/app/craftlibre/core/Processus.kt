package app.craftlibre.core

import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

enum class Etat { ARRETE, DEMARRAGE, EN_LIGNE, ARRET, PLANTE }

data class LigneConsole(val numero: Long, val texte: String, val genre: Genre) {
    enum class Genre { NORMAL, ALERTE, ERREUR, TCHAT, COMMANDE, APPLI }
}

/** Lit le journal d'un serveur Minecraft, quel que soit le loader. */
object Journal {
    // « [12:00:00] [Server thread/INFO]: … », « [12:00:00 INFO]: … », « [..] [..] [minecraft/X]: … »
    private val entete = Regex("""^\[[^]]*\d\d:\d\d:\d\d[^]]*](?: \[[^]]*])*:? ?""")
    private val ansi = Regex("\u001B\\[[0-9;?]*[A-Za-z]|\u00A7[0-9a-fk-orx]")
    private val pseudo = """(\.?[A-Za-z0-9_]{1,17})"""
    private val arrivee = Regex("^$pseudo(?: \\(formerly known as [^)]*\\))? joined the game$")
    private val depart = Regex("^$pseudo left the game$")
    private val tchat = Regex("""^(\[Not Secure] )?<[^>]+> .*""")

    fun nettoyer(brut: String) = brut.replace(ansi, "").replace("\r", "").removePrefix("> ").trimEnd()
    /** Depuis la 26.x, le jeu écrit « System chat: » devant ses propres annonces. */
    fun message(ligne: String) = ligne.replaceFirst(entete, "").removePrefix("System chat: ")

    fun pret(ligne: String) = message(ligne).let { it.startsWith("Done (") && it.contains("For help") }
    fun arrive(ligne: String) = arrivee.find(message(ligne))?.groupValues?.get(1)
    fun part(ligne: String) = depart.find(message(ligne))?.groupValues?.get(1)

    fun genre(ligne: String): LigneConsole.Genre {
        val tete = entete.find(ligne)?.value.orEmpty()
        return when {
            tchat.matches(message(ligne)) -> LigneConsole.Genre.TCHAT
            "ERROR" in tete || "FATAL" in tete || ligne.startsWith("Exception") || ligne.startsWith("Caused by") -> LigneConsole.Genre.ERREUR
            "WARN" in tete || ligne.trimStart().startsWith("at ") -> LigneConsole.Genre.ALERTE
            else -> LigneConsole.Genre.NORMAL
        }
    }

    /** Traduit les pannes les plus courantes en une phrase utile. */
    fun diagnostic(lignes: List<String>): String? {
        val t = lignes.joinToString("\n")
        return when {
            "OutOfMemoryError" in t || "insufficient memory" in t || "Could not reserve enough space" in t -> "Mémoire insuffisante. Augmente la RAM du serveur, ou ferme d'autres applis si le téléphone est plein."
            "FAILED TO BIND TO PORT" in t || "Address already in use" in t -> "Le port est déjà utilisé par un autre serveur. Change le port dans les réglages."
            "UnsupportedClassVersionError" in t -> "Un mod demande une version de Java plus récente. Il n'est pas fait pour cette version du jeu."
            "Incompatible mods found" in t || "Some of your mods are incompatible" in t || "Incompatible mod set" in t -> "Des mods ne vont pas ensemble, ou il en manque un. Le détail est dans la console."
            "Missing or unsupported mandatory dependencies" in t || "requires any version of" in t || "which is missing" in t -> "Il manque une dépendance à un mod. Le détail est dans la console."
            "Invalid dist DEDICATED_SERVER" in t || "environment type SERVER" in t -> "Un des mods ne marche que côté joueur : retire-le du serveur."
            "session.lock" in t || "already locked" in t -> "Le monde est encore ouvert par un ancien processus. Attends quelques secondes puis relance."
            else -> null
        }
    }
}

/**
 * Un serveur en marche. L'écoute se fait par [surChangement] : l'interface relit alors
 * l'état, les joueurs et la console.
 */
class Processus(
    private val dossier: File,
    private val ligne: List<String>,
    private val env: Map<String, String>,
    private val surChangement: () -> Unit = {},
    /** Texte à attendre en plus de « Done » : Geyser charge après, et le serveur refuse tout le monde pendant ce temps. */
    private val attendreAussi: String? = null,
    private val surLigne: (LigneConsole) -> Unit = {},
) {
    @Volatile var etat = Etat.ARRETE; private set
    @Volatile var demarreA = 0L; private set
    @Volatile var diagnostic: String? = null; private set
    @Volatile var pid = -1; private set
    /** Vrai quand Geyser répond aux Switch et consoles qui cherchent une partie sur le Wi-Fi. */
    @Volatile var mondeLocal = false; private set

    private val compteur = AtomicLong()
    private val lignes = ArrayDeque<LigneConsole>()
    private val presents = linkedSetOf<String>()
    @Volatile private var process: Process? = null
    @Volatile private var arretDemande = false
    private var enPanne = false
    private var jeuPret = false
    private var suitePrete = false
    private val attentes = mutableListOf<Pair<Regex, (String) -> Unit>>()

    val console: List<LigneConsole> get() = synchronized(lignes) { lignes.toList() }
    val joueurs: List<String> get() = synchronized(presents) { presents.toList() }
    val vivant get() = process?.isAlive == true

    @Synchronized
    fun demarrer() {
        if (vivant) return
        arretDemande = false
        diagnostic = null
        mondeLocal = false
        enPanne = false
        jeuPret = false
        suitePrete = attendreAussi == null
        synchronized(presents) { presents.clear() }
        tuerOrphelin()
        noter("Démarrage…", LigneConsole.Genre.APPLI)
        changer(Etat.DEMARRAGE)
        val p = try {
            ProcessBuilder(ligne).directory(dossier).redirectErrorStream(true).apply { environment().putAll(env) }.start()
        } catch (e: Exception) {
            diagnostic = "Java n'a pas pu démarrer : ${e.message}"
            changer(Etat.PLANTE)
            return
        }
        process = p
        demarreA = System.currentTimeMillis()
        pid = lirePid(p)
        if (pid > 0) fichierPid().writeText(pid.toString())
        Thread({ lireSortie(p) }, "console-${dossier.name}").apply { isDaemon = true }.start()
    }

    private fun lireSortie(p: Process) {
        try {
            p.inputStream.bufferedReader().forEachLine { traiter(Journal.nettoyer(it)) }
        } catch (_: java.io.IOException) {
            // Flux fermé quand le processus est tué.
        }
        val code = p.waitFor()
        fichierPid().delete()
        mondeLocal = false
        synchronized(presents) { presents.clear() }
        if (arretDemande || (code == 0 && !enPanne)) {
            noter("Serveur arrêté.", LigneConsole.Genre.APPLI)
            changer(Etat.ARRETE)
        } else {
            diagnostic = Journal.diagnostic(console.takeLast(400).map { it.texte })
                ?: if (code == 137) "Android a coupé le serveur pour récupérer de la mémoire. Baisse la RAM ou ferme d'autres applis."
                else "Le serveur s'est arrêté tout seul (code $code). Regarde la console."
            noter(diagnostic!!, LigneConsole.Genre.APPLI)
            changer(Etat.PLANTE)
        }
    }

    private fun traiter(l: String) {
        // L'éditeur de liens d'Android commente chaque bibliothèque de Java : sans intérêt ici.
        if (l.isBlank() || l.startsWith("WARNING: linker:")) return
        noter(l, Journal.genre(l))
        var bouge = false
        if (etat == Etat.DEMARRAGE) {
            if (Journal.pret(l)) { jeuPret = true; if (!suitePrete) ouvrirQuandMeme() }
            if (attendreAussi != null && attendreAussi in l) suitePrete = true
            if (jeuPret && suitePrete) { etat = Etat.EN_LIGNE; bouge = true }
        }
        if (etat != Etat.ARRET && PANNES.any { it in l }) acheverPlus()
        if ("LAN discovery started" in l) { mondeLocal = true; bouge = true }
        if ("LAN discovery could not start" in l || "LAN discovery will not start" in l) { mondeLocal = false; bouge = true }
        Journal.arrive(l)?.let { synchronized(presents) { presents += it }; bouge = true }
        Journal.part(l)?.let { synchronized(presents) { presents -= it }; bouge = true }
        val touches = synchronized(attentes) { attentes.filter { it.first.containsMatchIn(l) }.also { attentes.removeAll(it) } }
        touches.forEach { it.second(l) }
        if (bouge) surChangement()
    }

    /** Si la pièce attendue ne se manifeste jamais, les joueurs Java ne doivent pas en faire les frais. */
    private fun ouvrirQuandMeme() {
        val p = process
        Thread({
            if (p?.waitFor(120, TimeUnit.SECONDS) == false && p === process && etat == Etat.DEMARRAGE) changer(Etat.EN_LIGNE)
        }, "attente-${dossier.name}").apply { isDaemon = true }.start()
    }

    /**
     * Après une panne fatale, des mods gardent parfois le processus en vie sans serveur dedans : il
     * bloquerait le port et l'appli attendrait pour rien. On lui laisse le temps d'écrire son rapport.
     */
    @Synchronized
    private fun acheverPlus() {
        if (enPanne) return
        enPanne = true
        val p = process ?: return
        Thread({ if (!p.waitFor(20, TimeUnit.SECONDS)) p.destroyForcibly() }, "panne-${dossier.name}").apply { isDaemon = true }.start()
    }

    private fun noter(texte: String, genre: LigneConsole.Genre) {
        val l = LigneConsole(compteur.incrementAndGet(), texte, genre)
        synchronized(lignes) { lignes.addLast(l); while (lignes.size > 1500) lignes.removeFirst() }
        surLigne(l)
    }

    private fun changer(e: Etat) { etat = e; surChangement() }

    /** Envoie une commande à la console du serveur (sans « / »). Une seule ligne, toujours. */
    fun commande(texte: String): Boolean {
        val propre = texte.trim().removePrefix("/").replace(Regex("[\\r\\n]+"), " ")
        val p = process ?: return false
        if (propre.isEmpty() || !p.isAlive) return false
        noter("› $propre", LigneConsole.Genre.COMMANDE)
        return try {
            synchronized(p) { p.outputStream.write((propre + "\n").toByteArray()); p.outputStream.flush() }
            true
        } catch (_: java.io.IOException) { false }
    }

    /** Envoie une commande et attend une ligne qui correspond à [reponse]. */
    fun commandeEtAttendre(texte: String, reponse: Regex, secondes: Long): String? {
        val verrou = java.util.concurrent.CountDownLatch(1)
        var recue: String? = null
        val attente: Pair<Regex, (String) -> Unit> = reponse to { l -> recue = l; verrou.countDown() }
        synchronized(attentes) { attentes += attente }
        if (!commande(texte)) return null
        verrou.await(secondes, TimeUnit.SECONDS)
        synchronized(attentes) { attentes -= attente }
        return recue
    }

    /** Arrêt propre : « stop » sauvegarde le monde. Forcé seulement après [secondes]. */
    fun arreter(secondes: Long = 90) {
        val p = process ?: return
        if (!p.isAlive) return
        arretDemande = true
        changer(Etat.ARRET)
        commande("stop")
        Thread({
            if (!p.waitFor(secondes, TimeUnit.SECONDS)) {
                noter("Le serveur ne répond plus : arrêt forcé.", LigneConsole.Genre.APPLI)
                p.destroyForcibly()
            }
        }, "arret-${dossier.name}").apply { isDaemon = true }.start()
    }

    fun forcerArret() { arretDemande = true; process?.destroyForcibly() }
    fun attendreFin(secondes: Long): Boolean = process?.waitFor(secondes, TimeUnit.SECONDS) ?: true

    private companion object {
        val PANNES = listOf("FAILED TO BIND TO PORT", "Failed to initialize server", "This crash report has been saved to", "Failed to start the minecraft server")
    }

    private fun fichierPid() = File(dossier, ".pid")

    /** Si l'appli a été tuée, son serveur a pu lui survivre et garder le monde verrouillé. */
    private fun tuerOrphelin() {
        val ancien = runCatching { fichierPid().readText().trim().toInt() }.getOrNull() ?: return
        val cmd = runCatching { File("/proc/$ancien/cmdline").readText() }.getOrNull().orEmpty()
        if (cmd.contains(dossier.path)) {
            noter("Un ancien processus tournait encore : je l'arrête d'abord.", LigneConsole.Genre.APPLI)
            runCatching {
                Runtime.getRuntime().exec(arrayOf("kill", "$ancien")).waitFor()
                var tours = 0
                while (File("/proc/$ancien").exists() && tours++ < 100) Thread.sleep(200)
                if (File("/proc/$ancien").exists()) Runtime.getRuntime().exec(arrayOf("kill", "-9", "$ancien")).waitFor()
            }
        }
        fichierPid().delete()
    }

    private fun lirePid(p: Process): Int =
        Regex("""pid=(\d+)""").find(p.toString())?.groupValues?.get(1)?.toIntOrNull() ?: -1

    /** Mémoire réellement occupée, en Mo. */
    fun memoireMo(): Int = if (pid <= 0) 0 else runCatching {
        File("/proc/$pid/status").useLines { l -> l.first { it.startsWith("VmRSS:") } }.filter { it.isDigit() }.toLong().div(1024).toInt()
    }.getOrDefault(0)
}
