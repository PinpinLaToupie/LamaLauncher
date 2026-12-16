// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * The answer to [text] if it is a sum, or null for anything else, a lone number included: "3"
 * is the start of an app's name far more often than a question.
 */
fun calculate(text: String): String? {
    val source = text.trim().removeSuffix("=").trim()
        .replace('×', '*').replace('÷', '/').replace('−', '-').replace(',', '.')
        .replace(Regex("(?<=[\\d)%]) *[xX] *(?=[\\d(.-])"), "*")
        .filterNot { it.isWhitespace() || it == ' ' || it == ' ' }
    if (source.length > 200 || source.none { it.isDigit() } || source.none { it in "+-*/^%" }) return null
    if (source.any { !it.isDigit() && it !in "+-*/^%()." }) return null
    if (source.removePrefix("-").toBigDecimalOrNull() != null) return null
    val value = runCatching { Sum(source).read() }.getOrNull() ?: return null
    return value.setScale(8, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        .let { if (it == "-0") "0" else it }
        .replace('.', ',')
}

/** One pass, left to right, each level of precedence calling the one that binds tighter. */
private class Sum(private val s: String) {
    private val exact = MathContext(24)
    private var i = 0
    private var depth = 0

    fun read(): BigDecimal = sum().also { require(i == s.length) }

    private fun sum(): BigDecimal {
        var left = product()
        while (i < s.length && s[i] in "+-") {
            val op = s[i++]
            val (right, percent) = productOrPercent()
            // "80-20%" means 20% off, as every phone's calculator has it.
            val amount = if (percent) left.multiply(right, exact) else right
            left = if (op == '+') left.add(amount, exact) else left.subtract(amount, exact)
        }
        return left
    }

    private fun productOrPercent(): Pair<BigDecimal, Boolean> {
        val start = i
        val value = product()
        val span = s.substring(start, i)
        return value to (span.endsWith("%") && span.dropLast(1).toBigDecimalOrNull() != null)
    }

    private fun product(): BigDecimal {
        var left = power()
        while (i < s.length && s[i] in "*/") {
            val op = s[i++]
            val right = power()
            left = if (op == '*') left.multiply(right, exact) else left.divide(right, exact)
        }
        return left
    }

    private fun power(): BigDecimal {
        if (i < s.length && s[i] == '-') {
            i++
            return power().negate()
        }
        val base = atom()
        if (i < s.length && s[i] == '^') {
            i++
            val exponent = power().intValueExact()
            require(exponent in -99..99)
            return base.pow(exponent, exact)
        }
        return base
    }

    private fun atom(): BigDecimal {
        var value = if (s[i] == '(') {
            require(++depth < 40)
            i++
            sum().also { require(s[i++] == ')') }
        } else {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            BigDecimal(s.substring(start, i))
        }
        while (i < s.length && s[i] == '%') {
            i++
            value = value.divide(BigDecimal(100), exact)
        }
        return value
    }
}
