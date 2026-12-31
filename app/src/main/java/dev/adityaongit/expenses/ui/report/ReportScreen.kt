package dev.adityaongit.expenses.ui.report

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.FilePdf
import com.adamglin.phosphoricons.bold.FileXls
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.names
import dev.adityaongit.expenses.ui.book.EntryFilter
import dev.adityaongit.expenses.ui.book.FilterBar
import dev.adityaongit.expenses.ui.book.Period
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceRow
import dev.adityaongit.expenses.ui.kit.FloatingBar
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.rememberCsvSaver
import dev.adityaongit.expenses.ui.kit.rememberSaved
import dev.adityaongit.expenses.ui.kit.share
import dev.adityaongit.expenses.ui.kit.watch
import kotlinx.coroutines.launch

/** Pick which entries and what about them, then share a PDF or save a CSV for Excel. */
@Composable
fun ReportScreen(bookId: String, nav: NavController) {
    val app = LocalApp.current
    val context = LocalContext.current
    val notifier = LocalNotifier.current
    val scope = rememberCoroutineScope()
    val book = watch(bookId, initial = null) { app.store.book(bookId) }
    val entries = watch(bookId, initial = emptyList()) { app.store.entries(bookId) }
    val parties = watch(bookId, initial = emptyList()) { app.store.parties(bookId) }
    val saveCsv = rememberCsvSaver()
    var period by rememberSaved { Period() }
    var filter by rememberSaved { EntryFilter() }
    var type by rememberSaveable { mutableStateOf(ReportType.All) }
    if (book == null) return

    val shown =
        remember(entries, period, filter) {
            entries.filter { period.has(it.date) && filter.has(it) }
        }
    val data = ReportData(book, entries, shown, parties)

    Screen(
        "Report",
        onBack = { nav.back() },
        bottomBar = {
            FloatingBar {
                BigButton(
                    "Excel",
                    PhosphorIcons.Bold.FileXls,
                    enabled = shown.isNotEmpty(),
                    quiet = true,
                ) {
                    saveCsv("${book.name} ${type.title}", "Saved for Excel") {
                        data.csv(type)
                    }
                }
                BigButton("PDF", PhosphorIcons.Bold.FilePdf, enabled = shown.isNotEmpty()) {
                    val filters =
                        listOf(period.label) + filter.parts(parties.names()).map { it.first }
                    scope.launch {
                        runCatching { data.writePdf(app, type, filters.joinToString()) }
                            .onSuccess { context.share(it, "application/pdf", "Share report") }
                            .onFailure { notifier.show("Could not make the report") }
                    }
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(listPadding(pad))
        ) {
            LargeTitle("Share a report")
            FilterBar(entries, parties, period, filter, { period = it }, { filter = it })
            Hint(entriesLabel(shown.size), Modifier.padding(top = 6.dp))
            GroupHeader("What to include")
            ReportType.entries.forEach { t ->
                ChoiceRow(Choice(t.title, t.hint), type == t) { type = t }
            }
        }
    }
}
