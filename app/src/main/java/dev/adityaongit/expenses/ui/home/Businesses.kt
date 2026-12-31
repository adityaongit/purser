package dev.adityaongit.expenses.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.room.Delete
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CaretDown
import com.adamglin.phosphoricons.bold.Check
import com.adamglin.phosphoricons.bold.DotsThree
import com.adamglin.phosphoricons.bold.PencilSimple
import com.adamglin.phosphoricons.bold.Plus
import com.adamglin.phosphoricons.bold.Storefront
import com.adamglin.phosphoricons.bold.Trash
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Business
import dev.adityaongit.expenses.data.plural
import dev.adityaongit.expenses.ui.kit.Avatar
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.kit.ConfirmDelete
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Menu
import dev.adityaongit.expenses.ui.kit.MenuItem
import dev.adityaongit.expenses.ui.kit.NameSheet
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.PillIcon
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.Sheet
import dev.adityaongit.expenses.ui.kit.tap

/** The open business at the start of the home bar, tapped to switch. */
@Composable
fun BusinessTitle(name: String, onClick: () -> Unit) {
    Row(
        Modifier.tap("Switch business", onClick = onClick).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(name, 34)
        Text(
            name,
            Modifier.padding(start = 10.dp).widthIn(max = 150.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            PhosphorIcons.Bold.CaretDown,
            null,
            Modifier.padding(start = 2.dp).size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private sealed interface BusinessAction {
    data object New : BusinessAction

    data class Rename(val b: Business) : BusinessAction

    data class Delete(val b: Business) : BusinessAction
}

/**
 * Lists the businesses with their book counts. Pick one to see its books, or add, rename or delete
 * one.
 */
@Composable
fun BusinessSheet(
    businesses: List<Business>,
    current: String?,
    books: List<Book>,
    onDismiss: () -> Unit,
    onPick: (Business) -> Unit,
) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    var action by remember { mutableStateOf<BusinessAction?>(null) }
    Sheet("Businesses", onDismiss) {
        LazyColumn(
            Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            items(businesses, key = { it.id }) { b ->
                val n = books.count { it.businessId == b.id }
                var menu by remember { mutableStateOf(false) }
                PageRow(onClick = { onPick(b) }) {
                    SettingRow(
                        PhosphorIcons.Bold.Storefront,
                        b.name,
                        plural(n, "book"),
                    ) {
                        if (b.id == current)
                            Icon(
                                PhosphorIcons.Bold.Check,
                                "Open now",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        Box {
                            PillIcon(PhosphorIcons.Bold.DotsThree, "More for ${b.name}", 30.dp) {
                                menu = true
                            }
                            Menu(menu, b.name, { menu = false }) {
                                MenuItem("Rename", PhosphorIcons.Bold.PencilSimple) {
                                    menu = false
                                    action = BusinessAction.Rename(b)
                                }
                                // The last business stays, so there is always somewhere to put
                                // books.
                                if (businesses.size > 1)
                                    MenuItem("Delete", PhosphorIcons.Bold.Trash, danger = true) {
                                        menu = false
                                        action = BusinessAction.Delete(b)
                                    }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(16.dp)) {
            BigButton("New business", PhosphorIcons.Bold.Plus) { action = BusinessAction.New }
        }
    }

    when (val a = action) {
        BusinessAction.New ->
            NameSheet(
                "New business",
                null,
                "Business name",
                "Like Home, Shop or Office. Each has its own books.",
                { action = null },
            ) { name ->
                val b = Business(name = name)
                app.write { save(b) }
                action = null
                onPick(b)
            }
        is BusinessAction.Rename ->
            NameSheet("Rename business", a.b.name, "Business name", null, { action = null }) { name
                ->
                app.write { save(a.b.copy(name = name)) }
                action = null
            }
        is BusinessAction.Delete -> {
            val n = books.count { it.businessId == a.b.id }
            ConfirmDelete(
                "Delete ${a.b.name}?",
                if (n == 0) "It has no books."
                else
                    "Deletes its ${plural(n, "book")}, with all entries and parties, for good. Export a backup first to keep a copy.",
                onDismiss = { action = null },
                onDelete = {
                    app.write { delete(a.b) }
                    notifier.show("Deleted ${a.b.name}")
                    action = null
                },
            )
        }
        null -> {}
    }
}
