package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CalendarBlank
import com.adamglin.phosphoricons.bold.FunnelSimple
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.category
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.names
import dev.adityaongit.expenses.ui.category.categoryIcon
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.kit.Gutter
import dev.adityaongit.expenses.ui.kit.Pill
import dev.adityaongit.expenses.ui.kit.Sheet
import dev.adityaongit.expenses.ui.kit.bleed
import dev.adityaongit.expenses.ui.kit.tap
import dev.adityaongit.expenses.ui.settings.icon
import dev.adityaongit.expenses.ui.settings.shortAccount
import kotlinx.serialization.Serializable

/** What narrows a list of entries, besides its [Period]; an empty set means any. */
@Serializable
data class EntryFilter(
    val kind: Kind? = null,
    val parties: Set<String> = emptySet(),
    val categories: Set<String> = emptySet(),
    val modes: Set<PayMode> = emptySet(),
    val accounts: Set<String> = emptySet(),
) {
    fun has(e: Entry): Boolean =
        (kind == null || e.kind == kind) &&
            (parties.isEmpty() || e.partyId in parties) &&
            (categories.isEmpty() || e.category in categories) &&
            (modes.isEmpty() || e.mode in modes) &&
            (accounts.isEmpty() || e.account in accounts || e.toAccount in accounts)

    /** Each part that is on, in words, with the filter as it is without that part. */
    fun parts(partyNames: Map<String, String>): List<Pair<String, EntryFilter>> =
        listOfNotNull(
            kind?.let { it.label to copy(kind = null) },
            few(parties.map { partyNames[it].orEmpty() }, "parties")
                ?.to(copy(parties = emptySet())),
            few(categories, "categories")?.to(copy(categories = emptySet())),
            few(modes.map { it.label }, "modes")?.to(copy(modes = emptySet())),
            few(accounts, "accounts")?.to(copy(accounts = emptySet())),
        )

    /** The one name, or how many there are. */
    private fun few(names: Collection<String>, many: String): String? =
        if (names.size > 1) "${names.size} $many" else names.singleOrNull()
}

/** The period and filters of a list as capsules: tap one to choose, or to clear what it has on. */
@Composable
fun FilterBar(
    entries: List<Entry>,
    parties: List<Party>,
    period: Period,
    filter: EntryFilter,
    onPeriod: (Period) -> Unit,
    onFilter: (EntryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pickingPeriod by remember { mutableStateOf(false) }
    var filtering by remember { mutableStateOf(false) }
    val parts = filter.parts(parties.names())
    LazyRow(
        modifier.bleed(),
        contentPadding = PaddingValues(horizontal = Gutter),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Pill(
                period.label,
                PhosphorIcons.Bold.CalendarBlank,
                on = !period.isAll,
                clear = !period.isAll,
            ) {
                if (period.isAll) pickingPeriod = true else onPeriod(Period())
            }
        }
        item {
            Pill(
                if (parts.isEmpty()) "Filters" else "Filters · ${parts.size}",
                PhosphorIcons.Bold.FunnelSimple,
                on = parts.isNotEmpty(),
            ) {
                filtering = true
            }
        }
        items(parts) { (label, without) ->
            Pill(label, on = true, clear = true) { onFilter(without) }
        }
    }
    if (pickingPeriod)
        PeriodSheet(period, { pickingPeriod = false }) {
            onPeriod(it)
            pickingPeriod = false
        }
    if (filtering)
        FilterSheet(filter, entries, parties, { filtering = false }) {
            onFilter(it)
            filtering = false
        }
}

/** Every filter on one page: tap what to keep, then Show. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(
    filter: EntryFilter,
    entries: List<Entry>,
    parties: List<Party>,
    onDismiss: () -> Unit,
    onApply: (EntryFilter) -> Unit,
) {
    var f by remember { mutableStateOf(filter) }
    val categories = remember(entries) { entries.map { it.category }.distinct().sorted() }
    val accounts =
        remember(entries) {
            entries.flatMap { listOfNotNull(it.account, it.toAccount) }.distinct().sorted()
        }
    Sheet(
        "Filters",
        onDismiss,
        action = {
            TextButton(onClick = { f = EntryFilter() }, enabled = f != EntryFilter()) {
                Text("Clear all")
            }
        },
    ) {
        Column(
            Modifier.weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            @Composable
            fun <T> Group(
                title: String,
                all: List<T>,
                label: (T) -> String,
                on: (T) -> Boolean,
                icon: (T) -> ImageVector? = { null },
                tap: (T) -> Unit,
            ) {
                if (all.isEmpty()) return
                Text(
                    title,
                    Modifier.padding(top = 14.dp, bottom = 2.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    all.forEach { x ->
                        Pill(
                            label(x),
                            icon(x),
                            on(x),
                            modifier = Modifier.semantics { selected = on(x) },
                        ) {
                            tap(x)
                        }
                    }
                }
            }
            Group("Type", Kind.entries, { it.label }, { f.kind == it }) {
                f = f.copy(kind = if (f.kind == it) null else it)
            }
            Group("Paid with", PayMode.entries, { it.label }, { it in f.modes }, { it.icon }) {
                f = f.copy(modes = f.modes.toggle(it))
            }
            Group("Account", accounts, { it.shortAccount() }, { it in f.accounts }) {
                f = f.copy(accounts = f.accounts.toggle(it))
            }
            Group("Category", categories, { it }, { it in f.categories }, { categoryIcon(it) }) {
                f = f.copy(categories = f.categories.toggle(it))
            }
            Group("Party", parties, { it.name }, { it.id in f.parties }) {
                f = f.copy(parties = f.parties.toggle(it.id))
            }
        }
        Row(Modifier.padding(16.dp)) { BigButton("Show entries") { onApply(f) } }
    }
}

private fun <T> Set<T>.toggle(x: T): Set<T> = if (x in this) this - x else this + x
