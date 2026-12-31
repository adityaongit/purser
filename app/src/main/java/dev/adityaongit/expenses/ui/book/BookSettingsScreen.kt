package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.ClockCounterClockwise
import com.adamglin.phosphoricons.bold.CreditCard
import com.adamglin.phosphoricons.bold.FileCsv
import com.adamglin.phosphoricons.bold.ListChecks
import com.adamglin.phosphoricons.bold.PencilSimple
import com.adamglin.phosphoricons.bold.PiggyBank
import com.adamglin.phosphoricons.bold.Shapes
import com.adamglin.phosphoricons.bold.Trash
import com.adamglin.phosphoricons.bold.User
import dev.adityaongit.expenses.ActivityRoute
import dev.adityaongit.expenses.App
import dev.adityaongit.expenses.BookCategoriesRoute
import dev.adityaongit.expenses.EntryFormRoute
import dev.adityaongit.expenses.HomeRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.BookSettings
import dev.adityaongit.expenses.data.categories
import dev.adityaongit.expenses.data.csv
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.lines
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.plural
import dev.adityaongit.expenses.ui.category.TintRow
import dev.adityaongit.expenses.ui.home.delete
import dev.adityaongit.expenses.ui.home.rename
import dev.adityaongit.expenses.ui.kit.ConfirmDelete
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.NameSheet
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.RowsScreen
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.ToggleRow
import dev.adityaongit.expenses.ui.kit.rememberCsvSaver
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.settings.icon
import dev.adityaongit.expenses.ui.theme.tint

/** A book's settings. Each change is saved as it is made. */
@Composable
fun BookSettingsScreen(id: String, nav: NavController) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val book = watch(id, initial = null) { app.store.book(id) }
    val parties = watch(id, initial = emptyList()) { app.store.parties(id) }
    val entries = watch(id, initial = emptyList()) { app.store.entries(id) }
    val saveCsv = rememberCsvSaver()
    if (book == null) return
    val s = book.settings
    val contents = "${entriesLabel(entries.size)} and ${plural(parties.size, "party", "parties")}"
    var budgeting by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

    RowsScreen("Book settings", { nav.back() }) {
        PageRow(onClick = { renaming = true }) {
            SettingRow(PhosphorIcons.Bold.PencilSimple, "Name", value = book.name, arrow = true)
        }
        PageRow {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
                Text(
                    "Colour",
                    Modifier.padding(horizontal = 2.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
                TintRow(book.tint, Modifier.padding(top = 10.dp)) {
                    app.change(book, s.copy(tint = it))
                }
            }
        }

        GroupHeader("Entries")
        PageRow(onClick = { nav.navigate(BookCategoriesRoute(id)) }) {
            SettingRow(
                PhosphorIcons.Bold.Shapes,
                "Categories",
                value = "${s.categories.size}",
                arrow = true,
            )
        }
        PageRow(onClick = { budgeting = true }) {
            SettingRow(
                PhosphorIcons.Bold.PiggyBank,
                "Budget",
                if (s.categoryBudgets.isNotEmpty())
                    "With limits for ${s.categoryBudgets.size} categories"
                else null,
                value =
                    if (s.budget > 0) money(s.budget) + (if (s.budgetMonthly) " a month" else "")
                    else "Not set",
                arrow = true,
            )
        }
        PageRow(onClick = { nav.navigate(EntryFormRoute(id)) }) {
            SettingRow(PhosphorIcons.Bold.ListChecks, "Entry form", arrow = true)
        }

        GroupHeader("Data")
        PageRow(onClick = { nav.navigate(ActivityRoute(id)) }) {
            SettingRow(
                PhosphorIcons.Bold.ClockCounterClockwise,
                "Activity",
                "Every add, edit, delete and move",
                arrow = true,
            )
        }
        PageRow(
            onClick = {
                saveCsv(book.name, "Exported ${entriesLabel(entries.size)}") {
                    csv(lines(entries), parties)
                }
            }
        ) {
            SettingRow(PhosphorIcons.Bold.FileCsv, "Export CSV", "For Sheets or Excel")
        }
        PageRow(onClick = { confirmDelete = true }) {
            SettingRow(PhosphorIcons.Bold.Trash, "Delete book", contents, danger = true)
        }
    }

    if (renaming)
        NameSheet("Rename book", book.name, "Book name", null, { renaming = false }) { name ->
            app.rename(book, name)
            renaming = false
        }
    if (budgeting) BudgetSheet(book, entries, onDismiss = { budgeting = false })
    if (confirmDelete)
        ConfirmDelete(
            "Delete ${book.name}?",
            "Deletes $contents for good. Export a CSV first to keep a copy.",
            onDismiss = { confirmDelete = false },
            onDelete = {
                confirmDelete = false
                app.delete(book, notifier)
                nav.popBackStack(HomeRoute, inclusive = false)
            },
        )
}

/** What the form for a new entry asks for. */
@Composable
fun EntryFormScreen(id: String, nav: NavController) {
    val app = LocalApp.current
    val book = watch(id, initial = null) { app.store.book(id) } ?: return
    val s = book.settings

    @Composable
    fun AskFor(icon: ImageVector, label: String, on: Boolean, change: (Boolean) -> BookSettings) =
        PageRow {
            ToggleRow(icon, label, null, on) { app.change(book, change(it)) }
        }

    RowsScreen("Entry form", { nav.back() }) {
        GroupHeader("Ask for")
        AskFor(PhosphorIcons.Bold.Shapes, "Category", s.showCategory) { s.copy(showCategory = it) }
        AskFor(PhosphorIcons.Bold.CreditCard, "Paid with", s.showMode) { s.copy(showMode = it) }
        AskFor(PhosphorIcons.Bold.User, "Party", s.showParty) { s.copy(showParty = it) }
    }
}

/** Saves [new] settings for the book, and the categories in its entries that were renamed. */
fun App.change(book: Book, new: BookSettings, renames: Map<String, String> = emptyMap()) = write {
    saveSettings(book.with(new), renames)
}
