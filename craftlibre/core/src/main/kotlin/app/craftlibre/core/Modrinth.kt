package app.craftlibre.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Projet(
    val id: String,
    val slug: String,
    val titre: String,
    val resume: String,
    val icone: String?,
    val telechargements: Long,
    val auteur: String,
)

/** Une extension présente dans le dossier du serveur. */
data class Extension(
    val fichier: String,
    val titre: String,
    val version: String,
    val projetId: String?,
    val versionId: String?,
    val active: Boolean,
    val taille: Long,
    val icone: String?,
    val requisPar: String? = null,
)

/** Recherche et installation de mods ou plugins depuis modrinth.com. */
class Modrinth(private val dossier: File, private val serveur: Serveur) {
    private val loader = serveur.loader
    private val dossierExt = File(dossier, loader.dossierExtensions ?: "mods")
    private val fiche = File(dossier, "craftlibre-extensions.json")

    fun chercher(texte: String, debut: Int = 0): List<Projet> {
        val type = if (loader.dossierExtensions == "plugins") "plugin" else "mod"
        val facettes = JSONArray()
            .put(JSONArray().put("project_type:$type"))
            .put(JSONArray().put("versions:${serveur.version}"))
            .put(JSONArray(loader.modrinth.map { "categories:$it" }))
        // Un mod purement visuel ne sert à rien sur un serveur (et peut l'empêcher de démarrer).
        if (type == "mod") facettes.put(JSONArray(listOf("server_side:required", "server_side:optional")))
        val tri = if (texte.isBlank()) "downloads" else "relevance"
        val r = Http.objet("$API/search?query=${Http.coder(texte)}&limit=30&offset=$debut&index=$tri&facets=${Http.coder(facettes.toString())}")
        return r.getJSONArray("hits").objets().map {
            Projet(it.getString("project_id"), it.optString("slug"), it.getString("title"), it.optString("description"), it.lien("icon_url"), it.optLong("downloads"), it.optString("author"))
        }
    }

    /** Meilleure version pour ce serveur : loader le plus précis, puis version stable, puis la plus récente. */
    private fun meilleure(projet: String): JSONObject? {
        val l = Http.coder(JSONArray(loader.modrinth).toString())
        val v = Http.coder(JSONArray(listOf(serveur.version)).toString())
        val toutes = Http.liste("$API/project/$projet/version?loaders=$l&game_versions=$v").objets()
        fun precision(o: JSONObject) = o.getJSONArray("loaders").textes().minOf { x -> loader.modrinth.indexOf(x).let { if (it < 0) 99 else it } }
        fun stabilite(o: JSONObject) = listOf("release", "beta", "alpha").indexOf(o.optString("version_type"))
        // Les pièces de la famille Via appellent leurs fonctions internes : mélanger une version stable de
        // l'une et une version du jour de l'autre éjecte les joueurs. On les prend toutes au plus récent.
        val memeJour = toutes.firstOrNull()?.getString("project_id") in FAMILLE_VIA
        val ordre = if (memeJour) compareByDescending<JSONObject> { it.getString("date_published") }.thenBy { precision(it) }
        else compareBy({ stabilite(it) }, { precision(it) })
        return toutes.sortedWith(ordre).firstOrNull()
    }

    /**
     * Installe un projet et tout ce dont il a besoin. Rend la liste des titres ajoutés.
     * Les fichiers sont vérifiés par leur empreinte SHA-512.
     */
    @Synchronized
    fun installer(projetId: String, suivi: Suivi = {}): List<String> {
        val registre = lireRegistre()
        val ajoutes = mutableListOf<String>()
        val faits = mutableSetOf<String>()

        fun poser(ref: String, version: JSONObject?, requisPar: String?) {
            if (ref in faits || (requisPar != null && fichierDe(registre, ref) != null)) return
            // [ref] peut être un nom court (« viaversion ») : tout est rangé sous l'identifiant du projet.
            val p = Http.objet("$API/project/$ref")
            val id = p.getString("id")
            faits += ref
            if (!faits.add(id) && ref != id) return
            val dejaLa = fichierDe(registre, id)
            val titre = p.getString("title")
            val v = version ?: meilleure(id)
            if (v == null) {
                if (requisPar == null) throw ErreurClaire("$titre n'existe pas pour ${loader.nom} ${serveur.version}.")
                throw ErreurClaire("$requisPar a besoin de « $titre », qui n'existe pas pour ${loader.nom} ${serveur.version}.")
            }
            val deps = v.optJSONArray("dependencies")?.objets().orEmpty().filter { it.optString("dependency_type") == "required" }
            deps.forEach { d ->
                val vid = d.texte("version_id")
                val pid = d.texte("project_id") ?: vid?.let { Http.objet("$API/version/$it").getString("project_id") }
                if (pid != null) poser(pid, null, titre)
            }
            val f = v.getJSONArray("files").objets().let { l -> l.firstOrNull { it.optBoolean("primary") } ?: l.first() }
            val nom = nomSur(f.getString("filename"))
            suivi(Avancement("Téléchargement de $titre", 0f))
            Http.telecharger(f.getString("url"), File(dossierExt, nom), "sha512:" + f.getJSONObject("hashes").getString("sha512"), f.optLong("size", -1)) {
                suivi(Avancement("Téléchargement de $titre", it))
            }
            if (dejaLa != null && dejaLa != nom) { File(dossierExt, dejaLa).delete(); File(dossierExt, "$dejaLa.disabled").delete(); registre.remove(dejaLa) }
            registre.put(nom, JSONObject().put("projet", id).put("version", v.getString("id")).put("numero", v.optString("version_number")).put("titre", titre).put("icone", p.lien("icon_url") ?: "").put("requisPar", requisPar ?: ""))
            ecrireAtomique(fiche, registre.toString(1))
            ajoutes += titre
        }
        poser(projetId, null, null)
        return ajoutes
    }

