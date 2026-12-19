package eu.clearlauncher.app.text

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

private const val MaxLength = 100
private const val Decimals = 10

/**
 * The result of the calculation in [input], or null if it is none (a plain number, a name) or
 * has no result (unfinished, divided by zero). Comma and point are both decimal marks.
 */
fun calculate(input: String): BigDecimal? {
    if (input.length > MaxLength) return null
    val parser = CalculationParser(input)
    val value = parser.parse() ?: return null
    return value.takeIf { parser.calculates }
}

/** [value] as the language writes it, with at most ten decimals. */
fun formatResult(value: BigDecimal, locale: Locale): String = format(value, locale, grouping = true)

/** Like [formatResult] without thousands separators, for pasting elsewhere. */
fun copyText(value: BigDecimal, locale: Locale): String = format(value, locale, grouping = false)

private fun format(value: BigDecimal, locale: Locale, grouping: Boolean): String =
    NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = grouping
        maximumFractionDigits = Decimals
    }.format(value.setScale(Decimals, RoundingMode.HALF_UP))

/** Sum of terms, term of factors, factor a number, a bracket or a minus; null as soon as it does not fit. */
private class CalculationParser(private val text: String) {
    private var pos = 0

    /** Whether something is calculated: an operator between two values, or a percent sign. */
    var calculates = false
        private set

    /** [percent]: the value stands alone as "10%", which plus and minus take of what is before them. */
    private class Value(val number: BigDecimal, val percent: Boolean = false)

    fun parse(): BigDecimal? {
        val value = sum() ?: return null
        return value.takeIf { peek() == null }
    }

    private fun peek(): Char? {
        while (pos < text.length && text[pos].isWhitespace()) pos++
        return text.getOrNull(pos)
    }

    private fun take(chars: String): Char? = peek()?.takeIf { it in chars }?.also { pos++ }

    private fun sum(): BigDecimal? {
        var left = (term() ?: return null).number
        while (true) {
            val sign = take("+-−") ?: return left
            val right = term() ?: return null
            calculates = true
            val amount = if (right.percent) left * right.number else right.number
            left = if (sign == '+') left + amount else left - amount
        }
    }

    private fun term(): Value? {
        var left = factor() ?: return null
        while (true) {
            val sign = take("*xX×/:÷") ?: return left
            val right = factor() ?: return null
            calculates = true
            left = Value(
                if (sign in "*xX×") left.number * right.number
                else if (right.number.signum() == 0) return null
                else left.number.divide(right.number, MathContext.DECIMAL128),
            )
        }
    }

    private fun factor(): Value? {
        if (take("-−") != null) return factor()?.let { Value(it.number.negate(), it.percent) }
        val number = if (take("(") != null) sum()?.takeIf { take(")") != null } else number()
        if (number == null) return null
        if (take("%٪") == null) return Value(number)
        calculates = true
        return Value(number.movePointLeft(2), percent = true)
    }

    private fun number(): BigDecimal? {
        peek()
        val digits = StringBuilder()
        var point = false
        while (pos < text.length) {
            val digit = Character.digit(text[pos], 10)
            when {
                digit >= 0 -> digits.append(digit)
                text[pos] in ".,٫" && !point -> {
                    point = true
                    digits.append('.')
                }
                else -> break
            }
            pos++
        }
        return if (digits.any { it != '.' }) digits.toString().toBigDecimalOrNull() else null
    }
}
