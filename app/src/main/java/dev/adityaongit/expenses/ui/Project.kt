@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dev.adityaongit.expenses.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.input.ImeAction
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

private sealed interface ProjectSheet {
    data class Day(val date: String, val edit: Boolean) : ProjectSheet
    data class Expense(val entry: Entry?) : ProjectSheet
    data object NewParty : ProjectSheet
}

@Composable
fun ProjectScreen(id: String, nav: NavController) {
    val app = LocalApp.current
    val project = watch(id, initial = null) { app.store.project(id) }
    val entries = watch(id, initial = emptyList()) { app.store.entries(id) }
    val parties = watch(id, initial = emptyList()) { app.store.parties(id) }
    LaunchedEffect(id) { app.prefs.edit().putString(LAST_PROJECT, id).apply() }
    var tab by rememberSaveable { mutableStateOf<Screen?>(null) }
    var sheet by remember { mutableStateOf<ProjectSheet?>(null) }
    if (project == null) return

    val s = project.settings
    val current = tab?.takeIf { it in s.screens } ?: s.screens.first()
    val openParty = { partyId: String -> nav.navigate(PartyRoute(id, partyId)) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(project.name) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "All projects") }
                },
                actions = {
                    IconButton(onClick = { nav.navigate(SettingsRoute(id)) }) { Icon(Icons.Default.Settings, "Project settings") }
                },
            )
        },
        bottomBar = {
            if (s.screens.size > 1) NavigationBar {
                s.screens.forEach { sc ->
                    NavigationBarItem(
                        selected = sc == current,
                        onClick = { tab = sc },
                        icon = { Icon(sc.icon, null) },
                        label = { Text(sc.label) },
                    )
                }
            }
        },
        floatingActionButton = {
            val (label, open) = when (current) {
                Screen.Daily -> "Add day" to { sheet = ProjectSheet.Day(today(), edit = false) }
                Screen.Expenses -> "Add expense" to { sheet = ProjectSheet.Expense(null) }
                Screen.Ledger -> "Add ${s.partyLabel.lowercase()}" to { sheet = ProjectSheet.NewParty }
            }
            ExtendedFloatingActionButton(onClick = open, icon = { Icon(Icons.Default.Add, null) }, text = { Text(label) })
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (current) {
                Screen.Daily -> DailyTab(
                    project, entries, parties,
                    onDay = { sheet = ProjectSheet.Day(it, edit = true) },
                    onAddToday = { sheet = ProjectSheet.Day(today(), edit = false) },
                    onParty = openParty,
                )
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

private val ListPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp)

// ---- Daily ----

private fun workSummary(work: List<Entry>): String =
    work.groupBy { it.item }.map { (item, rows) -> "${qtyText(rows.sumOf { it.qty })} $item" }.joinToString(" · ")

@Composable
private fun DailyTab(
    project: Project,
    entries: List<Entry>,
    parties: List<Party>,
    onDay: (String) -> Unit,
    onAddToday: () -> Unit,
    onParty: (String) -> Unit,
) {
    val s = project.settings
    val days = remember(entries) { days(entries) }
    val linked = parties.find { it.id == s.dailyPartyId }
    val today = today()

    LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SummaryCard("Total spent", money(days.sumOf { it.total }), "${days.size} ${if (days.size == 1) "day" else "days"}")
        }
        if (linked != null) item {
            val b = balance(ledger(linked.id, entries, s))
            ElevatedCard(onClick = { onParty(linked.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Days are credited to ${linked.name}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(dueText(b.due), style = MaterialTheme.typography.titleLarge.merge(Tabular), color = if (b.due < 0) MaterialTheme.colorScheme.paid else MaterialTheme.colorScheme.onSurface)
                    Text("Credit ${money(b.credit)} · Paid ${money(b.debit)}", style = MaterialTheme.typography.bodyMedium.merge(Tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (days.none { it.date == today }) item {
            val previous = days.firstOrNull { it.date < today && it.work.isNotEmpty() }
            OutlinedCard(onClick = onAddToday, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Add today", style = MaterialTheme.typography.titleMedium)
                        if (previous != null) Text(
                            "Copies ${workSummary(previous.work)} from ${dateLabel(previous.date)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        items(days, key = { it.date }) { DayCard(it, onClick = { onDay(it.date) }) }
    }
}

@Composable
private fun DayCard(d: Day, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AmountRow(dateLabel(d.date), money(d.total), MaterialTheme.typography.titleMedium)
            if (d.work.isNotEmpty()) AmountRow(workSummary(d.work), money(d.work.sumOf { it.amount }))
            d.expenses.forEach { AmountRow(it.item.ifBlank { "Expense" }, money(it.amount)) }
            Text(
                "Running total ${money(d.runningTotal)}",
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

    val work = remember(date) {
        if (edit) {
            val rows = existing.filter { it.kind == Kind.WORK }.sortedBy { it.createdAt }
            rows.map { WorkLine(it.id, it.item, it.rate, it.qty) } +
                s.rateItems.filter { r -> rows.none { it.item == r.name } }.map { WorkLine(newId(), it.name, it.rate, 0.0) }
        } else {
            // A new day copies the counts of the last day before it.
            val previous = if (existing.isEmpty()) days(entries).firstOrNull { it.date < date && it.work.isNotEmpty() } else null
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
            work.forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(line.item, style = MaterialTheme.typography.bodyLarge)
                        Text("${money(line.rate)} a day", style = MaterialTheme.typography.bodySmall.merge(Tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Stepper(line.qty, { line.qty = it }, line.item)
                }
            }
        }
        Text("Expenses", style = MaterialTheme.typography.titleSmall)
        misc.forEachIndexed { i, m ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(m.reason, { m.reason = it }, Modifier.weight(1.3f), label = { Text("What for") }, singleLine = true)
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
        AmountRow(if (edit) "Day total" else "Adding", money(total), MaterialTheme.typography.titleMedium)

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

@Composable
private fun ExpensesTab(entries: List<Entry>, onEdit: (Entry) -> Unit) {
    val rows = remember(entries) {
        entries.filter { it.kind == Kind.EXPENSE }.sortedWith(compareByDescending<Entry> { it.date }.thenByDescending { it.createdAt })
    }
    val byCategory = remember(rows) {
        rows.groupBy { it.item.ifBlank { "Other" } }.mapValues { (_, v) -> v.sumOf { it.amount } }.toList().sortedByDescending { it.second }
    }
    val months = remember(rows) { rows.groupBy { it.date.take(7) } }

    LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SummaryCard("Total spent", money(rows.sumOf { it.amount }), "${rows.size} ${if (rows.size == 1) "expense" else "expenses"}")
        }
        if (byCategory.size > 1) item {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("By category", style = MaterialTheme.typography.titleSmall)
                    byCategory.forEach { (c, amount) -> AmountRow(c, money(amount)) }
                }
            }
        }
        if (rows.isEmpty()) item {
            Text("No expenses yet.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        months.forEach { (month, list) ->
            item(key = month) {
                Box(Modifier.padding(top = 12.dp, bottom = 4.dp)) {
                    AmountRow(monthLabel(month), money(list.sumOf { it.amount }), MaterialTheme.typography.titleSmall)
                }
            }
            items(list, key = { it.id }) { e ->
                ElevatedCard(onClick = { onEdit(e) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.item.ifBlank { "Expense" }, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                listOf(dateLabel(e.date), e.note).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(money(e.amount), style = MaterialTheme.typography.titleMedium.merge(Tabular))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseSheet(project: Project, entry: Entry?, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val categories = project.settings.categories
    var date by remember { mutableStateOf(entry?.date ?: today()) }
    var reason by remember { mutableStateOf(entry?.item ?: "") }
    var amount by remember { mutableStateOf(entry?.let { plainMoney(it.amount) } ?: "") }
    var note by remember { mutableStateOf(entry?.note ?: "") }
    val paise = parseMoney(amount)

    FormSheet(if (entry == null) "Add expense" else "Edit expense", onDismiss) {
        DateButton(date, { date = it })
        Field(reason, { reason = it }, "What for")
        if (categories.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { c -> FilterChip(selected = reason == c, onClick = { reason = c }, label = { Text(c) }) }
        }
        MoneyField(amount, { amount = it }, "Amount", error = amount.isNotBlank() && (paise ?: 0) <= 0)
        Field(note, { note = it }, "Note (optional)", imeAction = ImeAction.Done)
        SheetActions(
            saveEnabled = reason.isNotBlank() && (paise ?: 0) > 0,
            onSave = {
                val base = entry ?: Entry(projectId = project.id, date = date, kind = Kind.EXPENSE, amount = 0)
                val saved = base.copy(date = date, item = reason.trim(), amount = paise!!, note = note.trim(), updatedAt = System.currentTimeMillis())
                app.write { save(listOf(saved)) }
                onDismiss()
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

    LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SummaryCard(
                "You owe in total",
                money(t.owed),
                if (t.advance > 0) "Paid in advance ${money(t.advance)}" else null,
            )
        }
        item { CreditDebitHelp(s.partyLabel.lowercase()) }
        if (parties.isEmpty()) item {
            Text(
                "Add a ${s.partyLabel.lowercase()} first, then record what you take from them on credit and what you pay them.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(rows, key = { it.first.id }) { (p, b, last) ->
            ElevatedCard(onClick = { onParty(p.id) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            last?.let { "Last entry ${dateLabel(it)}" } ?: "No entries yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        dueText(b.due),
                        style = MaterialTheme.typography.titleSmall.merge(Tabular),
                        color = when {
                            b.due < 0 -> MaterialTheme.colorScheme.paid
                            b.due == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditDebitHelp(party: String) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Credit · taken", style = MaterialTheme.typography.labelLarge)
            Text("Material or work you took from a $party without paying yet. You owe them more.", style = MaterialTheme.typography.bodyMedium)
            Text("Debit · paid", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.paid, modifier = Modifier.padding(top = 8.dp))
            Text("Money you paid them. You owe them less.", style = MaterialTheme.typography.bodyMedium)
            Text(
                "You owe = credit − debit. Pay more than you took and it shows as an advance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
