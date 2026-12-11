@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package dev.adityaongit.expenses.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.adityaongit.expenses.LAST_PROJECT
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.PartyRoute
import dev.adityaongit.expenses.SettingsRoute
import dev.adityaongit.expenses.data.Day
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.Project
import dev.adityaongit.expenses.data.ProjectSettings
import dev.adityaongit.expenses.data.Screen
import dev.adityaongit.expenses.data.balance
import dev.adityaongit.expenses.data.days
import dev.adityaongit.expenses.data.ledger
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.newId
import dev.adityaongit.expenses.data.parseMoney
import dev.adityaongit.expenses.data.plainMoney
import dev.adityaongit.expenses.data.qtyText
import dev.adityaongit.expenses.data.totals
import dev.adityaongit.expenses.data.workAmount
import kotlin.math.abs

private sealed interface ProjectSheet {
    data class Day(val date: String, val edit: Boolean) : ProjectSheet
    data class Expense(val entry: Entry?) : ProjectSheet
    data object NewParty : ProjectSheet
}

/** "Vendors", "Thekedars". */
fun ProjectSettings.partiesLabel(): String = partyLabel.trim().let { if (it.endsWith("s")) it else it + "s" }

private fun Screen.title(s: ProjectSettings) = if (this == Screen.Ledger) s.partiesLabel() else label

@Composable
fun ProjectScreen(id: String, nav: NavController) {
    val app = LocalApp.current
    val project = watch(id, initial = null) { app.store.project(id) }
    val entries = watch<List<Entry>?>(id, initial = null) { app.store.entries(id) }
    val parties = watch(id, initial = emptyList()) { app.store.parties(id) }
    LaunchedEffect(id) { app.prefs.edit().putString(LAST_PROJECT, id).apply() }
    var tab by rememberSaveable { mutableStateOf<Screen?>(null) }
    var sheet by remember { mutableStateOf<ProjectSheet?>(null) }
    val export = rememberCsvExport(entries.orEmpty(), parties)
    if (project == null || entries == null) return

    val s = project.settings
    val current = tab?.takeIf { it in s.screens } ?: s.screens.first()
    val openParty = { partyId: String -> nav.navigate(PartyRoute(id, partyId)) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(project.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "All books") }
                    },
                    actions = {
                        IconButton(onClick = { export(project.name) }) { Icon(Icons.Default.Share, "Export CSV") }
                        IconButton(onClick = { nav.navigate(SettingsRoute(id)) }) { Icon(Icons.Default.Settings, "Book settings") }
                    },
                )
                if (s.screens.size > 1) PrimaryTabRow(selectedTabIndex = s.screens.indexOf(current), containerColor = MaterialTheme.colorScheme.surface) {
                    s.screens.forEach { sc ->
                        Tab(
                            selected = sc == current,
                            onClick = { tab = sc },
                            text = { Text(sc.title(s), fontWeight = if (sc == current) FontWeight.SemiBold else FontWeight.Normal) },
                        )
                    }
                }
            }
        },
        bottomBar = {
            ActionBar {
                when (current) {
                    Screen.Daily -> ActionButton("Add day", Icons.Default.Add, SolidRed, { sheet = ProjectSheet.Day(today(), edit = false) })
                    Screen.Expenses -> ActionButton("Add expense", Icons.Default.Add, SolidRed, { sheet = ProjectSheet.Expense(null) })
                    Screen.Ledger -> ActionButton("Add ${s.partyLabel.lowercase()}", Icons.Default.Add, MaterialTheme.colorScheme.primary, { sheet = ProjectSheet.NewParty })
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (current) {
                Screen.Daily -> DailyTab(project, entries, parties, onDay = { sheet = ProjectSheet.Day(it, edit = true) }, onParty = openParty)
                Screen.Expenses -> ExpensesTab(entries, onEdit = { sheet = ProjectSheet.Expense(it) })
                Screen.Ledger -> LedgerTab(project, entries, parties, onParty = openParty)
            }
        }
    }

    when (val sh = sheet) {
        is ProjectSheet.Day -> DaySheet(project, entries, sh.date, sh.edit, onDismiss = { sheet = null })
        is ProjectSheet.Expense -> ExpenseSheet(project, sh.entry, onDismiss = { sheet = null })
        ProjectSheet.NewParty -> PartySheet(project, parties, null, 0, onDismiss = { sheet = null }, onSaved = { sheet = null; openParty(it) })
        null -> {}
    }
}

private val ListPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp)

// ---- Daily ----

/** "2 Mistri", "1.5 Majdoor": counts per rate item, in the order entered. */
private fun workCounts(work: List<Entry>): List<String> =
    work.groupBy { it.item }.map { (item, rows) -> "${qtyText(rows.sumOf { it.qty })} $item" }

