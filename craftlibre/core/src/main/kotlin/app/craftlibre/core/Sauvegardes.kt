package app.craftlibre.core

import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Copies de sécurité des mondes, rangées hors du dossier du serveur. */
class Sauvegardes(private val dossierServeur: File, private val coffre: File) {
    data class Copie(val fichier: File, val date: Long, val taille: Long)

    fun liste(): List<Copie> = coffre.listFiles().orEmpty().filter { it.name.endsWith(".zip") }
        .map { Copie(it, it.lastModified(), it.length()) }.sortedByDescending { it.date }

    private fun nomDuMonde() = Proprietes(File(dossierServeur, "server.properties"))["level-name"]?.ifBlank { null } ?: "world"

    /** Le monde, plus le Nether et l'End que les anciens Paper rangent à part. */
    fun dossiersMonde(): List<File> {
        val n = nomDuMonde()
        return listOf(n, "${n}_nether", "${n}_the_end").map { File(dossierServeur, it) }.filter { it.isDirectory }
    }

    fun existe() = dossiersMonde().isNotEmpty()

    /**
     * Copie le monde. Si le serveur tourne, on lui demande d'abord de tout écrire puis de
     * ne plus toucher aux fichiers pendant la copie.
     */
    fun creer(processus: Processus?, suivi: Suivi = {}): Copie {
        val mondes = dossiersMonde()
        if (mondes.isEmpty()) throw ErreurClaire("Il n'y a pas encore de monde : démarre le serveur une première fois.")
        coffre.mkdirs()
        val enLigne = processus?.etat == Etat.EN_LIGNE
        if (enLigne) {
            suivi(Avancement("Écriture du monde sur le disque"))
            processus!!.commande("save-off")
            // La réponse change selon les versions : « Saved the game » ou « Saved the world ».
            processus.commandeEtAttendre("save-all flush", Regex("Saved the (game|world)", RegexOption.IGNORE_CASE), 60)
        }
        val nom = "monde-" + SimpleDateFormat("yyyy-MM-dd-HH'h'mm-ss", Locale.ROOT).format(Date()) + ".zip"
        val cible = File(coffre, nom)
        val temp = File(coffre, "$nom.part")
        try {
            temp.outputStream().use { zipper(mondes, it, suivi) }
            temp.renameTo(cible)
        } finally {
            temp.delete()
            if (enLigne) processus!!.commande("save-on")
        }
        return Copie(cible, cible.lastModified(), cible.length())
    }

    private fun zipper(mondes: List<File>, sortie: OutputStream, suivi: Suivi) {
        val fichiers = mondes.flatMap { m -> m.walkTopDown().filter { it.isFile && it.name != "session.lock" }.toList() }
        val total = fichiers.sumOf { it.length() }.coerceAtLeast(1)
        var fait = 0L
        ZipOutputStream(sortie.buffered(256 * 1024)).use { z ->
            // Les régions sont déjà compressées : inutile de s'acharner.
            z.setLevel(Deflater.BEST_SPEED)
            fichiers.forEach { f ->
                z.putNextEntry(ZipEntry(f.relativeTo(dossierServeur).path).apply { time = f.lastModified() })
                f.inputStream().use { it.copyTo(z, 64 * 1024) }
                z.closeEntry()
                fait += f.length()
                suivi(Avancement("Copie du monde", fait.toFloat() / total))
            }
        }
    }

    /** Remet un monde en place. L'actuel est mis de côté et ne disparaît que si tout s'est bien passé. */
    fun restaurer(archive: File) = remplacer { neuf ->
        extraireZip(archive, neuf)
        val mondes = mondesDans(neuf)
        val n = nomDuMonde()
        // Nos copies portent déjà les bons noms ; un monde importé, lui, prend le nom attendu.
        if (mondes.any { it.name == n } && mondes.all { it.parentFile == neuf }) mondes.associateWith { it.name }
        else mapOf(mondes.first() to n)
    }

    private fun mondesDans(d: File): List<File> {
        val trouves = d.walkTopDown().maxDepth(5).filter { it.name == "level.dat" && it.isFile }.map { it.parentFile!! }.toList()
        if (trouves.isEmpty()) throw ErreurClaire("Aucun monde Minecraft Java dans ce fichier (level.dat introuvable).")
        return trouves.sortedBy { it.path.length }
    }

    private fun remplacer(choisir: (File) -> Map<File, String>) {
        val neuf = File(dossierServeur, ".monde-neuf").apply { deleteRecursively(); mkdirs() }
        val ancien = File(dossierServeur, ".monde-ancien").apply { deleteRecursively(); mkdirs() }
        try {
            val plan = choisir(neuf)
            dossiersMonde().forEach { if (!it.renameTo(File(ancien, it.name))) throw ErreurClaire("Le monde actuel est occupé : arrête le serveur d'abord.") }
            try {
                plan.forEach { (source, nom) ->
                    if (!source.renameTo(File(dossierServeur, nom))) throw ErreurClaire("Le monde n'a pas pu être mis en place.")
                }
            } catch (e: Exception) {
                plan.values.forEach { File(dossierServeur, it).deleteRecursively() }
                ancien.listFiles().orEmpty().forEach { it.renameTo(File(dossierServeur, it.name)) }
                throw e
            }
        } finally {
            neuf.deleteRecursively()
            ancien.deleteRecursively()
        }
    }

    /** Efface le monde : un neuf sera créé au prochain démarrage. */
    fun effacerMonde() = dossiersMonde().forEach { it.deleteRecursively() }
}
