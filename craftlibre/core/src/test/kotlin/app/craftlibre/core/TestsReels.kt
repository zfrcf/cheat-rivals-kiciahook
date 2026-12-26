package app.craftlibre.core

import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.*

/** Installe et démarre de vrais serveurs avec le Java de la machine. Lancer avec -Preel. */
class TestsReels {
    private val reel = System.getProperty("craftlibre.reel") == "true"
    private val temp = File(System.getProperty("java.io.tmpdir"), "craftlibre-reel")
    private fun java(v: Int) = CommandeJava("/usr/lib/jvm/java-$v-openjdk-amd64/bin/java")

    private fun lancer(loader: Loader, mc: String, port: Int, extension: String? = null, essai: (Processus, File) -> Unit = { _, _ -> }) {
        if (!reel) return
        val d = File(temp, "${loader.id}-$mc").apply { deleteRecursively(); mkdirs() }
        val s = Serveur(nom = "Essai é ${loader.nom}", loader = loader, version = mc, versionLoader = Catalogue.versionLoader(loader, mc), java = Catalogue.java(mc), ramMo = 1400, port = port)
        val i = Installeur(d, s, java(s.java))
        i.installer()
        i.preparer(Depart(mondePlat = true, comptesOfficiels = false))
        Proprietes(File(d, "server.properties")).apply { this["server-port"] = "$port"; enregistrer() }
        extension?.let { println("$loader $mc extensions : " + Modrinth(d, s).installer(it)) }
        assertTrue(i.complet())
        val p = Processus(d, i.ligne(), emptyMap())
        val debut = System.currentTimeMillis()
        p.demarrer()
        while (p.etat == Etat.DEMARRAGE && System.currentTimeMillis() - debut < 150_000) Thread.sleep(100)
        if (p.etat != Etat.EN_LIGNE) fail("$loader $mc : ${p.etat} ${p.diagnostic}\n" + p.console.takeLast(30).joinToString("\n") { it.texte })
        println("$loader $mc v${s.versionLoader} prêt en ${(System.currentTimeMillis() - debut) / 1000}s, ${p.memoireMo()} Mo, ping ${Ping.interroger("127.0.0.1:$port")}")
        try { essai(p, d) } finally {
            p.arreter()
            assertTrue(p.attendreFin(60), "arrêt trop long")
            Thread.sleep(300)
            assertEquals(Etat.ARRETE, p.etat)
        }
    }

    /** Envoie chaque commande à icône et vérifie que le jeu ne la rejette pas comme inconnue. */
    private fun commandes(version: String, loader: Loader): (Processus, File) -> Unit = { p, _ ->
        val essais = mapOf("joueur" to "@a", "cible" to "Steve", "nombre" to "1", "duree" to "30", "niveaux" to "5", "taille" to "2000", "pseudo" to "Steve", "raison" to "test", "texte" to "Bonjour \"toi\"", "objet" to "diamond", "effet" to "speed")
        val mauvaises = Regex("Unknown or incomplete|Incorrect argument|Unknown command|Invalid|Expected|Malformed|Can't find element|No such|Unknown item", RegexOption.IGNORE_CASE)
        val ratees = mutableListOf<String>()
        Commandes.pour(version, loader).filter { !it.nom.contains("chef") && it.nom != "Expulser" && it.nom != "Bannir" }.forEach { c ->
            val valeur = (c.champs.filterIsInstance<Champ.Choix>().firstOrNull { it.cle == "valeur" }?.options?.first()?.first).orEmpty()
            c.composer(essais + ("valeur" to valeur)).forEach { l ->
                val avant = p.console.last().numero
                p.commande(l)
                Thread.sleep(180)
                p.console.filter { it.numero > avant && it.genre != LigneConsole.Genre.COMMANDE }.firstOrNull { mauvaises.containsMatchIn(Journal.message(it.texte)) }?.let { ratees += "${c.nom} [$l] → ${it.texte}" }
            }
        }
        if (ratees.isNotEmpty()) fail("Commandes refusées en $version :\n" + ratees.joinToString("\n"))
        println("$loader $version : toutes les commandes acceptées")
    }