@Composable
private fun DailyTab(project: Project, entries: List<Entry>, parties: List<Party>, onDay: (String) -> Unit, onParty: (String) -> Unit) {
    val s = project.settings
    val days = remember(entries) { days(entries) }
    val months = remember(days) { days.groupBy { it.date.take(7) } }
    val linked = parties.find { it.id == s.dailyPartyId }
    val workTotal = days.sumOf { d -> d.work.sumOf { it.amount } }
    val otherTotal = days.sumOf { d -> d.expenses.sumOf { it.amount } }

    LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TotalsCard(
                "Total spent", money(workTotal + otherTotal), MaterialTheme.colorScheme.red,
                rows = listOfNotNull(
                    if (s.rateItems.isNotEmpty() || workTotal > 0) Triple("Workers", money(workTotal), MaterialTheme.colorScheme.onSurface) else null,
                    Triple("Other expenses", money(otherTotal), MaterialTheme.colorScheme.onSurface),
                    Triple("Days", days.size.toString(), MaterialTheme.colorScheme.onSurface),
                ),
            )
        }
        if (linked != null) item {
            val b = balance(ledger(linked.id, entries, s))
            Panel(onClick = { onParty(linked.id) }) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(linked.name)
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(linked.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Every day's total is credited to them", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(dueText(b.due), style = MaterialTheme.typography.titleSmall.merge(Tabular), fontWeight = FontWeight.SemiBold, color = dueColor(b.due))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (days.isEmpty()) item {
            EmptyState(
                "No days yet",
                if (s.rateItems.isEmpty()) "Tap Add day to note today's expenses."
                else "Tap Add day to count today's ${s.rateItems.joinToString(" and ") { it.name.lowercase() }}. The next day starts with the same counts.",
            )
        }
        months.forEach { (month, list) ->
            stickyHeader(key = "m$month") { GroupHeader(monthLabel(month), money(list.sumOf { it.total })) }
            items(list, key = { it.date }) { DayCard(it, onClick = { onDay(it.date) }) }
        }
    }
}

