package dev.adityaongit.expenses.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Check
import com.adamglin.phosphoricons.bold.MagnifyingGlass
import com.adamglin.phosphoricons.bold.X
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.glassGlow
import dev.adityaongit.expenses.ui.theme.isDark
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** A small capsule that opens or clears something. */
@Composable
fun Pill(
    label: String,
    icon: ImageVector? = null,
    on: Boolean = false,
    clear: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val ink = if (on) c.onSecondaryContainer else c.onSurface
    Row(
        // The capsule is 36 high; the space around it makes the touch target 48.
        modifier
            .tap(if (clear) "Clear $label" else label, onClick = onClick)
            .padding(vertical = 6.dp)
            .heightIn(min = 36.dp)
            .then(if (on) Modifier.frost(c.secondaryContainer) else Modifier.frost())
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(17.dp), tint = ink)
        Text(
            label,
            Modifier.widthIn(max = 230.dp),
            style = MaterialTheme.typography.labelLarge,
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (clear) Icon(PhosphorIcons.Bold.X, null, Modifier.size(15.dp), tint = ink)
    }
}

/**
 * What can be done with something, as a sheet from the bottom: a [title] and one [MenuItem] a row.
 */
@Composable
fun Menu(
    open: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (open)
        Sheet(title, onDismiss) { Column(Modifier.padding(bottom = 20.dp), content = content) }
}

