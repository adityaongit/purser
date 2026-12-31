@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalTextApi::class)

package dev.adityaongit.expenses.ui.theme

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.adityaongit.expenses.R
import kotlin.math.roundToInt

// Google Sans, the face Google Pay is set in, free to ship since 2025. One variable file cut down
// to Latin; other scripts fall back to the phone's own fonts. Large text is regular weight.
private val Sans =
    FontFamily(
        listOf(400, 500, 600, 700).map { w ->
            Font(
                R.font.google_sans,
                FontWeight(w),
                variationSettings = FontVariation.Settings(FontVariation.weight(w)),
            )
        }
    )

private fun style(weight: Int, size: Int, line: Int, spacing: Double = 0.0) =
    TextStyle(
        fontFamily = Sans,
        fontWeight = FontWeight(weight),
        fontSize = size.sp,
        lineHeight = line.sp,
        letterSpacing = spacing.sp,
    )

private val Type =
    Typography(
        displayLarge = style(400, 52, 60, -0.5),
        displayMedium = style(400, 40, 48, -0.4),
        displaySmall = style(400, 32, 40),
        headlineLarge = style(400, 28, 36),
        headlineMedium = style(400, 24, 32),
        headlineSmall = style(400, 22, 28),
        titleLarge = style(400, 20, 28),
        titleMedium = style(500, 16, 22),
        titleSmall = style(500, 14, 20),
        bodyLarge = style(400, 16, 22),
        bodyMedium = style(400, 14, 20),
        bodySmall = style(400, 12, 16),
        labelLarge = style(500, 14, 20),
        labelMedium = style(500, 12, 16),
        labelSmall = style(500, 11, 14),
    )

// Things you press are capsules or circles; these are for the rest.
private val Rounded =
    Shapes(
        extraSmall = RoundedCornerShape(12.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp), // text fields and tiles
        large = RoundedCornerShape(20.dp), // cards
        extraLarge = RoundedCornerShape(28.dp), // sheets and dialogs
    )

/** Tabular figures, so amounts line up in columns. */
val Tabular = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun AppTheme(
    dark: Boolean,
    wallpaper: Boolean,
    black: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scheme =
        when {
            wallpaper && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            dark -> DarkBlue
            else -> LightBlue
        }.let { if (black) it.pureBlack() else it }
    CompositionLocalProvider(
        LocalMoney provides if (dark) DarkMoney else LightMoney,
        LocalDark provides dark,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            typography = Type,
            shapes = Rounded,
            content = content,
        )
    }
}

/** The screen width, in dp, that the app's sizes were chosen on. */
private const val DRAWN_FOR = 411

/**
 * How dense to draw on a screen [widthDp] wide. A narrower one than the app was drawn for gets
 * everything a little smaller, as at full size it looks zoomed in; at most 15%, to stay readable.
 */
fun fitDensity(dpi: Int, widthDp: Int): Int =
    (dpi * (widthDp / DRAWN_FOR.toFloat()).coerceIn(0.85f, 1f)).roundToInt()

/** Applies [fitDensity] to a whole activity, so its dialogs get it too. For attachBaseContext. */
fun Activity.fitToScreen() {
    val now = baseContext.resources.configuration
    // An empty one, so that all but the density stays the phone's.
    val change = Configuration()
    change.densityDpi = fitDensity(now.densityDpi, now.smallestScreenWidthDp)
    applyOverrideConfiguration(change)
}
