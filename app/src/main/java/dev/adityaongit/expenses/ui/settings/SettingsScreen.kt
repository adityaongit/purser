package dev.adityaongit.expenses.ui.settings

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CircleHalf
import com.adamglin.phosphoricons.bold.ClockCounterClockwise
import com.adamglin.phosphoricons.bold.CreditCard
import com.adamglin.phosphoricons.bold.Info
import com.adamglin.phosphoricons.bold.Lightning
import com.adamglin.phosphoricons.bold.Lock
import com.adamglin.phosphoricons.bold.Palette
import com.adamglin.phosphoricons.bold.Repeat
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.AccountsRoute
import dev.adityaongit.expenses.AutoLogRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.RepeatsRoute
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.AutoLogAccess
import dev.adityaongit.expenses.data.Prefs
import dev.adityaongit.expenses.data.Repeat
import dev.adityaongit.expenses.data.ThemeMode
import dev.adityaongit.expenses.hideInRecents
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.Segmented
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.ToggleRow
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.theme.pureBlack

/** Settings for the whole app. Each book has its own settings from its menu. */
@Composable
fun SettingsScreen(nav: NavController) {
    val app = LocalApp.current
    val prefs = app.prefs
    val books = watch(initial = emptyList()) { app.store.books() }
    val accounts = watch(initial = emptyList()) { app.store.accounts() }
    val repeats = watch(initial = emptyList()) { app.store.repeats() }

    Screen("Settings", onBack = { nav.back() }) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(listPadding(pad))) {
            LargeTitle("Settings")
            PageRow(onClick = { nav.navigate(AccountsRoute) }) {
                SettingRow(
                    PhosphorIcons.Bold.CreditCard,
                    "Accounts and cards",
                    value = if (accounts.isEmpty()) "Add" else "${accounts.size}",
                    arrow = true,
                )
            }
            PageRow(onClick = { nav.navigate(AutoLogRoute) }) {
                SettingRow(
                    PhosphorIcons.Bold.Lightning,
                    "Auto-log payments",
                    value = if (prefs.autoLog && AutoLogAccess.any(app)) "On" else "Off",
                    arrow = true,
                )
            }
            PageRow(onClick = { nav.navigate(RepeatsRoute) }) {
                SettingRow(
                    PhosphorIcons.Bold.Repeat,
                    "Repeating entries",
                    value = if (repeats.isEmpty()) "None" else "${repeats.size}",
                    arrow = true,
                )
            }
            PageRow { AppLockToggle() }
            ReminderRows()
            WidgetRow()

            GroupHeader("Appearance")
            Appearance(prefs)

            GroupHeader("Books")
            PageRow {
                ToggleRow(
                    PhosphorIcons.Bold.ClockCounterClockwise,
                    "Open last book on start",
                    null,
                    prefs.reopenLast,
                ) {
                    prefs.reopenLast = it
                }
            }

            BackupSection(books.filter { it.businessId == prefs.business })

            GroupHeader("About")
            PageRow {
                SettingRow(PhosphorIcons.Bold.Info, APP_NAME, value = "Version ${version()}")
            }
        }
    }
}

@Composable
private fun version(): String? {
    val context = LocalContext.current
    return remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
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

@Composable
private fun Appearance(prefs: Prefs) {
    PageRow {
        Segmented(
            ThemeMode.entries.map { it.name },
            prefs.theme.ordinal,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            prefs.theme = ThemeMode.entries[it]
        }
    }
    val light = prefs.theme == ThemeMode.Light
    PageRow {
        ToggleRow(
            PhosphorIcons.Bold.CircleHalf,
            "Pure black",
            if (light) "In dark theme" else null,
            prefs.pureBlack,
            enabled = !light,
        ) {
            prefs.pureBlack = it
        }
    }
    val possible = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    PageRow {
        ToggleRow(
            PhosphorIcons.Bold.Palette,
            "Wallpaper colours",
            if (possible) null else "Needs Android 12 or later",
            possible && prefs.wallpaperColours,
            enabled = possible,
        ) {
            prefs.wallpaperColours = it
        }
    }
}
