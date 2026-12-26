package app.craftlibre.core

import java.io.File

/** server.properties, en gardant l'ordre, les commentaires et les clés inconnues. */
class Proprietes(private val fichier: File) {
    private val lignes = if (fichier.isFile) fichier.readLines().toMutableList() else mutableListOf()

    private fun rang(cle: String) = lignes.indexOfFirst { !it.startsWith("#") && it.substringBefore('=').trim() == cle }

    operator fun get(cle: String): String? = rang(cle).takeIf { it >= 0 }?.let { decoder(lignes[it].substringAfter('=', "")) }

    operator fun set(cle: String, valeur: String) {
        val l = "$cle=${encoder(valeur)}"
        val i = rang(cle)
        if (i >= 0) lignes[i] = l else lignes += l
    }

    fun toutes(): Map<String, String> = lignes.filter { !it.startsWith("#") && '=' in it }.map { it.substringBefore('=').trim() }.associateWith { this[it].orEmpty() }

    fun enregistrer() = ecrireAtomique(fichier, lignes.joinToString("\n", postfix = "\n"))

    // Java lit ce format avec ses échappements : accents en \uXXXX, sinon ils ressortent en charabia.
    private fun encoder(v: String) = buildString {
        v.forEachIndexed { i, c ->
            when {
                c == '\\' -> append("\\\\")
                c == '\n' -> append("\\n")
                c == ' ' && i == 0 -> append("\\ ")
                c.code in 32..126 -> append(c)
                else -> append("\\u%04x".format(c.code))
            }
        }
    }

    private fun decoder(v: String): String {
        val s = StringBuilder()
        var i = 0
        while (i < v.length) {
            val c = v[i]
            if (c != '\\' || i == v.length - 1) { s.append(c); i++; continue }
            when (val n = v[i + 1]) {
                'u' -> {
                    val code = v.drop(i + 2).take(4).toIntOrNull(16)
                    if (code != null && i + 6 <= v.length) { s.append(code.toChar()); i += 6; continue }
                    s.append('u')
                }
                'n' -> s.append('\n')
                't' -> s.append('\t')
                else -> s.append(n)
            }
            i += 2
        }
        return s.toString()
    }
}