@Composable
private fun DayCard(d: Day, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dayHeading(d.date), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(money(d.total), style = MaterialTheme.typography.titleMedium.merge(Tabular), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.red)
            }
            if (d.work.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    workCounts(d.work).forEach { Tag(it) }
                }
                Text(money(d.work.sumOf { it.amount }), style = MaterialTheme.typography.bodyMedium.merge(Tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            d.expenses.forEach {
                Row {
                    Text(it.item.ifBlank { "Expense" }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(money(it.amount), style = MaterialTheme.typography.bodyMedium.merge(Tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                "Total till this day  ${money(d.runningTotal)}",
                Modifier.align(Alignment.End),
                style = MaterialTheme.typography.bodySmall.merge(Tabular),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private class WorkLine(val id: String, val item: String, val rate: Long, qty: Double) {
    var qty by mutableDoubleStateOf(qty)
}

private class MiscLine(val id: String = newId(), reason: String = "", amount: String = "", val note: String = "") {
    var reason by mutableStateOf(reason)
    var amount by mutableStateOf(amount)
}

/**
 * Adding never edits: on a date that already has entries, what is entered here is
 * added to it. Editing replaces the day's rows with exactly what the form shows.
 */
@Composable
fun DaySheet(project: Project, entries: List<Entry>, initialDate: String, edit: Boolean, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val s = project.settings
    var date by remember { mutableStateOf(initialDate) }
    val existing = entries.filter { it.date == date && (it.kind == Kind.WORK || it.kind == Kind.EXPENSE) }
    val previous = if (!edit && existing.isEmpty()) days(entries).firstOrNull { it.date < date && it.work.isNotEmpty() } else null

    val work = remember(date) {
        if (edit) {
            val rows = existing.filter { it.kind == Kind.WORK }.sortedBy { it.createdAt }
            rows.map { WorkLine(it.id, it.item, it.rate, it.qty) } +
                s.rateItems.filter { r -> rows.none { it.item == r.name } }.map { WorkLine(newId(), it.name, it.rate, 0.0) }
        } else {
            // A new day copies the counts of the last day before it.
            s.rateItems.map { r ->
                WorkLine(newId(), r.name, r.rate, previous?.work?.filter { it.item == r.name }?.sumOf { it.qty } ?: 0.0)
            }
        }
    }
    val misc = remember(date) {
        (if (edit) existing.filter { it.kind == Kind.EXPENSE }.sortedBy { it.createdAt }.map { MiscLine(it.id, it.item, plainMoney(it.amount), it.note) } else listOf(MiscLine()))
            .toMutableStateList()
    }

    val amounts = misc.map { it.amount.isBlank() to parseMoney(it.amount) }
    val miscValid = misc.indices.all { i ->
        val (blank, paise) = amounts[i]
        if (blank) misc[i].reason.isBlank() else paise != null && paise > 0
    }
    val total = work.sumOf { workAmount(it.qty, it.rate) } + amounts.sumOf { it.second ?: 0 }

    FormSheet(if (edit) "Edit day" else "Add day", onDismiss) {
        DateButton(date, { date = it }, enabled = !edit)
        if (!edit && existing.isNotEmpty()) Text(
            "This day already has ${money(existing.sumOf { it.amount })}. What you enter here is added to it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (work.isNotEmpty()) {
            Text("Workers", style = MaterialTheme.typography.titleSmall)
            if (previous != null) Hint("Same counts as ${dayHeading(previous.date)}. Change what is different.")
            work.forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(line.item, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${money(line.rate)} a day" + if (line.qty > 0) " · ${money(workAmount(line.qty, line.rate))}" else "",
                            style = MaterialTheme.typography.bodySmall.merge(Tabular),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Stepper(line.qty, { line.qty = it }, line.item)
                }
            }
        }
        Text("Expenses", style = MaterialTheme.typography.titleSmall)
        misc.forEachIndexed { i, m ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    m.reason, { m.reason = it }, Modifier.weight(1.3f),
                    label = { Text("What for") }, singleLine = true, shape = RoundedCornerShape(12.dp),
                )
                MoneyField(m.amount, { m.amount = it }, "Amount", Modifier.weight(1f), error = !m.amount.isBlank() && (amounts[i].second ?: 0) <= 0)
                IconButton(onClick = { misc.removeAt(i) }) { Icon(Icons.Default.Close, "Remove ${m.reason.ifBlank { "expense" }}") }
            }
            if (m.reason.isBlank() && s.categories.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                s.categories.forEach { c -> FilterChip(selected = false, onClick = { m.reason = c }, label = { Text(c) }) }
            }
        }
        TextButton(onClick = { misc.add(MiscLine()) }) {
            Icon(Icons.Default.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("Add expense")
        }
        AmountRow(if (edit) "Day total" else "Adding", money(total), MaterialTheme.typography.titleMedium, MaterialTheme.colorScheme.red)

        SheetActions(
            saveEnabled = miscValid && (edit || total > 0),
            onSave = {
                val now = System.currentTimeMillis()
                // createdAt + index keeps the order the rows were entered in.
                val rows = work.filter { it.qty > 0 }.mapIndexed { i, l ->
                    Entry(l.id, project.id, date, Kind.WORK, item = l.item, qty = l.qty, rate = l.rate, amount = workAmount(l.qty, l.rate), createdAt = now + i, updatedAt = now)
                } + misc.filter { !it.amount.isBlank() }.mapIndexed { i, m ->
                    Entry(m.id, project.id, date, Kind.EXPENSE, item = m.reason.trim(), amount = parseMoney(m.amount)!!, note = m.note, createdAt = now + 100 + i, updatedAt = now)
                }
                app.write { if (edit) replaceDay(project.id, date, rows) else save(rows) }
                onDismiss()
            },
            deleteMessage = if (edit) "Deletes every worker and expense of ${dateLabel(date)}." else null,
            onDelete = { app.write { deleteDay(project.id, date) }; onDismiss() },
        )
    }
}

// ---- Expenses ----

private fun Entry.category() = item.ifBlank { "Other" }

@Composable
private fun ExpensesTab(entries: List<Entry>, onEdit: (Entry) -> Unit) {
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    val all = remember(entries) {
        entries.filter { it.kind == Kind.EXPENSE }.sortedWith(compareByDescending<Entry> { it.date }.thenByDescending { it.createdAt })
    }
    val categories = remember(all) {
        all.groupBy { it.category() }.mapValues { (_, v) -> v.sumOf { it.amount } }.toList().sortedByDescending { it.second }.map { it.first }
    }
    val f = filter?.takeIf { it in categories }
    val rows = if (f == null) all else all.filter { it.category() == f }
    val month = today().take(7)

    LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TotalsCard(
                f ?: "Total spent", money(rows.sumOf { it.amount }), MaterialTheme.colorScheme.red,
                rows = listOf(
                    Triple("This month", money(rows.filter { it.date.startsWith(month) }.sumOf { it.amount }), MaterialTheme.colorScheme.onSurface),
                    Triple("Entries", rows.size.toString(), MaterialTheme.colorScheme.onSurface),
                ),
            )
        }
        if (categories.size > 1) item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = f == null, onClick = { filter = null }, label = { Text("All") }) }
                items(categories) { c -> FilterChip(selected = f == c, onClick = { filter = if (f == c) null else c }, label = { Text(c) }) }
            }
        }
        if (rows.isEmpty()) item { EmptyState("No expenses yet", "Tap Add expense to note what you spent.") }
        rows.groupBy { it.date }.forEach { (date, list) ->
            stickyHeader(key = "d$date") { GroupHeader(dayHeading(date), money(list.sumOf { it.amount })) }
            item(key = "p$date") {
                Panel {
                    list.forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        EntryRow(
                            e.item.ifBlank { "Expense" }, e.note,
                            money(e.amount), MaterialTheme.colorScheme.red,
                            Modifier.clickable { onEdit(e) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseSheet(project: Project, entry: Entry?, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    val categories = project.settings.categories
    var date by remember { mutableStateOf(entry?.date ?: today()) }
    var reason by remember { mutableStateOf(entry?.item ?: "") }
    var amount by remember { mutableStateOf(entry?.let { plainMoney(it.amount) } ?: "") }
    var note by remember { mutableStateOf(entry?.note ?: "") }
    val paise = parseMoney(amount)

    fun save() {
        val base = entry ?: Entry(projectId = project.id, date = date, kind = Kind.EXPENSE, amount = 0)
        val saved = base.copy(date = date, item = reason.trim(), amount = paise!!, note = note.trim(), updatedAt = System.currentTimeMillis())
        app.write { save(listOf(saved)) }
    }

    FormSheet(if (entry == null) "Add expense" else "Edit expense", onDismiss, accent = MaterialTheme.colorScheme.red) {
        BigAmountField(amount, { amount = it }, amount.isNotBlank() && (paise ?: 0) <= 0, MaterialTheme.colorScheme.red, focus = entry == null)
        Field(reason, { reason = it }, "What for")
        if (categories.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { c -> FilterChip(selected = reason == c, onClick = { reason = c }, label = { Text(c) }) }
        }
        Field(note, { note = it }, "Note (optional)", imeAction = ImeAction.Done)
        DateButton(date, { date = it })
        SheetActions(
            saveEnabled = reason.isNotBlank() && (paise ?: 0) > 0,
            onSave = { save(); onDismiss() },
            onSaveAndNew = if (entry != null) null else {
                {
                    save()
                    Toast.makeText(context, "Saved ${reason.trim()} ${money(paise!!)}", Toast.LENGTH_SHORT).show()
                    amount = ""; reason = ""; note = ""
                }
            },
            deleteMessage = entry?.let { "Deletes ${it.item.ifBlank { "this expense" }} of ${money(it.amount)}." },
            onDelete = { entry?.let { e -> app.write { delete(e) } }; onDismiss() },
        )
    }
}

// ---- Ledger ----

@Composable
private fun LedgerTab(project: Project, entries: List<Entry>, parties: List<Party>, onParty: (String) -> Unit) {
    val s = project.settings
    val rows = remember(entries, parties, s) {
        parties.map { p -> val lines = ledger(p.id, entries, s); Triple(p, balance(lines), lines.firstOrNull()?.entry?.date) }
    }
    val t = totals(rows.map { it.second })
    val label = s.partyLabel.lowercase()

    LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TotalsCard(
                "You owe", money(t.owed), if (t.owed > 0) MaterialTheme.colorScheme.red else MaterialTheme.colorScheme.onSurface,
                rows = listOfNotNull(
                    if (t.advance > 0) Triple("Paid in advance", money(t.advance), MaterialTheme.colorScheme.green) else null,
                    Triple(s.partiesLabel(), parties.size.toString(), MaterialTheme.colorScheme.onSurface),
                ),
                footer = "Credit · taken: material or work on udhaar, you owe more.\nDebit · paid: money you gave, you owe less.",
            )
        }
        if (parties.isEmpty()) item {
            EmptyState("No ${label}s yet", "Add a $label, then note what you take from them on credit and what you pay them.")
        } else item {
            Panel {
                rows.forEachIndexed { i, (p, b, last) ->
                    if (i > 0) RowDivider()
                    EntryRow(
                        p.name,
                        last?.let { "Last entry ${dayHeading(it)}" } ?: "No entries yet",
                        money(abs(b.due)), dueColor(b.due),
                        Modifier.clickable { onParty(p.id) },
                        below = when {
                            b.due > 0 -> "you owe"
                            b.due < 0 -> "advance"
                            else -> "settled"
                        },
                        leading = { Avatar(p.name) },
                    )
                }
            }
        }
    }
}
