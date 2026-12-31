package dev.adityaongit.expenses.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CaretLeft
import dev.adityaongit.expenses.ui.theme.ButtonGlow
import dev.adityaongit.expenses.ui.theme.faint
import dev.adityaongit.expenses.ui.theme.glassGlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** Collects a Room flow; [keys] say when to make a new one. */
@Composable
fun <T> watch(vararg keys: Any?, initial: T, flow: () -> Flow<T>): T =
    remember(*keys) { flow() }.collectAsStateWithLifecycle(initial).value

/** State that is still there when the page is left and opened again, for anything serializable. */
@Composable
inline fun <reified T : Any> rememberSaved(crossinline start: () -> T): MutableState<T> {
    val saver = Saver<T, String>({ Json.encodeToString(it) }, { Json.decodeFromString(it) })
    return rememberSaveable(stateSaver = saver) { mutableStateOf(start()) }
}

/** One snackbar host for the whole app, so an Undo survives leaving the screen it came from. */
class Notifier(val host: SnackbarHostState, private val scope: CoroutineScope) {
    fun show(message: String, undo: (() -> Unit)? = null) {
        scope.launch {
            host.currentSnackbarData?.dismiss()
            val result =
                host.showSnackbar(
                    message,
                    actionLabel = if (undo != null) "Undo" else null,
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) undo?.invoke()
        }
    }
}

val LocalNotifier = staticCompositionLocalOf<Notifier> { error("Notifier not provided") }

/** What goes here, when nothing does yet. */
@Composable
fun EmptyState(icon: ImageVector, title: String, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            icon,
            null,
            Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.faint,
        )
        Text(
            title,
            Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            text,
            Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Height of the floating top bar under the status bar. */
private val BarHeight = 60.dp

/**
 * Every page: content that runs edge to edge under a floating glass back button and actions. The
 * page starts with its own [LargeTitle]; the small one in the bar fades in once that has scrolled
 * away.
 */
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** Set when the page knows better than counting scroll, as with pages side by side. */
    scrolled: Boolean? = null,
    leading: (@Composable () -> Unit)? = null,
    middle: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val backdrop = rememberBackdrop()
    val limit = with(LocalDensity.current) { 44.dp.toPx() }
    var offset by remember { mutableFloatStateOf(0f) }
    val counter = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // Pulling past the top means the list is at its start, whatever was counted.
                offset = if (available.y > 0f) 0f else (offset - consumed.y).coerceAtLeast(0f)
                return Offset.Zero
            }
        }
    }
    val small = scrolled ?: (offset > limit)
    val titleAlpha by animateFloatAsState(if (small) 1f else 0f, tween(220), label = "title")
    val page = MaterialTheme.colorScheme.background
    CompositionLocalProvider(LocalBackdrop provides backdrop) {
        Scaffold(
            modifier.nestedScroll(counter),
            containerColor = page,
            topBar = {
                Box(Modifier.fillMaxWidth()) {
                    Box(Modifier.matchParentSize().alpha(titleAlpha).fadeBottom().background(page))
                    Row(
                        Modifier.fillMaxWidth()
                            .statusBarsPadding()
                            .heightIn(min = BarHeight)
                            .padding(horizontal = Gutter, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (leading != null) leading()
                        else if (onBack != null)
                            GlassButton(PhosphorIcons.Bold.CaretLeft, "Back", onClick = onBack)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (middle != null) middle()
                            else
                                Text(
                                    title,
                                    Modifier.alpha(titleAlpha),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                        }
                        // Keeps the title centred when only one side has a button.
                        if (actions != null) actions()
                        else if (middle == null && onBack != null) Box(Modifier.size(48.dp))
                    }
                }
            },
            bottomBar = bottomBar,
            snackbarHost = { SnackbarHost(LocalNotifier.current.host) { GlassNote(it) } },
        ) { pad ->
            Box(Modifier.fillMaxSize().backdropSource(backdrop).background(page)) { content(pad) }
        }
    }
}