    fun liste(): List<Extension> {
        val registre = lireRegistre()
        return dossierExt.listFiles().orEmpty()
            .filter { it.isFile && (it.name.endsWith(".jar") || it.name.endsWith(".jar.disabled")) }
            .map { f ->
                val nom = f.name.removeSuffix(".disabled")
                val r = registre.optJSONObject(nom)
                Extension(nom, r?.optString("titre")?.ifEmpty { null } ?: nom.removeSuffix(".jar"), r?.optString("numero").orEmpty(), r?.optString("projet"), r?.optString("version"), !f.name.endsWith(".disabled"), f.length(), r?.texte("icone"), r?.texte("requisPar"))
            }
            .sortedBy { it.titre.lowercase() }
    }

    fun activer(e: Extension, oui: Boolean) {
        val actif = File(dossierExt, e.fichier)
        val coupe = File(dossierExt, e.fichier + ".disabled")
        if (oui) coupe.renameTo(actif) else actif.renameTo(coupe)
    }

    fun supprimer(e: Extension) {
        File(dossierExt, e.fichier).delete()
        File(dossierExt, e.fichier + ".disabled").delete()
        val r = lireRegistre()
        r.remove(e.fichier)
        ecrireAtomique(fiche, r.toString(1))
    }

    /** Met à jour tout ce qui vient de Modrinth. Rend les titres mis à jour. */
    fun toutMettreAJour(suivi: Suivi = {}): List<String> = liste().filter { it.projetId != null && it.active }.mapNotNull { e ->
        suivi(Avancement("Vérification de ${e.titre}"))
        val v = meilleure(e.projetId!!) ?: return@mapNotNull null
        if (v.getString("id") == e.versionId) null else { installer(e.projetId, suivi); e.titre }
    }

    /** Ajoute un fichier .jar choisi sur le téléphone. */
    fun importer(nom: String, copier: (File) -> Unit) {
        val propre = nomSur(nom)
        if (!propre.endsWith(".jar")) throw ErreurClaire("Il faut un fichier .jar.")
        dossierExt.mkdirs()
        val temp = File(dossierExt, "$propre.part")
        copier(temp)
        if (!runCatching { java.util.zip.ZipFile(temp).use { it.size() > 0 } }.getOrDefault(false)) {
            temp.delete()
            throw ErreurClaire("Ce fichier .jar est abîmé.")
        }
        temp.renameTo(File(dossierExt, propre))
    }

    private fun fichierDe(r: JSONObject, projet: String): String? = r.keys().asSequence().firstOrNull { n ->
        r.getJSONObject(n).optString("projet") == projet && (File(dossierExt, n).exists() || File(dossierExt, "$n.disabled").exists())
    }

    private fun lireRegistre() = runCatching { JSONObject(fiche.readText()) }.getOrDefault(JSONObject())
    private fun nomSur(n: String) = n.substringAfterLast('/').substringAfterLast('\\').replace(Regex("""[^\w.+\- ()\[\]]"""), "_").trimStart('.')

    companion object {
        private const val API = "https://api.modrinth.com/v2"
        /** ViaVersion, ViaBackwards, ViaRewind. */
        private val FAMILLE_VIA = setOf("P1OZGk5p", "NpvuJQoq", "TbHIxhx5")
    }
}

private fun JSONObject.texte(cle: String): String? = if (isNull(cle)) null else optString(cle).ifEmpty { null }
private fun JSONObject.lien(cle: String): String? = texte(cle)?.takeIf { it.startsWith("https://") }
