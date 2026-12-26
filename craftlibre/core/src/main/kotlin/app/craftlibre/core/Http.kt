package app.craftlibre.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/** Avancement d'un travail long : un texte et une fraction (négative si inconnue). */
data class Avancement(val texte: String, val fraction: Float = -1f)
typealias Suivi = (Avancement) -> Unit

object Http {
    // Modrinth et PaperMC demandent un nom d'application reconnaissable.
    private const val AGENT = "CraftLibre/1.0 (application Android)"

    class ErreurHttp(val code: Int, val corps: String, url: String) :
        IOException("Réponse $code de ${URL(url).host}")

    private fun ouvrir(url: String, entetes: Map<String, String> = emptyMap()): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 40_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", AGENT)
        entetes.forEach { (k, v) -> c.setRequestProperty(k, v) }
        return c
    }

    fun texte(url: String, corpsJson: String? = null, entetes: Map<String, String> = emptyMap(), accepterErreur: Boolean = false): String {
        var derniere: IOException? = null
        // Une création (POST) n'est jamais rejouée ; une lecture l'est deux fois.
        repeat(if (corpsJson == null) 3 else 1) { essai ->
            if (essai > 0) Thread.sleep(800L * essai)
            try {
                val c = ouvrir(url, entetes)
                try {
                    if (corpsJson != null) {
                        c.requestMethod = "POST"
                        c.doOutput = true
                        c.setRequestProperty("Content-Type", "application/json")
                        c.outputStream.use { it.write(corpsJson.toByteArray()) }
                    }
                    val code = c.responseCode
                    val corps = (if (code < 400) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty()
                    if (code < 400 || accepterErreur) return corps
                    val e = ErreurHttp(code, corps, url)
                    if (code in 400..499 && code != 429) throw e
                    derniere = e
                } finally {
                    c.disconnect()
                }
            } catch (e: ErreurHttp) {
                throw e
            } catch (e: IOException) {
                derniere = e
            }
        }
        throw derniere!!
    }

    fun objet(url: String) = JSONObject(texte(url))
    fun liste(url: String) = JSONArray(texte(url))
    fun coder(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /**
     * Télécharge vers [cible] en passant par un fichier temporaire, et vérifie l'empreinte
     * si elle est connue. [empreinte] : « sha1:… », « sha256:… » ou « sha512:… ».
     */
    fun telecharger(url: String, cible: File, empreinte: String? = null, taille: Long = -1, arret: () -> Boolean = { false }, suivi: (Float) -> Unit = {}) {
        cible.parentFile?.mkdirs()
        val temp = File(cible.parentFile, cible.name + ".part")
        var derniere: IOException? = null
        repeat(3) { essai ->
            if (essai > 0) Thread.sleep(1500L * essai)
            try {
                val algo = empreinte?.substringBefore(':')?.let { mapOf("sha1" to "SHA-1", "sha256" to "SHA-256", "sha512" to "SHA-512")[it] }
                val digest = algo?.let { MessageDigest.getInstance(it) }
                val c = ouvrir(url)
                try {
                    if (c.responseCode >= 400) {
                        val e = ErreurHttp(c.responseCode, "", url)
                        if (c.responseCode in 400..499 && c.responseCode != 429) throw e
                        derniere = e
                        return@repeat
                    }
                    val total = c.contentLengthLong.takeIf { it > 0 } ?: taille
                    var lu = 0L
                    var dernierPas = -1
                    c.inputStream.use { entree ->
                        temp.outputStream().use { sortie ->
                            val tampon = ByteArray(64 * 1024)
                            while (true) {
                                if (arret()) throw InterruptedException("annulé")
                                val n = entree.read(tampon)
                                if (n < 0) break
                                sortie.write(tampon, 0, n)
                                digest?.update(tampon, 0, n)
                                lu += n
                                if (total > 0) {
                                    val pas = (lu * 200 / total).toInt()
                                    if (pas != dernierPas) { dernierPas = pas; suivi((lu.toFloat() / total).coerceAtMost(1f)) }
                                }
                            }
                        }
                    }
                    if (total in 1 until Long.MAX_VALUE && lu < total && c.contentEncoding == null) throw IOException("Téléchargement coupé")
                } finally {
                    c.disconnect()
                }
                if (digest != null) {
                    val vu = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!vu.equals(empreinte.substringAfter(':'), ignoreCase = true)) {
                        temp.delete()
                        throw IOException("Fichier abîmé pendant le téléchargement : ${cible.name}")
                    }
                }
                cible.delete()
                if (!temp.renameTo(cible)) { temp.copyTo(cible, overwrite = true); temp.delete() }
                return
            } catch (e: ErreurHttp) {
                temp.delete()
                throw e
            } catch (e: IOException) {
                derniere = e
            }
        }
        temp.delete()
        throw derniere!!
    }
}

fun JSONArray.objets(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
fun JSONArray.textes(): List<String> = (0 until length()).map { getString(it) }
