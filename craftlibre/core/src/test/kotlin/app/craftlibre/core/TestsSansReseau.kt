package app.craftlibre.core

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.*

class TestsSansReseau {
    private val temp = kotlin.io.path.createTempDirectory("craftlibre").toFile()
    @AfterTest fun nettoyer() { temp.deleteRecursively() }

    @Test fun versionsComparees() {
        assertTrue(comparerVersions("26.1", "1.21.11") > 0)
        assertTrue(comparerVersions("1.21.11", "1.21.9") > 0)
        assertEquals(0, comparerVersions("26.4", "26.4.0"))
        assertFalse(versionStable("26.4-rc-2"))
        assertEquals("0.31.0-beta.10", listOf("0.20.0-beta.9", "0.24.0", "0.31.0-beta.9", "0.31.0-beta.10").maxWithOrNull(Catalogue::comparerLoaders))
    }

    @Test fun neoForgeVersMinecraft() {
        assertEquals("1.21.1", Catalogue.minecraftDeNeoForge("21.1.268"))
        assertEquals("1.21", Catalogue.minecraftDeNeoForge("21.0.167"))
        assertEquals("26.4.1", Catalogue.minecraftDeNeoForge("26.4.1.7-beta"))
        assertEquals("26.4", Catalogue.minecraftDeNeoForge("26.4.0.34-beta"))
    }

