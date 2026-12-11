@file:OptIn(ExperimentalMaterial3Api::class)

package dev.adityaongit.expenses.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Balance
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.LedgerLine
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.Project
import dev.adityaongit.expenses.data.balance
import dev.adityaongit.expenses.data.ledger
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.parseMoney
import dev.adityaongit.expenses.data.plainMoney
import kotlin.math.abs

private sealed interface PartySheetState {
    data class Line(val kind: Kind, val entry: Entry?) : PartySheetState
    data class Day(val date: String) : PartySheetState
    data object Rename : PartySheetState
}

@Composable
fun PartyScreen(projectId: String, partyId: String, nav: NavController) {
    val app = LocalApp.current
    val project = watch(projectId, initial = null) { app.store.project(projectId) }
    val entries = watch(projectId, initial = emptyList()) { app.store.entries(projectId) }
    val parties = watch(projectId, initial = emptyList()) { app.store.parties(projectId) }
    var sheet by remember { mutableStateOf<PartySheetState?>(null) }
    val party = parties.find { it.id == partyId }
    if (project == null || party == null) return

    val s = project.settings
    val lines = remember(entries, s, partyId) { ledger(partyId, entries, s) }
    val b = balance(lines)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(party.name) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to ledger") } },
                actions = { IconButton(onClick = { sheet = PartySheetState.Rename }) { Icon(Icons.Default.Edit, "Rename or delete ${party.name}") } },
            )
        },
        // Two buttons instead of one toggle, so the direction is chosen on purpose.
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp, 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { sheet = PartySheetState.Line(Kind.CREDIT, null) }, modifier = Modifier.weight(1f)) { Text("Credit · taken") }
                    Button(
                        onClick = { sheet = PartySheetState.Line(Kind.DEBIT, null) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.paid, contentColor = MaterialTheme.colorScheme.surface),
                    ) { Text("Debit · paid") }
                }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { BalanceCard(b) }
            if (s.dailyPartyId == partyId) item {
                Text(
                    "Every day's total is added here as a credit. Edit it from its day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (lines.isEmpty()) item {
                Text(
                    "No entries yet. Credit what you take from ${party.name}; debit what you pay them.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(lines, key = { it.entry.id }) { line ->
                LineCard(line) {
                    sheet = line.dayDate?.let { PartySheetState.Day(it) } ?: PartySheetState.Line(line.entry.kind, line.entry)
                }
            }
        }
    }

    when (val sh = sheet) {
        is PartySheetState.Line -> LedgerEntrySheet(project, party, sh.kind, sh.entry, b.due, onDismiss = { sheet = null })
        is PartySheetState.Day -> DaySheet(project, entries, sh.date, edit = true, onDismiss = { sheet = null })
        PartySheetState.Rename -> PartySheet(
            project, parties, party, lines.count { it.dayDate == null },
            onDismiss = { sheet = null },
            onSaved = { sheet = null },
            onDeleted = { sheet = null; nav.popBackStack() },
        )
        null -> {}
    }
}

@Composable
private fun BalanceCard(b: Balance) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                when {
                    b.due > 0 -> "You owe"
                    b.due < 0 -> "Paid in advance"
                    else -> "Settled"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                money(abs(b.due)),
                style = MaterialTheme.typography.headlineMedium.merge(Tabular),
                color = if (b.due < 0) MaterialTheme.colorScheme.paid else MaterialTheme.colorScheme.onSurface,
            )
            Row(Modifier.padding(top = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Credit · taken", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(b.credit), style = MaterialTheme.typography.titleMedium.merge(Tabular))
                }
                Column(Modifier.weight(1f)) {
                    Text("Debit · paid", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(b.debit), style = MaterialTheme.typography.titleMedium.merge(Tabular), color = MaterialTheme.colorScheme.paid)
                }
            }
        }
    }
}

