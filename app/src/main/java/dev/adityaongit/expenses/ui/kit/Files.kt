package dev.adityaongit.expenses.ui.kit

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.BYTE_ORDER_MARK
import java.io.File
import java.io.OutputStream

/** Writes a file and returns what to tell the user about it. */
typealias FileWriter = suspend (OutputStream) -> String

/**
 * Lets the user choose where to save a file of this [type], then writes it off the main thread.
 * Call the result with the file's name and what writes it.
 */
@Composable
fun rememberFileSaver(type: String): (name: String, write: FileWriter) -> Unit {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    var writer by remember { mutableStateOf<FileWriter?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(type)) { uri ->
            val write = writer
            if (uri == null) return@rememberLauncherForActivityResult
            app.write {
                // "wt" cuts off the rest of a longer file that this one replaces.
                val said = runCatching {
                    app.contentResolver.openOutputStream(uri, "wt")!!.use { write!!(it) }
                }
                notifier.show(said.getOrDefault("Could not save the file"))
            }
        }
    return { name, write ->
        writer = write
        launcher.launch(name)
    }
}

/** Saves the text that [csv] makes, for Excel or Google Sheets. */
@Composable
fun rememberCsvSaver(): (name: String, said: String, csv: suspend () -> String) -> Unit {
    val save = rememberFileSaver("text/csv")
    return { name, said, csv ->
        save("${name.trim()}.csv") {
            it.write((BYTE_ORDER_MARK + csv()).toByteArray())
            said
        }
    }
}

/** A file of the app's as an address that other apps can open. */
fun Context.sharedUri(file: File): Uri =
    FileProvider.getUriForFile(this, "$packageName.files", file)

/** Opens Android's share sheet (WhatsApp, Gmail, Drive) for [file]. */
fun Context.share(file: File, type: String, title: String) {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType(type)
            .putExtra(Intent.EXTRA_STREAM, sharedUri(file))
            .putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(send, title))
}
