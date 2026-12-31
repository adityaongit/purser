package dev.adityaongit.expenses.ui.entry

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.ArrowsDownUp
import com.adamglin.phosphoricons.bold.CopySimple
import com.adamglin.phosphoricons.bold.FolderSimple
import com.adamglin.phosphoricons.bold.Trash
import dev.adityaongit.expenses.App
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Activity
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.opposite
import dev.adityaongit.expenses.ui.kit.BookIcon
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceSheet
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Notifier
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.Sheet

/** Ways to put an entry in another book. */
private enum class Put(val title: String, val said: String) {
    Move("Move to", "Moved"),
    Copy("Copy to", "Copied"),
    Opposite("Copy the opposite to", "Copied opposite"),
}

/** The one called [name], in any case. */
fun List<Party>.named(name: String): Party? = find {
    it.name.equals(name.trim(), ignoreCase = true)
}

/** "cash out, ₹500": an entry in a message about it. */
val Entry.said: String
    get() = "${kind.label.lowercase()}, ${money(amount)}"

/**
 * Saves what the form holds: a new entry, or [old] changed, and the parts split off it. [parties]
 * has everyone it names; [newParties] are those the book does not have yet.
 */
fun App.saveEntry(
    book: Book,
    draft: EntryDraft,
    parties: List<Party>,
    newParties: List<Party>,
    old: Entry?,
): Entry {
    val party = parties.named(draft.party)
    val entry = draft.toEntry(book.id, party?.id, old)
    val parts = draft.partEntries(entry) { parties.named(it)?.id }
    val said =
        listOfNotNull(
                "${if (old == null) "Added" else "Edited"} ${entry.kind.label} ${money(draft.paise)}",
                "split in ${parts.size + 1}".takeIf { parts.isNotEmpty() },
                listOfNotNull(entry.item, party?.name.takeIf { draft.hasParty }, entry.toAccount)
                    .filter { it.isNotBlank() }
                    .joinToString()
                    .ifEmpty { null },
            )
            .joinToString(" · ")
    write {
        saveEntry(book, entry, old, newParties, draft.every, parts)
        log(Activity(bookId = book.id, text = said))
    }
    return entry
}

/** Deletes [entry], with an Undo. */
fun App.deleteEntry(entry: Entry, notifier: Notifier) {
    write { delete(entry) }
    log(entry.bookId, "Deleted ${entry.kind.label} ${money(entry.amount)}")
    notifier.show("Deleted ${entry.said}") { write { save(listOf(entry)) } }
}

/**
 * Moves, copies or deletes an entry. [onGone] runs when that takes it out of its [book], instead of
 * [onDismiss].
 */
@Composable
fun EntryActions(
    entry: Entry,
    book: Book,
    others: List<Book>,
    onDismiss: () -> Unit,
    onGone: () -> Unit,
) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    var put by remember { mutableStateOf<Put?>(null) }
    put?.let { chosen ->
        ChoiceSheet(
            chosen.title,
            others.map { Choice(it.name, leading = { BookIcon(it) }) },
            current = -1,
            onDismiss,
        ) {
            val target = others[it]
            app.write {
                putEntries(
                    listOf(entry),
                    book,
                    target,
                    keep = chosen != Put.Move,
                    opposite = chosen == Put.Opposite,
                )
            }
            notifier.show("${chosen.said} to ${target.name}")
            if (chosen == Put.Move) onGone() else onDismiss()
        }
        return
    }
    Sheet("Entry", onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            if (others.isEmpty())
                Hint(
                    "Make another book to move or copy entries to it.",
                    Modifier.padding(start = 8.dp, bottom = 8.dp),
                )
            else {
                PageRow(onClick = { put = Put.Move }) {
                    SettingRow(PhosphorIcons.Bold.FolderSimple, "Move to another book")
                }
                PageRow(onClick = { put = Put.Copy }) {
                    SettingRow(PhosphorIcons.Bold.CopySimple, "Copy to another book")
                }
                if (entry.kind.opposite() != null)
                    PageRow(onClick = { put = Put.Opposite }) {
                        SettingRow(
                            PhosphorIcons.Bold.ArrowsDownUp,
                            "Copy as the opposite",
                            "Cash Out here becomes Cash In there, and the other way round",
                        )
                    }
                Spacer(Modifier.height(16.dp))
            }
            PageRow(
                onClick = {
                    app.deleteEntry(entry, notifier)
                    onGone()
                }
            ) {
                SettingRow(PhosphorIcons.Bold.Trash, "Delete entry", danger = true)
            }
        }
    }
}