@Composable
private fun LineCard(line: LedgerLine, onClick: () -> Unit) {
    val e = line.entry
    val credit = e.kind == Kind.CREDIT
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (credit) "Credit · taken" else "Debit · paid",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (credit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.paid,
                )
                Text(
                    if (line.dayDate != null) "Daily expenses" else e.note.ifBlank { if (credit) "Taken on credit" else "Payment" },
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(dateLabel(e.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (if (credit) "+" else "−") + money(e.amount),
                    style = MaterialTheme.typography.titleMedium.merge(Tabular),
                    color = if (credit) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.paid,
                )
                Text(
                    dueText(line.dueAfter),
                    style = MaterialTheme.typography.bodySmall.merge(Tabular),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** [currentDue] is what you owe the party now, before this form's change. */
@Composable
private fun LedgerEntrySheet(project: Project, party: Party, initialKind: Kind, entry: Entry?, currentDue: Long, onDismiss: () -> Unit) {
    val app = LocalApp.current
    var kind by remember { mutableStateOf(entry?.kind ?: initialKind) }
    var date by remember { mutableStateOf(entry?.date ?: today()) }
    var amount by remember { mutableStateOf(entry?.let { plainMoney(it.amount) } ?: "") }
    var note by remember { mutableStateOf(entry?.note ?: "") }
    val paise = parseMoney(amount)
    val sign = { k: Kind -> if (k == Kind.CREDIT) 1 else -1 }
    // Due without this entry, then with it as the form shows it.
    val before = currentDue - (entry?.let { sign(it.kind) * it.amount } ?: 0)
    val after = before + sign(kind) * (paise ?: 0)

    FormSheet(if (entry == null) party.name else "Edit entry · ${party.name}", onDismiss) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(kind == Kind.CREDIT, { kind = Kind.CREDIT }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Credit · taken") }
            SegmentedButton(kind == Kind.DEBIT, { kind = Kind.DEBIT }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Debit · paid") }
        }
        Text(
            if (kind == Kind.CREDIT) "Material or work you took from ${party.name} without paying yet. You owe them more."
            else "Money you paid ${party.name}. You owe them less.",
            style = MaterialTheme.typography.bodyMedium,
        )
        DateButton(date, { date = it })
        MoneyField(amount, { amount = it }, "Amount", error = amount.isNotBlank() && (paise ?: 0) <= 0)
        Field(note, { note = it }, if (kind == Kind.CREDIT) "What was taken (optional)" else "Note (optional)", imeAction = ImeAction.Done)
        Column {
            AmountRow("Before", dueText(before), color = MaterialTheme.colorScheme.onSurfaceVariant)
            AmountRow("After saving", dueText(after), MaterialTheme.typography.titleMedium)
        }
        SheetActions(
            saveEnabled = (paise ?: 0) > 0,
            onSave = {
                val base = entry ?: Entry(projectId = project.id, date = date, kind = kind, partyId = party.id, amount = 0)
                val saved = base.copy(date = date, kind = kind, amount = paise!!, note = note.trim(), updatedAt = System.currentTimeMillis())
                app.write { save(listOf(saved)) }
                onDismiss()
            },
            deleteMessage = entry?.let { "Deletes this ${if (it.kind == Kind.CREDIT) "credit" else "debit"} of ${money(it.amount)}." },
            onDelete = { entry?.let { e -> app.write { delete(e) } }; onDismiss() },
        )
    }
}

/** New party when [party] is null, else rename or delete it. Names are unique per project. */
@Composable
fun PartySheet(
    project: Project,
    parties: List<Party>,
    party: Party?,
    entryCount: Int,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit,
    onDeleted: () -> Unit = {},
) {
    val app = LocalApp.current
    val label = project.settings.partyLabel
    var name by remember { mutableStateOf(party?.name ?: "") }
    val taken = parties.any { it.id != party?.id && it.name.trim().equals(name.trim(), ignoreCase = true) }

    FormSheet(if (party == null) "Add ${label.lowercase()}" else "Rename ${label.lowercase()}", onDismiss) {
        Field(name, { name = it }, "Name", error = if (taken) "A ${label.lowercase()} with this name already exists" else null, imeAction = ImeAction.Done)
        SheetActions(
            saveEnabled = name.isNotBlank() && !taken,
            onSave = {
                val saved = (party ?: Party(projectId = project.id, name = "")).copy(name = name.trim(), updatedAt = System.currentTimeMillis())
                app.write { save(saved) }
                onSaved(saved.id)
            },
            deleteMessage = party?.let { "Deletes ${it.name} and their $entryCount ${if (entryCount == 1) "entry" else "entries"}. Days stay as they are." },
            onDelete = { party?.let { p -> app.write { deleteParty(project, p) } }; onDeleted() },
        )
    }
}
