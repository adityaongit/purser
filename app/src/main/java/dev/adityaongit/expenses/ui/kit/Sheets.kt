@file:OptIn(ExperimentalMaterial3Api::class)

package dev.adityaongit.expenses.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Check
import com.adamglin.phosphoricons.bold.MagnifyingGlass
import com.adamglin.phosphoricons.bold.Money
import com.adamglin.phosphoricons.bold.UserPlus
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.ui.theme.Money

/** A bottom sheet with its title, and an optional action beside it. */
@Composable
fun Sheet(
    title: String,
    onDismiss: () -> Unit,
    action: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.Transparent,
        // Above the glass, and drawn on it below.
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        CompositionLocalProvider(LocalBackdrop provides LocalAppBackdrop.current) {
            GlassSheet {
                Row(
                    Modifier.fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, bottom = 10.dp)
                        .heightIn(min = 40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    action()
                }
                content()
            }
        }
    }
}

/**
 * The sheet itself: glass over the page it came from, with more tint than a button as there is more
 * to read on it.
 */
@Composable
private fun GlassSheet(content: @Composable ColumnScope.() -> Unit) {
    val page = MaterialTheme.colorScheme.background
    val round = 32.dp
    Column(
        Modifier.fillMaxWidth()
            // A long one stops under the clock.
            .statusBarsPadding()
            .glass(page.copy(alpha = 0.72f), round, blur = 24.dp, below = round)
            .navigationBarsPadding()
            // Rows and fields in a sheet bring 16 of their own.
            .padding(horizontal = Gutter - 16.dp)
    ) {
        Box(
            Modifier.align(Alignment.CenterHorizontally)
                .padding(top = 10.dp, bottom = 16.dp)
                .size(36.dp, 5.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
        )
        // What is on the glass has the glass behind it, not the page.
        CompositionLocalProvider(LocalBackdrop provides null) { content() }
    }
}

@Composable
fun FormSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Sheet(title, onDismiss) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }

/**
 * Save across the sheet, with Delete before it (Undo comes from the snackbar afterwards, so it
 * needs no confirmation).
 */
@Composable
fun SheetActions(
    saveEnabled: Boolean,
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
    deleteLabel: String = "Delete",
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onDelete != null)
            Box(
                Modifier.weight(1f)
                    .tap(deleteLabel, onClick = onDelete)
                    .heightIn(min = 52.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(deleteLabel, style = MaterialTheme.typography.titleMedium, color = Money.owe)
            }
        BigButton("Save", enabled = saveEnabled, onClick = onSave)
    }
}

@Composable
fun ConfirmDelete(title: String, message: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(
                onClick = onDelete,
                colors =
                    ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Delete")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Name something new, or rename it when [old] is set. */
@Composable
fun NameSheet(
    title: String,
    old: String?,
    label: String,
    hint: String?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf(old ?: "") }
    val focus = remember { FocusRequester() }
    FormSheet(title, onDismiss) {
        val field = Modifier.fillMaxWidth().focusRequester(focus)
        Field(name, { name = it }, label, field)
        // Something new starts by typing its name; an old name is there to read first.
        LaunchedEffect(Unit) { if (old == null) focus.requestFocus() }
        if (hint != null) Hint(hint)
        SheetActions(
            saveEnabled = name.isNotBlank() && name.trim() != old,
            onSave = { onSave(name.trim()) },
        )
    }
}

/** One row of a [ChoiceSheet]. */
data class Choice(
    val label: String,
    val supporting: String? = null,
    val leading: (@Composable () -> Unit)? = null,
)

/**
 * Material's list in a bottom sheet, for picking one of many: the chosen row is tinted and ticked.
 * Long lists get a search box; with [onNew], a name not in the list can be added.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoiceSheet(
    title: String,
    choices: List<Choice>,
    current: Int,
    onDismiss: () -> Unit,
    onNew: ((String) -> Unit)? = null,
    newLabel: String = "New party",
    newIcon: ImageVector = PhosphorIcons.Bold.UserPlus,
    onPick: (Int) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val shown =
        choices.withIndex().filter { q.isEmpty() || it.value.label.contains(q, ignoreCase = true) }
    Sheet(title, onDismiss) {
        if (choices.size > 7 || onNew != null)
            SearchField(query, if (onNew != null) "Search or add new" else "Search") { query = it }
        LazyColumn(contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            if (
                onNew != null &&
                    q.isNotEmpty() &&
                    choices.none { it.label.equals(q, ignoreCase = true) }
            )
                item {
                    ChoiceRow(
                        Choice(
                            "Add “$q”",
                            newLabel,
                            leading = { IconDisc(newIcon) },
                        ),
                        false,
                    ) {
                        onNew(q)
                    }
                }
            items(shown, key = { it.index }) { (i, c) -> ChoiceRow(c, i == current) { onPick(i) } }
        }
    }
}

/** The search box over a list in a sheet. */
@Composable
fun SearchField(query: String, hint: String, onChange: (String) -> Unit) {
    TextField(
        query,
        onChange,
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        placeholder = { Text(hint) },
        leadingIcon = { Icon(PhosphorIcons.Bold.MagnifyingGlass, null) },
        singleLine = true,
        shape = CircleShape,
        colors = fieldColors(),
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Done,
            ),
    )
}

/** One of a list of choices, tinted and ticked when it is the current one. */
@Composable
fun ChoiceRow(c: Choice, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(c.label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = c.supporting?.let { { Text(it) } },
        leadingContent = c.leading,
        trailingContent =
            if (selected)
                ({
                    Icon(
                        PhosphorIcons.Bold.Check,
                        "Chosen",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                })
            else null,
        colors =
            ListItemDefaults.colors(
                containerColor =
                    if (selected) MaterialTheme.colorScheme.surfaceContainerHigh
                    else Color.Transparent
            ),
        modifier =
            Modifier.clip(MaterialTheme.shapes.medium)
                .selectable(selected, role = Role.RadioButton, onClick = onClick),
    )
}
