package dev.adityaongit.expenses.ui.book

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.bold.ChartPieSlice
import com.adamglin.phosphoricons.bold.Checks
import com.adamglin.phosphoricons.bold.ClockCounterClockwise
import com.adamglin.phosphoricons.bold.DotsThree
import com.adamglin.phosphoricons.bold.Export
import com.adamglin.phosphoricons.bold.GearSix
import com.adamglin.phosphoricons.bold.MagnifyingGlass
import com.adamglin.phosphoricons.bold.Plus
import com.adamglin.phosphoricons.bold.Receipt
import com.adamglin.phosphoricons.bold.Trash
import com.adamglin.phosphoricons.bold.UserPlus
import com.adamglin.phosphoricons.bold.X
import com.adamglin.phosphoricons.fill.ChartPieSlice
import com.adamglin.phosphoricons.fill.Receipt
import com.adamglin.phosphoricons.fill.Users
import dev.adityaongit.expenses.ActivityRoute
import dev.adityaongit.expenses.BookSettingsRoute
import dev.adityaongit.expenses.EntryEditRoute
import dev.adityaongit.expenses.EntryRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.PartyRoute
import dev.adityaongit.expenses.ReportRoute
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.names
import dev.adityaongit.expenses.ui.kit.ConfirmDelete
import dev.adityaongit.expenses.ui.kit.Fab
import dev.adityaongit.expenses.ui.kit.FloatingBar
import dev.adityaongit.expenses.ui.kit.GlassButton
import dev.adityaongit.expenses.ui.kit.GlassPill
import dev.adityaongit.expenses.ui.kit.GlassTabs
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Menu
import dev.adityaongit.expenses.ui.kit.MenuItem
import dev.adityaongit.expenses.ui.kit.PillIcon
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.SearchBox
import dev.adityaongit.expenses.ui.kit.rememberSaved
import dev.adityaongit.expenses.ui.kit.watch
import kotlinx.coroutines.launch

private enum class BookTab(val icon: ImageVector) {
    Entries(PhosphorIcons.Fill.Receipt),
    Parties(PhosphorIcons.Fill.Users),
    Charts(PhosphorIcons.Fill.ChartPieSlice),
}

/** How far a page scrolls before the bar takes over its title. */
private const val TITLE_SCROLL = 110

/**
 * A book: three pages side by side under one floating tab bar. Entries has the balance and every
 * entry by day, Parties who owes whom, Charts where the money went. Holding an entry starts
 * choosing several to change together.
 */
