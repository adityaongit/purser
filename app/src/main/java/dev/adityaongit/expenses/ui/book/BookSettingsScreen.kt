package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.adamglin.phosphoricons.bold.PencilSimple
import com.adamglin.phosphoricons.bold.PiggyBank
import com.adamglin.phosphoricons.bold.Shapes
import com.adamglin.phosphoricons.bold.Trash
import com.adamglin.phosphoricons.bold.User
import dev.adityaongit.expenses.ActivityRoute
import dev.adityaongit.expenses.App
import dev.adityaongit.expenses.HomeRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.BookSettings
import dev.adityaongit.expenses.data.categories
import dev.adityaongit.expenses.data.csv
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.lines
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.plural
import dev.adityaongit.expenses.data.withCategory
import dev.adityaongit.expenses.ui.category.CategoryDisc
import dev.adityaongit.expenses.ui.category.CategorySheet
import dev.adityaongit.expenses.ui.category.NewTile
import dev.adityaongit.expenses.ui.category.TileItem
import dev.adityaongit.expenses.ui.category.TintRow
import dev.adityaongit.expenses.ui.home.delete
import dev.adityaongit.expenses.ui.home.rename
import dev.adityaongit.expenses.ui.kit.ConfirmDelete
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.NameSheet
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.ToggleRow
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.rememberCsvSaver
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.settings.icon
import dev.adityaongit.expenses.ui.theme.tint
import kotlinx.coroutines.flow.first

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
    // The category being renamed or removed; "" for a new one.
    var category by remember { mutableStateOf<String?>(null) }
    fun change(new: BookSettings, renames: Map<String, String> = emptyMap()) = app.write {
        saveSettings(book.with(new), renames)
    }

    Screen("Book settings", onBack = { nav.back() }) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(listPadding(pad))) {
            LargeTitle("Book settings")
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
                    TintRow(book.tint, Modifier.padding(top = 10.dp)) { change(s.copy(tint = it)) }
                }
            }

            GroupHeader("Categories")
            CategoryTiles(s) { category = it }

            GroupHeader("Budget")
            PageRow(onClick = { budgeting = true }) {
                SettingRow(
                    PhosphorIcons.Bold.PiggyBank,
                    "Budget",
                    if (s.categoryBudgets.isNotEmpty())
                        "With limits for ${s.categoryBudgets.size} categories"
                    else null,
                    value =
                        if (s.budget > 0)
                            money(s.budget) + (if (s.budgetMonthly) " a month" else "")
                        else "Not set",
                    arrow = true,
                )
            }

            GroupHeader("Ask for in the entry form")
            AskFor(PhosphorIcons.Bold.Shapes, "Category", s.showCategory) {
                change(s.copy(showCategory = it))
            }
            AskFor(PhosphorIcons.Bold.CreditCard, "Paid with", s.showMode) {
                change(s.copy(showMode = it))
            }
            AskFor(PhosphorIcons.Bold.User, "Party", s.showParty) { change(s.copy(showParty = it)) }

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
                SettingRow(
                    PhosphorIcons.Bold.Trash,
                    "Delete book",
                    contents,
                    danger = true,
                )
            }
        }
    }

    if (renaming)
        NameSheet("Rename book", book.name, "Book name", null, { renaming = false }) { name ->
            app.rename(book, name)
            renaming = false
        }
    category?.let { old ->
        CategorySheet(
            old,
            s.categories,
            entries.count { it.item == old },
            onDismiss = { category = null },
            onRemove =
                if (old.isEmpty()) null
                else
                    ({
                        change(s.withoutCategory(old))
                        category = null
                        notifier.show("Removed $old") { app.restoreCategory(id, old, s) }
                    }),
        ) { name ->
            if (old.isEmpty()) change(s.withCategory(name))
            else if (name != old) change(s.withCategoryRenamed(old, name), mapOf(old to name))
            category = null
        }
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

/** The book's categories, with any limits, and a last tile for a new one: [onEdit] gets "". */
@Composable
private fun CategoryTiles(s: BookSettings, onEdit: (String) -> Unit) = Column {
    // Four across; a lazy grid can't measure itself inside a scrolling page.
    (s.categories + "").chunked(4).forEach { row ->
        Row {
            row.forEach { c ->
                Box(Modifier.weight(1f)) {
                    if (c.isEmpty()) NewTile("New") { onEdit("") }
                    else
                        TileItem(
                            c,
                            s.categoryBudgets[c]?.let(::money),
                            false,
                            { CategoryDisc(c, 48.dp) },
                        ) {
                            onEdit(c)
                        }
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun AskFor(icon: ImageVector, label: String, on: Boolean, onChange: (Boolean) -> Unit) =
    PageRow {
        ToggleRow(icon, label, null, on, onChange = onChange)
    }

private fun BookSettings.withoutCategory(name: String) =
    copy(categories = categories - name, categoryBudgets = categoryBudgets - name)

private fun BookSettings.withCategoryRenamed(old: String, new: String) =
    copy(
        categories = categories.map { if (it == old) new else it },
        categoryBudgets = categoryBudgets.mapKeys { (k, _) -> if (k == old) new else k },
    )

/**
 * Puts back a removed [category] with the budget it had in [before], leaving later changes alone.
 */
private fun App.restoreCategory(bookId: String, category: String, before: BookSettings) = write {
    val book = book(bookId).first() ?: return@write
    val now = book.settings.withCategory(category)
    val budget = before.categoryBudgets[category]?.let { mapOf(category to it) }.orEmpty()
    save(book.with(now.copy(categoryBudgets = now.categoryBudgets + budget)))
}
