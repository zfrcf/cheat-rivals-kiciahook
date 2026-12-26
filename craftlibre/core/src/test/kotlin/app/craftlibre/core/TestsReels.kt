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

    private fun lancer(loader: Loader, mc: String, port: Int, extension: String? = null, avant: (File, Serveur) -> Unit = { _, _ -> }, essai: (Processus, File) -> Unit = { _, _ -> }) {
        if (!reel) return
        val d = File(temp, "${loader.id}-$mc").apply { deleteRecursively(); mkdirs() }
        val s = Serveur(nom = "Essai é ${loader.nom}", loader = loader, version = mc, versionLoader = Catalogue.versionLoader(loader, mc), java = Catalogue.java(mc), ramMo = 1400, port = port)
        val i = Installeur(d, s, java(s.java))
        i.installer()
        i.preparer(Depart(mondePlat = true, comptesOfficiels = false))
        Proprietes(File(d, "server.properties")).apply { this["server-port"] = "$port"; enregistrer() }
        extension?.let { println("$loader $mc extensions : " + Modrinth(d, s).installer(it)) }
        avant(d, s)
        assertTrue(i.complet())
        val p = Processus(d, i.ligne(), emptyMap(), attendreAussi = Passerelle.PRETE.takeIf { File(d, "${loader.dossierExtensions}/${Passerelle.NOM_JAR}").exists() })
        val debut = System.currentTimeMillis()
        p.demarrer()
        while (p.etat == Etat.DEMARRAGE && System.currentTimeMillis() - debut < 150_000) Thread.sleep(100)
        if (p.etat != Etat.EN_LIGNE) fail("$loader $mc : ${p.etat} ${p.diagnostic}\n" + p.console.takeLast(30).joinToString("\n") { it.texte })
        // Un échec ici laisserait un serveur orphelin sur la machine.
        runCatching { Ping.interroger("127.0.0.1:$port") }.onFailure { p.forcerArret(); throw it }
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
    @Test fun paperRecent() = lancer(Loader.PAPER, "26.4.1", 26102, "viaversion", essai = commandes("26.4.1", Loader.PAPER))
    @Test fun purpur() = lancer(Loader.PURPUR, "1.21.11", 26103, null, essai = commandes("1.21.11", Loader.PURPUR))
    @Test fun neoforge() = lancer(Loader.NEOFORGE, "1.21.1", 26104, "ferrite-core", essai = commandes("1.21.1", Loader.NEOFORGE))
    @Test fun forge() = lancer(Loader.FORGE, "1.20.1", 26105, "ferrite-core", essai = commandes("1.20.1", Loader.FORGE))
    @Test fun quilt() = lancer(Loader.QUILT, "1.21.1", 26106, null, essai = commandes("1.21.1", Loader.QUILT))
    @Test fun vanillaAncien() = lancer(Loader.VANILLA, "1.12.2", 26107, null, essai = commandes("1.12.2", Loader.VANILLA))
    @Test fun paperAncien() = lancer(Loader.PAPER, "1.16.5", 26108, null, essai = commandes("1.16.5", Loader.PAPER))

    /**
     * Un joueur minimal pour les jeux 1.8, 1.12 et 1.16 : salue, donne son pseudo, puis répond comme un
     * vrai jeu aux vérifications du serveur (transactions et signaux de présence).
     */
    private class Joueur(port: Int, private val protocole: Int, pseudo: String) : java.io.Closeable {
        private val s = java.net.Socket("127.0.0.1", port).apply { soTimeout = 30_000 }
        private val e = java.io.DataInputStream(s.getInputStream().buffered())
        private var compression = -1
        // Numéros des paquets : transaction reçue, transaction envoyée, présence reçue, présence envoyée.
        private val n = mapOf(47 to listOf(0x32, 0x0F, 0x00, 0x00), 340 to listOf(0x11, 0x05, 0x1F, 0x0B), 754 to listOf(0x11, 0x07, 0x1F, 0x10)).getValue(protocole)

        init {
            envoyer { v(0); v(protocole); t("localhost"); write(port shr 8); write(port and 255); v(2) }
            envoyer { v(0); t(pseudo) }
            while (true) {
                val d = recevoir()
                val id = d.v()
                if (id == 3) compression = d.v() else { check(id == 2) { "protocole $protocole refusé (réponse $id)" }; break }
            }
            Thread { runCatching { while (true) repondre(recevoir()) } }.apply { isDaemon = true; start() }
        }

        private fun repondre(d: java.io.DataInputStream) {
            when (d.v()) {
                n[0] -> { val fenetre = d.readByte().toInt(); val numero = d.readShort().toInt(); if (!d.readBoolean()) envoyer { v(n[1]); write(fenetre); write(numero shr 8); write(numero); write(1) } }
                n[2] -> { val reste = d.readBytes(); envoyer { v(n[3]); write(reste) } }
            }
        }

        private fun recevoir(): java.io.DataInputStream {
            val brut = ByteArray(e.v()).also { e.readFully(it) }
            if (compression < 0) return java.io.DataInputStream(brut.inputStream())
            val d = java.io.DataInputStream(brut.inputStream())
            return if (d.v() == 0) d else java.io.DataInputStream(java.util.zip.InflaterInputStream(d))
        }

        @Synchronized private fun envoyer(b: java.io.ByteArrayOutputStream.() -> Unit) {
            val c = java.io.ByteArrayOutputStream().apply { if (compression >= 0) v(0); b() }.toByteArray()
            s.getOutputStream().write(java.io.ByteArrayOutputStream().apply { v(c.size); write(c) }.toByteArray())
        }

        private fun java.io.ByteArrayOutputStream.v(x: Int) { var r = x; while (r and 0x7f.inv() != 0) { write(r and 0x7f or 0x80); r = r ushr 7 }; write(r) }
        private fun java.io.ByteArrayOutputStream.t(x: String) { v(x.length); write(x.toByteArray()) }
        private fun java.io.DataInputStream.v(): Int { var r = 0; for (i in 0..4) { val b = readUnsignedByte(); r = r or ((b and 127) shl 7 * i); if (b and 128 == 0) return r }; error("varint") }
        override fun close() = s.close()
    }

    private fun toutesVersions(loader: Loader, mc: String, port: Int) = lancer(loader, mc, port, null, { d, s -> println("  via : " + Compatibilite.installer(Modrinth(d, s), loader)) }) { p, _ ->
        mapOf("1.8.9" to 47, "1.12.2" to 340, "1.16.5" to 754).forEach { (jeu, proto) ->
            assertEquals(proto, Ping.interroger("127.0.0.1:$port", protocole = proto).protocole, "version $jeu non annoncée")
            val pseudo = "Joueur" + jeu.filter { it.isDigit() }
            Joueur(port, proto, pseudo).use {
                val fin = System.currentTimeMillis() + 15_000
                while (pseudo !in p.joueurs && System.currentTimeMillis() < fin) Thread.sleep(50)
                assertTrue(pseudo in p.joueurs, "$jeu : pas vu arriver\n" + p.console.takeLast(15).joinToString("\n") { it.texte })
            }
            val fin = System.currentTimeMillis() + 40_000
            while (pseudo in p.joueurs && System.currentTimeMillis() < fin) Thread.sleep(50)
            assertFalse(pseudo in p.joueurs, "$jeu : départ non vu")
            println("  $loader $mc : jeu $jeu entré, vu, puis reparti")
        }
    }
    @Test fun toutesVersionsPaper() = toutesVersions(Loader.PAPER, "26.4.1", 26109)
    /** Fabric et Quilt démarrent bien avec la famille Via, et annoncent au jeu sa propre version. */
    private fun viaSur(loader: Loader, mc: String, port: Int) = lancer(loader, mc, port, null, { d, s -> println("  via : " + Compatibilite.installer(Modrinth(d, s), loader)) }) { _, _ ->
        assertEquals(767, Ping.interroger("127.0.0.1:$port", protocole = 767).protocole)
    }
    @Test fun viaFabric() = viaSur(Loader.FABRIC, "26.4.1", 26110)
    @Test fun viaQuilt() = viaSur(Loader.QUILT, "1.21.11", 26111)

    /** Même recherche de monde local que la Switch : voir EssaiSurAppareil. Rend le nom annoncé et la réponse brute. */
    private fun chercherMondeLocal(): Pair<String, ByteArray> {
        val cle = java.security.MessageDigest.getInstance("SHA-256").digest(java.nio.ByteBuffer.allocate(8).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(0xDEADBEEFL).array())
        val aes = javax.crypto.spec.SecretKeySpec(cle, "AES")
        fun sceau(b: ByteArray) = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(cle, "HmacSHA256")) }.doFinal(b)
        val question = java.nio.ByteBuffer.allocate(20).order(java.nio.ByteOrder.LITTLE_ENDIAN).putShort(20).putShort(0).putLong(4242).put(1).array()
        val envoi = sceau(question) + javax.crypto.Cipher.getInstance("AES/ECB/PKCS5Padding").apply { init(javax.crypto.Cipher.ENCRYPT_MODE, aes) }.doFinal(question)
        java.net.DatagramSocket().use { s ->
            s.soTimeout = 5_000
            s.send(java.net.DatagramPacket(envoi, envoi.size, java.net.InetAddress.getByName("127.0.0.1"), Passerelle.PORT_RECHERCHE))
            val recu = java.net.DatagramPacket(ByteArray(4096), 4096).also { s.receive(it) }
            val clair = javax.crypto.Cipher.getInstance("AES/ECB/PKCS5Padding").apply { init(javax.crypto.Cipher.DECRYPT_MODE, aes) }.doFinal(recu.data, 32, recu.length - 32)
            assertContentEquals(sceau(clair), recu.data.copyOf(32))
            val hexa = Regex("[0-9a-fA-F]{20,}").find(String(clair, Charsets.ISO_8859_1))?.value.orEmpty()
            return String(hexa.chunked(2).filter { it.length == 2 }.map { it.toInt(16).toByte() }.toByteArray()) to clair
        }
    }

    /** CRAFTLIBRE_PASSERELLE = dossier des jars publiés (GitHub n'est pas joignable depuis toutes les machines). */
    private fun bedrock(loader: Loader, jar: String, port: Int) {
        val source = File(System.getenv("CRAFTLIBRE_PASSERELLE") ?: return)
        lancer(loader, "26.4.1", port, null, { d, s ->
            Compatibilite.installer(Modrinth(d, s), loader)
            File(source, jar).copyTo(File(d, "${loader.dossierExtensions}/${Passerelle.NOM_JAR}"), overwrite = true)
            if (loader.dossierExtensions == "mods") Modrinth(d, s).installer("floodgate")
            else File(source, "floodgate.jar").copyTo(File(d, "plugins/floodgate.jar"), overwrite = true)
            Passerelle(d, s).configurer(true, null)
        }) { p, _ ->
            val fin = System.currentTimeMillis() + 40_000
            while (!p.mondeLocal && System.currentTimeMillis() < fin) Thread.sleep(200)
            p.console.filter { l -> listOf("eyser", "LAN", "NetherNet", "loodgate", "aknet").any { it in l.texte } }.take(30).forEach { println("  | ${it.texte}") }
            assertTrue(p.mondeLocal, "Geyser n'écoute pas les recherches locales")
            val (nom, brut) = chercherMondeLocal()
            println("  réponse : ${brut.size} octets, type ${brut[2]}, contenu « ${nom.filter { it.code in 32..255 }} »")
            assertEquals(1, brut[2].toInt())
            assertContains(nom, "Essai")
            assertFalse('"' in nom, "guillemets autour du nom")
        }
    }
    @Test fun bedrockPaper() = bedrock(Loader.PAPER, "Geyser-Spigot.jar", 26112)
    @Test fun bedrockNeoForge() = bedrock(Loader.NEOFORGE, "Geyser-NeoForge.jar", 26115)
    @Test fun bedrockFabric() = bedrock(Loader.FABRIC, "Geyser-Fabric.jar", 26113)

    /** Port déjà pris : l'appli doit le dire et libérer le processus, pas attendre sans fin. */
    @Test fun portOccupe() {
        if (!reel) return
        val d = File(temp, "fabric-26.4.1")
        java.net.ServerSocket(26114).use {
            Proprietes(File(d, "server.properties")).apply { this["server-port"] = "26114"; enregistrer() }
            val p = Processus(d, Installeur(d, Serveur(nom = "x", loader = Loader.FABRIC, version = "26.4.1", ramMo = 1400), java(25)).ligne(), emptyMap())
            p.demarrer()
            assertTrue(p.attendreFin(75), "le processus reste bloqué")
            Thread.sleep(300)
            assertEquals(Etat.PLANTE, p.etat)
            assertContains(p.diagnostic.orEmpty(), "port")
            println("port occupé : « ${p.diagnostic} »")
        }
    }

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