/** A short message on glass, with a word to undo it. */
@Composable
private fun GlassNote(note: SnackbarData) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.padding(horizontal = Gutter, vertical = 8.dp)
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .glass(corner = 26.dp)
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            note.visuals.message,
            Modifier.weight(1f).padding(vertical = 14.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = c.onSurface,
        )
        note.visuals.actionLabel?.let { word ->
            Text(
                word,
                Modifier.tap(word, glow = glassGlow) { note.performAction() }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                style = MaterialTheme.typography.titleSmall,
                color = c.primary,
            )
        }
    }
}

/** Fades whatever is drawn before it towards the bottom edge. */
private fun Modifier.fadeBottom() =
    this.graphicsLayer {
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
        }
        .drawWithContent {
            drawContent()
            drawRect(
                Brush.verticalGradient(0.9f to Color.Black, 1f to Color.Transparent),
                blendMode = BlendMode.DstIn,
            )
        }

/** The page's name, large, as the first thing in its content. */
@Composable
fun LargeTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().padding(bottom = 12.dp).semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Floats its content above the page's bottom edge, clear of the gesture bar. */
@Composable
fun FloatingBar(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = Gutter)
            .padding(top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** A full-width button for a page's one main action. [quiet] is the lesser one of a pair. */
@Composable
fun RowScope.BigButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    quiet: Boolean = false,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    // Off is grey, not a washed-out blue that still looks tappable.
    val content =
        when {
            !enabled -> c.onSurface.copy(alpha = 0.38f)
            quiet -> c.onPrimaryContainer
            else -> c.onPrimary
        }
    val fill =
        when {
            !enabled -> c.surfaceContainerHigh.copy(alpha = 0.7f)
            quiet -> c.primaryContainer.copy(alpha = 0.7f)
            else -> c.primary.copy(alpha = 0.86f)
        }
    Row(
        Modifier.weight(1f)
            .tap(text, enabled = enabled, glow = ButtonGlow, onClick = onClick)
            .heightIn(min = 52.dp)
            .glass(fill)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.padding(end = 8.dp).size(20.dp), tint = content)
        Text(
            text,
            style = MaterialTheme.typography.titleMedium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The page's add button, in blue, at the end of a [FloatingBar]. */
@Composable
fun Fab(icon: ImageVector, label: String, wide: Boolean = true, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.tap(label, glow = ButtonGlow, onClick = onClick)
            .height(60.dp)
            .then(if (wide) Modifier else Modifier.width(60.dp))
            .glass(c.primary.copy(alpha = 0.86f))
            .padding(horizontal = if (wide) 20.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, if (wide) null else label, tint = c.onPrimary)
        if (wide)
            Text(
                label,
                Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                color = c.onPrimary,
            )
    }
}

/** The space between the screen's sides and everything on it. */
val Gutter = 24.dp

/**
 * Lets content out of [listPadding]'s margins: a sideways list by all of them, to the screen's
 * edges.
 */
fun Modifier.bleed(by: Dp = Gutter): Modifier = layout { m, c ->
    val extra = (by * 2).roundToPx()
    val p = m.measure(c.copy(minWidth = c.maxWidth + extra, maxWidth = c.maxWidth + extra))
    layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
}

/** Screen insets plus [Gutter] at the sides, and a little air under the last row. */
@Composable
fun listPadding(pad: PaddingValues): PaddingValues {
    val dir = LocalLayoutDirection.current
    return PaddingValues(
        start = pad.calculateStartPadding(dir) + Gutter,
        end = pad.calculateEndPadding(dir) + Gutter,
        top = pad.calculateTopPadding() + 4.dp,
        bottom = pad.calculateBottomPadding() + 20.dp,
    )
}

/** A page of rows under its [title], as all of the settings are. */
@Composable
fun RowsScreen(title: String, onBack: () -> Unit, rows: @Composable ColumnScope.() -> Unit) =
    Screen(title, onBack) { pad ->
        Column(Modifier.verticalScroll(rememberScrollState()).padding(listPadding(pad))) {
            LargeTitle(title)
            rows()
        }
    }