@Composable
fun BookScreen(id: String, nav: NavController) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val book = watch(id, initial = null) { app.store.book(id) }
    val entries = watch<List<Entry>?>(id, initial = null) { app.store.entries(id) }
    val parties = watch(id, initial = emptyList()) { app.store.parties(id) }
    LaunchedEffect(book?.businessId) {
        app.prefs.lastBook = id
        // Back from a book lands on its own business's list.
        book?.let { app.prefs.business = it.businessId }
    }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var period by rememberSaved { Period() }
    var filter by rememberSaved { EntryFilter() }
    /** The ids of the entries chosen to change together, or null while none are. */
    var picked by remember { mutableStateOf<Set<String>?>(null) }
    var budgeting by remember { mutableStateOf(false) }
    var addingParty by remember { mutableStateOf(false) }
    val pager = rememberPagerState { BookTab.entries.size }
    val tab =
        if (searching || picked != null) BookTab.Entries else BookTab.entries[pager.targetPage]
    val lists = BookTab.entries.map { rememberLazyListState() }
    val scrolled by remember {
        derivedStateOf {
            lists[pager.targetPage].let {
                it.firstVisibleItemIndex > 0 || it.firstVisibleItemScrollOffset > TITLE_SCROLL
            }
        }
    }
    if (book == null || entries == null) return
    val shown =
        remember(entries, parties, query, period, filter) {
            narrowed(entries, parties.names(), query, period, filter)
        }

    fun goTo(tab: BookTab) {
        scope.launch { pager.animateScrollToPage(tab.ordinal) }
    }
    fun closeSearch() {
        searching = false
        query = ""
    }
    BackHandler(searching) { closeSearch() }
    BackHandler(picked != null) { picked = null }
    BackHandler(!searching && picked == null && pager.currentPage != 0) { goTo(BookTab.Entries) }

    Screen(
        picked?.let { "${it.size} selected" }
            ?: if (tab == BookTab.Entries) book.name else tab.name,
        onBack = { nav.back() },
        scrolled = picked != null || scrolled && !searching,
        leading =
            if (picked != null)
                ({ GlassButton(PhosphorIcons.Bold.X, "Stop selecting") { picked = null } })
            else if (searching) ({}) else null,
        middle =
            if (searching && picked == null)
                ({ SearchBox(query, { query = it }, "Search entries", ::closeSearch) })
            else null,
        actions =
            if (picked != null)
                ({
                    GlassButton(PhosphorIcons.Bold.Checks, "Select all") {
                        picked = shown.map { it.id }.toSet()
                    }
                })
            else if (searching) null
            else
                ({
                    GlassPill {
                        PillIcon(PhosphorIcons.Bold.MagnifyingGlass, "Search entries") {
                            searching = true
                            scope.launch { pager.scrollToPage(BookTab.Entries.ordinal) }
                        }
                        BookMenu(book, entries, nav)
                    }
                }),
        bottomBar = {
            picked?.let { ids ->
                BulkBar(book, entries.filter { it.id in ids }) { picked = null }
            }
            if (picked == null && !searching)
                FloatingBar {
                    GlassTabs(
                        BookTab.entries.map { it.icon to it.name },
                        tab.ordinal,
                        Modifier.weight(1f),
                    ) {
                        goTo(BookTab.entries[it])
                    }
                    if (tab == BookTab.Parties)
                        Fab(PhosphorIcons.Bold.UserPlus, "Add party", wide = false) {
                            addingParty = true
                        }
                    else
                        Fab(PhosphorIcons.Bold.Plus, "Add entry", wide = false) {
                            nav.navigate(EntryEditRoute(id))
                        }
                }
        },
    ) { pad ->
        HorizontalPager(
            pager,
            userScrollEnabled = !searching && picked == null,
            beyondViewportPageCount = 1,
        ) { page ->
            val list = lists[page]
            when (BookTab.entries[page]) {
                BookTab.Entries ->
                    EntriesTab(
                        book,
                        entries,
                        shown,
                        parties,
                        picked,
                        query.takeIf { searching },
                        period,
                        filter,
                        list,
                        pad,
                        onPeriod = { period = it },
                        onFilter = { filter = it },
                        onOwed = { goTo(BookTab.Parties) },
                        onBudget = { budgeting = true },
                        onHold = { picked = picked.orEmpty() + it.id },
                    ) { e ->
                        val chosen = picked
                        if (chosen == null) nav.navigate(EntryRoute(id, e.id))
                        else picked = if (e.id in chosen) chosen - e.id else chosen + e.id
                    }
                BookTab.Parties -> PartiesTab(id, entries, parties, list, pad, nav)
                BookTab.Charts ->
                    ChartsTab(book, entries, list, pad, onBudget = { budgeting = true }) { f, p ->
                        filter = f
                        period = p
                        goTo(BookTab.Entries)
                    }
            }
        }
    }

    if (budgeting) BudgetSheet(book, entries, onDismiss = { budgeting = false })
    if (addingParty)
        PartySheet(
            book,
            parties,
            null,
            entries,
            onDismiss = { addingParty = false },
            onSaved = {
                addingParty = false
                nav.navigate(PartyRoute(id, it))
            },
        )
}

/** The book's other pages, and deleting everything in it. */
@Composable
private fun BookMenu(book: Book, entries: List<Entry>, nav: NavController) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    var open by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    PillIcon(PhosphorIcons.Bold.DotsThree, "More options", 30.dp) { open = true }
    Menu(open, book.name, { open = false }) {
        MenuItem("Book settings", PhosphorIcons.Bold.GearSix) {
            open = false
            nav.navigate(BookSettingsRoute(book.id))
        }
        MenuItem("Share a report", PhosphorIcons.Bold.Export) {
            open = false
            nav.navigate(ReportRoute(book.id))
        }
        MenuItem("Activity", PhosphorIcons.Bold.ClockCounterClockwise) {
            open = false
            nav.navigate(ActivityRoute(book.id))
        }
        MenuItem("Delete all entries", PhosphorIcons.Bold.Trash, danger = true) {
            open = false
            clearing = true
        }
    }
    if (clearing) {
        val all = entriesLabel(entries.size)
        ConfirmDelete(
            "Delete all $all?",
            "The book, its parties and settings stay. Share a report first to keep a copy.",
            onDismiss = { clearing = false },
            onDelete = {
                clearing = false
                app.write { deleteEntries(book.id) }
                app.log(book.id, "Deleted all $all")
                notifier.show("Deleted $all") { app.write { save(entries) } }
            },
        )
    }
}
