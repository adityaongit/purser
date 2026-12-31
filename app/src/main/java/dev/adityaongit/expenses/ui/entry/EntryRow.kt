package dev.adityaongit.expenses.ui.entry

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.ArrowDownLeft
import com.adamglin.phosphoricons.bold.ArrowUpRight
import com.adamglin.phosphoricons.bold.ArrowsLeftRight
import com.adamglin.phosphoricons.bold.Check
import com.adamglin.phosphoricons.bold.Money
import com.adamglin.phosphoricons.bold.Paperclip
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.cash
import dev.adityaongit.expenses.data.clock
import dev.adityaongit.expenses.data.isUdhaar
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.total
import dev.adityaongit.expenses.ui.category.CategoryDisc
import dev.adityaongit.expenses.ui.kit.Avatar
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.Hold
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.Stat
import dev.adityaongit.expenses.ui.kit.bankLogo
import dev.adityaongit.expenses.ui.kit.clockLabel
import dev.adityaongit.expenses.ui.kit.dayHeading
import dev.adityaongit.expenses.ui.kit.shopLogo
import dev.adityaongit.expenses.ui.kit.shortMonthLabel
import dev.adityaongit.expenses.ui.kit.thisMonth
import dev.adityaongit.expenses.ui.settings.shortAccount
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular
import kotlinx.coroutines.flow.first

/**
 * Money in comes towards you, money out goes away: the arrows Google Pay uses. With udhaar it is
 * the goods that do.
 */
val Kind.arrow: ImageVector
    get() =
        when (this) {
            Kind.OUT,
            Kind.LENT -> PhosphorIcons.Bold.ArrowUpRight
            Kind.MOVE -> PhosphorIcons.Bold.ArrowsLeftRight
            else -> PhosphorIcons.Bold.ArrowDownLeft
        }

/** Spending is the usual case, so only money in is marked, as in Google Pay. */
val Kind.sign: String
    get() = if (this == Kind.IN) "+" else ""

/** What to call an entry: who it was with, else what its note says, else its category. */
fun Entry.title(partyName: String?): String =
    partyName
        ?: toAccount?.takeIf { kind == Kind.MOVE }?.let { "To ${it.shortAccount()}" }
        ?: note
            .lineSequence()
            .first()
            .removePrefix("Paid to ")
            .removePrefix("Received from ")
            .trim()
            .ifBlank { null }
        ?: item.ifBlank { null }
        // In a party's own ledger there is no party name, so say what happened with them.
        ?: if (partyId == null) kind.label
        else
            when (kind) {
                Kind.OUT -> "You paid"
                Kind.IN -> "They paid"
                else -> kind.label
            }

/**
 * One entry in a day's group: its category's icon, who or what it was, how it was paid and when,
 * and on the right the amount with [below] under it (the balance in a book, what you owe in a
 * party's ledger). Only money in is coloured, so it stands out from a page of spending. While some
 * are picked, [picked] says whether this is one of them.
 */
