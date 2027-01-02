package dev.adityaongit.expenses.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CloudArrowUp
import com.adamglin.phosphoricons.bold.CreditCard
import com.adamglin.phosphoricons.bold.Gear
import com.adamglin.phosphoricons.bold.Lightning
import com.adamglin.phosphoricons.bold.Palette
import com.adamglin.phosphoricons.bold.Repeat
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.AccountsRoute
import dev.adityaongit.expenses.AppearanceRoute
import dev.adityaongit.expenses.AutoLogRoute
import dev.adityaongit.expenses.BackupRoute
import dev.adityaongit.expenses.GeneralRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.RepeatsRoute
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.AutoLogAccess
import dev.adityaongit.expenses.data.appVersion
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.RowsScreen
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.theme.Tints

/** Settings for the whole app, a page each. Each book has its own settings from its menu. */
@Composable
fun SettingsScreen(nav: NavController) {
    val app = LocalApp.current
    val prefs = app.prefs
    val accounts = watch(initial = emptyList()) { app.store.accounts() }
    val repeats = watch(initial = emptyList()) { app.store.repeats() }

    @Composable
    fun Page(route: Any, icon: ImageVector, tint: String, title: String, value: String?) =
        PageRow(onClick = { nav.navigate(route) }) {
            SettingRow(
                icon,
                title,
                value = value,
                arrow = true,
                tint = Tints.first { it.name == tint },
            )
        }

    RowsScreen("Settings", { nav.back() }) {
        GroupHeader("Money")
        Page(
            AccountsRoute,
            PhosphorIcons.Bold.CreditCard,
            "Blue",
            "Accounts and cards",
            if (accounts.isEmpty()) "Add" else "${accounts.size}",
        )
        Page(
            AutoLogRoute,
            PhosphorIcons.Bold.Lightning,
            "Yellow",
            "Auto-log payments",
            if (prefs.autoLog && AutoLogAccess.any(app)) "On" else "Off",
        )
        Page(
            RepeatsRoute,
            PhosphorIcons.Bold.Repeat,
            "Purple",
            "Repeating entries",
            if (repeats.isEmpty()) "None" else "${repeats.size}",
        )

        GroupHeader("App")
        Page(GeneralRoute, PhosphorIcons.Bold.Gear, "Grey", "General", null)
        Page(
            AppearanceRoute,
            PhosphorIcons.Bold.Palette,
            "Pink",
            "Appearance",
            prefs.theme.name,
        )
        Page(
            BackupRoute,
            PhosphorIcons.Bold.CloudArrowUp,
            "Green",
            "Backup and restore",
            when {
                !prefs.driveOn -> "Off"
                prefs.driveError != null -> "Failed"
                else -> "On"
            },
        )
        UpdateRow()
        Version()
    }
}

@Composable
private fun Version() {
    val context = LocalContext.current
    val version = remember { context.appVersion }
    Hint(
        "$APP_NAME $version",
        Modifier.fillMaxWidth().padding(top = 32.dp),
        textAlign = TextAlign.Center,
    )
}
