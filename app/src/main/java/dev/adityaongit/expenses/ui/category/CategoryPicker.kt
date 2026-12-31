package dev.adityaongit.expenses.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Plus
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.CategoryLook
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.ui.kit.Field
import dev.adityaongit.expenses.ui.kit.FormSheet
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.kit.SheetActions
import dev.adityaongit.expenses.ui.kit.tap
import dev.adityaongit.expenses.ui.theme.Tabular
import dev.adityaongit.expenses.ui.theme.Tint
import dev.adityaongit.expenses.ui.theme.Tints
import dev.adityaongit.expenses.ui.theme.tint
import kotlinx.coroutines.flow.first

/** One choice in a [TileGrid]. */
data class Tile(val label: String, val icon: @Composable () -> Unit, val hint: String? = null)

/** Choices as icons to tap, four across; the last one asks for something [onNew]. */
@Composable
fun TileGrid(
    tiles: List<Tile>,
    selected: Int,
    newLabel: String = "New",
    onNew: () -> Unit,
    onPick: (Int) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    LazyVerticalGrid(
        GridCells.Adaptive(82.dp),
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        itemsIndexed(tiles) { i, t ->
            TileItem(t.label, t.hint, i == selected, t.icon) {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onPick(i)
            }
        }
        item { NewTile(newLabel, onNew) }
    }
}

@Composable
internal fun NewTile(label: String, onClick: () -> Unit) =
    TileItem(
        label,
        null,
        false,
        {
            IconDisc(
                PhosphorIcons.Bold.Plus,
                48.dp,
                ink = MaterialTheme.colorScheme.onSurface,
                disc = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
        },
        onClick,
    )

@Composable
internal fun TileItem(
    label: String,
    hint: String?,
    on: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Column(
        Modifier.tap(label, onClick = onClick)
            .clip(MaterialTheme.shapes.medium)
            .border(1.5.dp, if (on) c.primary else Color.Transparent, MaterialTheme.shapes.medium)
            .semantics(mergeDescendants = true) {
                selected = on
                contentDescription = listOfNotNull(label, hint).joinToString(", ")
            }
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Text(
            label,
            Modifier.padding(top = 7.dp),
            style = MaterialTheme.typography.labelMedium,
            color = c.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (hint != null)
            Text(
                hint,
                style = MaterialTheme.typography.labelSmall.merge(Tabular),
                color = c.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
    }
}

/** The colours a book or category can have, as dots. */
@Composable
fun TintRow(selected: Tint, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Tints.forEachIndexed { i, t ->
            val on = t == selected
            Box(
                Modifier.tap(t.name, Role.RadioButton) { onPick(i) }
                    .semantics {
                        contentDescription = t.name
                        this.selected = on
                    }
                    .size(38.dp)
                    .then(if (on) Modifier.border(2.dp, t.ink, CircleShape) else Modifier)
                    .padding(5.dp)
                    .background(t.fill, CircleShape)
            )
        }
    }
}

/**
 * Names a new category when [old] is empty, else changes or removes it. Until an icon or colour is
 * picked, both follow the name as it is typed. A look is saved here, for every book; [onSave] gets
 * the name.
 */
@Composable
fun CategorySheet(
    old: String,
    all: List<String>,
    used: Int,
    onDismiss: () -> Unit,
    onRemove: (() -> Unit)? = null,
    onSave: (String) -> Unit,
) {
    val app = LocalApp.current
    val before = remember { look(old) }
    var name by remember { mutableStateOf(old) }
    var icon by remember { mutableStateOf(before?.icon) }
    var tint by remember { mutableStateOf(before?.tint) }
    val taken = all.any { it != old && it.equals(name.trim(), ignoreCase = true) }
    val shown = CategoryIcons[icon] ?: categoryIcon(name)
    val colour = Tints.getOrNull(tint ?: -1) ?: categoryTint(name)
    FormSheet(if (old.isEmpty()) "New category" else "Category", onDismiss) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconDisc(shown, 52.dp, ink = colour.ink, disc = colour.pale)
            Field(
                name,
                { name = it },
                "Name",
                Modifier.weight(1f),
                error = if (taken) "This name is already used" else null,
            )
        }
        TintRow(colour) { tint = it }
        // Three rows that scroll sideways, so Save stays in view. It opens at the icon in use.
        val icons = remember { CategoryIcons.entries.distinctBy { it.value } }
        val grid =
            rememberLazyGridState(
                (icons.indexOfFirst { it.value == shown } / 3 * 3 - 6).coerceAtLeast(0)
            )
        LazyHorizontalGrid(
            GridCells.Fixed(3),
            Modifier.fillMaxWidth().height(168.dp),
            grid,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(icons, key = { it.key }) { (key, v) ->
                val on = v == shown
                Box(
                    Modifier.tap(key, Role.RadioButton) { icon = key }
                        .semantics {
                            contentDescription = key
                            selected = on
                        }
                        .size(52.dp)
                        .background(if (on) colour.fill else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        v,
                        null,
                        Modifier.size(26.dp),
                        tint = if (on) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (old.isNotEmpty() && used > 0 && name.trim() != old)
            Hint("Also renames $used past ${if (used == 1) "entry" else "entries"}.")
        SheetActions(
            saveEnabled =
                name.isNotBlank() &&
                    !taken &&
                    (name.trim() != old || icon != before?.icon || tint != before?.tint),
            onSave = {
                if (icon != null || tint != null) {
                    val look =
                        CategoryLook(
                            name.trim().lowercase(),
                            icon ?: icons.first { it.value == shown }.key,
                            tint ?: Tints.indexOf(colour),
                        )
                    app.write { save(look) }
                }
                onSave(name.trim())
            },
            onDelete = onRemove,
            deleteLabel = "Remove",
        )
    }
}
