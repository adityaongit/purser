package dev.adityaongit.expenses.ui.settings

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Clock
import com.adamglin.phosphoricons.bold.CloudArrowDown
import com.adamglin.phosphoricons.bold.CloudArrowUp
import com.adamglin.phosphoricons.bold.CloudCheck
import com.adamglin.phosphoricons.bold.FileCsv
import com.adamglin.phosphoricons.bold.GoogleDriveLogo
import com.adamglin.phosphoricons.bold.WarningCircle
import com.adamglin.phosphoricons.bold.WifiHigh
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Drive
import dev.adityaongit.expenses.data.DriveFile
import dev.adityaongit.expenses.data.KEEP_BACKUPS
import dev.adityaongit.expenses.data.authorizeDrive
import dev.adityaongit.expenses.data.backUpToDrive
import dev.adityaongit.expenses.data.scheduleDriveBackup
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceSheet
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.Segmented
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.ToggleRow
import dev.adityaongit.expenses.ui.kit.stamp
import java.io.File
import java.io.InputStream
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Days between backups; anything else is a number of days typed by hand. */
private val Often = listOf(0 to "Off", 1 to "Daily", 7 to "Weekly", 30 to "Monthly")

private fun oftenLabel(days: Int) = Often.find { it.first == days }?.second ?: "Every $days days"

/**
 * The scheduled backup to the user's own Google Drive. [busy] shows what is going on, null when it
 * is over, and [restore] takes a backup from there.
 */
@Composable
fun DriveSection(busy: (String?) -> Unit, restore: (() -> InputStream) -> Unit) {
    val app = LocalApp.current
    val prefs = app.prefs
    val context = LocalContext.current
    val notifier = LocalNotifier.current
    val scope = rememberCoroutineScope()
    val withDrive = rememberDriveAccess()
    var found by remember { mutableStateOf<List<DriveFile>?>(null) }
    var pickingDays by remember { mutableStateOf(false) }

    fun backUp(token: String) = scope.launch {
        busy("Backing up to Google Drive…")
        val done = runCatching { backUpToDrive(app, token) }
        busy(null)
        done.onFailure { prefs.driveError = it.message ?: "Backup failed" }
        notifier.show(done.getOrElse { it.message ?: "Backup failed" })
    }

    fun findBackups(token: String) = scope.launch {
        busy("Looking in Google Drive…")
        val files =
            withContext(Dispatchers.IO) { runCatching { Drive(token, prefs).backups(".zip") } }
        busy(null)
        files
            .onSuccess {
                if (it.isEmpty()) notifier.show("No backups in Google Drive yet") else found = it
            }
            .onFailure { notifier.show(it.message ?: "Could not reach Google Drive") }
    }

    GroupHeader("Google Drive")
    if (!prefs.driveOn) {
        PageRow(
            onClick = {
                withDrive { access, token ->
                    prefs.driveAccount = access.toGoogleSignInAccount()?.email
                    prefs.driveOn = true
                    scheduleDriveBackup(app)
                    backUp(token)
                }
            }
        ) {
            SettingRow(
                PhosphorIcons.Bold.GoogleDriveLogo,
                "Back up to Google Drive",
                "Automatic, to your own Drive",
            )
        }
        return
    }

    val error = prefs.driveError
    PageRow {
        SettingRow(
            if (error != null) PhosphorIcons.Bold.WarningCircle else PhosphorIcons.Bold.CloudCheck,
            prefs.driveAccount ?: "Google Drive",
            when {
                error != null -> error
                prefs.driveLast == 0L -> "No backup yet"
                else -> {
                    val ago = DateUtils.getRelativeTimeSpanString(prefs.driveLast)
                    "Last backup $ago · ${Formatter.formatShortFileSize(context, prefs.driveLastSize)}"
                }
            },
        )
    }
    PageRow(onClick = { withDrive { _, token -> backUp(token) } }) {
        SettingRow(PhosphorIcons.Bold.CloudArrowUp, "Back up now")
    }
    PageRow(onClick = { pickingDays = true }) {
        SettingRow(
            PhosphorIcons.Bold.Clock,
            "How often",
            value = oftenLabel(prefs.driveDays),
            arrow = true,
        )
    }
    PageRow {
        ToggleRow(PhosphorIcons.Bold.WifiHigh, "Only on Wi-Fi", null, prefs.driveWifiOnly) {
            prefs.driveWifiOnly = it
            scheduleDriveBackup(app)
        }
    }
    PageRow {
        ToggleRow(PhosphorIcons.Bold.FileCsv, "Also back up CSV", null, prefs.driveCsv) {
            prefs.driveCsv = it
        }
    }
    PageRow { ReplaceOrKeep(prefs.driveReplace) { prefs.driveReplace = it } }
    PageRow(onClick = { withDrive { _, token -> findBackups(token) } }) {
        SettingRow(
            PhosphorIcons.Bold.CloudArrowDown,
            "Restore from Google Drive",
            "Pick a backup. Replaces what is here",
        )
    }
    TextButton(
        onClick = {
            prefs.forgetDrive()
            scheduleDriveBackup(app)
            notifier.show("Google Drive disconnected. Backups already there stay.")
        },
        Modifier.padding(start = 4.dp),
    ) {
        Text("Disconnect Google Drive")
    }

    if (pickingDays)
        OftenPicker(prefs.driveDays, { pickingDays = false }) {
            prefs.driveDays = it
            scheduleDriveBackup(app)
            pickingDays = false
        }
    found?.let { files ->
        ChoiceSheet(
            "Restore from Google Drive",
            files.map {
                val made = stamp(Instant.parse(it.modifiedTime).toEpochMilli())
                Choice(it.name, "$made · ${Formatter.formatShortFileSize(context, it.size)}")
            },
            -1,
            onDismiss = { found = null },
        ) { i ->
            found = null
            withDrive { _, token ->
                restore {
                    val copy = File(app.cacheDir, "drive-restore.zip")
                    Drive(token, prefs).download(files[i].id, copy)
                    // An open file is still readable once deleted, and nothing is left behind.
                    copy.inputStream().also { copy.delete() }
                }
            }
        }
    }
}

