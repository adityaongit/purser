@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dev.adityaongit.expenses.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.adityaongit.expenses.LAST_PROJECT
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.ProjectsRoute
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.RateItem
import dev.adityaongit.expenses.data.Screen
import dev.adityaongit.expenses.data.csv
import dev.adityaongit.expenses.data.parseMoney
import dev.adityaongit.expenses.data.plainMoney

private class RateRow(name: String, rate: String) {
    var name by mutableStateOf(name)
    var rate by mutableStateOf(rate)
}

private val screenHelp = mapOf(
    Screen.Daily to "Workers per day and small expenses",
    Screen.Expenses to "A list of expenses by category",
    Screen.Ledger to "What you owe each vendor",
)

@Composable
fun SettingsScreen(id: String, nav: NavController) {
    val app = LocalApp.current
    val project = watch(id, initial = null) { app.store.project(id) }
    val parties = watch(id, initial = emptyList()) { app.store.parties(id) }
    val entries = watch(id, initial = emptyList()) { app.store.entries(id) }
    if (project == null) return
    val s0 = project.settings

    // An editable copy; nothing is saved until Save.
    var name by remember { mutableStateOf(project.name) }
    var screens by remember { mutableStateOf(s0.screens.toSet()) }
    val rates = remember { s0.rateItems.map { RateRow(it.name, plainMoney(it.rate)) }.toMutableStateList() }
    val categories = remember { s0.categories.toMutableStateList() }
    var newCategory by remember { mutableStateOf("") }
    var partyLabel by remember { mutableStateOf(s0.partyLabel) }
    var dailyParty by remember { mutableStateOf(s0.dailyPartyId) }
    var confirmDelete by remember { mutableStateOf(false) }

    val rateNames = rates.map { it.name.trim().lowercase() }
    val ratesValid = rates.all { it.name.isNotBlank() && (parseMoney(it.rate) ?: 0) > 0 } && rateNames.size == rateNames.toSet().size
    val valid = name.isNotBlank() && screens.isNotEmpty() && ratesValid && partyLabel.isNotBlank()
    val label = partyLabel.trim().ifBlank { "Vendor" }.lowercase()

    val export = rememberCsvExport(entries, parties)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Book settings") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back without saving") } },
                actions = {
                    TextButton(enabled = valid, onClick = {
                        val settings = s0.copy(
                            screens = Screen.entries.filter { it in screens },
                            rateItems = rates.map { RateItem(it.name.trim(), parseMoney(it.rate)!!) },
                            categories = categories.toList(),
                            partyLabel = partyLabel.trim(),
                            dailyPartyId = dailyParty,
                        )
                        val saved = project.copy(name = name.trim(), settingsJson = settings.encode(), updatedAt = System.currentTimeMillis())
                        app.write { save(saved) }
                        nav.popBackStack()
                    }) { Text("Save") }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Field(name, { name = it }, "Book name", error = if (name.isBlank()) "Enter a name" else null)

            Section("Tabs")
            Column {
                Screen.entries.forEach { sc ->
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(sc in screens, role = Role.Checkbox, onValueChange = { screens = if (it) screens + sc else screens - sc })
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = sc in screens, onCheckedChange = null)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(sc.label, style = MaterialTheme.typography.bodyLarge)
                            Text(screenHelp.getValue(sc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (screens.isEmpty()) Text("Keep at least one tab.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            if (Screen.Daily in screens) {
                Section("Paid per day")
                rates.forEachIndexed { i, r ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(r.name, { r.name = it }, Modifier.weight(1.2f), label = { Text("Name") }, singleLine = true, isError = r.name.isBlank())
                        MoneyField(r.rate, { r.rate = it }, "Per day", Modifier.weight(1f), error = (parseMoney(r.rate) ?: 0) <= 0)
                        IconButton(onClick = { rates.removeAt(i) }) { Icon(Icons.Default.Close, "Remove ${r.name}") }
                    }
                }
                if (!ratesValid && rates.isNotEmpty()) Text("Each needs a different name and a rate.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { rates.add(RateRow("", "")) }) { Icon(Icons.Default.Add, null); Spacer(Modifier.size(8.dp)); Text("Add worker type") }
                Help("A new rate applies to days you add from now on. Saved days keep the rate they were saved with.")
            }

            Section("Expense categories")
            if (categories.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { c ->
                    InputChip(
                        selected = false,
                        onClick = { categories.remove(c) },
                        label = { Text(c) },
                        trailingIcon = { Icon(Icons.Default.Close, "Remove $c", Modifier.size(InputChipDefaults.IconSize)) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(newCategory, { newCategory = it }, "New category", Modifier.weight(1f), imeAction = ImeAction.Done)
                TextButton(
                    enabled = newCategory.isNotBlank() && categories.none { it.equals(newCategory.trim(), ignoreCase = true) },
                    onClick = { categories.add(newCategory.trim()); newCategory = "" },
                ) { Text("Add") }
            }
            Help("Shown as quick picks when you add an expense. Removing one leaves past expenses as they are.")

            if (Screen.Ledger in screens) {
                Section("Ledger")
                Field(partyLabel, { partyLabel = it }, "Call them", error = if (partyLabel.isBlank()) "For example Vendor, Supplier or Thekedar" else null)
                if (Screen.Daily in screens) {
                    Text("Credit daily expenses to", style = MaterialTheme.typography.titleSmall)
                    Column(Modifier.selectableGroup()) {
                        (listOf(null to "No one") + parties.map { it.id to it.name }).forEach { (pid, pname) ->
                            Row(
                                Modifier.fillMaxWidth().selectable(dailyParty == pid, role = Role.RadioButton, onClick = { dailyParty = pid }).padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = dailyParty == pid, onClick = null)
                                Text(pname, Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                    Help(
                        "For a thekedar who pays the workers and small expenses and is paid by you every few days: " +
                            "each day's total is added to their ledger as a credit, and what you pay them is a debit." +
                            if (parties.isEmpty()) " Add the $label in the Ledger tab first." else "",
                    )
                }
            }

            Section("Export")
            OutlinedButton(onClick = { export(project.name) }) { Text("Export CSV") }
            Help("Every entry as one row: date, type, $label, item, quantity, rate, amount and note. Opens in Google Sheets or Excel.")

            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            TextButton(onClick = { confirmDelete = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text("Delete book")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) ConfirmDelete(
        "Deletes ${project.name} with its ${entries.size} entries and ${parties.size} ${label}s. Export a CSV first if you want a copy. This cannot be undone.",
        onDismiss = { confirmDelete = false },
        onDelete = {
            confirmDelete = false
            app.prefs.edit().remove(LAST_PROJECT).apply()
            app.write { delete(project) }
            nav.popBackStack(ProjectsRoute, inclusive = false)
        },
    )
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun Help(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Saves every entry as a CSV file where the user picks. Call the result with the book's name. */
@Composable
fun rememberCsvExport(entries: List<Entry>, parties: List<Party>): (String) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // The byte order mark makes Excel read names in Hindi and other scripts correctly.
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)!!.use { it.write(("\uFEFF" + csv(entries, parties)).toByteArray()) }
        }.isSuccess
        Toast.makeText(context, if (ok) "Exported ${entries.size} entries" else "Could not save the file", Toast.LENGTH_SHORT).show()
    }
    return { name -> launcher.launch("${name.trim()}.csv") }
}
