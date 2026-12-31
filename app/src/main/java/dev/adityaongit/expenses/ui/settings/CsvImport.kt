package dev.adityaongit.expenses.ui.settings

import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.CsvPlan
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.hasBooks
import dev.adityaongit.expenses.data.parseCsv
import dev.adityaongit.expenses.data.planCsvImport
import dev.adityaongit.expenses.data.plural
import dev.adityaongit.expenses.data.readAtMost
import dev.adityaongit.expenses.ui.kit.BookIcon
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceSheet
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The largest file read, about 100,000 entries. */
private const val MAX_FILE = 20_000_000L

/** How many of the rows left out are named one by one. */
private const val SKIPPED_SHOWN = 5

/**
 * Opens a CSV and imports it into [books]: asks for the book when the file does not name one, and
 * shows what will change before anything does.
 */
@Composable
fun rememberCsvImport(books: List<Book>): ManagedActivityResultLauncher<Array<String>, Uri?> {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val scope = rememberCoroutineScope()
    /** A file that does not say which book it is for. */
    var homeless by remember { mutableStateOf<List<List<String>>?>(null) }
    var plan by remember { mutableStateOf<Pair<CsvPlan, Book?>?>(null) }

    fun plan(rows: List<List<String>>, into: Book?) = scope.launch {
        val made =
            withContext(Dispatchers.Default) {
                val all = app.store.books().first()
                val parties = app.store.allParties().first()
                val entries = app.store.allEntries().first()
                planCsvImport(rows, all, parties, entries, into, app.prefs.business)
            }
        plan = made to into
    }

    homeless?.let { rows ->
        ChoiceSheet(
            "Import into which book?",
            books.map { Choice(it.name, leading = { BookIcon(it) }) },
            -1,
            onDismiss = { homeless = null },
        ) {
            homeless = null
            plan(rows, books[it])
        }
    }
    plan?.let { (made, into) ->
        PlanDialog(made, into, onDismiss = { plan = null }) {
            plan = null
            val count = entriesLabel(made.entries.size)
            app.write { importCsv(made, "Imported $count from CSV") }
            notifier.show("Imported $count")
        }
    }

    return rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val read =
                withContext(Dispatchers.IO) {
                    runCatching {
                        app.contentResolver.openInputStream(uri)!!.use {
                            parseCsv(it.readAtMost(MAX_FILE).decodeToString())
                        }
                    }
                }
            val rows = read.getOrNull()
            when {
                rows == null ->
                    notifier.show(read.exceptionOrNull()?.message ?: "Could not read the file")
                hasBooks(rows) -> plan(rows, null)
                books.isEmpty() ->
                    notifier.show("Add a book first, or import a file with a Book column")
                else -> homeless = rows
            }
        }
    }
}

/** Says what the import will do. */
@Composable
private fun PlanDialog(
    plan: CsvPlan,
    into: Book?,
    onDismiss: () -> Unit,
    onImport: () -> Unit,
) {
    val any = plan.entries.isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (any) "Import ${entriesLabel(plan.entries.size)}?" else "Nothing to import")
        },
        text = { Text(plan.describe(into)) },
        confirmButton = { if (any) TextButton(onClick = onImport) { Text("Import") } },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (any) "Cancel" else "OK") }
        },
    )
}

private fun CsvPlan.describe(into: Book?): String = buildList {
    if (into != null) add("Into ${into.name}.")
    if (added.isNotEmpty()) add("${added.size} new.")
    if (updated.isNotEmpty()) add("${updated.size} updated.")
    if (books.isNotEmpty()) add("New books: ${books.joinToString { it.name }}.")
    if (parties.isNotEmpty()) add(plural(parties.size, "new party", "new parties") + ".")
    if (entries.isEmpty() && skipped.isEmpty()) add("Everything in this file is already here.")
    if (skipped.isNotEmpty()) {
        add("${plural(skipped.size, "row")} left out:")
        skipped.take(SKIPPED_SHOWN).forEach { add("• $it") }
        if (skipped.size > SKIPPED_SHOWN) add("• and ${skipped.size - SKIPPED_SHOWN} more")
    }
}
    .joinToString("\n")
