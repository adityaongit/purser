package dev.adityaongit.expenses.data

import java.time.LocalDate
import java.time.LocalTime
import java.util.TimeZone

// The rules of a book, with no Android in them: covered by LedgerTest.

val Kind.label: String
    get() =
        when (this) {
            Kind.IN -> "Cash In"
            Kind.OUT -> "Cash Out"
            Kind.CREDIT -> "Udhaar taken"
            Kind.LENT -> "Udhaar given"
            Kind.MOVE -> "Transfer"
        }

/** Goods or work changed hands and money did not. */
val Kind.isUdhaar: Boolean
    get() = this == Kind.CREDIT || this == Kind.LENT

/** "1 entry", "5 entries". */
fun plural(n: Int, one: String, many: String = one + "s"): String =
    "$n ${if (n == 1) one else many}"

fun entriesLabel(n: Int): String = plural(n, "entry", "entries")

/**
 * The same thing as the other side sees it, for copying an entry as its opposite. A transfer has
 * none.
 */
fun Kind.opposite(): Kind? =
    when (this) {
        Kind.IN -> Kind.OUT
        Kind.OUT -> Kind.IN
        Kind.CREDIT -> Kind.LENT
        Kind.LENT -> Kind.CREDIT
        Kind.MOVE -> null
    }

/** The years an entry can be in. A date from a file outside them is a mistake, or meant to harm. */
val Years = 1900..2100

/** Whether [date] is a day as entries hold it, "2026-12-31". */
fun isDay(date: String): Boolean = runCatching {
    LocalDate.parse(date).year in Years
}
    .getOrDefault(false)

private const val DAY_SECONDS = 86_400L

/** "HH:mm" the money moved: the time set on the entry, else when it was entered. */
val Entry.clock: String
    get() =
        time
            ?: LocalTime.ofSecondOfDay(
                    Math.floorMod(
                        (createdAt + TimeZone.getDefault().getOffset(createdAt)) / 1000,
                        DAY_SECONDS,
                    )
                )
                .toString()
                .take(5)

/**
 * What an entry does to the book's cash: + in, − out. Udhaar moves no cash, and a transfer only
 * moves it from one pocket to another.
 */
val Entry.cash: Long
    get() =
        when (kind) {
            Kind.IN -> amount
            Kind.OUT -> -amount
            Kind.CREDIT,
            Kind.LENT,
            Kind.MOVE -> 0
        }

/**
 * What an entry adds to what you owe its party. What they gave you, goods or money, adds to it;
 * what you gave them lowers it. Zero without a party.
 */
val Entry.dueEffect: Long
    get() =
        if (partyId == null) 0
        else
            when (kind) {
                Kind.CREDIT,
                Kind.IN -> amount
                Kind.LENT,
                Kind.OUT -> -amount
                Kind.MOVE -> 0
            }

/**
 * Spending happens when goods are taken or money is spent: udhaar, and cash out. A payment to a
 * party with no category settles udhaar already counted, so it is left out.
 */
// ponytail: a settlement given the same category as its udhaar counts twice; payments start
// uncategorised.
val Entry.isSpending: Boolean
    get() = kind == Kind.CREDIT || (kind == Kind.OUT && (partyId == null || item.isNotBlank()))

/** Oldest first: by date, then time, then the order entries were made. */
fun List<Entry>.chronological(): List<Entry> = map {
    it to it.clock
}
    .sortedWith(compareBy({ it.first.date }, { it.second }, { it.first.createdAt }))
    .map { it.first }

/** An entry with the book's cash balance after it. */
data class Line(val entry: Entry, val balance: Long)

/**
 * Every entry, newest first, each with the balance after it. Filter after this, so balances stay
 * the book's.
 */
fun lines(entries: List<Entry>): List<Line> {
    var balance = 0L
    return entries
        .chronological()
        .map {
            balance += it.cash
            Line(it, balance)
        }
        .asReversed()
}

/** Party names by id, as entries refer to them. */
fun List<Party>.names(): Map<String, String> = associate { it.id to it.name }

/** One line of a party's ledger with what you owe them after it. */
data class PartyLine(val entry: Entry, val dueAfter: Long)

/**
 * A party's ledger, newest first. Positive due: you owe them. Negative: they owe you. On the same
 * date, udhaar comes before what was paid for it.
 */
fun partyLedger(partyId: String, entries: List<Entry>): List<PartyLine> {
    var due = 0L
    return entries
        .filter { it.partyId == partyId }
        .chronological()
        .sortedWith(compareBy({ it.date }, { !it.kind.isUdhaar }))
        .map {
            due += it.dueEffect
            PartyLine(it, due)
        }
        .asReversed()
}

/**
 * What you owe each party, by its id; below zero, they owe you. Parties with no entries are not in
 * it.
 */
fun dues(entries: List<Entry>): Map<String, Long> =
    entries
        .filter { it.partyId != null }
        .groupingBy { it.partyId!! }
        .fold(0L) { due, e -> due + e.dueEffect }

/**
 * A category as a quick pick: what was last entered for it, and how, so the same again is one tap.
 */
data class QuickPick(
    val name: String,
    val amount: Long = 0,
    val mode: PayMode? = null,
    val kind: Kind = Kind.OUT,
)

/**
 * The book's categories, most used first (ties keep the book's order), each with its last amount
 * and mode.
 */
fun quickPicks(categories: List<String>, entries: List<Entry>): List<QuickPick> {
    val used = entries.groupBy { it.item }
    return categories
        .sortedByDescending { used[it]?.size ?: 0 }
        .map { name ->
            val last = used[name]?.chronological()?.last() ?: return@map QuickPick(name)
            QuickPick(name, last.amount, last.mode, last.kind)
        }
}

/** Adds [name] as a category unless it is blank or already there (any case). */
fun BookSettings.withCategory(name: String): BookSettings {
    val n = name.trim()
    return if (n.isEmpty() || categories.any { it.equals(n, ignoreCase = true) }) this
    else copy(categories = categories + n)
}

/**
 * Every word of [query] appears in the entry: category, note, party, mode, type or amount ("1,250",
 * "₹1250").
 */
fun Entry.matches(query: String, partyName: String?): Boolean {
    val words =
        query
            .lowercase()
            .split(' ')
            .map { it.replace(",", "").removePrefix("₹") }
            .filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val text =
        listOf(
                item,
                note,
                partyName,
                mode?.label,
                account,
                toAccount,
                kind.label,
                plainMoney(amount),
            )
            .joinToString(" ") { it.orEmpty() }
            .lowercase()
    return words.all { it in text }
}
