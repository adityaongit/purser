package dev.adityaongit.expenses.data

import java.time.Instant
import java.time.ZoneId

// What is in each account, worked out from its entries. Pure, covered by BalancesTest.

/** The name cash goes by among the accounts. */
const val CASH = "Cash"

/** The account or cash that an entry's money came from or went into. Null when not noted. */
val Entry.pocket: String?
    get() = account ?: CASH.takeIf { mode == PayMode.CASH }

/** What an entry adds to the account called [name]: + in, − out. */
fun Entry.movement(name: String): Long {
    val own =
        when {
            pocket != name -> 0
            kind == Kind.IN -> amount
            kind == Kind.OUT || kind == Kind.MOVE -> -amount
            else -> 0
        }
    return if (kind == Kind.MOVE && toAccount == name) own + amount else own
}

/**
 * What is in the account now: the balance that was set, and every entry since. Below zero on a
 * credit card that has something to pay. Null until a balance is set.
 */
fun Account.balanceNow(entries: List<Entry>): Long? {
    val set = balance ?: return null
    val at = balanceAt ?: return set
    val minute = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val day = "${minute.toLocalDate()}"
    val clock = "${minute.toLocalTime()}".take(5)

    /** Entries know the minute only; in the same one, what was entered later came later. */
    fun Entry.isSince() =
        when {
            date != day -> date > day
            this.clock != clock -> this.clock > clock
            else -> createdAt > at
        }
    return set +
        entries.sumOf { e -> e.movement(name).let { if (it != 0L && e.isSince()) it else 0 } }
}
