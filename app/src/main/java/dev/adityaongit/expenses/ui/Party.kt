@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package dev.adityaongit.expenses.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.adityaongit.expenses.LocalApp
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

/** Credit adds to what you owe: red. Debit pays it off: green. The same colors as the balance. */
@Composable
private fun Kind.color(): Color = if (this == Kind.CREDIT) MaterialTheme.colorScheme.red else MaterialTheme.colorScheme.green

private val Kind.title get() = if (this == Kind.CREDIT) "Credit · taken" else "Debit · paid"

@Composable
fun PartyScreen(projectId: String, partyId: String, nav: NavController) {
    val app = LocalApp.current
    val project = watch(projectId, initial = null) { app.store.project(projectId) }
    val entries = watch<List<Entry>?>(projectId, initial = null) { app.store.entries(projectId) }
    val parties = watch(projectId, initial = emptyList()) { app.store.parties(projectId) }
    var sheet by remember { mutableStateOf<PartySheetState?>(null) }
    val party = parties.find { it.id == partyId }
    if (project == null || party == null || entries == null) return

    val s = project.settings
    val lines = remember(entries, s, partyId) { ledger(partyId, entries, s) }
    val b = balance(lines)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(party.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to ${s.partiesLabel().lowercase()}") } },
                actions = { IconButton(onClick = { sheet = PartySheetState.Rename }) { Icon(Icons.Default.Edit, "Rename or delete ${party.name}") } },
            )
        },
        // Two buttons instead of one toggle, so the direction is chosen on purpose.
        bottomBar = {
            ActionBar {
                ActionButton("Credit · taken", null, SolidRed, { sheet = PartySheetState.Line(Kind.CREDIT, null) }, iconText = "+")
                ActionButton("Debit · paid", null, SolidGreen, { sheet = PartySheetState.Line(Kind.DEBIT, null) }, iconText = "−")
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                TotalsCard(
                    when {
                        b.due > 0 -> "You owe"
                        b.due < 0 -> "Paid in advance"
                        else -> "Settled"
                    },
                    money(abs(b.due)), dueColor(b.due),
                    rows = listOf(
                        Triple("Credit · taken", money(b.credit), MaterialTheme.colorScheme.red),
                        Triple("Debit · paid", money(b.debit), MaterialTheme.colorScheme.green),
                    ),
                    footer = if (s.dailyPartyId == partyId) "Every day's total is added here as a credit. Edit it from its day." else null,
                )
            }
            if (lines.isEmpty()) item {
                EmptyState("No entries yet", "Credit what you take from ${party.name} on udhaar. Debit what you pay them.")
            }
            lines.groupBy { it.entry.date }.forEach { (date, list) ->
                stickyHeader(key = "d$date") { GroupHeader(dayHeading(date)) }
                item(key = "p$date") {
                    Panel {
                        list.forEachIndexed { i, line ->
                            if (i > 0) RowDivider()
                            LineRow(line) {
                                sheet = line.dayDate?.let { PartySheetState.Day(it) } ?: PartySheetState.Line(line.entry.kind, line.entry)
                            }
                        }
                    }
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

/** One ledger line, with what you owe after it, like a bank passbook. */
@Composable
private fun LineRow(line: LedgerLine, onClick: () -> Unit) {
    val e = line.entry
    val credit = e.kind == Kind.CREDIT
    EntryRow(
        title = if (line.dayDate != null) "Daily expenses" else e.note.ifBlank { if (credit) "Taken on credit" else "Payment" },
        subtitle = null,
        amount = (if (credit) "+" else "−") + money(e.amount),
        amountColor = e.kind.color(),
        modifier = Modifier.clickable(onClick = onClick),
        below = dueText(line.dueAfter),
        tags = { Tag(e.kind.title, e.kind.color(), e.kind.color().copy(alpha = 0.12f)) },
    )
}

/** [currentDue] is what you owe the party now, before this form's change. */
@Composable
private fun LedgerEntrySheet(project: Project, party: Party, initialKind: Kind, entry: Entry?, currentDue: Long, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    var kind by remember { mutableStateOf(entry?.kind ?: initialKind) }
    var date by remember { mutableStateOf(entry?.date ?: today()) }
    var amount by remember { mutableStateOf(entry?.let { plainMoney(it.amount) } ?: "") }
    var note by remember { mutableStateOf(entry?.note ?: "") }
    val paise = parseMoney(amount)
    val sign = { k: Kind -> if (k == Kind.CREDIT) 1 else -1 }
    // Due without this entry, then with it as the form shows it.
    val before = currentDue - (entry?.let { sign(it.kind) * it.amount } ?: 0)
    val after = before + sign(kind) * (paise ?: 0)
    val color = kind.color()

    fun save() {
        val base = entry ?: Entry(projectId = project.id, date = date, kind = kind, partyId = party.id, amount = 0)
        val saved = base.copy(date = date, kind = kind, amount = paise!!, note = note.trim(), updatedAt = System.currentTimeMillis())
        app.write { save(listOf(saved)) }
    }

    FormSheet((if (entry == null) "" else "Edit ") + kind.title + " · " + party.name, onDismiss, accent = color) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf(Kind.CREDIT, Kind.DEBIT).forEachIndexed { i, k ->
                SegmentedButton(
                    selected = kind == k,
                    onClick = { kind = k },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                    colors = SegmentedButtonDefaults.colors(activeContainerColor = k.color().copy(alpha = 0.14f), activeContentColor = k.color()),
                ) { Text(k.title, fontWeight = if (kind == k) FontWeight.SemiBold else FontWeight.Normal) }
            }
        }
        Hint(
            if (kind == Kind.CREDIT) "Material or work you took from ${party.name} without paying yet. You owe them more."
            else "Money you paid ${party.name}. You owe them less.",
        )
        BigAmountField(amount, { amount = it }, amount.isNotBlank() && (paise ?: 0) <= 0, color, focus = entry == null)
        Field(note, { note = it }, if (kind == Kind.CREDIT) "What was taken (optional)" else "Note, like UPI or cash (optional)", imeAction = ImeAction.Done)
        DateButton(date, { date = it })
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AmountRow("Now", dueText(before), color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountRow("After saving", dueText(after), MaterialTheme.typography.titleMedium, dueColor(after))
            }
        }
        SheetActions(
            saveEnabled = (paise ?: 0) > 0,
            onSave = { save(); onDismiss() },
            onSaveAndNew = if (entry != null) null else {
                {
                    save()
                    Toast.makeText(context, "Saved ${kind.title.lowercase()} ${money(paise!!)}", Toast.LENGTH_SHORT).show()
                    amount = ""; note = ""
                }
            },
            deleteMessage = entry?.let { "Deletes this ${if (it.kind == Kind.CREDIT) "credit" else "debit"} of ${money(it.amount)}." },
            onDelete = { entry?.let { e -> app.write { delete(e) } }; onDismiss() },
            color = if (kind == Kind.CREDIT) SolidRed else SolidGreen,
        )
    }
}

/** New party when [party] is null, else rename or delete it. Names are unique per book. */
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