/** One file that is updated each time, or a new one with its date. */
@Composable
private fun ReplaceOrKeep(replace: Boolean, onChange: (Boolean) -> Unit) {
    Column(Modifier.padding(16.dp)) {
        Text("Files in Drive", style = MaterialTheme.typography.bodyLarge)
        Segmented(
            listOf("Replace the same", "New each time"),
            if (replace) 0 else 1,
            Modifier.fillMaxWidth().padding(top = 10.dp),
        ) {
            onChange(it == 0)
        }
        Text(
            if (replace) "One file, updated each time. Drive keeps older versions for 30 days."
            else "A new dated file each time. The last $KEEP_BACKUPS are kept.",
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Picks how many [days] apart backups are, from a list or typed. */
@Composable
private fun OftenPicker(days: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val listed = Often.indexOfFirst { it.first == days }
    var typing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(if (listed < 0) "$days" else "") }
    if (!typing)
        return ChoiceSheet(
            "How often",
            (Often.map { it.second } + "Every few days…").map { Choice(it) },
            if (listed < 0) Often.size else listed,
            onDismiss,
        ) { i ->
            Often.getOrNull(i)?.let { onPick(it.first) } ?: run { typing = true }
        }
    val typed = text.toIntOrNull()?.takeIf { it in 1..365 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Back up every") },
        text = {
            TextField(
                text,
                { text = it.filter(Char::isDigit).take(3) },
                label = { Text("Days") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = {
            TextButton(enabled = typed != null, onClick = { onPick(typed!!) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** What to do once Drive may be used: Google's answer, and the token in it. */
private typealias DriveUse = (AuthorizationResult, token: String) -> Unit

/** Runs something with a Drive token, showing Google's consent screen first if it is needed. */
@Composable
private fun rememberDriveAccess(): (DriveUse) -> Unit {
    val context = LocalContext.current
    val notifier = LocalNotifier.current
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf<DriveUse?>(null) }
    val consent =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
            val access = runCatching {
                Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(it.data)
            }
                .getOrNull()
            val token = access?.accessToken
            if (token != null) waiting?.invoke(access, token)
            else notifier.show("Google Drive not connected")
            waiting = null
        }
    return { use ->
        scope.launch {
            val access = runCatching {
                authorizeDrive(context)
            }
                .getOrElse {
                    val why = it.message ?: "try again"
                    return@launch notifier.show("Could not reach Google: $why")
                }
            val ask = access.pendingIntent
            val token = access.accessToken
            when {
                access.hasResolution() && ask != null -> {
                    waiting = use
                    consent.launch(IntentSenderRequest.Builder(ask.intentSender).build())
                }
                token != null -> use(access, token)
                else -> notifier.show("Google Drive not connected")
            }
        }
    }
}
