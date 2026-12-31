package dev.adityaongit.expenses.ui.home

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CalendarBlank
import com.adamglin.phosphoricons.bold.Clock
import com.adamglin.phosphoricons.bold.CopySimple
import com.adamglin.phosphoricons.bold.PencilSimple
import com.adamglin.phosphoricons.bold.TextAa
import com.adamglin.phosphoricons.bold.Trash
import com.adamglin.phosphoricons.bold.TrendDown
import com.adamglin.phosphoricons.bold.TrendUp
import dev.adityaongit.expenses.App
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Activity
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.BookSettings
import dev.adityaongit.expenses.data.BookSort
import dev.adityaongit.expenses.data.BookSummary
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.plural
import dev.adityaongit.expenses.data.summary
import dev.adityaongit.expenses.ui.kit.BookIcon
import dev.adityaongit.expenses.ui.kit.ConfirmDelete
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Menu
import dev.adityaongit.expenses.ui.kit.MenuItem
import dev.adityaongit.expenses.ui.kit.NameSheet
import dev.adityaongit.expenses.ui.kit.Notifier
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.ago
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular
import dev.adityaongit.expenses.ui.theme.Tints
import dev.adityaongit.expenses.ui.theme.tint

/** A book as home lists it: where it stands, and when anything in it last changed. */
data class BookLine(val book: Book, val sum: BookSummary, val updated: Long)

fun bookLines(books: List<Book>, entries: List<Entry>, parties: List<Party>): List<BookLine> {
    val entriesOf = entries.groupBy { it.bookId }
    val partiesOf = parties.groupBy { it.bookId }
    return books.map { book ->
        val own = entriesOf[book.id].orEmpty()
        val changes = own.map { it.updatedAt } + partiesOf[book.id].orEmpty().map { it.updatedAt }
        BookLine(
            book,
            summary(own, book.settings),
            updated = maxOf(book.updatedAt, changes.maxOrNull() ?: 0),
        )
    }
}

fun List<BookLine>.sorted(sort: BookSort): List<BookLine> =
    when (sort) {
        BookSort.Updated -> sortedByDescending { it.updated }
        BookSort.Name -> sortedBy { it.book.name.lowercase() }
        BookSort.High -> sortedByDescending { it.sum.net }
        BookSort.Low -> sortedBy { it.sum.net }
        BookSort.Created -> sortedByDescending { it.book.createdAt }
    }

val BookSort.icon: ImageVector
    get() =
        when (this) {
            BookSort.Updated -> PhosphorIcons.Bold.Clock
            BookSort.Name -> PhosphorIcons.Bold.TextAa
            BookSort.High -> PhosphorIcons.Bold.TrendUp
            BookSort.Low -> PhosphorIcons.Bold.TrendDown
            BookSort.Created -> PhosphorIcons.Bold.CalendarBlank
        }

/** A new book in [business], in the colour that fewest of the other [books] have. */
fun newBook(
    name: String,
    books: List<Book>,
    business: String,
    settings: BookSettings = BookSettings(),
): Book {
    val used = books.groupingBy { it.tint }.eachCount()
    val fresh = Tints.indices.minBy { used[Tints[it]] ?: 0 }
    return Book(
        name = name,
        settingsJson = settings.copy(tint = fresh).encode(),
        businessId = business,
    )
}

fun App.make(book: Book) = write {
    save(book)
    log(Activity(bookId = book.id, text = "Book made"))
}

fun App.rename(book: Book, name: String) = write {
    save(book.named(name))
    log(Activity(bookId = book.id, text = "Renamed the book to $name"))
}

/** Deletes [book] with everything in it, for good. */
fun App.delete(book: Book, notifier: Notifier) {
    if (prefs.lastBook == book.id) prefs.lastBook = null
    write { delete(book) }
    notifier.show("Deleted ${book.name}")
}

/** What was asked for from a book's row. */
sealed interface BookAction {
    data object New : BookAction

    data class Rename(val book: Book) : BookAction

    data class Delete(val book: Book) : BookAction
}

/**
 * A book in the list: its icon, name and when it changed, and on the right its balance. Hold it to
 * rename, duplicate or delete it.
 */
@Composable
fun BookRow(
    line: BookLine,
    modifier: Modifier,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onAction: (BookAction) -> Unit,
) {
    val (book, sum, updated) = line
    val c = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    // One line under the name, the one that matters most.
    val alert =
        when {
            sum.owed > 0 -> "You owe ${money(sum.owed)}"
            sum.budget > 0 && sum.left < 0 -> "Over budget"
            else -> null
        }
    PageRow(modifier) {
        Row(
            Modifier.combinedClickable(
                    onClick = onOpen,
                    onLongClickLabel = "Rename, duplicate or delete",
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menu = true
                    },
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookIcon(book)
            Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                Text(
                    book.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    alert ?: ago(updated).replaceFirstChar(Char::uppercase),
                    Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium.merge(Tabular),
                    color = if (alert != null) Money.owe else c.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                money(sum.net),
                style = MaterialTheme.typography.titleMedium.merge(Tabular),
                color = if (sum.net < 0) Money.owe else c.onSurface,
            )
        }
    }
    Menu(menu, book.name, { menu = false }) {
        MenuItem("Rename", PhosphorIcons.Bold.PencilSimple) {
            menu = false
            onAction(BookAction.Rename(book))
        }
        MenuItem("Duplicate", PhosphorIcons.Bold.CopySimple) {
            menu = false
            onDuplicate()
        }
        MenuItem("Delete", PhosphorIcons.Bold.Trash, danger = true) {
            menu = false
            onAction(BookAction.Delete(book))
        }
    }
}

/** Makes an empty book with the settings and [parties] of [book]. */
fun App.duplicate(book: Book, books: List<Book>, parties: List<Party>, notifier: Notifier) {
    val copy = newBook("${book.name} (copy)", books, book.businessId, book.settings)
    val own =
        parties.filter { it.bookId == book.id }.map { Party(bookId = copy.id, name = it.name) }
    write {
        save(copy)
        own.forEach { save(it) }
        val with = "its settings and ${plural(own.size, "party", "parties")}"
        log(Activity(bookId = copy.id, text = "Made from ${book.name}, with $with"))
    }
    notifier.show("Made ${copy.name}")
}

/** The sheet or question that [action] needs. [onMade] gets a new book. */
@Composable
fun BookActionSheet(
    action: BookAction,
    books: List<Book>,
    entries: List<Entry>,
    business: String,
    onDismiss: () -> Unit,
    onMade: (Book) -> Unit,
) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    when (action) {
        BookAction.New ->
            NameSheet(
                "New book",
                null,
                "Book name",
                "Colour, categories and budget are in the book's settings.",
                onDismiss,
            ) { name ->
                val made = newBook(name, books, business)
                app.make(made)
                onDismiss()
                onMade(made)
            }
        is BookAction.Rename ->
            NameSheet("Rename book", action.book.name, "Book name", null, onDismiss) { name ->
                app.rename(action.book, name)
                onDismiss()
            }
        is BookAction.Delete -> {
            val count = entriesLabel(entries.count { it.bookId == action.book.id })
            ConfirmDelete(
                "Delete ${action.book.name}?",
                "Deletes $count and the book's parties for good. Share a report first to keep a copy.",
                onDismiss,
            ) {
                app.delete(action.book, notifier)
                onDismiss()
            }
        }
    }
}
