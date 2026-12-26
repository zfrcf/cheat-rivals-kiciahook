package app.craftlibre.android

import android.content.Intent
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiScrollable
import androidx.test.uiautomator.UiSelector
import androidx.test.uiautomator.Until
import app.craftlibre.core.*
import org.junit.Assert.*
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File
import java.util.concurrent.TimeUnit

/** Le parcours complet sur un vrai Android : moteur Java, installation, démarrage, interface. */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class EssaiSurAppareil {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val ecran = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private fun dire(t: String) { android.util.Log.i("ESSAI", t); println(t) }

    private fun photo(nom: String) {
        Thread.sleep(900)
        val b: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(ctx.getExternalFilesDir(null), "$nom.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun ouvrir() {
        ctx.startActivity(ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        assertTrue(ecran.wait(Until.hasObject(By.pkg(ctx.packageName).depth(0)), 20_000))
    }
    private fun toucher(texte: String) {
        val o = ecran.wait(Until.findObject(By.text(texte)), 10_000) ?: run { photo("introuvable-$texte".replace(Regex("[^\\w-]"), "_")); fail("« $texte » introuvable à l'écran"); return }
        o.click()
        ecran.waitForIdle(2_000)
    }

    private fun attendre(secondes: Long, quoi: String, id: String, condition: (Vue) -> Boolean): Vue {
        val fin = System.currentTimeMillis() + secondes * 1000
        var texte = ""
        while (System.currentTimeMillis() < fin) {
            val v = Gestionnaire.vues.value.firstOrNull { it.s.id == id }
            if (v != null) {
                v.travail?.texte?.let { if (it != texte) { texte = it; dire("  … $it") } }
                if (condition(v)) return v
                if (v.erreur != null) { console(id); fail("$quoi : ${v.erreur}") }
            }
            Thread.sleep(250)
        }
        console(id)
        fail("$quoi : trop long")
        throw AssertionError()
    }
    private fun console(id: String) = Gestionnaire.processus(id)?.console?.takeLast(60)?.forEach { dire("  | ${it.texte}") }

    private fun parcours(loader: Loader, version: String, mod: String? = null, arreter: Boolean = true): String {
        val t0 = System.currentTimeMillis()
        val id = Gestionnaire.creer("Essai ${loader.nom}", loader, version, 1280, Acces.WIFI, Depart(mondePlat = true, comptesOfficiels = false))
        attendre(420, "installation", id) { it.s.installe && it.travail == null }
        dire("$loader $version installé en ${(System.currentTimeMillis() - t0) / 1000}s")
        if (mod != null) dire("ajoutés : " + Gestionnaire.modrinth(Gestionnaire.serveur(id)!!).installer(mod))
        val t1 = System.currentTimeMillis()
        Gestionnaire.demarrer(id)
        val v = attendre(420, "démarrage", id) { it.etat == Etat.EN_LIGNE }
        dire("$loader $version en ligne en ${(System.currentTimeMillis() - t1) / 1000}s, ${v.memoireMo} Mo")
        val port = Gestionnaire.serveur(id)!!.port
        // Juste après « Done », un gros serveur peut encore couper une connexion : le jeu réessaie, nous aussi.
        val reponse = (1..4).firstNotNullOfOrNull { runCatching { Ping.interroger("127.0.0.1:$port", 20_000) }.onFailure { Thread.sleep(3_000) }.getOrNull() }
        assertNotNull("le serveur ne répond pas", reponse)
        dire("ping : $reponse")
        val p = Gestionnaire.processus(id)!!
        assertNotNull("commande sans réponse", p.commandeEtAttendre("time set day", Regex("Set .*time", RegexOption.IGNORE_CASE), 20))
        val copie = Gestionnaire.sauvegardes(id).creer(p)
        assertTrue(copie.taille > 1000)
        if (arreter) {
            Gestionnaire.arreter(id)
            attendre(90, "arrêt", id) { it.etat == Etat.ARRETE }
            assertTrue(p.console.any { it.texte.contains("Saving worlds") || it.texte.contains("Saving chunks") || it.texte.contains("saved") })
        }
        return id
    }

    @Test fun a_ecransVides() {
        ouvrir(); photo("01-accueil-vide")
        toucher("Nouveau serveur")
        ecran.wait(Until.hasObject(By.text("26.4.1")), 20_000)
        photo("02-creation")
        ecran.swipe(ecran.displayWidth / 2, ecran.displayHeight * 3 / 4, ecran.displayWidth / 2, ecran.displayHeight / 5, 30); photo("03-creation-suite")
        ecran.swipe(ecran.displayWidth / 2, ecran.displayHeight * 3 / 4, ecran.displayWidth / 2, ecran.displayHeight / 5, 30); photo("04-creation-fin")
        ecran.pressBack()
    }

    /** L'agent playit.gg s'exécute, joint le réseau et refuse proprement une clé inventée. */
    @Test fun b_agentPlayit() {
        val p = ProcessBuilder(File(ctx.applicationInfo.nativeLibraryDir, "libplayit.so").path).redirectErrorStream(true)
            .apply { environment()["CRAFTLIBRE_PLAYIT_CLE"] = "00" }.start()
        val lu = StringBuilder()
        Thread { runCatching { p.inputStream.bufferedReader().forEachLine { lu.append(it).append('\n') } } }.start()
        val fin = System.currentTimeMillis() + 40_000
        while (System.currentTimeMillis() < fin && "InvalidAgentKey" !in lu) Thread.sleep(200)
        dire("agent : $lu")
        assertTrue(lu.contains("InvalidAgentKey"))
        p.outputStream.close()
        assertTrue("l'agent doit s'arrêter avec l'appli", p.waitFor(5, TimeUnit.SECONDS))
    }

    @Test fun c_fabricJava25() {
        val id = parcours(Loader.FABRIC, "26.4.1", "lithium", arreter = false)
        ouvrir(); photo("10-accueil")
        toucher("Essai Fabric"); photo("11-serveur")
        toucher("Commandes"); photo("12-commandes")
        toucher("Donner"); photo("13-donner")
        toucher("Tout le monde"); toucher("64"); toucher("Diamant"); photo("14-donner-rempli")
        ecran.pressBack(); ecran.waitForIdle()
        toucher("Jour"); photo("15-reponse")
        toucher("Console"); photo("16-console")
        toucher("Mods"); photo("17-mods")
        toucher("Ajouter"); ecran.wait(Until.hasObject(By.textContains("téléchargements")), 20_000); Thread.sleep(2500); photo("18-recherche")
        toucher("Réglages"); photo("19-reglages")
        runCatching { UiScrollable(UiSelector().scrollable(true)).scrollTextIntoView("Sauvegarder maintenant") }; photo("20-reglages-monde")
        assertTrue(ServiceVisible.actif(ctx))
        Gestionnaire.arreter(id)
        attendre(90, "arrêt", id) { it.etat == Etat.ARRETE }
        ecran.pressBack()
    }

    @Test fun d_ecranPlayit() {
        ouvrir()
        ecran.findObject(By.desc("Aide et réglages"))?.click() ?: ecran.click(ecran.displayWidth - 100, 150)
        ecran.waitForIdle(); photo("30-aide")
        runCatching { toucher("Relier à playit.gg"); photo("31-playit") }
    }

    @Test fun e_paperJava21() { parcours(Loader.PAPER, "1.21.11", "viaversion") }
    @Test fun f_neoforgeJava21() { parcours(Loader.NEOFORGE, "1.21.1") }
    @Test fun g_forgeJava17() { parcours(Loader.FORGE, "1.20.1") }

    /**
     * Fait ce que fait une Switch qui cherche une partie sur le Wi-Fi (Bedrock 26.60 et plus) : une question
     * chiffrée sur le port UDP 7551. Rend la réponse déchiffrée. Format : NetherNetConstants, CloudburstMC/Network.
     */
    private fun chercherMondeLocal(): ByteArray {
        val cle = java.security.MessageDigest.getInstance("SHA-256").digest(java.nio.ByteBuffer.allocate(8).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(0xDEADBEEFL).array())
        val aes = javax.crypto.spec.SecretKeySpec(cle, "AES")
        fun sceau(b: ByteArray) = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(cle, "HmacSHA256")) }.doFinal(b)
        val question = java.nio.ByteBuffer.allocate(20).order(java.nio.ByteOrder.LITTLE_ENDIAN).putShort(20).putShort(0).putLong(4242).put(1).array()
        val envoi = sceau(question) + javax.crypto.Cipher.getInstance("AES/ECB/PKCS5Padding").apply { init(javax.crypto.Cipher.ENCRYPT_MODE, aes) }.doFinal(question)
        java.net.DatagramSocket().use { s ->
            s.soTimeout = 3_000
            val recu = java.net.DatagramPacket(ByteArray(4096), 4096)
            for (essai in 1..5) try {
                s.send(java.net.DatagramPacket(envoi, envoi.size, java.net.InetAddress.getByName("127.0.0.1"), Passerelle.PORT_RECHERCHE))
                s.receive(recu)
                val clair = javax.crypto.Cipher.getInstance("AES/ECB/PKCS5Padding").apply { init(javax.crypto.Cipher.DECRYPT_MODE, aes) }.doFinal(recu.data, 32, recu.length - 32)
                assertArrayEquals("réponse mal signée", sceau(clair), recu.data.copyOf(32))
                return clair
            } catch (_: java.net.SocketTimeoutException) {}
        }
        fail("aucune réponse à la recherche de monde local")
        throw AssertionError()
    }

    /**
     * Une fausse console (essais/FausseConsole.java) rejoint le serveur de bout en bout : recherche locale,
     * connexion WebRTC par la bibliothèque compilée pour Android, puis premier paquet de Bedrock 26.71.
     */
    private fun fausseConsole(id: String) {
        val jar = File(ctx.cacheDir, "fausse-console.jar")
        InstrumentationRegistry.getInstrumentation().context.assets.open("fausse-console.jar").use { e -> jar.outputStream().use { e.copyTo(it) } }
        val d = Gestionnaire.dossier(id)
        val libs = File(d, "libraries").walkTopDown().filter { f -> f.extension == "jar" && listOf("netty", "slf4j", "log4j", "gson", "fastutil", "guava").any { it in f.path } }
        val java = Gestionnaire.moteurs.commande(25)
        val p = ProcessBuilder(java.binaire, "-Xmx256M", "-Djava.io.tmpdir=${ctx.cacheDir}", "-cp", (listOf(jar, File(d, "plugins/${Passerelle.NOM_JAR}")) + libs).joinToString(":"), "FausseConsole", "127.0.0.1", "2259")
            .redirectErrorStream(true).apply { environment().putAll(java.env); environment()["LD_LIBRARY_PATH"] += ":" + ctx.applicationInfo.nativeLibraryDir }.start()
        val sortie = p.inputStream.bufferedReader().readText()
        p.waitFor()
        sortie.lines().filter { it.isNotBlank() && "WARNING" !in it }.takeLast(12).forEach { dire("  console : $it") }
        assertEquals("la fausse console n'est pas entrée", 0, p.exitValue())
    }

    /** Le serveur se présente comme un monde local aux Switch et consoles, avec la bibliothèque WebRTC d'Android. */
    @Test fun i_mondeLocalPourLaSwitch() {
        org.junit.Assume.assumeTrue("Geyser n'est pas encore fourni", Passerelle.possible(Loader.PAPER, "26.4.1"))
        val id = parcours(Loader.PAPER, "26.4.1", arreter = false)
        try {
            attendre(60, "monde local", id) { it.mondeLocal }
            val reponse = chercherMondeLocal()
            assertEquals("ce n'est pas une réponse de découverte", 1, reponse[2].toInt())
            // Le nom voyage en clair ou en hexadécimal selon les versions.
            val brut = String(reponse, Charsets.ISO_8859_1)
            val decode = Regex("[0-9a-fA-F]{20,}").find(brut)?.value?.chunked(2)?.filter { it.length == 2 }?.map { it.toInt(16).toChar() }?.joinToString("").orEmpty()
            dire("réponse de découverte : ${reponse.size} octets")
            fausseConsole(id)
            assertTrue("nom du serveur absent", "Essai Paper" in brut || "Essai Paper" in decode)
            assertFalse("bibliothèque WebRTC absente", Gestionnaire.processus(id)!!.console.any { "UnsatisfiedLinkError" in it.texte })
            ouvrir(); photo("50-accueil-switch"); toucher("Essai Paper"); photo("51-switch")
        } finally {
            Gestionnaire.processus(id)?.console?.filter { "eyser" in it.texte || "LAN" in it.texte || "NetherNet" in it.texte }?.take(40)?.forEach { dire("  | ${it.texte}") }
            Gestionnaire.arreter(id)
            attendre(90, "arrêt", id) { it.etat == Etat.ARRETE }
        }
    }

    /** Deux serveurs en même temps, sur deux ports. */
    @Test fun h_deuxServeurs() {
        val ids = Gestionnaire.vues.value.filter { it.s.loader == Loader.FABRIC || (it.s.loader == Loader.PAPER && it.s.version == "1.21.11") }.map { it.s.id }
        assertEquals(2, ids.size)
        ids.forEach { Gestionnaire.demarrer(it) }
        ids.forEach { id -> attendre(420, "démarrage double", id) { it.etat == Etat.EN_LIGNE } }
        val ports = ids.map { Gestionnaire.serveur(it)!!.port }
        assertEquals(2, ports.toSet().size)
        ports.forEach { dire("port $it : ${Ping.interroger("127.0.0.1:$it", 20_000)}") }
        ouvrir(); photo("40-deux-serveurs")
        Gestionnaire.toutArreter()
        ids.forEach { id -> attendre(90, "arrêt double", id) { it.etat == Etat.ARRETE } }
    }
}

private object ServiceVisible {
    @Suppress("DEPRECATION")
    fun actif(c: android.content.Context) = (c.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager)
        .getRunningServices(50).any { it.service.className.endsWith("ServiceServeurs") && it.foreground }
}
