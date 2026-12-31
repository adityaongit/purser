package dev.adityaongit.expenses.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.BookOpen
import com.adamglin.phosphoricons.bold.GearSix
import com.adamglin.phosphoricons.bold.Lightning
import com.adamglin.phosphoricons.bold.MagnifyingGlass
import com.adamglin.phosphoricons.bold.Plus
import com.adamglin.phosphoricons.bold.SortAscending
import com.adamglin.phosphoricons.bold.X
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.Asked
import dev.adityaongit.expenses.AutoLogRoute
import dev.adityaongit.expenses.BookRoute
import dev.adityaongit.expenses.EntryEditRoute
import dev.adityaongit.expenses.EntryRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.SettingsRoute
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.BookSort
import dev.adityaongit.expenses.data.Business
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.matches
import dev.adityaongit.expenses.data.names
import dev.adityaongit.expenses.ui.entry.EntryRow
import dev.adityaongit.expenses.ui.entry.entriesByDay
import dev.adityaongit.expenses.ui.entry.monthStats
import dev.adityaongit.expenses.ui.entry.namesOf
import dev.adityaongit.expenses.ui.kit.AddRow
import dev.adityaongit.expenses.ui.kit.BalanceCard
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.kit.BookIcon
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceSheet
import dev.adityaongit.expenses.ui.kit.EmptyState
import dev.adityaongit.expenses.ui.kit.Fab
import dev.adityaongit.expenses.ui.kit.FloatingBar
import dev.adityaongit.expenses.ui.kit.GlassPill
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Menu
import dev.adityaongit.expenses.ui.kit.MenuItem
import dev.adityaongit.expenses.ui.kit.PillIcon
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.SearchBox
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.dayHeading
import dev.adityaongit.expenses.ui.kit.dueStats
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.tap
import dev.adityaongit.expenses.ui.kit.thisMonth
import dev.adityaongit.expenses.ui.kit.watch

/** How many of the latest entries home shows. */
private const val RECENT = 5

/** How far home scrolls before its bar turns solid. */
private const val BAR_SCROLL = 120

/**
 * What you have in all and this month so far, then your books and the latest entries in any of
 * them. Searching looks through all of it.
 */
