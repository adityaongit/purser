package dev.adityaongit.expenses.data

import java.time.YearMonth

// Totals for the book's cards, charts and reports. Pure like Ledger.kt: covered by ReportsTest.

fun List<Entry>.total(kind: Kind): Long = sumOf { if (it.kind == kind) it.amount else 0 }

private fun <K> List<Entry>.totalBy(key: (Entry) -> K): Map<K, Long> =
    groupingBy(key).fold(0L) { sum, e -> sum + e.amount }

/**
 * Where a book stands. [net] is the cash balance. [owed] is udhaar still to pay, summed per party;
 * an advance to one party never cancels what you owe another.
 *
 * The book's [cost] is cash out plus what is still owed. A payment that settles udhaar is counted
 * once: as cash out, while the udhaar it settles leaves [owed].
 *
 * With a budget that starts again each month, [month] is this month's spending and only that counts
 * against it.
 */
data class BookSummary(
    val cashIn: Long,
    val cashOut: Long,
    val owed: Long,
    val advance: Long,
    val budget: Long,
    val month: Long? = null,
) {
    val net: Long
        get() = cashIn - cashOut

    // ponytail: money received back from a party (a refund) is not taken off the cost.
    val cost: Long
        get() = month ?: (cashOut + owed)

    /** Negative when over budget. Meaningless when [budget] is 0. */
    val left: Long
        get() = budget - cost
}

fun summary(
    entries: List<Entry>,
    settings: BookSettings,
    now: YearMonth = YearMonth.now(),
): BookSummary {
    val dues = dues(entries).values
    val month = "$now"
    return BookSummary(
        cashIn = entries.total(Kind.IN),
        cashOut = entries.total(Kind.OUT),
        owed = dues.filter { it > 0 }.sum(),
        advance = -dues.filter { it < 0 }.sum(),
        budget = settings.budget,
        month =
            if (settings.budgetMonthly) spent(entries.filter { it.date.startsWith(month) })
            else null,
    )
}

/** What was spent: goods taken on udhaar and cash out, see [isSpending]. */
fun spent(entries: List<Entry>): Long = entries.sumOf { if (it.isSpending) it.amount else 0 }

/** Cash out per month, oldest first, months without any included. "2026-12" to paise. */
fun monthly(entries: List<Entry>): List<Pair<String, Long>> {
    val spent = entries.filter { it.kind == Kind.OUT }.totalBy { it.date.take(7) }
    if (spent.isEmpty()) return emptyList()
    val last = YearMonth.parse(spent.keys.max())
    return generateSequence(YearMonth.parse(spent.keys.min())) { it.plusMonths(1) }
        .takeWhile { it <= last }
        .map { "$it" to (spent["$it"] ?: 0L) }
        .toList()
}

/** The category to show and group by. */
val Entry.category: String
    get() = item.ifBlank { "Other" }

/** Spending per category, largest first. Entries without one count as "Other". */
fun categories(entries: List<Entry>): List<Pair<String, Long>> =
    entries
        .filter { it.isSpending }
        .totalBy { it.category }
        .toList()
        .sortedByDescending { it.second }

/**
 * Spending per category with its budget (0 when none). Budgeted categories with nothing spent yet
 * are included.
 */
data class CategorySpend(val name: String, val spent: Long, val budget: Long) {
    val over: Long
        get() = if (budget > 0) (spent - budget).coerceAtLeast(0) else 0
}

fun categorySpends(entries: List<Entry>, budgets: Map<String, Long>): List<CategorySpend> {
    val spent =
        categories(entries).map { (name, sum) -> CategorySpend(name, sum, budgets[name] ?: 0) }
    val names = spent.map { it.name }.toSet()
    val unspent = budgets.filter { (name, budget) -> budget > 0 && name !in names }
    return spent + unspent.map { (name, budget) -> CategorySpend(name, 0, budget) }
}

/**
 * Cash out per account or card, largest first. Entries with none named go under their payment mode.
 */
fun accountSpends(entries: List<Entry>): List<Pair<String, Long>> =
    entries
        .filter { it.kind == Kind.OUT }
        .totalBy { it.account ?: it.modeName }
        .toList()
        .sortedByDescending { it.second }

private val Entry.modeName: String
    get() = mode?.label ?: "Not noted"

/**
 * One line of a summary report: money in and out for a day, party, category or mode. [balance] only
 * for days and parties.
 */
data class SummaryRow(
    val label: String,
    val cashIn: Long,
    val cashOut: Long,
    val balance: Long? = null,
) {
    val net: Long
        get() = cashIn - cashOut
}

private fun summarise(entries: List<Entry>, key: (Entry) -> String): List<SummaryRow> =
    entries
        .filter { it.kind == Kind.IN || it.kind == Kind.OUT }
        .groupBy(key)
        .map { (label, own) -> SummaryRow(label, own.total(Kind.IN), own.total(Kind.OUT)) }

/**
 * Per day, oldest first, with the book's balance at the end of each day: that counts [all] of its
 * entries, also those left out of the report.
 */
fun dayWise(entries: List<Entry>, all: List<Entry> = entries): List<SummaryRow> {
    var balance = 0L
    val balances =
        all.groupBy { it.date }
            .toSortedMap()
            .mapValues { (_, own) ->
                balance += own.sumOf { it.cash }
                balance
            }
    return summarise(entries) { it.date }
        .sortedBy { it.label }
        .map { it.copy(balance = balances[it.label]) }
}

/**
 * Per party, in the order of what you owe them, which counts [all] of the book's entries. Entries
 * without a party are left out.
 */
fun partyWise(
    entries: List<Entry>,
    parties: List<Party>,
    all: List<Entry> = entries,
): List<SummaryRow> {
    val byParty = entries.groupBy { it.partyId }
    val dues = dues(all)
    return parties
        .mapNotNull { p ->
            val own = byParty[p.id] ?: return@mapNotNull null
            SummaryRow(p.name, own.total(Kind.IN), own.total(Kind.OUT), dues[p.id] ?: 0)
        }
        .sortedByDescending { it.balance }
}

/** Per category, largest first. Entries without one count as "Other". */
fun categoryWise(entries: List<Entry>): List<SummaryRow> =
    summarise(entries) { it.category }.sortedByDescending { it.cashOut + it.cashIn }

/** Per payment mode. Entries without one count as "Not noted". */
fun modeWise(entries: List<Entry>): List<SummaryRow> =
    summarise(entries) { it.modeName }.sortedByDescending { it.cashOut + it.cashIn }
