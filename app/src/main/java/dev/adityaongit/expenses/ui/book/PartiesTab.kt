package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Money
import com.adamglin.phosphoricons.bold.UsersThree
import dev.adityaongit.expenses.PartyRoute
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.dueEffect
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.ui.kit.Avatar
import dev.adityaongit.expenses.ui.kit.EmptyState
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.MoneyRow
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.Stat
import dev.adityaongit.expenses.ui.kit.StatGrid
import dev.adityaongit.expenses.ui.kit.dayHeading
import dev.adityaongit.expenses.ui.kit.dueStats
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.theme.Money
import kotlin.math.abs

/**
 * What is owed between you and a party, in words. Positive due: you owe them. Negative: they owe
 * you.
 */
fun dueText(due: Long): String =
    when {
        due > 0 -> "You owe ${money(due)}"
        due < 0 -> "Owes you ${money(-due)}"
        else -> "Settled"
    }

@Composable
fun dueColor(due: Long): Color =
    when {
        due > 0 -> Money.owe
        due < 0 -> Money.paid
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

/** What you owe a party, and the day of the last entry with them. */
private data class PartyDue(val party: Party, val due: Long, val last: String?)

/**
 * The book's Parties tab: what is owed in all, then everyone the book deals with, the most first. A
 * tap opens their ledger.
 */
@Composable
fun PartiesTab(
    bookId: String,
    entries: List<Entry>,
    parties: List<Party>,
    state: LazyListState,
    pad: PaddingValues,
    nav: NavController,
) {
    val rows =
        remember(entries, parties) {
            val own = entries.groupBy { it.partyId }
            parties
                .map { p ->
                    val with = own[p.id].orEmpty()
                    PartyDue(p, with.sumOf { it.dueEffect }, with.maxOfOrNull { it.date })
                }
                .sortedByDescending { abs(it.due) }
        }
    val owed = rows.sumOf { it.due.coerceAtLeast(0) }
    val lent = -rows.sumOf { it.due.coerceAtMost(0) }
    LazyColumn(Modifier.fillMaxSize(), state, listPadding(pad)) {
        item(key = "title") { LargeTitle("Parties") }
        if (parties.isEmpty())
            item(key = "empty") {
                EmptyState(
                    PhosphorIcons.Bold.UsersThree,
                    "No parties yet",
                    "A party is anyone you give or take udhaar with: a shop, a worker, a friend.",
                )
            }
        else
            item(key = "sums") {
                PlainCard(Modifier.padding(top = 4.dp, bottom = 12.dp)) {
                    StatGrid(
                        dueStats(owed, lent).ifEmpty { listOf(Stat("All settled", money(0))) },
                        top = false,
                    )
                }
            }
        items(rows, key = { "p:${it.party.id}" }) { (p, due, last) ->
            PageRow(Modifier.animateItem(), onClick = { nav.navigate(PartyRoute(bookId, p.id)) }) {
                MoneyRow(
                    p.name,
                    when {
                        last == null -> "No entries yet"
                        due > 0 -> "You owe"
                        due < 0 -> "Owes you"
                        else -> dayHeading(last)
                    },
                    if (due == 0L) "Settled" else money(abs(due)),
                    dueColor(due),
                    leading = { Avatar(p.name) },
                )
            }
        }
    }
}
