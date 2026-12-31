package dev.adityaongit.expenses.ui.kit

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CaretRight
import com.adamglin.phosphoricons.bold.Plus
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.ui.entry.arrow
import dev.adityaongit.expenses.ui.theme.Tabular
import dev.adityaongit.expenses.ui.theme.Tint
import dev.adityaongit.expenses.ui.theme.Tints
import dev.adityaongit.expenses.ui.theme.faint
import dev.adityaongit.expenses.ui.theme.tint
import kotlin.math.absoluteValue

/**
 * A heading above a group of rows, with the group's total on the right. [large] for a page's main
 * sections.
 */
@Composable
fun GroupHeader(
    text: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(top = if (large) 28.dp else 22.dp, bottom = 6.dp).semantics(
            mergeDescendants = true
        ) {
            heading()
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.run { if (large) titleLarge else titleSmall },
            color = if (large) c.onSurface else c.onSurfaceVariant,
        )
        if (trailing != null)
            Text(
                trailing,
                style = MaterialTheme.typography.labelLarge.merge(Tabular),
                color = c.onSurfaceVariant,
            )
    }
}

/** What holding a row does, with [label] to read out. */
class Hold(val label: String, val action: () -> Unit)

/**
 * A row straight on the page. Its content has 16 of its own at the sides, so it reaches out by that
 * much to line up with the title.
 */
@Composable
fun PageRow(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onHold: Hold? = null,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val touch =
        if (onClick == null) Modifier
        else if (onHold == null) Modifier.clickable(onClick = onClick)
        else
            Modifier.combinedClickable(
                onClick = onClick,
                onLongClickLabel = onHold.label,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onHold.action()
                },
            )
    Box(modifier.bleed(16.dp).clip(MaterialTheme.shapes.medium).then(touch)) {
        content()
    }
}

/** The row at the end of a list that adds one more to it. */
@Composable
fun AddRow(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    PageRow(modifier, onClick) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconDisc(PhosphorIcons.Bold.Plus)
            Text(
                text,
                Modifier.padding(start = 16.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** A Material list item with an amount on the right and a small line under it. */
@Composable
fun MoneyRow(
    headline: String,
    supporting: String?,
    amount: String?,
    amountColor: Color = MaterialTheme.colorScheme.onSurface,
    below: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    ListItem(
        headlineContent = {
            Text(
                headline,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent =
            supporting
                ?.takeIf { it.isNotBlank() }
                ?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        leadingContent = leading,
        trailingContent =
            amount?.let {
                {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            it,
                            style = MaterialTheme.typography.titleMedium.merge(Tabular),
                            color = amountColor,
                        )
                        if (below != null)
                            Text(
                                below,
                                style = MaterialTheme.typography.labelMedium.merge(Tabular),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                    }
                }
            },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/** A person's or shop's initial on a pale disc, as Google Pay shows someone without a photo. */
@Composable
fun Avatar(name: String, size: Int = 40) {
    val tint = Tints[name.trim().lowercase().hashCode().absoluteValue % Tints.size]
    Initial(name, size, tint.pale, tint.ink)
}

/** A book's initial, solid in its own colour so it stands apart from people. */
@Composable fun BookIcon(p: Book, size: Int = 40) = Initial(p.name, size, p.tint.fill, Color.White)

@Composable
private fun Initial(name: String, size: Int, fill: Color, ink: Color) {
    Box(Modifier.size(size.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
        Text(
            name.trim().take(1).uppercase(),
            style = MaterialTheme.typography.titleMedium,
            color = ink,
        )
    }
}

/** A line of muted text, for hints in forms. */
@Composable
fun Hint(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign: TextAlign? = null,
) {
    Text(
        text,
        modifier,
        color = color,
        textAlign = textAlign,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/**
 * A row of a settings page: icon, title with an optional line under it, and a value or arrow at the
 * end. With a [tint] the icon sits on a disc, for the rows that lead to a page of their own.
 */
@Composable
fun SettingRow(
    icon: ImageVector,
    title: String,
    text: String? = null,
    modifier: Modifier = Modifier,
    value: String? = null,
    arrow: Boolean = false,
    danger: Boolean = false,
    logo: Int? = null,
    tint: Tint? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (logo != null) Image(painterResource(logo), null, Modifier.size(24.dp))
        else if (tint != null) IconDisc(icon, ink = tint.ink, disc = tint.pale)
        else
            Icon(
                icon,
                null,
                Modifier.size(24.dp),
                tint = if (danger) c.error else c.onSurfaceVariant,
            )
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (danger) c.error else c.onSurface,
            )
            if (text != null)
                Text(
                    text,
                    Modifier.padding(top = 1.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant,
                )
        }
        if (value != null)
            Text(
                value,
                Modifier.widthIn(max = 180.dp),
                style = MaterialTheme.typography.bodyLarge.merge(Tabular),
                color = c.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        trailing?.invoke()
        if (arrow)
            Icon(
                PhosphorIcons.Bold.CaretRight,
                null,
                Modifier.size(20.dp),
                tint = c.faint,
            )
    }
}

/** A [SettingRow] that is one big switch. */
@Composable
fun ToggleRow(
    icon: ImageVector,
    title: String,
    text: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    SettingRow(
        icon,
        title,
        text,
        Modifier.toggleable(checked, enabled = enabled, role = Role.Switch) {
            haptic.performHapticFeedback(
                if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff
            )
            onChange(it)
        },
    ) {
        Switch(checked, enabled)
    }
}

/**
 * The start of a row, or a choice in a grid: a [logo] when there is one, else an icon in [ink] on a
 * pale [disc].
 */
@Composable
fun IconDisc(
    icon: ImageVector,
    size: Dp = 40.dp,
    logo: Int? = null,
    ink: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    disc: Color = MaterialTheme.colorScheme.primaryContainer,
    bank: Int? = null,
) {
    if (logo != null)
        Image(
            painterResource(logo),
            null,
            Modifier.size(size)
                .clip(CircleShape)
                .border(
                    0.5.dp,
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    CircleShape,
                ),
        )
    else
        Box(
            Modifier.size(size)
                .background(
                    if (bank != null) MaterialTheme.colorScheme.surfaceContainer else disc,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            // A bank's mark has no ground of its own, so it sits on the disc like an icon.
            if (bank != null) Image(painterResource(bank), null, Modifier.size(size * 0.55f))
            else Icon(icon, null, Modifier.size(size * 0.55f), tint = ink)
        }
}
