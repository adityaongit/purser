package dev.adityaongit.expenses.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Money
import com.adamglin.phosphoricons.bold.Repeat
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.Every
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Repeat
import dev.adityaongit.expenses.data.entry
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.parseMoney
import dev.adityaongit.expenses.data.plainMoney
import dev.adityaongit.expenses.ui.entry.EntryDisc
import dev.adityaongit.expenses.ui.entry.sign
import dev.adityaongit.expenses.ui.entry.title
import dev.adityaongit.expenses.ui.kit.DateDialog
import dev.adityaongit.expenses.ui.kit.EmptyState
import dev.adityaongit.expenses.ui.kit.FormSheet
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.MoneyField
import dev.adityaongit.expenses.ui.kit.MoneyRow
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.Segmented
import dev.adityaongit.expenses.ui.kit.SheetActions
import dev.adityaongit.expenses.ui.kit.dateLabel
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.shortDayLabel
import dev.adityaongit.expenses.ui.kit.tap
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular
import java.time.LocalDate

/**
 * Everything that comes back by itself, in every book, soonest first. A tap changes or stops one.
 */
@Composable
fun RepeatsScreen(nav: NavController) {
    val app = LocalApp.current
    val repeats = watch<List<Repeat>?>(initial = null) { app.store.repeats() } ?: return
    val books = watch(initial = emptyList()) { app.store.books() }
    val parties = watch(initial = emptyList()) { app.store.allParties() }
    var editing by remember { mutableStateOf<Repeat?>(null) }
    fun name(r: Repeat) = r.entry().title(parties.find { it.id == r.partyId }?.name)

    Screen("Repeating", onBack = { nav.back() }) { pad ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(pad)) {
            item(key = "title") { LargeTitle("Repeating") }
            if (repeats.isEmpty())
                item(key = "empty") {
                    EmptyState(
                        PhosphorIcons.Bold.Repeat,
                        "Nothing repeats yet",
                        "Rent, EMI, salary: open the entry, set Repeat, and it adds itself from " +
                            "then on.",
                    )
                }
            items(repeats, key = { "r:${it.id}" }) { r ->
                val book = books.find { it.id == r.bookId }?.name.takeIf { books.size > 1 }
                PageRow(Modifier.animateItem(), onClick = { editing = r }) {
                    MoneyRow(
                        name(r),
                        listOfNotNull(r.every.label, book).joinToString(" · "),
                        r.kind.sign + money(r.amount),
                        if (r.kind == Kind.IN) Money.paid else MaterialTheme.colorScheme.onSurface,
                        below = shortDayLabel(r.next),
                        leading = { EntryDisc(r.entry(), name(r)) },
                    )
                }
            }
        }
    }

    editing?.let { r -> RepeatSheet(r, name(r)) { editing = null } }
}

/** Changes how much [r] is, how often it comes and when next, or stops it. */
@Composable
private fun RepeatSheet(r: Repeat, name: String, onDone: () -> Unit) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    var amount by remember { mutableStateOf(plainMoney(r.amount)) }
    var every by remember { mutableStateOf(r.every) }
    var next by remember { mutableStateOf(r.next) }
    var picking by remember { mutableStateOf(false) }
    val paise = parseMoney(amount) ?: 0

    FormSheet(name, onDone) {
        Segmented(listOf("Week", "Month", "Year"), every.ordinal, Modifier.fillMaxWidth()) {
            every = Every.entries[it]
        }
        MoneyField(amount, { amount = it }, "Amount", error = paise == 0L)
        Row(
            Modifier.fillMaxWidth()
                .tap("Change the next date") { picking = true }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Next on", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                dateLabel(next),
                style = MaterialTheme.typography.titleMedium.merge(Tabular),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        SheetActions(
            saveEnabled = paise > 0,
            onSave = {
                // A new date or rhythm counts from the next one.
                val moved = next != r.next || every != r.every
                val start = if (moved) next else r.start
                app.write {
                    save(r.copy(amount = paise, every = every, next = next, start = start))
                    runRepeats(LocalDate.now())
                }
                onDone()
            },
            onDelete = {
                app.write { delete(r) }
                notifier.show("$name no longer repeats. Past entries stay.") {
                    app.write { save(r) }
                }
                onDone()
            },
            deleteLabel = "Stop",
        )
    }
    if (picking)
        DateDialog(next, { picking = false }) {
            next = it
            picking = false
        }
}