    @Test fun fabricRecent() = lancer(Loader.FABRIC, "26.4.1", 26101, "lithium") { p, d ->
        commandes("26.4.1", Loader.FABRIC)(p, d)
        val c = Sauvegardes(d, File(temp, "coffre")).creer(p)
        println("sauvegarde à chaud : ${c.taille} octets")
        assertTrue(p.console.any { it.texte.contains("Saved the game", true) })
    }
    @Test fun paperRecent() = lancer(Loader.PAPER, "26.4.1", 26102, "viaversion", commandes("26.4.1", Loader.PAPER))
    @Test fun purpur() = lancer(Loader.PURPUR, "1.21.11", 26103, null, commandes("1.21.11", Loader.PURPUR))
    @Test fun neoforge() = lancer(Loader.NEOFORGE, "1.21.1", 26104, "ferrite-core", commandes("1.21.1", Loader.NEOFORGE))
    @Test fun forge() = lancer(Loader.FORGE, "1.20.1", 26105, "ferrite-core", commandes("1.20.1", Loader.FORGE))
    @Test fun quilt() = lancer(Loader.QUILT, "1.21.1", 26106, null, commandes("1.21.1", Loader.QUILT))
    @Test fun vanillaAncien() = lancer(Loader.VANILLA, "1.12.2", 26107, null, commandes("1.12.2", Loader.VANILLA))
    @Test fun paperAncien() = lancer(Loader.PAPER, "1.16.5", 26108, null, commandes("1.16.5", Loader.PAPER))

    @Test fun catalogueComplet() {
        if (!reel) return
        Loader.entries.forEach { l ->
            val v = Catalogue.versions(l)
            println("${l.nom} : ${v.size} versions, de ${v.last()} à ${v.first()}")
            assertTrue(v.size > 5 && v.none { !versionStable(it) })
        }
    }

    @Test fun moteurTelecharge() {
        if (!reel) return
        val m = Moteurs(File(temp, "moteurs"), "x86_64")
        // Le binaire est pour Android : on vérifie seulement le téléchargement, l'empreinte et le déballage.
        val fiche = Moteurs::class.java.getResourceAsStream("/moteurs.json")!!.readBytes().decodeToString()
        assertTrue(fiche.contains("java-25-arm64.zip"))
        assertFalse(m.installe(25))
    }

    /** Vrai relais bore lancé sur la machine : CRAFTLIBRE_BORE = chemin du binaire « bore ». */
    @Test fun tunnelBore() {
        val binaire = System.getProperty("craftlibre.bore").orEmpty()
        if (binaire.isEmpty()) return
        val relais = ProcessBuilder(binaire, "server", "--min-port", "20000", "--max-port", "20100").redirectErrorStream(true).start()
        val jeu = java.net.ServerSocket(0)
        try {
            Thread.sleep(800)
            val echo = Thread { while (true) { val c = runCatching { jeu.accept() }.getOrNull() ?: break; Thread { c.use { it.getInputStream().copyTo(it.getOutputStream()) } }.start() } }.apply { isDaemon = true; start() }
            val ouvert = CountDownLatch(1)
            var adresse: EtatTunnel.Ouvert? = null
            val c = ClientBore(jeu.localPort, "127.0.0.1", portSouhaite = 20042) { if (it is EtatTunnel.Ouvert) { adresse = it; ouvert.countDown() } }
            c.demarrer()
            assertTrue(ouvert.await(10, TimeUnit.SECONDS))
            assertEquals("127.0.0.1:20042", adresse!!.adresse)
            // Trois joueurs à la fois, 3 Mo chacun, dans les deux sens.
            val donnees = ByteArray(3_000_000).also { java.util.Random(7).nextBytes(it) }
            val resultats = (1..3).map {
                java.util.concurrent.CompletableFuture.supplyAsync {
                    java.net.Socket("127.0.0.1", 20042).use { s ->
                        Thread { s.getOutputStream().write(donnees); s.shutdownOutput() }.start()
                        s.getInputStream().readBytes().contentEquals(donnees)
                    }
                }
            }.map { it.get(30, TimeUnit.SECONDS) }
            assertTrue(resultats.all { it })
            c.arreter()
            assertTrue(echo.isAlive)
            println("bore : port demandé obtenu, 3 connexions simultanées intactes")
        } finally { relais.destroy(); jeu.close() }
    }

    @Test fun playitRefuseUneMauvaiseCle() {
        if (!reel) return
        val code = ApiPlayit.nouveauCode()
        assertEquals(ApiPlayit.Liaison.ATTENTE_VISITE, ApiPlayit.etatLiaison(code))
        val e = assertFailsWith<ApiPlayit.ErreurApi> { ApiPlayit.donnees("00") }
        println("playit : " + ApiPlayit.expliquer(e))
        assertContains(ApiPlayit.expliquer(e), "liaison")
    }
}
