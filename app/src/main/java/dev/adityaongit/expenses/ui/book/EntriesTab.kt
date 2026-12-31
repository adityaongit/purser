package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.MagnifyingGlass
import com.adamglin.phosphoricons.bold.Receipt
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.BookSummary
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.cash
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.matches
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.names
import dev.adityaongit.expenses.data.summary
import dev.adityaongit.expenses.ui.entry.arrow
import dev.adityaongit.expenses.ui.entry.entriesByDay
import dev.adityaongit.expenses.ui.kit.BalanceCard
import dev.adityaongit.expenses.ui.kit.BalanceLine
import dev.adityaongit.expenses.ui.kit.BookIcon
import dev.adityaongit.expenses.ui.kit.EmptyState
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.Stat
import dev.adityaongit.expenses.ui.kit.dueStats
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular

/**
 * The book's Entries tab: the balance, the filters and the [shown] entries by day. While searching,
 * [query] is what is typed and the balance gives way to the results. While entries are being
 * chosen, [picked] has their ids.
 */
@Composable
fun EntriesTab(
    book: Book,
    entries: List<Entry>,
    shown: List<Entry>,
    parties: List<Party>,
    picked: Set<String>?,
    query: String?,
    period: Period,
    filter: EntryFilter,
    state: LazyListState,
    pad: PaddingValues,
    onPeriod: (Period) -> Unit,
    onFilter: (EntryFilter) -> Unit,
    onOwed: () -> Unit,
    onBudget: () -> Unit,
    onHold: (Entry) -> Unit,
    onOpen: (Entry) -> Unit,
) {
    val names = remember(parties) { parties.names() }
    val days = remember(shown) { shown.groupBy { it.date } }
    val narrowed = !query.isNullOrBlank() || !period.isAll || filter != EntryFilter()
    LazyColumn(Modifier.fillMaxSize(), state, listPadding(pad)) {
        if (query == null) {
            item(key = "title") { LargeTitle(book.name) }
            item(key = "balance") {
                // With only a date range on, the book carries in what it held before it.
                val first = period.start.takeIf { filter == EntryFilter() }
                val opening =
                    remember(entries, first) {
                        first?.let { day -> entries.sumOf { if (it.date < day) it.cash else 0 } }
                    }
                val sum = remember(shown, book.settings) { summary(shown, book.settings) }
                BookBalance(book, sum, opening, narrowed, onOwed, onBudget)
            }
        }
        item(key = "filters") {
            FilterBar(
                entries,
                parties,
                period,
                filter,
                onPeriod,
                onFilter,
                Modifier.padding(top = if (query == null) 14.dp else 0.dp),
            )
        }
        if (narrowed && shown.isNotEmpty())
            item(key = "count") {
                Text(
                    "${shown.size} of ${entriesLabel(entries.size)}",
                    Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodyMedium.merge(Tabular),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        if (shown.isEmpty())
            item(key = "empty") {
                if (narrowed)
                    EmptyState(
                        PhosphorIcons.Bold.MagnifyingGlass,
                        "Nothing found",
                        "Try fewer words or clear a filter.",
                    )
                else
                    EmptyState(
                        PhosphorIcons.Bold.Receipt,
                        "No entries yet",
                        "Money you spend is Cash Out. Money you get is Cash In.",
                    )
            }
        entriesByDay(days, names, picked = picked, onHold = onHold, onOpen = onOpen)
    }
}

/** The [entries] that a search, a period and a filter leave. */
fun narrowed(
    entries: List<Entry>,
    names: Map<String, String>,
    query: String,
    period: Period,
    filter: EntryFilter,
): List<Entry> = entries.filter {
    period.has(it.date) && filter.has(it) && it.matches(query, names[it.partyId])
}

/**
 * What is left of [sum], and what made it. For the whole book, not [narrowed] to some entries, what
 * is owed and the budget open their pages.
 */
@Composable
private fun BookBalance(
    book: Book,
    sum: BookSummary,
    opening: Long?,
    narrowed: Boolean,
    onOwed: () -> Unit,
    onBudget: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    BalanceCard(
        "Balance",
        (opening ?: 0) + sum.net,
        listOf(
            Stat("In", money(sum.cashIn), Kind.IN.arrow, Money.paid),
            Stat("Out", money(sum.cashOut), Kind.OUT.arrow, c.onSurfaceVariant),
        ) + if (narrowed) emptyList() else dueStats(sum.owed, sum.lent, onOwed),
        opening?.let { "${money(it)} brought forward" },
        mark = { BookIcon(book) },
    ) {
        if (!narrowed && sum.budget > 0)
            BalanceLine(
                sum.budgetTitle,
                sum.budgetLeft,
                "Change the budget",
                if (sum.left < 0) Money.owe else c.onSurface,
                onBudget,
            ) {
                BudgetBar(sum.cost, sum.budget)
            }
    }
}
