package dev.adityaongit.expenses.ui.entry

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Repeat
import com.adamglin.phosphoricons.bold.Trash
import com.adamglin.phosphoricons.bold.X
import dev.adityaongit.expenses.EntryEditRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Account
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.QuickPick
import dev.adityaongit.expenses.data.Repeat
import dev.adityaongit.expenses.data.dueEffect
import dev.adityaongit.expenses.data.dues
import dev.adityaongit.expenses.data.next
import dev.adityaongit.expenses.data.quickPicks
import dev.adityaongit.expenses.ui.category.CategorySheet
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.kit.DateDialog
import dev.adityaongit.expenses.ui.kit.GlassButton
import dev.adityaongit.expenses.ui.kit.Gutter
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.Segmented
import dev.adityaongit.expenses.ui.kit.TimeDialog
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.rememberSaved
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.settings.AccountSheet
import dev.adityaongit.expenses.ui.theme.Money

/** The add or edit entry page: loads the book, then shows [EntryForm]. */
@Composable
fun EntryEditScreen(route: EntryEditRoute, nav: NavController) {
    val app = LocalApp.current
    val book = watch(route.bookId, initial = null) { app.store.book(route.bookId) }
    val entries =
        watch<List<Entry>?>(route.bookId, initial = null) { app.store.entries(route.bookId) }
    val parties =
        watch<List<Party>?>(route.bookId, initial = null) { app.store.parties(route.bookId) }
    val repeats = watch<List<Repeat>?>(initial = null) { app.store.repeats() }
    if (book == null || entries == null || parties == null || repeats == null) return
    val entry = route.entryId?.let { id -> entries.find { it.id == id } ?: return }
    val partyId = entry?.partyId ?: route.partyId
    val party = parties.find { it.id == partyId }?.name.orEmpty()
    val kind = Kind.entries.find { it.name == route.kind } ?: Kind.OUT
    val start =
        entry?.toDraft(party, repeats.find { it.id == entry.repeatId }?.every)
            ?: newDraft(kind, party)
    EntryForm(book, entries, parties, entry, start) { nav.popBackStack() }
}

/**
 * Adds an entry, or edits [entry]. The amount is on top and big; below, the keypad gives way to a
 * grid of categories and then of accounts, so an entry is a few taps in one place. Everything else
 * is a row that can be left alone.
 */
