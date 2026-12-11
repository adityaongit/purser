@file:OptIn(ExperimentalMaterial3Api::class)

package dev.adityaongit.expenses.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.Project
import dev.adityaongit.expenses.data.Screen
import dev.adityaongit.expenses.data.Templates
import dev.adityaongit.expenses.data.balance
import dev.adityaongit.expenses.data.ledger
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.totals

private val TemplateHelp = mapOf(
    "Renovation / construction" to "Mistri and majdoor per day, small expenses, thekedar and shop ledgers",
    "Wedding" to "Expenses by category, and what you owe each vendor",
    "Blank" to "Just a list of expenses. Turn on more in settings",
)

@Composable
fun ProjectsScreen(open: (String) -> Unit) {
    val app = LocalApp.current
    // Null until the first read, so the empty state never flashes on launch.
    val projects = watch<List<Project>?>(initial = null) { app.store.projects() }
    val entries = watch(initial = emptyList()) { app.store.allEntries() }
    val parties = watch(initial = emptyList()) { app.store.allParties() }
    var creating by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Hisaab", fontWeight = FontWeight.Bold) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("ADD NEW BOOK", fontWeight = FontWeight.Bold) },
                shape = RoundedCornerShape(16.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (projects == null) return@LazyColumn
            if (projects.isEmpty()) item {
                EmptyState(
                    "Your first book",
                    "Keep each renovation, wedding or site in its own book, with its own rates, categories and vendors.",
                )
            } else item { GroupHeader("Your books") }
            items(projects, key = { it.id }) { p ->
                BookRow(p, entries.filter { it.projectId == p.id }, parties.filter { it.projectId == p.id }) { open(p.id) }
            }
        }
    }
    if (creating) NewProjectSheet(projects.orEmpty(), onDismiss = { creating = false }, onCreated = { creating = false; open(it) })
}

/** Spending and ledger are shown apart, never added: a thekedar's credit can be the same money as the days. */
@Composable
private fun BookRow(p: Project, entries: List<Entry>, parties: List<Party>, onClick: () -> Unit) {
    val s = p.settings
    val spends = Screen.Daily in s.screens || Screen.Expenses in s.screens
    val spent = entries.filter { it.kind == Kind.WORK || it.kind == Kind.EXPENSE }.sumOf { it.amount }
    val t = if (Screen.Ledger in s.screens) totals(parties.map { balance(ledger(it.id, entries, s)) }) else null
    val updated = maxOf(p.updatedAt, entries.maxOfOrNull { it.updatedAt } ?: 0, parties.maxOfOrNull { it.updatedAt } ?: 0)

    Panel(onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.name)
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Updated ${ago(updated)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (spends && t != null && (t.owed > 0 || t.advance > 0)) Text(
                    if (t.owed > 0) "You owe ${money(t.owed)}" else "Advance ${money(t.advance)}",
                    style = MaterialTheme.typography.bodySmall.merge(Tabular),
                    color = if (t.owed > 0) MaterialTheme.colorScheme.red else MaterialTheme.colorScheme.green,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val (amount, label, color) = when {
                    spends -> Triple(spent, "spent", MaterialTheme.colorScheme.onSurface)
                    t != null && t.owed > 0 -> Triple(t.owed, "you owe", MaterialTheme.colorScheme.red)
                    t != null && t.advance > 0 -> Triple(t.advance, "advance", MaterialTheme.colorScheme.green)
                    else -> Triple(0L, "settled", Color.Unspecified)
                }
                Text(money(amount), style = MaterialTheme.typography.titleMedium.merge(Tabular), fontWeight = FontWeight.Bold, color = color)
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NewProjectSheet(projects: List<Project>, onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val app = LocalApp.current
    var name by remember { mutableStateOf("") }
    // Built-in templates first, then "same settings as" each existing book.
    val choices = Templates + projects.map { "Same settings as ${it.name}" to it.settings.copy(dailyPartyId = null) }
    var chosen by remember { mutableIntStateOf(0) }

    FormSheet("Add new book", onDismiss) {
        Field(name, { name = it }, "Book name, like Ghar renovation", imeAction = ImeAction.Done)
        Text("Start from", style = MaterialTheme.typography.titleSmall)
        Column(Modifier.selectableGroup()) {
            choices.forEachIndexed { i, (label, _) ->
                Row(
                    Modifier.fillMaxWidth().selectable(i == chosen, role = Role.RadioButton, onClick = { chosen = i }).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = i == chosen, onClick = null)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                        TemplateHelp[label]?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
        Hint("The book gets its own copy. Change rates, categories and tabs any time in its settings.")
        SheetActions(saveEnabled = name.isNotBlank(), onSave = {
            val p = Project(name = name.trim(), settingsJson = choices[chosen].second.encode())
            app.write { save(p) }
            onCreated(p.id)
        })
    }
}