@Composable
fun HomeScreen(nav: NavController) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    // Null until the first read, so neither the empty state nor ₹0 flashes on launch.
    val allBooks = watch<List<Book>?>(initial = null) { app.store.books() }
    val businesses = watch<List<Business>?>(initial = null) { app.store.businesses() }
    val allEntries = watch<List<Entry>?>(initial = null) { app.store.allEntries() }
    val parties = watch(initial = emptyList()) { app.store.allParties() }
    // The saved business may be gone, after a restore or a delete: fall back to the first.
    val business = businesses?.run { find { it.id == app.prefs.business } ?: firstOrNull() }
    LaunchedEffect(businesses) {
        if (businesses?.none { it.id == app.prefs.business } == true)
            app.prefs.business = businesses.first().id
    }
    val lines =
        remember(allBooks, business, allEntries, parties) {
            if (business == null || allEntries == null) null
            else
                allBooks
                    ?.filter { it.businessId == business.id }
                    ?.let { bookLines(it, allEntries, parties) }
        }
    val books = lines.orEmpty().map { it.book }
    val entries =
        remember(lines, allEntries) {
            val ids = books.map { it.id }.toSet()
            allEntries.orEmpty().filter { it.bookId in ids }
        }
    val partyNames = remember(parties) { parties.names() }

    val list = rememberLazyListState()
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var action by remember { mutableStateOf<BookAction?>(null) }
    var sorting by remember { mutableStateOf(false) }
    var switching by remember { mutableStateOf(false) }
    /** The kind of entry to add, while its book is being chosen. */
    var adding by remember { mutableStateOf<Kind?>(null) }

    fun openEntry(entry: Entry) = nav.navigate(EntryRoute(entry.bookId, entry.id))
    fun addEntry(kind: Kind = Kind.OUT) {
        when (books.size) {
            0 -> action = BookAction.New
            1 -> nav.navigate(EntryEditRoute(books[0].id, kind = kind.name))
            else -> adding = kind
        }
    }
    LaunchedEffect(app.asked, lines == null) {
        val asked = app.asked ?: return@LaunchedEffect
        if (lines == null) return@LaunchedEffect
        when (asked) {
            is Asked.Add -> addEntry(asked.kind)
            // With no books there is nothing to look through.
            Asked.Search -> if (books.isNotEmpty()) query = ""
        }
        // Last, as it restarts this effect.
        app.asked = null
    }
    BackHandler(query != null) { query = null }
    val scrolled by remember {
        derivedStateOf {
            list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > BAR_SCROLL
        }
    }

    Screen(
        "",
        onBack = null,
        scrolled = scrolled,
        leading = {
            if (query == null) BusinessTitle(business?.name ?: APP_NAME) { switching = true }
        },
        middle =
            query?.let {
                { SearchBox(it, { q -> query = q }, "Search everything") { query = null } }
            },
        actions = {
            if (query == null)
                GlassPill {
                    if (books.isNotEmpty())
                        PillIcon(PhosphorIcons.Bold.MagnifyingGlass, "Search books and entries") {
                            query = ""
                        }
                    PillIcon(PhosphorIcons.Bold.GearSix, "Settings") {
                        nav.navigate(SettingsRoute)
                    }
                }
        },
        bottomBar = {
            if (query == null && books.isNotEmpty())
                FloatingBar {
                    Spacer(Modifier.weight(1f))
                    Fab(PhosphorIcons.Bold.Plus, "Add entry") { addEntry() }
                }
        },
    ) { pad ->
        val row: @Composable LazyItemScope.(BookLine) -> Unit = { line ->
            BookRow(
                line,
                Modifier.animateItem(),
                onOpen = { nav.navigate(BookRoute(line.book.id)) },
                onDuplicate = {
                    app.duplicate(line.book, allBooks.orEmpty(), parties, notifier)
                },
            ) {
                action = it
            }
        }
        val typed = query?.trim()
        if (typed != null) {
            Results(list, pad, typed, lines.orEmpty(), entries, partyNames, row, ::openEntry)
            return@Screen
        }
        LazyColumn(Modifier.fillMaxSize(), list, listPadding(pad)) {
            if (lines == null) return@LazyColumn
            if (lines.isEmpty()) {
                item {
                    NoBooks(
                        // On a new phone, the old one's books may be in a backup.
                        restore = allBooks.isNullOrEmpty(),
                        onNew = { action = BookAction.New },
                        onRestore = { nav.navigate(SettingsRoute) },
                    )
                }
                return@LazyColumn
            }
            item(key = "head") { TotalCard(lines, entries) }
            if (!app.prefs.autoLog && !app.prefs.autoLogOfferClosed)
                item(key = "auto") {
                    AutoLogOffer(
                        Modifier.animateItem(),
                        onClose = { app.prefs.autoLogOfferClosed = true },
                    ) {
                        nav.navigate(AutoLogRoute)
                    }
                }
            item(key = "books") {
                SectionHeader("Books", "Sort books".takeIf { books.size > 1 }, { sorting = true }) {
                    Icon(
                        PhosphorIcons.Bold.SortAscending,
                        null,
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(lines.sorted(app.prefs.bookSort), key = { "b:${it.book.id}" }, itemContent = row)
            item(key = "new") {
                AddRow("New book", Modifier.animateItem()) { action = BookAction.New }
            }
            recent(
                entries,
                partyNames,
                namesOf(books),
                onAll = { query = "" },
                onOpen = ::openEntry,
            )
        }
    }

    SortMenu(sorting) { sorting = false }
    adding?.let { kind ->
        AddToSheet(lines.orEmpty(), { adding = null }) {
            adding = null
            nav.navigate(EntryEditRoute(it.id, kind = kind.name))
        }
    }
    action?.let {
        BookActionSheet(
            it,
            allBooks.orEmpty(),
            entries,
            app.prefs.business,
            onDismiss = { action = null },
        ) { made ->
            nav.navigate(BookRoute(made.id))
        }
    }
    if (switching && businesses != null)
        BusinessSheet(businesses, business?.id, allBooks.orEmpty(), { switching = false }) {
            app.prefs.business = it.id
            switching = false
        }
}

/** The newest few entries of all books. */
private fun LazyListScope.recent(
    entries: List<Entry>,
    partyNames: Map<String, String>,
    bookNames: Map<String, String>,
    onAll: () -> Unit,
    onOpen: (Entry) -> Unit,
) {
    if (entries.isEmpty()) return
    item(key = "recent") {
        SectionHeader("Recent", "See all entries".takeIf { entries.size > RECENT }, onAll) {
            Text(
                "See all",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
    items(entries.take(RECENT), key = { "e:${it.id}" }) { e ->
        EntryRow(
            e,
            partyNames[e.partyId],
            below = dayHeading(e.date),
            Modifier.animateItem(),
            book = bookNames[e.bookId],
        ) {
            onOpen(e)
        }
    }
}

@Composable
private fun SortMenu(open: Boolean, onClose: () -> Unit) {
    val prefs = LocalApp.current.prefs
    Menu(open, "Sort by", onClose) {
        BookSort.entries.forEach { sort ->
            MenuItem(sort.label, sort.icon, on = prefs.bookSort == sort) {
                prefs.bookSort = sort
                onClose()
            }
        }
    }
}

/** Asks which book a new entry goes to, the one used last first. */
@Composable
private fun AddToSheet(lines: List<BookLine>, onDismiss: () -> Unit, onPick: (Book) -> Unit) {
    val books = lines.sorted(BookSort.Updated).map { it.book }
    ChoiceSheet(
        "Add entry to",
        books.map { Choice(it.name, leading = { BookIcon(it) }) },
        current = -1,
        onDismiss,
    ) {
        onPick(books[it])
    }
}

/** The books and entries that match what is [typed]. Before that, every entry. */
@Composable
private fun Results(
    list: LazyListState,
    pad: PaddingValues,
    typed: String,
    lines: List<BookLine>,
    entries: List<Entry>,
    partyNames: Map<String, String>,
    row: @Composable LazyItemScope.(BookLine) -> Unit,
    onOpen: (Entry) -> Unit,
) {
    val books =
        if (typed.isEmpty()) emptyList()
        else lines.filter { it.book.name.contains(typed, ignoreCase = true) }
    val days =
        remember(entries, partyNames, typed) {
            entries.filter { it.matches(typed, partyNames[it.partyId]) }.groupBy { it.date }
        }
    LazyColumn(Modifier.fillMaxSize(), list, listPadding(pad)) {
        if (books.isEmpty() && days.isEmpty())
            item {
                EmptyState(
                    PhosphorIcons.Bold.MagnifyingGlass,
                    "Nothing found",
                    "Try a name, a category, a note or an amount.",
                )
            }
        if (books.isNotEmpty() && days.isNotEmpty()) item(key = "books") { GroupHeader("Books") }
        items(books, key = { "b:${it.book.id}" }, itemContent = row)
        entriesByDay(days, partyNames, namesOf(lines.map { it.book }), onOpen = onOpen)
    }
}

/** What is in all the books together, this month so far, and what is owed. */
@Composable
private fun TotalCard(lines: List<BookLine>, entries: List<Entry>) {
    val month = remember(entries) { entries.filter { it.date.startsWith(thisMonth()) } }
    val dues = dueStats(lines.sumOf { it.sum.owed }, lines.sumOf { it.sum.lent })
    Box(Modifier.padding(top = 8.dp)) {
        BalanceCard("Total balance", lines.sumOf { it.sum.net }, monthStats(month) + dues)
    }
}

/** A large header with something to tap at its end, when [action] names it. */
@Composable
private fun SectionHeader(
    text: String,
    action: String?,
    onAction: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.Bottom) {
        GroupHeader(text, modifier = Modifier.weight(1f), large = true)
        if (action != null)
            Box(
                Modifier.offset(y = 4.dp)
                    .tap(action, onClick = onAction)
                    .semantics { contentDescription = action }
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                content()
            }
    }
}

@Composable
private fun NoBooks(restore: Boolean, onNew: () -> Unit, onRestore: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyState(
            PhosphorIcons.Bold.BookOpen,
            "Start your first book",
            "One book for your own spending, a home, a shop, a wedding or a site.",
        )
        Row { BigButton("New book", PhosphorIcons.Bold.Plus, onClick = onNew) }
        if (restore)
            TextButton(onRestore, Modifier.padding(top = 8.dp)) { Text("Restore a backup") }
    }
}

@Composable
private fun AutoLogOffer(modifier: Modifier, onClose: () -> Unit, onOpen: () -> Unit) {
    PlainCard(modifier.padding(top = 12.dp)) {
        SettingRow(
            PhosphorIcons.Bold.Lightning,
            "Log payments automatically",
            modifier = Modifier.clickable(onClick = onOpen),
        ) {
            Box(
                Modifier.tap("Hide this", onClick = onClose).size(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    PhosphorIcons.Bold.X,
                    "Hide this",
                    Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
