package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.adityaongit.expenses.App
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.BookSettings
import dev.adityaongit.expenses.data.categories
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.withCategory
import dev.adityaongit.expenses.ui.category.CategoryDisc
import dev.adityaongit.expenses.ui.category.CategorySheet
import dev.adityaongit.expenses.ui.category.NewTile
import dev.adityaongit.expenses.ui.category.TileItem
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.RowsScreen
import dev.adityaongit.expenses.ui.kit.watch
import kotlinx.coroutines.flow.first

/** The book's categories: add, rename, restyle and remove them. */
@Composable
fun BookCategoriesScreen(id: String, nav: NavController) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val book = watch(id, initial = null) { app.store.book(id) } ?: return
    val entries = watch(id, initial = emptyList()) { app.store.entries(id) }
    val s = book.settings
    // The category being renamed or removed; "" for a new one.
    var category by remember { mutableStateOf<String?>(null) }

    RowsScreen("Categories", { nav.back() }) { CategoryTiles(s) { category = it } }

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
                        app.change(book, s.withoutCategory(old))
                        category = null
                        notifier.show("Removed $old") { app.restoreCategory(id, old, s) }
                    }),
        ) { name ->
            if (old.isEmpty()) app.change(book, s.withCategory(name))
            else if (name != old)
                app.change(book, s.withCategoryRenamed(old, name), mapOf(old to name))
            category = null
        }
    }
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
