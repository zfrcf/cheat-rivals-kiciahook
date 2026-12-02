package app.cristal.util

import java.text.DecimalFormat

/** Petite calculatrice pour la recherche : + − × ÷, parenthèses, virgule décimale. */
object Calc {
    fun evaluate(input: String): String? {
        val s = input.replace(" ", "").replace(',', '.').replace('×', '*').replace('x', '*').replace('÷', '/').replace('−', '-')
        if (s.isEmpty() || !s.any { it in "+-*/" } || !s.all { it.isDigit() || it in "+-*/().%" }) return null
        return runCatching {
            val p = Parser(s); val v = p.expr()
            if (p.pos != s.length || v.isNaN() || v.isInfinite()) null else DecimalFormat("#,##0.########").format(v).replace(' ', ' ')
        }.getOrNull()
    }

    private class Parser(val s: String) {
        var pos = 0
        fun expr(): Double { var v = term(); while (pos < s.length && (s[pos] == '+' || s[pos] == '-')) { val op = s[pos++]; val r = term(); v = if (op == '+') v + r else v - r }; return v }
        fun term(): Double { var v = factor(); while (pos < s.length && (s[pos] == '*' || s[pos] == '/' || s[pos] == '%')) { val op = s[pos++]; val r = factor(); v = when (op) { '*' -> v * r; '/' -> v / r; else -> v % r } }; return v }
        fun factor(): Double {
            if (pos < s.length && s[pos] == '-') { pos++; return -factor() }
            if (pos < s.length && s[pos] == '(') { pos++; val v = expr(); if (pos < s.length && s[pos] == ')') pos++; return v }
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            return s.substring(start, pos).toDouble()
        }
    }
}
