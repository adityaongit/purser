package dev.adityaongit.expenses.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.DownloadSimple
import com.adamglin.phosphoricons.bold.FileCsv
import com.adamglin.phosphoricons.bold.UploadSimple
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.BackupInfo
import dev.adityaongit.expenses.data.confirmStagedBackup
import dev.adityaongit.expenses.data.csvOf
import dev.adityaongit.expenses.data.dropStagedBackup
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.plural
import dev.adityaongit.expenses.data.stageBackup
import dev.adityaongit.expenses.data.writeBackup
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.RowsScreen
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.rememberCsvSaver
import dev.adityaongit.expenses.ui.kit.rememberFileSaver
import dev.adityaongit.expenses.ui.kit.stamp
import dev.adityaongit.expenses.ui.kit.watch
import java.io.InputStream
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// File managers name the types of zip and CSV files in several ways.
private val ZipTypes =
    arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
private val CsvTypes =
    arrayOf(
        "text/*",
        "application/csv",
        "application/vnd.ms-excel",
        "application/octet-stream",
    )

/**
 * Backup and restore: the scheduled backup to Google Drive, then a full backup and CSV, exported
 * and imported through Android's file picker (Downloads, WhatsApp…). A backup covers everything;
 * CSV covers the books of the open business.
 */
@Composable
fun BackupScreen(nav: NavController) {
    val app = LocalApp.current
    val books =
        watch(initial = emptyList()) { app.store.books() }
            .filter { it.businessId == app.prefs.business }
    val notifier = LocalNotifier.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf<BackupInfo?>(null) }

    /** Unpacks a backup and asks before it replaces anything. */
    fun restore(open: () -> InputStream) = scope.launch {
        busy = "Reading backup…"
        val backup =
            withContext(Dispatchers.IO) { runCatching { open().use { stageBackup(app, it) } } }
        busy = null
        backup
            .onSuccess { restoring = it }
            .onFailure { notifier.show(it.message ?: "Could not read the backup") }
    }

    val saveBackup = rememberFileSaver("application/zip")
    val saveCsv = rememberCsvSaver()
    val openBackup =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) restore { app.contentResolver.openInputStream(uri)!! }
        }
    val importCsv = rememberCsvImport(books)

    RowsScreen("Backup and restore", { nav.back() }) {
        DriveSection({ busy = it }, ::restore)

        GroupHeader("Backup file")
        PageRow(
            onClick = {
                saveBackup("$APP_NAME backup ${LocalDate.now()}.zip") { out ->
                    val saved = writeBackup(app, out)
                    "Backup saved: ${contents(saved.books, saved.entries)}"
                }
            }
        ) {
            SettingRow(
                PhosphorIcons.Bold.DownloadSimple,
                "Export backup",
                "Everything, with bill photos",
            )
        }
        PageRow(onClick = { openBackup.launch(ZipTypes) }) {
            SettingRow(PhosphorIcons.Bold.UploadSimple, "Import backup", "Replaces what is here")
        }

        GroupHeader("Spreadsheet")
        PageRow(
            onClick = {
                saveCsv("$APP_NAME books", "Exported ${plural(books.size, "book")}") {
                    app.store.csvOf(books)
                }
            }
        ) {
            SettingRow(PhosphorIcons.Bold.FileCsv, "Export CSV", "For Excel or Google Sheets")
        }
        PageRow(onClick = { importCsv.launch(CsvTypes) }) {
            SettingRow(PhosphorIcons.Bold.FileCsv, "Import CSV", "Adds to what is here")
        }
    }

    restoring?.let { backup ->
        RestoreDialog(backup) {
            dropStagedBackup(app)
            restoring = null
        }
    }
    busy?.let { AlertDialog(onDismissRequest = {}, confirmButton = {}, text = { Text(it) }) }
}

private fun contents(books: Int, entries: Int) =
    "${plural(books, "book")}, ${entriesLabel(entries)}"

/** Asks before [backup] replaces everything, then starts the app again with it. */
@Composable
private fun RestoreDialog(backup: BackupInfo, onCancel: () -> Unit) {
    val app = LocalApp.current
    val here by produceState("") { value = app.store.run { contents(bookCount(), entryCount()) } }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Replace everything on this phone?") },
        text = {
            Text(
                "Backup from ${stamp(backup.createdAt)}: " +
                    "${contents(backup.books, backup.entries)}.\n\n" +
                    "On this phone now: $here. They will be replaced. " +
                    "$APP_NAME restarts to finish."
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    confirmStagedBackup(app)
                    app.prefs.lastBook = null
                    app.prefs.flush()
                    restart(app)
                }
            ) {
                Text("Replace and restart", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/** Starts the app again in a fresh process, so the restored database is opened from scratch. */
private fun restart(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
    context.startActivity(
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    )
    Runtime.getRuntime().exit(0)
}
