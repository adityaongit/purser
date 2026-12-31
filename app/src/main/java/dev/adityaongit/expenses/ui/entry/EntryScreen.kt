package dev.adityaongit.expenses.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.DotsThree
import com.adamglin.phosphoricons.bold.Export
import com.adamglin.phosphoricons.bold.PencilSimple
import dev.adityaongit.expenses.EntryEditRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.clock
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.names
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.kit.FloatingBar
import dev.adityaongit.expenses.ui.kit.GlassPill
import dev.adityaongit.expenses.ui.kit.PillIcon
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.clockLabel
import dev.adityaongit.expenses.ui.kit.dayLabel
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.share
import dev.adityaongit.expenses.ui.kit.stamp
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** How long after it was made a change to an entry counts as an edit. */
private const val EDIT_MILLIS = 60_000L

/** One entry on its own page: what is known about it, the message it was read from, and actions. */
@Composable
fun EntryScreen(bookId: String, entryId: String, nav: NavController) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val books = watch<List<Book>?>(initial = null) { app.store.books() }
    val parties = watch<List<Party>?>(bookId, initial = null) { app.store.parties(bookId) }
    // A list, so that not read yet and deleted are not the same.
    val found =
        watch<List<Entry?>?>(entryId, initial = null) { app.store.entry(entryId).map(::listOf) }
    val repeats = watch(initial = emptyList()) { app.store.repeats() }
    val messages = watch(entryId, initial = emptyList()) { app.store.capturesOf(entryId) }
    val splitId = found?.single()?.splitId
    val parts =
        watch(splitId, initial = emptyList()) {
            splitId?.let(app.store::partsOf) ?: flowOf(emptyList())
        }
    var acting by remember { mutableStateOf(false) }
    if (books == null || parties == null || found == null) return
    val book = books.find { it.id == bookId }
    val entry = found.single()?.takeIf { it.bookId == bookId }
    if (book == null || entry == null) {
        // Deleted or moved away while open.
        LifecycleResumeEffect(Unit) {
            nav.popBackStack()
            onPauseOrDispose {}
        }
        return
    }
    val party = parties.find { it.id == entry.partyId }
    val title = entry.title(party?.name)
    val scroll = rememberScrollState()
    val scrolled by remember { derivedStateOf { scroll.value > 300 } }

    Screen(
        title,
        onBack = { nav.back() },
        scrolled = scrolled,
        actions = {
            GlassPill {
                PillIcon(PhosphorIcons.Bold.PencilSimple, "Edit entry") {
                    nav.navigate(EntryEditRoute(bookId, entryId))
                }
                PillIcon(PhosphorIcons.Bold.DotsThree, "Entry actions", 30.dp) { acting = true }
            }
        },
        bottomBar = {
            FloatingBar {
                BigButton("Share", PhosphorIcons.Bold.Export, quiet = true) {
                    scope.launch {
                        val bill = writeBill(app, book, entry, party?.name)
                        nav.context.share(bill, "image/png", "Share entry")
                    }
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(listPadding(pad)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EntryHead(entry, party?.name)
            FactCard(entry, party, repeats.find { it.id == entry.repeatId }, messages, nav)
            SplitCard(entry, parts, parties.names(), nav)
            // Often the note is the title, and one that auto-log wrote says what the message does.
            val repeated = entry.note.trim() == title || messages.any { it.note == entry.note }
            if (entry.note.isNotBlank() && !repeated) NoteCard(entry.note)
            entry.photo?.let { BillCard(it) }
            messages.forEach { MessageCard(it) }
            val made = stamp(entry.createdAt)
            Text(
                listOfNotNull(
                        if (messages.isEmpty()) "Entered $made" else "Logged automatically",
                        "Last edited ${stamp(entry.updatedAt)}"
                            .takeIf {
                                entry.updatedAt - entry.createdAt > EDIT_MILLIS
                            },
                    )
                    .joinToString("\n"),
                Modifier.fillMaxWidth().padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
    if (acting)
        EntryActions(
            entry,
            book,
            books - book,
            onDismiss = { acting = false },
            onGone = { nav.back() },
        )
}

/** "Paid · 31 Dec 2026, 7:45 pm": what happened and when. */
private val Entry.happened: String
    get() {
        val what =
            when (kind) {
                Kind.OUT -> "Paid"
                Kind.IN -> "Received"
                Kind.CREDIT -> "Udhaar taken, not paid yet"
                Kind.LENT -> "Udhaar given, not paid yet"
                Kind.MOVE -> "Transfer"
            }
        return "$what · ${whenLabel(this)}"
    }

/** "31 Dec 2026, 7:45 pm": when the money moved. */
fun whenLabel(entry: Entry): String = "${dayLabel(entry.date)}, ${clockLabel(entry.clock)}"

/** Who or what it was, the amount, and when. */
@Composable
private fun EntryHead(entry: Entry, party: String?) {
    val title = entry.title(party)
    val type = MaterialTheme.typography
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EntryDisc(entry, party, 64.dp)
        Text(
            title,
            Modifier.padding(top = 14.dp),
            style = type.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            entry.kind.sign + money(entry.amount),
            Modifier.padding(top = 4.dp),
            style = type.displayMedium.merge(Tabular),
            maxLines = 1,
            color = if (entry.kind == Kind.IN) Money.paid else c.onSurface,
            autoSize = TextAutoSize.StepBased(20.sp, type.displayMedium.fontSize),
        )
        Text(
            entry.happened,
            Modifier.padding(top = 4.dp),
            style = type.bodyMedium.merge(Tabular),
            color = if (entry.kind == Kind.CREDIT) Money.owe else c.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