@Composable
fun MenuItem(
    text: String,
    icon: ImageVector,
    danger: Boolean = false,
    on: Boolean = false,
    onClick: () -> Unit,
) =
    SettingRow(icon, text, modifier = Modifier.clickable(onClick = onClick), danger = danger) {
        if (on)
            Icon(
                PhosphorIcons.Bold.Check,
                "Chosen",
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
    }

/** A search box for a [Screen]'s bar, focused as it appears. */
@Composable
fun SearchBox(query: String, onChange: (String) -> Unit, hint: String, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val c = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { focus.requestFocus() }
    BasicTextField(
        query,
        onChange,
        Modifier.fillMaxWidth().focusRequester(focus),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
        cursorBrush = SolidColor(c.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    ) { field ->
        Row(
            Modifier.height(48.dp).glass().padding(start = 14.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                PhosphorIcons.Bold.MagnifyingGlass,
                null,
                Modifier.size(20.dp),
                tint = c.onSurfaceVariant,
            )
            Box(Modifier.weight(1f).padding(start = 10.dp)) {
                if (query.isEmpty())
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.onSurfaceVariant,
                    )
                field()
            }
            PillIcon(PhosphorIcons.Bold.X, "Close search", onClick = onClose)
        }
    }
}

/**
 * Equal choices in a row on a [track], with a [thumb] under the [selected] one. Tap another, or
 * drag the thumb there: on its way it is a [Droplet].
 */
@Composable
private fun Sliding(
    count: Int,
    selected: Int,
    role: Role,
    modifier: Modifier,
    inset: Dp,
    track: Modifier,
    thumb: Modifier,
    onSelect: (Int) -> Unit,
    choice: @Composable (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val dragged by source.collectIsDraggedAsState()
    val place = remember { Animatable(selected.toFloat()) }
    val latest by rememberUpdatedState(selected)
    LaunchedEffect(selected) { place.animateTo(selected.toFloat(), Slide) }
    val grip by
        animateFloatAsState(if (dragged || place.isRunning) 1f else 0f, Slide, label = "grip")
    val bar = rememberBackdrop()

    fun select(i: Int) {
        if (i != latest) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onSelect(i)
    }
    BoxWithConstraints(modifier) {
        val w = (maxWidth - inset * 2) / count
        val h = maxHeight - inset * 2
        val step = with(LocalDensity.current) { w.toPx() }
        val corner = with(LocalDensity.current) { inset.toPx() }
        val drag = rememberDraggableState { by ->
            scope.launch { place.snapTo((place.value + by / step).coerceIn(0f, count - 1f)) }
        }
        val at = { Offset(corner + place.value * step, corner) }
        Box(
            Modifier.fillMaxSize()
                .draggable(
                    drag,
                    Orientation.Horizontal,
                    interactionSource = source,
                    onDragStopped = {
                        select(place.value.roundToInt())
                        // Where it was let go, or back when that was not allowed.
                        place.animateTo(latest.toFloat(), Slide)
                    },
                )
                .backdropSource(bar)
                .then(track)
        ) {
            Box(
                Modifier.offset { at().round() }
                    .size(w, h)
                    .alpha(1f - grip.coerceIn(0f, 1f))
                    .then(thumb)
            )
            Row(Modifier.padding(inset)) {
                repeat(count) { i ->
                    Box(
                        Modifier.width(w).fillMaxHeight().clip(CircleShape).selectable(
                            i == selected,
                            remember { MutableInteractionSource() },
                            null,
                            role = role,
                        ) {
                            select(i)
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        choice(i)
                    }
                }
            }
        }
        if (grip > 0f) Droplet(bar, DpSize(w, h), { grip }, at)
    }
}

/** How a thumb slides: it arrives, then settles. */
private val Slide = spring<Float>(dampingRatio = 0.75f, stiffness = 380f)

/** One choice of a few words. */
@Composable
fun Segmented(
    options: List<String>,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Sliding(
        options.size,
        selected,
        Role.RadioButton,
        modifier.height(40.dp),
        3.dp,
        Modifier.background(c.surfaceContainerHigh, CircleShape),
        Modifier.softShadow(8.dp, 0.12f)
            .background(if (isDark) c.surfaceBright else Color.White, CircleShape),
        onSelect,
    ) { i ->
        Text(
            options[i],
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (i == selected) c.onSurface else c.onSurfaceVariant,
        )
    }
}

/** A floating glass tab bar. */
@Composable
fun GlassTabs(
    tabs: List<Pair<ImageVector, String>>,
    selected: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Sliding(
        tabs.size,
        selected,
        Role.Tab,
        modifier.height(60.dp),
        4.dp,
        Modifier.glass(),
        Modifier.background(c.secondaryContainer.copy(alpha = 0.8f), CircleShape),
        onSelect,
    ) { i ->
        val (icon, label) = tabs[i]
        val ink = if (i == selected) c.onSecondaryContainer else c.onSurface
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(24.dp), tint = ink)
            Text(label, style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1)
        }
    }
}

/** One button of a [GlassActions] bar. */
class BarAction(
    val label: String,
    val icon: ImageVector,
    val danger: Boolean = false,
    val onClick: () -> Unit,
)

/** A floating glass bar of things to do, in the place and size of [GlassTabs]. */
@Composable
fun GlassActions(actions: List<BarAction>, enabled: Boolean) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(58.dp).glass().padding(4.dp)) {
        actions.forEach { action ->
            val ink = if (action.danger) Money.owe else c.onSurface
            Column(
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .alpha(if (enabled) 1f else 0.4f)
                    .tap(
                        action.label,
                        enabled = enabled,
                        glow = glassGlow,
                        onClick = action.onClick,
                    ),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(action.icon, null, Modifier.size(22.dp), tint = ink)
                Text(
                    action.label,
                    Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = ink,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * An iOS switch, which Material has none of. The row it sits in is the control, so it takes no taps
 * itself.
 */
@Composable
fun Switch(checked: Boolean, enabled: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val off = c.onSurface.copy(alpha = 0.16f)
    val on = Money.on
    val place = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) { place.animateTo(if (checked) 1f else 0f, Slide) }
    val grip by animateFloatAsState(if (place.isRunning) 1f else 0f, Slide, label = "grip")
    val bar = rememberBackdrop()
    val (inset, travel) = with(LocalDensity.current) { 2.dp.toPx() to 22.dp.toPx() }
    val at = { Offset(inset + travel * place.value, inset) }
    val knob = DpSize(36.dp, 24.dp)
    Box(Modifier.alpha(if (enabled) 1f else 0.4f).size(62.dp, 28.dp)) {
        Box(
            Modifier.fillMaxSize().backdropSource(bar).drawBehind {
                drawRoundRect(
                    lerp(off, on, place.value.coerceIn(0f, 1f)),
                    cornerRadius = CornerRadius(size.height / 2),
                )
            }
        ) {
            Box(
                Modifier.offset { at().round() }
                    .size(knob)
                    .alpha(1f - grip.coerceIn(0f, 1f))
                    .softShadow(6.dp, 0.18f)
                    .background(Color.White, CircleShape)
            )
        }
        if (grip > 0f) Droplet(bar, knob, { grip }, at)
    }
}
