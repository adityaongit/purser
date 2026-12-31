package dev.adityaongit.expenses.ui.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.adityaongit.expenses.data.Book
import kotlin.math.absoluteValue

// Google Pay's colours. Light is measured from its store screenshots: a white page, near-white
// cards, pale blue behind icons, near-black text. Those show no dark theme, so dark is Google's
// own dark palette, as its other apps use. "Wallpaper colours" replaces it when on.
val LightBlue =
    lightColorScheme(
        primary = Color(0xFF0B57D0),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD3E3FD),
        onPrimaryContainer = Color(0xFF0842A0),
        secondary = Color(0xFF5F6368),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFD3E3FD),
        onSecondaryContainer = Color(0xFF0842A0),
        tertiary = Color(0xFF1A73E8),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFE9EEF6),
        onTertiaryContainer = Color(0xFF1F1F1F),
        error = Color(0xFFC5221F),
        errorContainer = Color(0xFFFCE8E6),
        onErrorContainer = Color(0xFF5A0D0A),
        background = Color.White,
        onBackground = Color(0xFF1F1F1F),
        surface = Color.White,
        onSurface = Color(0xFF1F1F1F),
        surfaceVariant = Color(0xFFE9EEF6),
        onSurfaceVariant = Color(0xFF5F6368),
        outline = Color(0xFF80868B),
        outlineVariant = Color(0xFFDDE1E6),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF8FAFD),
        surfaceContainer = Color(0xFFF1F4F9),
        surfaceContainerHigh = Color(0xFFE9EEF6),
        surfaceContainerHighest = Color(0xFFE3E8EF),
        surfaceDim = Color(0xFFDDE3EA),
        surfaceBright = Color.White,
        inverseSurface = Color(0xFF303030),
        inverseOnSurface = Color(0xFFF2F2F2),
        inversePrimary = Color(0xFFA8C7FA),
    )

val DarkBlue =
    darkColorScheme(
        primary = Color(0xFFA8C7FA),
        onPrimary = Color(0xFF062E6F),
        primaryContainer = Color(0xFF1F3760),
        onPrimaryContainer = Color(0xFFD3E3FD),
        secondary = Color(0xFFBDC1C6),
        onSecondary = Color(0xFF1F1F1F),
        secondaryContainer = Color(0xFF1F3760),
        onSecondaryContainer = Color(0xFFD3E3FD),
        tertiary = Color(0xFF8AB4F8),
        onTertiary = Color(0xFF062E6F),
        tertiaryContainer = Color(0xFF282A2C),
        onTertiaryContainer = Color(0xFFE3E3E3),
        error = Color(0xFFF28B82),
        onError = Color(0xFF3B0705),
        errorContainer = Color(0xFF4A1F1C),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF131314),
        onBackground = Color(0xFFE3E3E3),
        surface = Color(0xFF131314),
        onSurface = Color(0xFFE3E3E3),
        surfaceVariant = Color(0xFF282A2C),
        onSurfaceVariant = Color(0xFFA3A8AE),
        outline = Color(0xFF8E9297),
        outlineVariant = Color(0xFF37393C),
        surfaceContainerLowest = Color(0xFF0E0E0F),
        surfaceContainerLow = Color(0xFF1E1F20),
        surfaceContainer = Color(0xFF232527),
        surfaceContainerHigh = Color(0xFF2A2C2F),
        surfaceContainerHighest = Color(0xFF333537),
        surfaceDim = Color(0xFF131314),
        surfaceBright = Color(0xFF5A5C5F),
        inverseSurface = Color(0xFFE3E3E3),
        inverseOnSurface = Color(0xFF303030),
        inversePrimary = Color(0xFF0B57D0),
    )

/**
 * Money colours, fixed under any wallpaper so they always mean the same thing. Owe: what you owe, a
 * negative balance, over budget. Paid: money in, what others owe you.
 */
@Immutable
data class MoneyColors(
    val owe: Color,
    val paid: Color,
    /** A switch that is on. */
    val on: Color,
)

