package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Handshake
import com.adamglin.phosphoricons.bold.PencilSimple
import dev.adityaongit.expenses.EntryEditRoute
import dev.adityaongit.expenses.EntryRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.partyLedger
import dev.adityaongit.expenses.data.total
import dev.adityaongit.expenses.ui.entry.EntryRow
import dev.adityaongit.expenses.ui.kit.BalanceLine
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.kit.EmptyState
import dev.adityaongit.expenses.ui.kit.Field
import dev.adityaongit.expenses.ui.kit.FloatingBar
import dev.adityaongit.expenses.ui.kit.FormSheet
import dev.adityaongit.expenses.ui.kit.GlassButton
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.HeroAmount
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.SheetActions
import dev.adityaongit.expenses.ui.kit.Stat
import dev.adityaongit.expenses.ui.kit.StatGrid
import dev.adityaongit.expenses.ui.kit.dayHeading
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.watch
import kotlin.math.abs

/** One party's ledger, like a passbook: every entry with them and what you owe after it. */
@Composable
fun PartyScreen(bookId: String, partyId: String, nav: NavController) {
    val app = LocalApp.current
    val book = watch(bookId, initial = null) { app.store.book(bookId) }
    val entries = watch<List<Entry>?>(bookId, initial = null) { app.store.entries(bookId) }
    val parties = watch(bookId, initial = emptyList()) { app.store.parties(bookId) }
    var renaming by remember { mutableStateOf(false) }
    val party = parties.find { it.id == partyId }
    if (book == null || party == null || entries == null) return

    val lines = remember(entries, partyId) { partyLedger(partyId, entries) }
    val d = lines.firstOrNull()?.dueAfter ?: 0L
    val own = lines.map { it.entry }

    Screen(
        party.name,
        onBack = { nav.back() },
        actions = {
            GlassButton(PhosphorIcons.Bold.PencilSimple, "Rename or delete ${party.name}") {
                renaming = true
            }
        },
        bottomBar = {
            FloatingBar {
                BigButton("Took udhaar", quiet = true) {
                    nav.navigate(EntryEditRoute(bookId, kind = Kind.CREDIT.name, partyId = partyId))
                }
                BigButton("Paid") {
                    nav.navigate(EntryEditRoute(bookId, kind = Kind.OUT.name, partyId = partyId))
                }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(pad)) {
            item(key = "hero") {
                Column {
                    LargeTitle(party.name)
                    HeroAmount(
                        when {
                            d > 0 -> "You owe"
                            d < 0 -> "Paid in advance"
                            else -> "All settled"
                        },
                        abs(d),
                        if (d == 0L) MaterialTheme.colorScheme.onSurface else dueColor(d),
                    )
                    PlainCard(Modifier.padding(top = 6.dp)) {
                        StatGrid(
                            listOf(
                                Stat("Udhaar", money(own.total(Kind.CREDIT))),
                                Stat("Paid", money(own.total(Kind.OUT))),
                            ),
                            top = false,
                        )
                        if (own.total(Kind.IN) > 0)
                            BalanceLine("Received", money(own.total(Kind.IN)))
                    }
                }
            }
            if (lines.isEmpty())
                item(key = "empty") {
                    EmptyState(
                        PhosphorIcons.Bold.Handshake,
                        "No entries yet",
                        "Add udhaar when you take goods, and Paid when you pay.",
                    )
                }
            lines
                .groupBy { it.entry.date }
                .forEach { (date, list) ->
                    item(key = "d$date") {
                        GroupHeader(dayHeading(date), modifier = Modifier.animateItem())
                    }
                    items(list, key = { "e:${it.entry.id}" }) { line ->
                        EntryRow(
                            line.entry,
                            null,
                            below = dueText(line.dueAfter),
                            modifier = Modifier.animateItem(),
                            belowColor = dueColor(line.dueAfter),
                        ) {
                            nav.navigate(EntryRoute(bookId, line.entry.id))
                        }
                    }
                }
        }
    }

    if (renaming)
        PartySheet(
            book,
            parties,
            party,
            entries,
            onDismiss = { renaming = false },
            onSaved = { renaming = false },
            onDeleted = {
                renaming = false
                nav.back()
            },
        )
}

/** New party when [party] is null, else rename or delete it. Names are unique per book. */
@Composable
fun PartySheet(
    book: Book,
    parties: List<Party>,
    party: Party?,
    entries: List<Entry>,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
    onDeleted: () -> Unit = {},
) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val repeats = watch(initial = emptyList()) { app.store.repeats() }
    var name by remember { mutableStateOf(party?.name ?: "") }
    val taken = parties.any {
        it.id != party?.id && it.name.trim().equals(name.trim(), ignoreCase = true)
    }

    FormSheet(if (party == null) "Add party" else "Rename party", onDismiss) {
        Field(
            name,
            { name = it },
            "Name",
            error = if (taken) "A party with this name already exists" else null,
        )
        if (party == null) Hint("Then add what you take and pay.")
        SheetActions(
            saveEnabled = name.isNotBlank() && !taken,
            onSave = {
                val saved =
                    (party ?: Party(bookId = book.id, name = "")).copy(
                        name = name.trim(),
                        updatedAt = System.currentTimeMillis(),
                    )
                app.write { save(saved) }
                onSaved(saved.id)
            },
            onDelete =
                party?.let { p ->
                    {
                        val own = entries.filter { it.partyId == p.id }
                        val repeating = repeats.filter { it.partyId == p.id }
                        app.write { delete(p) }
                        notifier.show("Deleted ${p.name} and ${entriesLabel(own.size)}") {
                            app.write { restore(p, own, repeating) }
                        }
                        onDeleted()
                    }
                },
        )
    }
}
