package dev.adityaongit.expenses.ui.entry

import dev.adityaongit.expenses.data.Account
import dev.adityaongit.expenses.data.AccountUse
import dev.adityaongit.expenses.data.BookSettings
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Every
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.QuickPick
import dev.adityaongit.expenses.data.calcMoney
import dev.adityaongit.expenses.data.clock
import dev.adityaongit.expenses.data.plainMoney
import dev.adityaongit.expenses.ui.kit.today
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

// What the entry form knows, with no Android in it: covered by EntryDraftTest.

/** The form's three tabs. Udhaar is money out that is not paid yet, so it has none of its own. */
enum class Direction {
    Out,
    In,
    Transfer,
}

private val Kind.direction: Direction
    get() =
        when (this) {
            Kind.OUT,
            Kind.CREDIT -> Direction.Out
            Kind.IN -> Direction.In
            Kind.MOVE -> Direction.Transfer
        }

/** The entry form as filled in so far. It changes by [copy], so it can be saved as one value. */
@Serializable
data class EntryDraft(
    val direction: Direction,
    val date: String,
    val time: String,
    /** As typed, so it may be a sum. */
    val amount: String = "",
    val category: String = "",
    val party: String = "",
    /** Taken and not paid yet. Counts only for money out to a party. */
    val udhaar: Boolean = false,
    val mode: PayMode? = null,
    val account: String? = null,
    /** Where a transfer goes. */
    val to: String? = null,
    val every: Every? = null,
    val note: String = "",
    val photo: String? = null,
) {
    val paise: Long
        get() = calcMoney(amount) ?: 0

    val isTransfer: Boolean
        get() = direction == Direction.Transfer

    val hasParty: Boolean
        get() = party.isNotBlank() && !isTransfer

    val kind: Kind
        get() =
            when (direction) {
                Direction.Transfer -> Kind.MOVE
                Direction.In -> Kind.IN
                Direction.Out -> if (udhaar && hasParty) Kind.CREDIT else Kind.OUT
            }

    /** Where a transfer comes from. */
    val from: String?
        get() = mode?.let { Way(it, account).pocket }

    /** Whether it can be saved. */
    val ready: Boolean
        get() = paise > 0 && (!isTransfer || from != null && to != null && from != to)

    /** Money can't go from an account to itself, so a transfer there is asked for again. */
    fun paidBy(way: Way?) =
        copy(mode = way?.mode, account = way?.account, to = to.takeIf { it != way?.pocket })

    /** Paid from a newly added account. UPI stays UPI unless the account is a card. */
    fun paidFrom(added: Account) =
        paidBy(
            Way(
                if (mode == PayMode.UPI && added.mode == PayMode.BANK) PayMode.UPI else added.mode,
                added.name,
            )
        )

    /** Fills in a category, and what was last paid for it where nothing was typed. */
    fun picked(pick: QuickPick) =
        copy(
            category = pick.name,
            amount = amount.ifBlank { if (pick.amount > 0) plainMoney(pick.amount) else "" },
            mode = mode ?: pick.mode,
        )

    /** Ready for the next one: the day, the way it was paid and the party stay. */
    fun next() = copy(amount = "", category = "", note = "", photo = null, every = null)

    /** The entry this makes in a book, or [old] brought up to date with it. */
    fun toEntry(bookId: String, partyId: String?, old: Entry? = null): Entry {
        val paid = kind != Kind.CREDIT
        return (old ?: Entry(bookId = bookId, date = date, kind = kind, amount = paise)).copy(
            date = date,
            time = time,
            kind = kind,
            partyId = partyId.takeIf { hasParty },
            item = if (isTransfer) "" else category.trim(),
            amount = paise,
            note = note.trim(),
            mode = mode.takeIf { paid },
            account = account.takeIf { paid },
            toAccount = to.takeIf { isTransfer },
            photo = photo,
            updatedAt = System.currentTimeMillis(),
        )
    }
}

/** A blank form for a [kind] of entry, now. */
fun newDraft(kind: Kind, party: String = ""): EntryDraft =
    EntryDraft(
        kind.direction,
        date = today(),
        time = "${LocalTime.now().truncatedTo(ChronoUnit.MINUTES)}",
        party = party,
        udhaar = kind == Kind.CREDIT,
    )

/** What the panel under the form asks for, in this order. */
enum class Step {
    Amount,
    Category,
    Account,
    To,
}

/** What the form asks for, given the fields that its [book] uses. */
fun EntryDraft.asks(book: BookSettings): Set<Step> =
    if (isTransfer) setOf(Step.Amount, Step.Account, Step.To)
    else
        setOfNotNull(
            Step.Amount,
            Step.Category.takeIf { book.showCategory || category.isNotBlank() },
            Step.Account.takeIf { kind != Kind.CREDIT && (book.showMode || mode != null) },
        )

/**
 * The next of [asked] after [step] that is still blank, or null when none is. A category remembers
 * how it is paid but not from which account, so [askAccount] asks for that too.
 */
fun EntryDraft.stepAfter(step: Step, asked: Set<Step>, askAccount: Boolean): Step? =
    asked
        .filter { it > step }
        .find {
            when (it) {
                Step.Amount -> false
                Step.Category -> category.isBlank()
                Step.Account ->
                    if (isTransfer) from == null
                    else mode == null || askAccount && account == null && mode != PayMode.CASH
                Step.To -> to == null
            }
        }

/** The form filled in with this entry, to edit it. */
fun Entry.toDraft(party: String, every: Every?): EntryDraft =
    EntryDraft(
        kind.direction,
        date,
        clock,
        plainMoney(amount),
        item,
        party,
        kind == Kind.CREDIT,
        mode,
        account,
        toAccount,
        every,
        note,
        photo,
    )

/** One way to pay: a plain mode, or an account and the mode it was last used with. */
data class Way(val mode: PayMode, val account: String? = null) {
    /** Where money can sit, to be moved from or to: cash or an account, not UPI in general. */
    val pocket: String?
        get() = account ?: mode.label.takeIf { mode == PayMode.CASH }
}

/**
 * The ways to pay: cash, the [saved] accounts with the most [used] first, plain modes, then
 * accounts that only messages have named.
 */
fun waysToPay(saved: List<Account>, used: List<AccountUse>): List<Way> {
    val uses = used.associateBy { it.name }
    val names = saved.map { it.name }
    return listOf(Way(PayMode.CASH)) +
        saved
            .sortedByDescending { uses[it.name]?.entries ?: 0 }
            .map { Way(uses[it.name]?.mode ?: it.mode, it.name) } +
        PayMode.entries.filter { it != PayMode.CASH }.map { Way(it) } +
        used.filter { it.name !in names }.map { Way(it.mode ?: PayMode.BANK, it.name) }
}
