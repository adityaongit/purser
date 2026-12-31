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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.AddressBook
import com.adamglin.phosphoricons.bold.Handshake
import com.adamglin.phosphoricons.bold.Money
import com.adamglin.phosphoricons.bold.PencilSimple
import com.adamglin.phosphoricons.bold.WhatsappLogo
import dev.adityaongit.expenses.EntryEditRoute
import dev.adityaongit.expenses.EntryRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.partyLedger
import dev.adityaongit.expenses.data.total
import dev.adityaongit.expenses.ui.entry.EntryRow
import dev.adityaongit.expenses.ui.entry.arrow
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.kit.EmptyState
import dev.adityaongit.expenses.ui.kit.Field
import dev.adityaongit.expenses.ui.kit.FloatingBar
import dev.adityaongit.expenses.ui.kit.FormSheet
import dev.adityaongit.expenses.ui.kit.GlassButton
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.HeroAmount
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Menu
import dev.adityaongit.expenses.ui.kit.MenuItem
import dev.adityaongit.expenses.ui.kit.Pill
import dev.adityaongit.expenses.ui.kit.PillIcon
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.SheetActions
import dev.adityaongit.expenses.ui.kit.Stat
import dev.adityaongit.expenses.ui.kit.StatGrid
import dev.adityaongit.expenses.ui.kit.dayHeading
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.watch
import kotlin.math.abs

/** One party's ledger, like a passbook: every entry with them and what is owed after it. */
@Composable
fun PartyScreen(bookId: String, partyId: String, nav: NavController) {
    val app = LocalApp.current
    val book = watch(bookId, initial = null) { app.store.book(bookId) }
    val entries = watch<List<Entry>?>(bookId, initial = null) { app.store.entries(bookId) }
    val parties = watch(bookId, initial = emptyList()) { app.store.parties(bookId) }
    var editing by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<Hands?>(null) }
    val party = parties.find { it.id == partyId }
    if (book == null || party == null || entries == null) return

    val lines = remember(entries, partyId) { partyLedger(partyId, entries) }
    val d = lines.firstOrNull()?.dueAfter ?: 0L
    val own = lines.map { it.entry }

    Screen(
        party.name,
        onBack = { nav.back() },
        actions = {
            GlassButton(PhosphorIcons.Bold.PencilSimple, "Edit or delete ${party.name}") {
                editing = true
            }
        },
        bottomBar = {
            FloatingBar {
                BigButton("You got", quiet = true) { adding = Hands.Got }
                BigButton("You gave") { adding = Hands.Gave }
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
                            d < 0 -> "Owes you"
                            else -> "All settled"
                        },
                        abs(d),
                        if (d == 0L) MaterialTheme.colorScheme.onSurface else dueColor(d),
                    )
                    if (d < 0)
                        Pill("Remind on WhatsApp", PhosphorIcons.Bold.WhatsappLogo) {
                            nav.context.remind(party, -d)
                        }
                    PlainCard(Modifier.padding(top = 6.dp)) {
                        StatGrid(partyStats(own), top = false)
                    }
                }
            }
            if (lines.isEmpty())
                item(key = "empty") {
                    EmptyState(
                        PhosphorIcons.Bold.Handshake,
                        "No entries yet",
                        "Goods and money, given or taken, all go here.",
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

    adding?.let { way ->
        GiveOrTake(way, party.name, { adding = null }) {
            adding = null
            nav.navigate(EntryEditRoute(bookId, kind = it.name, partyId = partyId))
        }
    }
    if (editing)
        PartySheet(
            book,
            parties,
            party,
            entries,
            onDismiss = { editing = false },
            onSaved = { editing = false },
            onDeleted = {
                editing = false
                nav.back()
            },
        )
}

/** Which way something changed hands with a party. */
private enum class Hands {
    Got,
    Gave,
}

/** What each side has given. A pair that was never used is left out. */
private fun partyStats(own: List<Entry>): List<Stat> {
    fun pair(udhaar: Kind, paid: String, kind: Kind) =
        listOf(
                Stat(udhaar.label, money(own.total(udhaar)), udhaar.arrow),
                Stat(paid, money(own.total(kind)), kind.arrow),
            )
            .takeIf { own.any { e -> e.kind == udhaar || e.kind == kind } }
    val taken = pair(Kind.CREDIT, "You paid", Kind.OUT)
    val given = pair(Kind.LENT, "They paid", Kind.IN)
    return (taken.orEmpty() + given.orEmpty()).ifEmpty {
        listOf(Stat(Kind.CREDIT.label, money(0)), Stat(Kind.LENT.label, money(0)))
    }
}

/** Asks whether it was money or goods, which are on udhaar. */
@Composable
private fun GiveOrTake(way: Hands, party: String, onDismiss: () -> Unit, onPick: (Kind) -> Unit) {
    val got = way == Hands.Got
    Menu(true, if (got) "You got from $party" else "You gave $party", onDismiss) {
        MenuItem("Money", PhosphorIcons.Bold.Money) { onPick(if (got) Kind.IN else Kind.OUT) }
        MenuItem("Goods or work on udhaar", PhosphorIcons.Bold.Handshake) {
            onPick(if (got) Kind.CREDIT else Kind.LENT)
        }
    }
}

/** New party when [party] is null, else change or delete it. Names are unique per book. */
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
    var phone by remember { mutableStateOf(party?.phone ?: "") }
    val pickNumber = rememberNumberPicker { phone = it }
    val wrong = phone.isNotBlank() && whatsappNumber(phone) == null
    val taken = parties.any {
        it.id != party?.id && it.name.trim().equals(name.trim(), ignoreCase = true)
    }

    FormSheet(if (party == null) "Add party" else "Edit party", onDismiss) {
        Field(
            name,
            { name = it },
            "Name",
            error = if (taken) "A party with this name already exists" else null,
        )
        Field(
            phone,
            { phone = it },
            "WhatsApp number, for reminders",
            error = if (wrong) "This is not a phone number" else null,
            keyboard = KeyboardType.Phone,
        ) {
            PillIcon(PhosphorIcons.Bold.AddressBook, "Choose from contacts", onClick = pickNumber)
        }
        SheetActions(
            saveEnabled = name.isNotBlank() && !taken && !wrong,
            onSave = {
                val saved =
                    (party ?: Party(bookId = book.id, name = "")).copy(
                        name = name.trim(),
                        phone = phone.trim().ifEmpty { null },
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