    @Test fun journalDesDifferentsLoaders() {
        val fabric = "[12:00:01] [Server thread/INFO]: Steve_12 joined the game"
        val paper = "[12:00:01 INFO]: Alex left the game"
        val forge = "[12:00:01] [Server thread/INFO] [net.minecraft.server.MinecraftServer/]: Steve joined the game"
        assertEquals("Steve_12", Journal.arrive(fabric))
        assertEquals("Alex", Journal.part(paper))
        assertEquals("Steve", Journal.arrive(forge))
        assertEquals("Alex", Journal.arrive("[18:13:14] [Server thread/INFO]: System chat: Alex joined the game"))
        assertEquals(".Switch", Journal.arrive("[12:00:01 INFO]: .Switch joined the game"))
        assertTrue(Journal.pret("""[26Dec2026 12:00:01.123] [Server thread/INFO] [minecraft/DedicatedServer]: Done (3.2s)! For help, type "help""""))
        // Un joueur ne doit pas pouvoir inventer une arrivée depuis le tchat.
        assertNull(Journal.arrive("[12:00:01] [Server thread/INFO]: <Steve> Bob joined the game"))
        assertNull(Journal.arrive("[12:00:01] [Server thread/INFO]: <Steve> ]: Bob joined the game"))
        assertEquals(LigneConsole.Genre.TCHAT, Journal.genre("[12:00:01] [Server thread/INFO]: <Steve> salut ERROR"))
        assertEquals("[18:04:53 WARN]: x", Journal.nettoyer("\u001B[33;1m[18:04:53 WARN]: x\u001B[m"))
    }

    @Test fun proprietesConservees() {
        val f = File(temp, "server.properties")
        f.writeText("#Minecraft\nmotd=Salut \\u00e0 tous\ninconnue=a=b\n")
        val p = Proprietes(f)
        assertEquals("Salut à tous", p["motd"])
        assertEquals("a=b", p["inconnue"])
        p["motd"] = "Forêt d'été \\ 100%"
        p["pvp"] = "true"
        p.enregistrer()
        assertEquals("Forêt d'été \\ 100%", Proprietes(f)["motd"])
        assertTrue(f.readText().startsWith("#Minecraft\n"))
        // Java doit relire exactement la même chose.
        val java = java.util.Properties().apply { f.inputStream().use { load(it) } }
        assertEquals("Forêt d'été \\ 100%", java.getProperty("motd"))
        assertEquals("a=b", java.getProperty("inconnue"))
    }

    @Test fun zipMalveillantRefuse() {
        val z = File(temp, "x.zip")
        ZipOutputStream(z.outputStream()).use { it.putNextEntry(ZipEntry("../dehors.txt")); it.write(1); it.closeEntry() }
        assertFailsWith<java.io.IOException> { extraireZip(z, File(temp, "cible")) }
        assertFalse(File(temp, "dehors.txt").exists())
    }

    @Test fun sauvegardePuisRetour() {
        val d = File(temp, "srv")
        File(d, "world/region").mkdirs(); File(d, "world/level.dat").writeText("v1"); File(d, "world/region/r.0.0.mca").writeText("abc")
        File(d, "world_nether").mkdirs(); File(d, "world_nether/level.dat").writeText("n1")
        val s = Sauvegardes(d, File(temp, "coffre"))
        val c = s.creer(null)
        File(d, "world/level.dat").writeText("v2"); File(d, "world_nether/level.dat").delete()
        s.restaurer(c.fichier)
        assertEquals("v1", File(d, "world/level.dat").readText())
        assertEquals("abc", File(d, "world/region/r.0.0.mca").readText())
        assertEquals("n1", File(d, "world_nether/level.dat").readText())
        assertFalse(File(d, ".monde-ancien").exists())
        // Une archive sans monde ne doit rien casser.
        val vide = File(temp, "vide.zip")
        ZipOutputStream(vide.outputStream()).use { it.putNextEntry(ZipEntry("lisez.txt")); it.closeEntry() }
        assertFailsWith<ErreurClaire> { s.restaurer(vide) }
        assertEquals("v1", File(d, "world/level.dat").readText())
        // Un monde importé sous un autre nom prend la place de « world ».
        val importe = File(temp, "import.zip")
        ZipOutputStream(importe.outputStream()).use { it.putNextEntry(ZipEntry("Mon Monde/level.dat")); it.write("solo".toByteArray()); it.closeEntry() }
        s.restaurer(importe)
        assertEquals("solo", File(d, "world/level.dat").readText())
    }

    @Test fun commandesComposees() {
        val l = Commandes.pour("26.4.1", Loader.FABRIC)
        assertEquals(listOf("give @a minecraft:diamond 64"), l.first { it.nom == "Donner" }.composer(mapOf("joueur" to "@a", "objet" to "diamond", "nombre" to "64")))
        assertEquals("""title @a title {"text":"Dis \"oui\""}""", l.first { it.nom == "Grand titre" }.composer(mapOf("texte" to "Dis \"oui\"")).single())
        assertEquals(listOf("say a stop"), l.first { it.nom == "Annonce" }.composer(mapOf("texte" to "a\nstop")))
        assertEquals("kick Steve", l.first { it.nom == "Expulser" }.composer(mapOf("joueur" to "Steve", "raison" to "")).single())
        assertTrue(Commandes.pour("1.12.2", Loader.PAPER).none { it.nom == "Foudre" })
    }

    @Test fun ficheServeurAllerRetour() {
        val e = Etagere(File(temp, "serveurs"))
        val s = Serveur(nom = "Été", loader = Loader.PAPER, version = "26.4.1", acces = Acces.BORE, portBore = 4242)
        e.enregistrer(s)
        assertEquals(s, e.lire().single())
        assertEquals(25566, e.portLibre())
        e.supprimer(s.id)
        assertTrue(e.lire().isEmpty())
    }

    @Test fun passerelleBedrock() {
        val a = Passerelle.ports(25565)
        val b = Passerelle.ports(25566)
        assertEquals(Passerelle.Ports(19132, 19133, 19134), a)
        assertTrue(listOf(a.jeu, a.webrtc, a.local).intersect(listOf(b.jeu, b.webrtc, b.local)).isEmpty())
        val c = Passerelle.config("Le \"village\" d'été", a, true, "abc")
        assertContains(c, "mode: hybrid")
        assertContains(c, "enabled: true")
        assertContains(c, """primary-motd: "Le \"village\" d'été"""")
        assertContains(Passerelle.config("x", a, false, null), "mode: builtin")
        // Le jeton ne doit pas sortir par accident dans un journal.
        assertFalse(ApiPlayit.Tunnel("1", "n", "a", true, null, "SECRET").toString().contains("SECRET"))
    }

    /** Même JSON que celui envoyé par le plugin officiel de playit.gg, plus le port local. */
    @Test fun requetePlayit() {
        val attendu = """{"name":"craftlibre-ab","protocol":{"type":"tunnel-type","details":"minecraft-java"},"origin":{"type":"agent","data":{"agent_id":"a1","config":{"fields":[{"name":"local_ip","value":"127.0.0.1"},{"name":"local_port","value":"25566"}]}}},"endpoint":{"type":"region","details":{"region":"global","port":null}},"enabled":true,"firewall_id":null}"""
        assertTrue(org.json.JSONObject(attendu).similar(ApiPlayit.corpsCreation("a1", "craftlibre-ab", 25566)))
    }
}
