package dev.adityaongit.expenses.data

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

// Amounts are whole paise in a Long, never a Double, so nothing is lost to rounding.

/** ₹1 lakh crore. Far above any real amount, and low enough that a book's total still fits. */
private val MaxRupees = BigDecimal(1_000_000_000_000L)

/** ₹1,23,456 or ₹1,23,456.50. */
fun money(paise: Long): String {
    val p = abs(paise) % 100
    val decimals = if (p == 0L) "" else "." + p.toString().padStart(2, '0')
    return (if (paise < 0) "−" else "") + "₹" + groupIndian("${abs(paise) / 100}") + decimals
}

/** "1234567.5" as "12,34,567.5": Indian grouping, with whatever follows the point left as typed. */
fun groupIndian(number: String): String {
    val whole = number.substringBefore('.')
    val rest = number.drop(whole.length)
    if (whole.length <= 3) return number
    val lakhs = whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    return "$lakhs,${whole.takeLast(3)}$rest"
}

/** Paise as a plain number for editing and CSV: 125050 -> "1250.5". */
fun plainMoney(paise: Long): String =
    BigDecimal.valueOf(paise, 2).stripTrailingZeros().toPlainString()

/** "1,250.5" -> 125050 paise. Null when empty, negative, too large or more than two decimals. */
fun parseMoney(text: String): Long? =
    text
        .trim()
        .replace(",", "")
        .toBigDecimalOrNull()
        ?.takeIf { it.stripTrailingZeros().scale() <= 2 }
        ?.toPaise()

private fun BigDecimal.toPaise(): Long? = takeIf {
    signum() >= 0 && this <= MaxRupees
}
    ?.setScale(2, RoundingMode.HALF_UP)
    ?.movePointRight(2)
    ?.toLong()

/** The calculator's operators, as the amount box shows them. */
const val CALC_OPS = "+−×÷"

/** The most characters a sum can have. */
private const val CALC_LENGTH = 40

/**
 * An amount that may be a sum, like "50+30×2", in paise: × and ÷ before + and −, rounded to the
 * paisa. "18%" is 0.18, so "5000×18%" is 900. A trailing operator is ignored while typing. Null
 * when it isn't a valid amount.
 */
fun calcMoney(text: String): Long? {
    val sum = text.replace(",", "").trim().trimEnd { it in CALC_OPS }
    if (sum.none { it in CALC_OPS || it == '%' }) return parseMoney(sum)
    val ops = sum.filter { it in CALC_OPS }
    val numbers = sum.split(*CALC_OPS.toCharArray()).map { calcNumber(it) ?: return null }
    // × and ÷ fold into the term before them; + and − start a new one.
    val terms = mutableListOf(numbers[0])
    ops.toList().zip(numbers.drop(1)).forEach { (op, n) ->
        when (op) {
            '×' -> terms += terms.removeAt(terms.lastIndex) * n
            '÷' -> {
                if (n.signum() == 0) return null
                terms += terms.removeAt(terms.lastIndex).divide(n, 10, RoundingMode.HALF_UP)
            }
            '−' -> terms += -n
            else -> terms += n
        }
    }
    return terms.reduce(BigDecimal::add).toPaise()
}

private fun calcNumber(s: String): BigDecimal? =
    if (s.endsWith('%')) s.dropLast(1).toBigDecimalOrNull()?.movePointLeft(2)
    else s.toBigDecimalOrNull()

/**
 * One calculator key pressed on [expr]: a digit, "00", ".", "%", an operator, "⌫", "C" or "=".
 * Keeps each number to 2 decimals, never starts with an operator, and swaps a trailing operator for
 * a new one. "=" replaces the sum with its result.
 */
fun calcKey(expr: String, key: String): String {
    val last = expr.takeLastWhile { it !in CALC_OPS }
    return when {
        key == "C" -> ""
        key == "⌫" -> expr.dropLast(1)
        key == "=" -> calcMoney(expr)?.let(::plainMoney) ?: expr
        key in CALC_OPS -> if (expr.isEmpty()) expr else expr.trimEnd { it in CALC_OPS } + key
        key == "%" -> if (last.isEmpty() || last.endsWith('%')) expr else "$expr%"
        last.endsWith('%') -> expr
        key == "." -> if ('.' in last) expr else expr + if (last.isEmpty()) "0." else "."
        expr.length >= CALC_LENGTH -> expr
        '.' in last && last.substringAfter('.').length + key.length > 2 -> expr
        last == "0" -> expr.dropLast(1) + key.trimStart('0').ifEmpty { "0" }
        last.isEmpty() && key == "00" -> expr + "0"
        else -> expr + key
    }
}