@Composable
fun EntryForm(
    book: Book,
    entries: List<Entry>,
    parties: List<Party>,
    entry: Entry?,
    start: EntryDraft,
    onDone: () -> Unit,
) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val focus = LocalFocusManager.current
    val picks =
        remember(book, entries) {
            val all = quickPicks(book.settings.categories, entries)
            // One being edited keeps its own amount and mode when its category changes.
            if (entry == null) all else all.map { QuickPick(it.name, kind = it.kind) }
        }
    val owed = remember(entries) { dues(entries) }
    val accounts = watch(initial = emptyList()) { app.store.accounts() }
    val used = watch(initial = emptyList()) { app.store.accountUse() }
    val ways = remember(accounts, used) { waysToPay(accounts, used) }

    var draft by rememberSaved { start }
    var step by rememberSaveable { mutableStateOf(if (entry == null) Step.Amount else null) }
    var asking by remember { mutableStateOf<Asking?>(null) }
    var closed by remember { mutableStateOf(false) }
    // A party made by Save & new, until the book's list has it.
    val made = remember { mutableStateListOf<Party>() }
    val known = parties + made
    val party = known.named(draft.party)

    /** Takes what a step filled in, and moves to the next thing still blank. */
    fun filled(at: Step, now: EntryDraft) {
        draft = now
        step = now.stepAfter(at, now.asks(book.settings), entry == null && accounts.isNotEmpty())
    }

    fun toggle(panel: Step) {
        focus.clearFocus()
        step = panel.takeIf { it != step }
    }

    fun ask(what: Asking) {
        focus.clearFocus()
        if (what == Asking.Split && draft.paise == 0L) {
            notifier.show("Enter the amount first")
            step = Step.Amount
            return
        }
        // The rows most of these change are easier to see without the panel.
        if (what !in setOf(Asking.Date, Asking.Time)) step = null
        asking = what
    }

    fun close() {
        if (!closed) onDone()
        closed = true
    }

    /** Null when there is nothing to save, as on a second tap before the page has gone. */
    fun save(): Entry? {
        if (closed || !draft.ready) return null
        val names = draft.split.map { it.party } + draft.party.takeIf { draft.hasParty }.orEmpty()
        val new =
            names
                .map { it.trim() }
                .filter { it.isNotEmpty() && known.named(it) == null }
                .distinctBy { it.lowercase() }
                .map { Party(bookId = book.id, name = it) }
        made += new
        return app.saveEntry(book, draft, known + new, new, entry)
    }

    BackHandler(step != null && entry == null && draft.amount.isNotBlank()) { step = null }
    Screen(
        if (entry == null) "New entry" else "Edit entry",
        onBack = null,
        modifier = Modifier.imePadding(),
        leading = { GlassButton(PhosphorIcons.Bold.X, "Close without saving", onClick = ::close) },
        middle = {
            Segmented(
                Direction.entries.map { it.name },
                draft.direction.ordinal,
                Modifier.widthIn(max = 290.dp),
            ) {
                draft = draft.copy(direction = Direction.entries[it])
                if (step != null) step = Step.Amount
            }
        },
        actions = {
            if (entry == null) Box(Modifier.size(48.dp))
            else
                GlassButton(PhosphorIcons.Bold.Trash, "Delete entry", ink = Money.owe) {
                    if (!closed) app.deleteEntry(entry, notifier)
                    close()
                }
        },
        bottomBar = {
            // Solid under the panel, so tiles never sit on half-visible rows.
            Column(
                Modifier.background(MaterialTheme.colorScheme.background).navigationBarsPadding()
            ) {
                Row(
                    Modifier.padding(horizontal = Gutter).padding(top = 6.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (entry == null)
                        BigButton("Save & new", enabled = draft.ready, quiet = true) {
                            save()?.let {
                                notifier.show("Saved ${it.said}")
                                draft = draft.next()
                                step = Step.Amount
                            }
                        }
                    BigButton("Save", enabled = draft.ready) { if (save() != null) close() }
                }
                EntryPanel(
                    step,
                    draft,
                    picks,
                    ways,
                    onAmount = { draft = draft.copy(amount = it) },
                    onNew = {
                        asking = if (step == Step.Category) Asking.Category else Asking.Account
                    },
                    onFilled = ::filled,
                )
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(listPadding(pad)),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BigAmount(draft, active = step == Step.Amount) { toggle(Step.Amount) }
            FormRows(draft, book.settings, step, { draft = it }, ::toggle, ::ask)
            if (party != null && draft.hasParty) {
                // The old entry's part of what is owed gives way to this form's.
                val now = owed[party.id] ?: 0
                val was = entry?.takeIf { it.partyId == party.id }?.dueEffect ?: 0
                val main = draft.toEntry(book.id, party.id)
                val saved = draft.partEntries(main) { known.named(it)?.id } + main
                val after =
                    now - was + saved.sumOf { if (it.partyId == party.id) it.dueEffect else 0 }
                if (after != now) DuePreview(now, after)
            }
            NoteAndBill(
                draft.note,
                { draft = draft.copy(note = it) },
                draft.photo,
                { draft = draft.copy(photo = it) },
                onFocus = { step = null },
            )
        }
    }

    val onClose = { asking = null }
    when (asking) {
        Asking.Category ->
            CategorySheet("", book.settings.categories, 0, onClose) {
                onClose()
                filled(Step.Category, draft.copy(category = it))
            }
        Asking.Account ->
            AccountSheet(Account(name = ""), isSaved = false, onClose) {
                onClose()
                if (step == Step.To) filled(Step.To, draft.copy(to = it.name))
                else filled(Step.Account, draft.paidFrom(it))
            }
        Asking.Party ->
            PartyPicker(parties, party, owed, onClose) { draft = draft.copy(party = it) }
        Asking.Split ->
            SplitSheet(draft, parties, book.settings.categories, owed, onClose) {
                draft = draft.copy(parts = it)
                onClose()
            }
        Asking.Repeat -> RepeatPicker(draft.every, onClose) { draft = draft.copy(every = it) }
        Asking.Date ->
            DateDialog(draft.date, onClose) {
                draft = draft.copy(date = it)
                onClose()
            }
        Asking.Time ->
            TimeDialog(draft.time, onClose) {
                draft = draft.copy(time = it)
                onClose()
            }
        null -> {}
    }
}