val LightMoney =
    MoneyColors(
        owe = Color(0xFFC5221F),
        paid = Color(0xFF137333),
        on = Color(0xFF2DAA52),
    )

val DarkMoney =
    MoneyColors(
        owe = Color(0xFFF28B82),
        paid = Color(0xFF81C995),
        on = Color(0xFF32B85A),
    )

val LocalMoney = staticCompositionLocalOf { LightMoney }

val LocalDark = staticCompositionLocalOf { false }

/** Quieter than grey text, for an arrow or an icon that only marks a place. */
val ColorScheme.faint: Color
    get() = onSurfaceVariant.copy(alpha = 0.6f)

/** Access as `Money.owe`, alongside MaterialTheme.colorScheme. */
val Money: MoneyColors
    @Composable @ReadOnlyComposable get() = LocalMoney.current

/** The app's theme, which can differ from the phone's. */
val isDark: Boolean
    @Composable @ReadOnlyComposable get() = LocalDark.current

/** Laid over glass so that what is on it can be read, thin enough for the page to show through. */
val glassTint: Color
    @Composable
    @ReadOnlyComposable
    get() = if (isDark) Color(0xFF1C1D1F).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.4f)

/** The light under a finger on glass. White does not show on a white page, so there it is blue. */
val glassGlow: Color
    @Composable
    @ReadOnlyComposable
    get() =
        if (isDark) Color.White.copy(alpha = 0.3f)
        else MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)

/** The light under a finger on a coloured button. */
val ButtonGlow = Color.White.copy(alpha = 0.36f)

/**
 * A colour for a book or a category, from Google's palette: [fill] goes under white text, [ink] is
 * an icon or letter, and [pale] the disc under it.
 */
@Immutable
data class Tint(
    val name: String,
    val fill: Color,
    private val light: Color,
    private val lightDisc: Color,
    private val dark: Color,
) {
    val ink: Color
        @Composable @ReadOnlyComposable get() = if (isDark) dark else light

    val pale: Color
        @Composable @ReadOnlyComposable get() = if (isDark) dark.copy(alpha = 0.2f) else lightDisc
}

/** Books and categories store a place in this list, so add to its end and keep the order. */
val Tints =
    listOf(
        Tint("Blue", Color(0xFF0B57D0), Color(0xFF0842A0), Color(0xFFD3E3FD), Color(0xFFA8C7FA)),
        Tint("Teal", Color(0xFF007B83), Color(0xFF00606A), Color(0xFFCBF0F8), Color(0xFF78D9EC)),
        Tint("Yellow", Color(0xFF9A6200), Color(0xFF7A4B00), Color(0xFFFEEFC3), Color(0xFFFDD663)),
        Tint("Pink", Color(0xFFB80672), Color(0xFF9C166B), Color(0xFFFDCFE8), Color(0xFFFF8BCB)),
        Tint("Purple", Color(0xFF7627BB), Color(0xFF681DA8), Color(0xFFE9D2FD), Color(0xFFD7AEFB)),
        Tint("Green", Color(0xFF188038), Color(0xFF0D652D), Color(0xFFCEEAD6), Color(0xFF81C995)),
        Tint("Orange", Color(0xFFB84A00), Color(0xFF8F3D00), Color(0xFFFEDFC8), Color(0xFFFCAD70)),
        Tint("Grey", Color(0xFF5F6368), Color(0xFF3C4043), Color(0xFFE8EAED), Color(0xFFBDC1C6)),
    )

/** The tint picked for the book, else one from its id, so every old book has a steady colour. */
val Book.tint: Tint
    get() = Tints.getOrNull(settings.tint) ?: Tints[id.hashCode().absoluteValue % Tints.size]

/**
 * Dark theme on true black, so AMOLED pixels switch off. Containers step up in neutral greys so
 * rows and cards still read as separate.
 */
fun ColorScheme.pureBlack() =
    copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF111113),
        surfaceContainer = Color(0xFF141417),
        surfaceContainerHigh = Color(0xFF1C1C20),
        surfaceContainerHighest = Color(0xFF26262B),
        surfaceBright = Color(0xFF4A4A50),
    )
