package dev.adityaongit.expenses.ui.kit

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Check
import com.adamglin.phosphoricons.bold.MagnifyingGlass
import com.adamglin.phosphoricons.bold.X
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.isDark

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
            .then(
                if (on) Modifier.background(c.secondaryContainer, CircleShape)
                else Modifier.border(1.dp, c.outlineVariant, CircleShape)
            )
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

/** Equal choices in a row, with a [thumb] that slides to the [selected] one. */
@Composable
private fun Sliding(
    count: Int,
    selected: Int,
    role: Role,
    modifier: Modifier,
    thumb: Modifier,
    onSelect: (Int) -> Unit,
    choice: @Composable (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(modifier) {
        val w = maxWidth / count
        val x by
            animateDpAsState(
                w * selected,
                spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                label = "thumb",
            )
        Box(Modifier.offset(x = x).width(w).fillMaxHeight().then(thumb))
        Row {
            repeat(count) { i ->
                Box(
                    Modifier.width(w).fillMaxHeight().clip(CircleShape).selectable(
                        i == selected,
                        remember { MutableInteractionSource() },
                        null,
                        role = role,
                    ) {
                        if (i != selected)
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(i)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    choice(i)
                }
            }
        }
    }
}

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
        modifier.height(40.dp).background(c.surfaceContainerHigh, CircleShape).padding(3.dp),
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
        modifier.height(58.dp).glass().padding(4.dp),
        Modifier.background(c.secondaryContainer, CircleShape),
        onSelect,
    ) { i ->
        val (icon, label) = tabs[i]
        val ink = if (i == selected) c.onSecondaryContainer else c.onSurfaceVariant
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(24.dp), tint = ink)
            Text(label, style = MaterialTheme.typography.labelSmall, color = ink, maxLines = 1)
        }
    }
}

/**
 * An iOS switch, which Material has none of. The row it sits in is the control, so it takes no taps
 * itself.
 */
@Composable
fun Switch(checked: Boolean, enabled: Boolean = true) {
    val x by
        animateDpAsState(
            if (checked) 22.dp else 2.dp,
            spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
            label = "switch",
        )
    val on by animateFloatAsState(if (checked) 1f else 0f, tween(180), label = "track")
    val c = MaterialTheme.colorScheme
    val track =
        lerp(
            c.onSurface.copy(alpha = 0.16f),
            Money.on,
            on,
        )
    Box(
        Modifier.alpha(if (enabled) 1f else 0.4f).size(52.dp, 32.dp).background(track, CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.offset(x = x)
                .size(28.dp)
                .softShadow(6.dp, 0.18f)
                .background(Color.White, CircleShape)
        )
    }
}