@Composable
fun EntryRow(
    e: Entry,
    partyName: String?,
    below: String?,
    modifier: Modifier = Modifier,
    belowColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    book: String? = null,
    picked: Boolean? = null,
    onHold: Hold? = null,
    onClick: () -> Unit,
) {
    val title = e.title(partyName)
    val c = MaterialTheme.colorScheme
    val bank = e.account?.let(::bankLogo)
    // The bank's logo stands for the account; its number, the time and the rest are on the entry's
    // page.
    val about =
        listOfNotNull(
                e.kind.label.takeIf { e.kind.isUdhaar || e.kind == Kind.MOVE },
                (e.account?.shortAccount() ?: e.mode?.label).takeIf { bank == null },
                // Among several books, which one says more than the category its icon already
                // shows.
                book ?: e.item.takeIf { it.isNotBlank() && it != title } ?: clockLabel(e.clock),
            )
            .joinToString(" · ")
    PageRow(modifier, onClick, onHold) {
        Row(
            Modifier.background(if (picked == true) c.surfaceContainerHigh else Color.Transparent)
                .semantics { if (picked != null) selected = picked }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (picked == true)
                IconDisc(PhosphorIcons.Bold.Check, ink = c.onPrimary, disc = c.primary)
            else EntryDisc(e, partyName)
            Column(Modifier.weight(1f).padding(start = 16.dp, end = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (e.photo != null)
                        Icon(
                            PhosphorIcons.Bold.Paperclip,
                            "Bill attached",
                            Modifier.padding(start = 4.dp).size(15.dp),
                            tint = c.onSurfaceVariant,
                        )
                }
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (bank != null)
                        Image(
                            painterResource(bank),
                            e.account.substringBefore(" ··"),
                            Modifier.padding(end = 6.dp).size(14.dp),
                        )
                    Text(
                        about,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    e.kind.sign + money(e.amount),
                    Modifier.semantics {
                        contentDescription = "${e.kind.label} ${money(e.amount)}"
                    },
                    style = MaterialTheme.typography.titleMedium.merge(Tabular),
                    color =
                        when (e.kind) {
                            Kind.IN -> Money.paid
                            Kind.MOVE -> c.onSurfaceVariant
                            else -> c.onSurface
                        },
                )
                if (below != null)
                    Text(
                        below,
                        Modifier.padding(top = 1.dp),
                        style = MaterialTheme.typography.labelMedium.merge(Tabular),
                        color = belowColor,
                    )
            }
        }
    }
}

/**
 * [days] of entries, each under a heading with what it did to the cash. [picked] has the ids of
 * those chosen, while some are.
 */
fun LazyListScope.entriesByDay(
    days: Map<String, List<Entry>>,
    partyNames: Map<String, String>,
    bookNames: Map<String, String> = emptyMap(),
    picked: Set<String>? = null,
    onHold: ((Entry) -> Unit)? = null,
    onOpen: (Entry) -> Unit,
) = days.forEach { (date, entries) ->
    item(key = "d$date") {
        val net = entries.sumOf { it.cash }
        GroupHeader(
            dayHeading(date),
            if (net > 0) "+${money(net)}" else if (net < 0) money(-net) else null,
            Modifier.animateItem(),
        )
    }
    items(entries, key = { "e:${it.id}" }) { e ->
        EntryRow(
            e,
            partyNames[e.partyId],
            below = null,
            Modifier.animateItem(),
            book = bookNames[e.bookId],
            picked = picked?.contains(e.id),
            onHold = onHold?.let { hold -> Hold("Select") { hold(e) } },
        ) {
            onOpen(e)
        }
    }
}

/** The names of [books], or none when there is only one and naming it says nothing. */
fun namesOf(books: List<Book>): Map<String, String> =
    if (books.size > 1) books.associate { it.id to it.name } else emptyMap()

/** What went out and came in, for a month's [entries]. */
@Composable
fun monthStats(entries: List<Entry>): List<Stat> {
    return listOf(
        Stat(
            "Spent in ${shortMonthLabel(thisMonth())}",
            money(entries.total(Kind.OUT)),
            Kind.OUT.arrow,
            MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        Stat("Received", money(entries.total(Kind.IN)), Kind.IN.arrow, Money.paid),
    )
}

/**
 * What stands for an entry: the shop's logo, its category's icon, the letter of the [party] it was
 * with, or else an arrow for the way the money went.
 */
@Composable
fun EntryDisc(e: Entry, party: String?, size: Dp = 40.dp) {
    val title = e.title(party)
    val logo = remember(title) { shopLogo(title) }
    when {
        e.kind != Kind.MOVE && (logo != null || e.item.isNotBlank()) ->
            CategoryDisc(e.item, size, logo)
        e.kind != Kind.MOVE && party != null -> Avatar(party, size.value.toInt())
        else ->
            IconDisc(
                e.kind.arrow,
                size,
                ink = MaterialTheme.colorScheme.onSurfaceVariant,
                disc = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
    }
}
