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
import dev.adityaongit.expenses.data.isUdhaar
import dev.adityaongit.expenses.data.newId
import dev.adityaongit.expenses.data.plainMoney
import dev.adityaongit.expenses.ui.kit.today
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

// What the entry form knows, with no Android in it: covered by EntryDraftTest.

/** The form's three tabs. Udhaar is money in or out that is still to be paid, so it has none. */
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
            Kind.IN,
            Kind.LENT -> Direction.In
            Kind.MOVE -> Direction.Transfer
        }

/**
 * A part split off a payment: for a person, who then owes it to you, or for another category.
 * [amount] is as typed.
 */
@Serializable
data class Part(val party: String = "", val category: String = "", val amount: String = "") {
    val paise: Long
        get() = calcMoney(amount) ?: 0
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
    /** Taken or given, and not paid yet. Counts only with a party. */
    val udhaar: Boolean = false,
    val mode: PayMode? = null,
    val account: String? = null,
    /** Where a transfer goes. */
    val to: String? = null,
    val every: Every? = null,
    val note: String = "",
    val photo: String? = null,
    /** What others share of it, see [split]. */
    val parts: List<Part> = emptyList(),
) {
    /** The whole amount, before it is split. */
    val paise: Long
        get() = calcMoney(amount) ?: 0

    /** Only money that has gone out can be split, and not while it repeats. */
    val canSplit: Boolean
        get() = kind == Kind.OUT && every == null

    val split: List<Part>
        get() = if (canSplit) parts else emptyList()

    /** What is left for the entry itself when the parts are taken off. */
    val share: Long
        get() = paise - split.sumOf { it.paise }

    val isTransfer: Boolean
        get() = direction == Direction.Transfer

    val hasParty: Boolean
        get() = party.isNotBlank() && !isTransfer

    val kind: Kind
        get() =
            when (direction) {
                Direction.Transfer -> Kind.MOVE
                Direction.In -> if (udhaar && hasParty) Kind.LENT else Kind.IN
                Direction.Out -> if (udhaar && hasParty) Kind.CREDIT else Kind.OUT
            }

    /** Where a transfer comes from. */
    val from: String?
        get() = mode?.let { Way(it, account).pocket }

    /** Whether it can be saved. */
    val ready: Boolean
        get() =
            share > 0 &&
                split.all { it.paise > 0 } &&
                (!isTransfer || from != null && to != null && from != to)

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
    fun next() =
        copy(
            amount = "",
            category = "",
            note = "",
            photo = null,
            every = null,
            parts = emptyList(),
        )

    /** The entry this makes in a book, or [old] brought up to date with it, without its parts. */
    fun toEntry(bookId: String, partyId: String?, old: Entry? = null): Entry {
        val paid = !kind.isUdhaar
        return (old ?: Entry(bookId = bookId, date = date, kind = kind, amount = share)).copy(
            date = date,
            time = time,
            kind = kind,
            partyId = partyId.takeIf { hasParty },
            item = if (isTransfer) "" else category.trim(),
            amount = share,
            note = note.trim(),
            mode = mode.takeIf { paid },
            account = account.takeIf { paid },
            toAccount = to.takeIf { isTransfer },
            photo = photo,
            updatedAt = System.currentTimeMillis(),
            splitId = old?.splitId ?: if (split.isEmpty()) null else newId(),
        )
    }

    /**
     * An entry for each part split off [main]. A person's has no category, as it is their spending
     * and not yours; [partyId] finds them by name.
     */
    fun partEntries(main: Entry, partyId: (String) -> String?): List<Entry> = split.map { part ->
        main.copy(
            id = newId(),
            partyId = if (part.party.isBlank()) main.partyId else partyId(part.party),
            item = part.category.trim(),
            amount = part.paise,
            repeatId = null,
        )
    }
}

/** [total] shared by [people], to the paisa. What does not divide is left with the first. */
fun equalShare(total: Long, people: Int): Long = total / people

/** A blank form for a [kind] of entry, now. */
fun newDraft(kind: Kind, party: String = ""): EntryDraft =
    EntryDraft(
        kind.direction,
        date = today(),
        time = "${LocalTime.now().truncatedTo(ChronoUnit.MINUTES)}",
        party = party,
        udhaar = kind.isUdhaar,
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
            Step.Account.takeIf { !kind.isUdhaar && (book.showMode || mode != null) },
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
        kind.isUdhaar,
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
