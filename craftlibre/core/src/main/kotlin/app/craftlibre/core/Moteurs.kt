package app.craftlibre.core

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/** Les moteurs Java téléchargeables, décrits par moteurs.json (empreintes figées dans l'appli). */
class Moteurs(private val racine: File, private val arch: String) {
    private val catalogue by lazy {
        JSONObject(Moteurs::class.java.getResourceAsStream("/moteurs.json")!!.readBytes().decodeToString())
    }

    private fun fiche(version: Int): JSONObject = catalogue.getJSONArray("moteurs").objets()
        .firstOrNull { it.getInt("version") == version && it.getString("arch") == arch }
        ?: throw ErreurClaire("Java $version n'existe pas pour ce téléphone ($arch).")

    fun dossier(version: Int) = File(racine, "java-$version")
    private fun temoin(version: Int) = File(dossier(version), ".installe")

    fun installe(version: Int): Boolean =
        runCatching { temoin(version).readText() == fiche(version).getString("sha256") }.getOrDefault(false)

    fun taille(version: Int): Long = fiche(version).getLong("taille")

    @Synchronized
    fun installer(version: Int, arret: () -> Boolean = { false }, suivi: Suivi = {}) {
        if (installe(version)) return
        val f = fiche(version)
        val archive = File(racine, f.getString("fichier"))
        val mo = f.getLong("taille") / 1_000_000
        Http.telecharger(catalogue.getString("base") + f.getString("fichier"), archive, "sha256:" + f.getString("sha256"), f.getLong("taille"), arret) {
            suivi(Avancement("Moteur Java $version ($mo Mo)", it))
        }
        suivi(Avancement("Déballage de Java $version"))
        val cible = dossier(version)
        cible.deleteRecursively()
        extraireZip(archive, cible)
        File(cible, "bin").listFiles().orEmpty().forEach { it.setExecutable(true, false) }
        File(cible, "lib/jspawnhelper").setExecutable(true, false)
        temoin(version).writeText(f.getString("sha256"))
        archive.delete()
    }

    /** Commande de base : le binaire et ses bibliothèques, sans rien attendre du système. */
    fun commande(version: Int): CommandeJava {
        val d = dossier(version)
        return CommandeJava(
            File(d, "bin/java").path,
            mapOf("LD_LIBRARY_PATH" to listOf("lib", "lib/server", "lib/deps").joinToString(":") { File(d, it).path }, "JAVA_HOME" to d.path),
        )
    }

    companion object {
        val disponibles = listOf(17, 21, 25)
    }
}

data class CommandeJava(val binaire: String, val env: Map<String, String> = emptyMap())

/** Déballe un zip en refusant toute entrée qui sortirait du dossier. */
fun extraireZip(archive: File, cible: File) {
    val base = cible.canonicalPath + File.separator
    cible.mkdirs()
    ZipInputStream(archive.inputStream().buffered()).use { z ->
        while (true) {
            val e = z.nextEntry ?: break
            val f = File(cible, e.name)
            if (!f.canonicalPath.startsWith(base) && f.canonicalPath + File.separator != base) throw IOException("Archive refusée : chemin suspect « ${e.name} »")
            if (e.isDirectory) f.mkdirs()
            else {
                f.parentFile?.mkdirs()
                f.outputStream().use { z.copyTo(it) }
            }
        }
    }
}
