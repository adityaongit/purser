package dev.adityaongit.expenses.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.ArrowCircleUp
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Update
import dev.adityaongit.expenses.data.appVersion
import dev.adityaongit.expenses.data.findUpdate
import dev.adityaongit.expenses.data.isNewer
import dev.adityaongit.expenses.ui.kit.BigButton
import dev.adityaongit.expenses.ui.kit.FormSheet
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.theme.Tints
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DAY = 86_400_000L

/**
 * Looks for a new version once a day, when the app is opened, and offers each one once. After that
 * it waits in Settings. While the user is in a form, or has a sheet or dialog open, the offer
 * waits.
 */
@Composable
fun OfferUpdate(inForm: Boolean) {
    val app = LocalApp.current
    val prefs = app.prefs
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var found by remember { mutableStateOf<Update?>(null) }
    var offered by remember { mutableStateOf<Update?>(null) }
    LaunchedEffect(Unit) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val now = System.currentTimeMillis()
            if (now - prefs.updateCheckedAt in 0..DAY) return@repeatOnLifecycle
            // Without a network it is tried again at the next opening.
            runCatching { findUpdate(app) }
                .onSuccess {
                    prefs.updateCheckedAt = now
                    found = it?.takeIf { it.version != prefs.updateOffered }
                }
        }
    }
    // A sheet or dialog is a window of its own, so this one has no focus then.
    val busy = inForm || !LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(found, busy) {
        if (found == null || busy) return@LaunchedEffect
        // Not in the moment between a sheet and the form it leads to.
        delay(500)
        offered = found
        found = null
    }
    offered?.let { UpdateSheet(it) { offered = null } }
}

/** Looks for a new version now. Names the one that was offered and not installed yet. */
@Composable
fun UpdateRow() {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<Update?>(null) }
    val waiting = app.prefs.updateOffered?.takeIf { isNewer(it, app.appVersion) }

    fun check() = scope.launch {
        checking = true
        runCatching { findUpdate(app) }
            .onSuccess {
                update = it
                if (it == null) notifier.show("You have the latest version")
            }
            .onFailure { notifier.show("Could not check. Try again when you are online.") }
        checking = false
    }
    PageRow(onClick = { if (!checking) check() }) {
        SettingRow(
            PhosphorIcons.Bold.ArrowCircleUp,
            "Check for updates",
            value = if (checking) "Checking" else waiting?.let { "$it is out" },
            tint = Tints.first { it.name == "Teal" },
        )
    }
    update?.let { UpdateSheet(it) { update = null } }
}

@Composable
private fun UpdateSheet(update: Update, onDismiss: () -> Unit) {
    val prefs = LocalApp.current.prefs
    val context = LocalContext.current
    val notifier = LocalNotifier.current

    fun close() {
        prefs.updateOffered = update.version
        onDismiss()
    }
    FormSheet("$APP_NAME ${update.version} is out", ::close) {
        update.news.forEach {
            Text(
                it,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Row {
            BigButton("Download") {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, update.apk.toUri()))
                }
                    .onFailure { notifier.show("No browser to open it with") }
                close()
            }
        }
    }
}
