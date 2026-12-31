package dev.adityaongit.expenses.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Bell
import com.adamglin.phosphoricons.bold.Clock
import com.adamglin.phosphoricons.bold.ClockCounterClockwise
import com.adamglin.phosphoricons.bold.Lock
import com.adamglin.phosphoricons.bold.SquaresFour
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.askForWidget
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.canNotify
import dev.adityaongit.expenses.hideInRecents
import dev.adityaongit.expenses.scheduleReminder
import dev.adityaongit.expenses.ui.kit.Chip
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.RowsScreen
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.TimeDialog
import dev.adityaongit.expenses.ui.kit.ToggleRow
import dev.adityaongit.expenses.ui.kit.clockLabel

/** After dinner, when the day's spending is done. */
private const val EVENING = "21:00"

/** What happens when the app opens, the daily reminder, and the widget. */
@Composable
fun GeneralScreen(nav: NavController) {
    val prefs = LocalApp.current.prefs
    RowsScreen("General", { nav.back() }) {
        GroupHeader("Opening the app")
        PageRow { AppLockToggle() }
        PageRow {
            ToggleRow(
                PhosphorIcons.Bold.ClockCounterClockwise,
                "Start on the last book",
                null,
                prefs.reopenLast,
            ) {
                prefs.reopenLast = it
            }
        }
        GroupHeader("Reminder")
        ReminderRows()
        GroupHeader("Home screen")
        WidgetRow()
    }
}

@Composable
private fun AppLockToggle() {
    val lock = LocalApp.current.lock
    val notifier = LocalNotifier.current
    val activity = LocalActivity.current
    ToggleRow(
        PhosphorIcons.Bold.Lock,
        "App lock",
        "Your phone's fingerprint or PIN",
        lock.on && lock.possible,
    ) { on ->
        if (on && !lock.possible) notifier.show("Set a screen lock in your phone's settings first")
        else {
            lock.on = on
            activity?.hideInRecents(on)
        }
    }
}

/** The daily reminder, and when it is on, its time. */
@Composable
private fun ReminderRows() {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    var picking by remember { mutableStateOf(false) }
    val at = app.prefs.remindAt

    fun remind(time: String?) {
        app.prefs.remindAt = time
        app.scheduleReminder()
    }
    val ask =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            if (allowed) remind(EVENING)
            else notifier.show("Allow notifications for this app in Android's settings first")
        }
    PageRow {
        ToggleRow(PhosphorIcons.Bold.Bell, "Daily reminder", null, at != null) { on ->
            when {
                !on -> remind(null)
                app.canNotify() || Build.VERSION.SDK_INT < 33 -> remind(EVENING)
                else -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    if (at != null)
        PageRow {
            SettingRow(PhosphorIcons.Bold.Clock, "Remind at") {
                Chip(clockLabel(at)) { picking = true }
            }
        }
    if (picking && at != null)
        TimeDialog(at, { picking = false }) {
            remind(it)
            picking = false
        }
}

/** Puts the widget on the home screen. */
@Composable
private fun WidgetRow() {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    PageRow(
        onClick = {
            if (!app.askForWidget()) notifier.show("Hold your home screen and choose Widgets")
        }
    ) {
        SettingRow(PhosphorIcons.Bold.SquaresFour, "Widget", value = "Add")
    }
}
