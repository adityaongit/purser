package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import dev.adityaongit.expenses.ui.kit.HeroAmount
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.MoneyRow
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.dayHeading
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular
import kotlin.math.abs

/**
 * What you owe a party, in words. Positive due: you owe them. Negative: you paid them in advance.
 */
fun dueText(due: Long): String =
    when {
        due > 0 -> "You owe ${money(due)}"
        due < 0 -> "Advance ${money(-due)}"
        else -> "Settled"
    }

@Composable
fun dueColor(due: Long): Color =
    when {
        due > 0 -> Money.owe
        due < 0 -> Money.paid
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

/** What is owed to a party, and the day of the last entry with them. */
private data class PartyDue(val party: Party, val due: Long, val last: String?)

/**
 * The book's Parties tab: what you owe in all, then everyone the book deals with, most owed first.
 * A tap opens their ledger.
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
                .sortedByDescending { it.due }
        }
    val owed = rows.sumOf { it.due.coerceAtLeast(0) }
    val advance = -rows.sumOf { it.due.coerceAtMost(0) }
    LazyColumn(Modifier.fillMaxSize(), state, listPadding(pad)) {
        item(key = "title") { LargeTitle("Parties") }
        if (parties.isEmpty())
            item(key = "empty") {
                EmptyState(
                    PhosphorIcons.Bold.UsersThree,
                    "No parties yet",
                    "A party is a shop, contractor or worker you take things from on udhaar and pay later.",
                )
            }
        else
            item(key = "hero") {
                Column(Modifier.padding(bottom = 12.dp)) {
                    HeroAmount(
                        "You owe in all",
                        owed,
                        if (owed > 0) Money.owe else MaterialTheme.colorScheme.onSurface,
                    )
                    if (advance > 0)
                        Text(
                            "${money(advance)} paid in advance",
                            style = MaterialTheme.typography.bodyLarge.merge(Tabular),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        due < 0 -> "Advance"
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
