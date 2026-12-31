package dev.adityaongit.expenses.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

// When a repeating entry is due, and the entry it makes. Pure, covered by RepeatsTest.

/**
 * The [n]th time after the start. Counted from the start, so the 31st stays the 31st after a
 * February.
 */
private fun Every.step(start: LocalDate, n: Long): LocalDate =
    when (this) {
        Every.WEEK -> start.plusWeeks(n)
        Every.MONTH -> start.plusMonths(n)
        Every.YEAR -> start.plusYears(n)
    }

/** The first date after [after] that something begun on [start] is due again. */
fun Every.next(start: String, after: String): String {
    val s = LocalDate.parse(start)
    val a = LocalDate.parse(after)
    val unit =
        when (this) {
            Every.WEEK -> ChronoUnit.WEEKS
            Every.MONTH -> ChronoUnit.MONTHS
            Every.YEAR -> ChronoUnit.YEARS
        }
    var n = unit.between(s, a).coerceAtLeast(1)
    while (step(s, n) <= a) n++
    return step(s, n).toString()
}

/** The entry this makes on its [Repeat.next] date. */
fun Repeat.entry(): Entry =
    Entry(
        bookId = bookId,
        date = next,
        time = time,
        kind = kind,
        partyId = partyId,
        item = item,
        amount = amount,
        note = note,
        mode = mode,
        account = account,
        toAccount = toAccount,
        repeatId = id,
    )

/**
 * Whether [e] is the last entry this has made, so the coming ones take after it. An older one says
 * nothing about them: the rent was lower then.
 */
fun Repeat.follows(e: Entry): Boolean =
    every.next(start, "${LocalDate.parse(e.date).plusDays(REPEAT_SLACK)}") >= next

/** The same at another rhythm, from its next date on. */
fun Repeat.at(every: Every): Repeat =
    if (every == this.every) this else copy(every = every, start = next)

/**
 * [e] as something that comes back [every] so often: a new repeat, or [old] brought up to date with
 * it. While its rhythm is unchanged the next date is too, so one deleted on purpose stays deleted.
 */
fun repeatOf(e: Entry, every: Every, old: Repeat? = null, sameDate: Boolean = false): Repeat {
    val keep = old?.takeIf { sameDate && it.every == every }
    return Repeat(
        id = old?.id ?: newId(),
        bookId = e.bookId,
        kind = e.kind,
        partyId = e.partyId,
        item = e.item,
        amount = e.amount,
        note = e.note,
        mode = e.mode,
        account = e.account,
        toAccount = e.toAccount,
        time = e.clock,
        every = every,
        start = keep?.start ?: e.date,
        next = keep?.next ?: every.next(e.date, e.date),
        createdAt = old?.createdAt ?: System.currentTimeMillis(),
    )
}
