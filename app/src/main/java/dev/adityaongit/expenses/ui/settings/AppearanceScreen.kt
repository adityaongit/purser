package dev.adityaongit.expenses.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CircleHalf
import com.adamglin.phosphoricons.bold.Palette
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.ThemeMode
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.RowsScreen
import dev.adityaongit.expenses.ui.kit.Segmented
import dev.adityaongit.expenses.ui.kit.ToggleRow

/** Light or dark, and where the colours come from. */
@Composable
fun AppearanceScreen(nav: NavController) {
    val prefs = LocalApp.current.prefs
    val light = prefs.theme == ThemeMode.Light
    val hasWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    RowsScreen("Appearance", { nav.back() }) {
        Segmented(
            ThemeMode.entries.map { it.name },
            prefs.theme.ordinal,
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
        ) {
            prefs.theme = ThemeMode.entries[it]
        }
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
        PageRow {
            ToggleRow(
                PhosphorIcons.Bold.Palette,
                "Wallpaper colours",
                if (hasWallpaper) null else "Needs Android 12 or later",
                hasWallpaper && prefs.wallpaperColours,
                enabled = hasWallpaper,
            ) {
                prefs.wallpaperColours = it
            }
        }
    }
}
