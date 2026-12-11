package dev.adityaongit.expenses.data

import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.roundToLong

// Pure calculations, no Android: covered by LedgerTest.

fun workAmount(qty: Double, rate: Long): Long = (qty * rate).roundToLong()

/** WORK and EXPENSE rows of one date, plus everything spent up to and including that day. */
data class Day(val date: String, val work: List<Entry>, val expenses: List<Entry>, val runningTotal: Long) {
    val total: Long get() = (work + expenses).sumOf { it.amount }
}

/** Newest day first. */
fun days(entries: List<Entry>): List<Day> {
    var running = 0L
    return entries.filter { it.kind == Kind.WORK || it.kind == Kind.EXPENSE }
        .groupBy { it.date }
        .toSortedMap()
        .map { (date, rows) ->
            val day = Day(
                date,
                rows.filter { it.kind == Kind.WORK }.sortedBy { it.createdAt },
                rows.filter { it.kind == Kind.EXPENSE }.sortedBy { it.createdAt },
                0,
            )
            running += day.total
            day.copy(runningTotal = running)
        }
        .reversed()
}

/**
 * What you owe a party: credit (taken from them) minus debit (paid to them).
 * Positive: you owe them. Negative: you paid in advance. Zero: settled.
 */
data class Balance(val credit: Long = 0, val debit: Long = 0) {
    val due: Long get() = credit - debit
}

/** One line of a party's ledger with what you owe them after it. [dayDate] is set for a linked day's total. */
data class LedgerLine(val entry: Entry, val dueAfter: Long, val dayDate: String? = null)

/** ID prefix of the rows made from day totals when daily expenses are linked to a party. */
const val DAY_ROW = "day:"

/**
 * A party's ledger, newest first. When the project links daily expenses to this
 * party, each day's total is a credit row ("Daily expenses"); it is never stored,
 * so it always matches the day.
 */
fun ledger(partyId: String, entries: List<Entry>, settings: ProjectSettings): List<LedgerLine> {
    val own = entries.filter { it.partyId == partyId && (it.kind == Kind.CREDIT || it.kind == Kind.DEBIT) }
    val fromDays = if (settings.dailyPartyId != partyId) emptyList() else days(entries).map {
        Entry(
            id = DAY_ROW + it.date, projectId = "", date = it.date, kind = Kind.CREDIT, partyId = partyId,
            item = "Daily expenses", amount = it.total, createdAt = 0,
        )
    }
    var due = 0L
    // Oldest first. On the same date, what was taken comes before what was paid.
    return (own + fromDays)
        .sortedWith(compareBy({ it.date }, { it.kind != Kind.CREDIT }, { it.createdAt }))
        .map {
            due += if (it.kind == Kind.CREDIT) it.amount else -it.amount
            LedgerLine(it, due, if (it.id.startsWith(DAY_ROW)) it.date else null)
        }
        .reversed()
}

fun balance(lines: List<LedgerLine>): Balance = Balance(
    credit = lines.filter { it.entry.kind == Kind.CREDIT }.sumOf { it.entry.amount },
    debit = lines.filter { it.entry.kind == Kind.DEBIT }.sumOf { it.entry.amount },
)

/**
 * Totals across parties. An advance paid to one party never cancels what you owe
 * another, so [owed] and [advance] are summed separately.
 */
data class LedgerTotals(val owed: Long, val advance: Long)

fun totals(balances: List<Balance>) = LedgerTotals(
    owed = balances.filter { it.due > 0 }.sumOf { it.due },
    advance = balances.filter { it.due < 0 }.sumOf { -it.due },
)

/** ₹1,23,456 or ₹1,23,456.50, with Indian digit grouping. */
fun money(paise: Long): String {
    val rupees = (abs(paise) / 100).toString()
    val p = abs(paise) % 100
    val grouped = if (rupees.length <= 3) rupees else
        rupees.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + rupees.takeLast(3)
    return (if (paise < 0) "−" else "") + "₹" + grouped + (if (p != 0L) "." + p.toString().padStart(2, '0') else "")
}

/** "1,250.5" -> 125050 paise. Null when empty, negative or more than two decimals. */
fun parseMoney(text: String): Long? = try {
    text.trim().replace(",", "").toBigDecimalOrNull()
        ?.takeIf { it.signum() >= 0 && it.stripTrailingZeros().scale() <= 2 }
        ?.movePointRight(2)?.longValueExact()
} catch (e: ArithmeticException) {
    null
}

/** Paise as a plain number for editing and CSV: 125050 -> "1250.5". */
fun plainMoney(paise: Long): String = BigDecimal.valueOf(paise, 2).stripTrailingZeros().toPlainString()

fun qtyText(q: Double): String = if (q % 1.0 == 0.0) q.toLong().toString() else q.toString()

val Kind.label: String
    get() = when (this) {
        Kind.WORK -> "Work"
        Kind.EXPENSE -> "Expense"
        Kind.CREDIT -> "Credit (taken)"
        Kind.DEBIT -> "Debit (paid)"
    }

/** Every stored entry of a project, one row each. Opens in Sheets and Excel. */
fun csv(entries: List<Entry>, parties: List<Party>): String {
    val names = parties.associate { it.id to it.name }
    val rows = listOf(listOf("Date", "Type", "Party", "Item", "Qty", "Rate", "Amount", "Note")) +
        entries.sortedWith(compareBy({ it.date }, { it.createdAt })).map {
            listOf(
                it.date, it.kind.label, names[it.partyId].orEmpty(), it.item,
                if (it.kind == Kind.WORK) qtyText(it.qty) else "",
                if (it.kind == Kind.WORK) plainMoney(it.rate) else "",
                plainMoney(it.amount), it.note,
            )
        }
    return rows.joinToString("\r\n", postfix = "\r\n") { row -> row.joinToString(",") { csvCell(it) } }
}

/** Quotes when needed, and keeps text starting with = + - @ from running as a formula. */
fun csvCell(value: String): String {
    val v = if (value.firstOrNull()?.let { it in "=+-@" } == true && value.toBigDecimalOrNull() == null) "'$value" else value
    return if (v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
}
