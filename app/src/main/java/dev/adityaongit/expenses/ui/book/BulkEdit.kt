package dev.adityaongit.expenses.ui.book

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.FolderSimple
import com.adamglin.phosphoricons.bold.Plus
import com.adamglin.phosphoricons.bold.Shapes
import com.adamglin.phosphoricons.bold.Trash
import com.adamglin.phosphoricons.bold.Wallet
import dev.adityaongit.expenses.App
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Activity
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Repeat
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.isUdhaar
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.ui.category.CategoryDisc
import dev.adityaongit.expenses.ui.entry.Way
import dev.adityaongit.expenses.ui.entry.waysToPay
import dev.adityaongit.expenses.ui.home.icon
import dev.adityaongit.expenses.ui.kit.BarAction
import dev.adityaongit.expenses.ui.kit.BookIcon
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceSheet
import dev.adityaongit.expenses.ui.kit.FloatingBar
import dev.adityaongit.expenses.ui.kit.GlassActions
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Notifier
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.settings.AccountDisc
import dev.adityaongit.expenses.ui.settings.icon
import dev.adityaongit.expenses.ui.settings.shortAccount

/** What can be changed on many entries at once. */
private enum class Bulk {
    Category,
    Account,
    Move,
}

/** The bar for the [picked] entries of [book]: change, move or delete them all, with an Undo. */
@Composable
fun BulkBar(book: Book, picked: List<Entry>, onDone: () -> Unit) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val others = watch(initial = emptyList()) { app.store.books() }.filter { it.id != book.id }
    var asking by remember { mutableStateOf<Bulk?>(null) }
    FloatingBar {
        GlassActions(
            listOfNotNull(
                BarAction("Category", PhosphorIcons.Bold.Shapes) { asking = Bulk.Category },
                BarAction("Paid with", PhosphorIcons.Bold.Wallet) { asking = Bulk.Account },
                BarAction("Move", PhosphorIcons.Bold.FolderSimple) { asking = Bulk.Move }
                    .takeIf { others.isNotEmpty() },
                BarAction("Delete", PhosphorIcons.Bold.Trash, danger = true) {
                    app.deleteAll(book, picked, notifier)
                    onDone()
                },
            ),
            enabled = picked.isNotEmpty(),
        )
    }

    val onClose = { asking = null }
    when (asking) {
        Bulk.Category ->
            CategoryChoice(book.settings.categories, onClose) { name ->
                app.categorise(book, picked, name, notifier)
                onDone()
            }
        Bulk.Account ->
            WayChoice(onClose) {
                app.payWith(book, picked, it, notifier)
                onDone()
            }
        Bulk.Move ->
            ChoiceSheet(
                "Move ${entriesLabel(picked.size)} to",
                others.map { Choice(it.name, leading = { BookIcon(it) }) },
                current = -1,
                onClose,
            ) {
                app.moveAll(picked, book, others[it], notifier)
                onDone()
            }
        null -> {}
    }
}

@Composable
private fun CategoryChoice(
    categories: List<String>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) =
    ChoiceSheet(
        "Category",
        categories.map { Choice(it, leading = { CategoryDisc(it) }) },
        current = -1,
        onDismiss,
        onNew = onPick,
        newLabel = "New category",
        newIcon = PhosphorIcons.Bold.Plus,
    ) {
        onPick(categories[it])
    }

@Composable
private fun WayChoice(onDismiss: () -> Unit, onPick: (Way) -> Unit) {
    val app = LocalApp.current
    val saved = watch(initial = emptyList()) { app.store.accounts() }
    val used = watch(initial = emptyList()) { app.store.accountUse() }
    val ways = waysToPay(saved, used)
    ChoiceSheet(
        "Paid with",
        ways.map { way ->
            if (way.account == null) Choice(way.mode.label, leading = { IconDisc(way.mode.icon) })
            else
                Choice(
                    way.account.shortAccount(),
                    way.mode.label,
                    leading = { AccountDisc(way.account, way.mode) },
                )
        },
        current = -1,
        onDismiss,
    ) {
        onPick(ways[it])
    }
}

/** A transfer has no category, so it is left as it is. */
private fun App.categorise(book: Book, entries: List<Entry>, name: String, notifier: Notifier) =
    change(book, entries.filter { it.kind != Kind.MOVE }, "to $name", notifier) {
        it.copy(item = name)
    }

/** Udhaar is paid with nothing, and a transfer needs both of its accounts chosen. */
private fun App.payWith(book: Book, entries: List<Entry>, way: Way, notifier: Notifier) =
    change(
        book,
        entries.filter { !it.kind.isUdhaar && it.kind != Kind.MOVE },
        "to ${way.account?.shortAccount() ?: way.mode.label}",
        notifier,
    ) {
        it.copy(mode = way.mode, account = way.account)
    }

/** Saves [old] entries with [edit] made to each. */
private fun App.change(
    book: Book,
    old: List<Entry>,
    what: String,
    notifier: Notifier,
    edit: (Entry) -> Entry,
) {
    if (old.isEmpty()) return notifier.show("Nothing here to change")
    val now = System.currentTimeMillis()
    val said = "${entriesLabel(old.size)} $what"
    write {
        val new = old.map { edit(it).copy(updatedAt = now) }
        save(new)
        addCategories(book, new.map { it.item })
        log(Activity(bookId = book.id, text = "Changed $said"))
    }
    notifier.show("Changed $said") { write { save(old) } }
}

private fun App.moveAll(entries: List<Entry>, from: Book, to: Book, notifier: Notifier) {
    var repeating = emptyList<Repeat>()
    write {
        repeating = entries.mapNotNull { it.repeatId }.distinct().mapNotNull { repeat(it) }
        putEntries(entries, from, to, keep = false)
    }
    notifier.show("Moved ${entriesLabel(entries.size)} to ${to.name}") {
        write {
            save(entries)
            repeating.forEach { save(it) }
        }
    }
}

private fun App.deleteAll(book: Book, entries: List<Entry>, notifier: Notifier) {
    val said = "Deleted ${entriesLabel(entries.size)}"
    write {
        delete(entries)
        log(Activity(bookId = book.id, text = said))
    }
    notifier.show(said) { write { save(entries) } }
}
