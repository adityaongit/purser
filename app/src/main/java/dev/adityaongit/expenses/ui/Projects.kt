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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ElevatedCard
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
import androidx.compose.ui.semantics.Role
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

@Composable
fun ProjectsScreen(open: (String) -> Unit) {
    val app = LocalApp.current
    val projects = watch(initial = emptyList()) { app.store.projects() }
    val entries = watch(initial = emptyList()) { app.store.allEntries() }
    val parties = watch(initial = emptyList()) { app.store.allParties() }
    var creating by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Projects") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("New project") },
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (projects.isEmpty()) item {
                Text(
                    "Keep each renovation, wedding or site in its own project, with its own rates, categories and vendors.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(projects, key = { it.id }) { p ->
                ElevatedCard(onClick = { open(p.id) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            summary(p, entries.filter { it.projectId == p.id }, parties.filter { it.projectId == p.id }),
                            style = MaterialTheme.typography.bodyMedium.merge(Tabular),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    if (creating) NewProjectSheet(projects, onDismiss = { creating = false }, onCreated = { creating = false; open(it) })
}

/** Spending and ledger are shown apart, never added: a thekedar's credit can be the same money as the days. */
private fun summary(p: Project, entries: List<Entry>, parties: List<Party>): String {
    val s = p.settings
    val parts = mutableListOf<String>()
    if (Screen.Daily in s.screens || Screen.Expenses in s.screens) {
        parts += "Spent " + money(entries.filter { it.kind == Kind.WORK || it.kind == Kind.EXPENSE }.sumOf { it.amount })
    }
    if (Screen.Ledger in s.screens) {
        val t = totals(parties.map { balance(ledger(it.id, entries, s)) })
        parts += "You owe " + money(t.owed)
        if (t.advance > 0) parts += "Advance " + money(t.advance)
    }
    return parts.joinToString(" · ")
}

@Composable
private fun NewProjectSheet(projects: List<Project>, onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val app = LocalApp.current
    var name by remember { mutableStateOf("") }
    // Built-in templates first, then "same settings as" each existing project.
    val choices = Templates + projects.map { "Same settings as ${it.name}" to it.settings.copy(dailyPartyId = null) }
    var chosen by remember { mutableIntStateOf(0) }

    FormSheet("New project", onDismiss) {
        Field(name, { name = it }, "Name", imeAction = ImeAction.Done)
        Text("Start from", style = MaterialTheme.typography.titleSmall)
        Column(Modifier.selectableGroup()) {
            choices.forEachIndexed { i, (label, _) ->
                Row(
                    Modifier.fillMaxWidth().selectable(i == chosen, role = Role.RadioButton, onClick = { chosen = i }).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = i == chosen, onClick = null)
                    Text(label, Modifier.padding(start = 12.dp))
                }
            }
        }
        Text(
            "The project gets its own copy. Change rates, categories and tabs any time in its settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SheetActions(saveEnabled = name.isNotBlank(), onSave = {
            val p = Project(name = name.trim(), settingsJson = choices[chosen].second.encode())
            app.write { save(p) }
            onCreated(p.id)
        })
    }
}
