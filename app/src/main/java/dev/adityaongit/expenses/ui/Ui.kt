@file:OptIn(ExperimentalMaterial3Api::class)

package dev.adityaongit.expenses.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.qtyText
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

// ---- Theme ----

// A fixed palette instead of wallpaper colors, so red and green always mean the same thing.
private val Light = lightColorScheme(
    primary = Color(0xFF3B4CC0), onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E4FF), onPrimaryContainer = Color(0xFF101C6B),
    secondaryContainer = Color(0xFFE6E8F4), onSecondaryContainer = Color(0xFF1B1F33),
    background = Color(0xFFF1F2F6), onBackground = Color(0xFF16181F),
    surface = Color.White, onSurface = Color(0xFF16181F), onSurfaceVariant = Color(0xFF5B5F6E),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFF7F8FB),
    surfaceContainerHigh = Color(0xFFEEEFF4), surfaceContainerHighest = Color(0xFFE6E7EE),
    outline = Color(0xFF8A8E9C), outlineVariant = Color(0xFFE2E4EB), error = Color(0xFFC62828),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFB8C2FF), onPrimary = Color(0xFF15237E),
    primaryContainer = Color(0xFF2D3CA6), onPrimaryContainer = Color(0xFFE0E4FF),
    secondaryContainer = Color(0xFF2E3142), onSecondaryContainer = Color(0xFFE1E3F2),
    background = Color(0xFF0F1015), onBackground = Color(0xFFE4E5EC),
    surface = Color(0xFF1A1B22), onSurface = Color(0xFFE4E5EC), onSurfaceVariant = Color(0xFFA6A9B8),
    surfaceContainerLowest = Color(0xFF141519), surfaceContainerLow = Color(0xFF1A1B22), surfaceContainer = Color(0xFF1F2028),
    surfaceContainerHigh = Color(0xFF282932), surfaceContainerHighest = Color(0xFF32333D),
    outline = Color(0xFF8B8E9C), outlineVariant = Color(0xFF2C2E38), error = Color(0xFFFF8A80),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

private val ColorScheme.isDark get() = background.luminance() < 0.5f

/** Text for money spent or owed: daily totals, expenses, credit taken, what you owe. */
val ColorScheme.red: Color get() = if (isDark) Color(0xFFFF8E8E) else Color(0xFFC62828)

/** Text for money paid off: debits, advances. */
val ColorScheme.green: Color get() = if (isDark) Color(0xFF6EDBA6) else Color(0xFF0D7F4F)

/** Button fills, the same in light and dark so white text always reads. */
val SolidRed = Color(0xFFCF2E2E)
val SolidGreen = Color(0xFF0E8752)

/** Tabular digits, so amounts line up. */
val Tabular = TextStyle(fontFeatureSettings = "tnum")

// ---- Data helpers ----

/** Collects a Room flow; [keys] say when to make a new one. */
@Composable
fun <T> watch(vararg keys: Any?, initial: T, flow: () -> Flow<T>): T =
    remember(*keys) { flow() }.collectAsStateWithLifecycle(initial).value

private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
private val shortDay = DateTimeFormatter.ofPattern("EEE, d MMM")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
fun dateLabel(iso: String): String = LocalDate.parse(iso).format(dayFormat)
fun monthLabel(isoMonth: String): String = YearMonth.parse(isoMonth).format(monthFormat)
fun today(): String = LocalDate.now().toString()

/** "Today", "Yesterday", "Mon, 8 Dec", or with the year when it is not this year. */
fun dayHeading(iso: String): String {
    val d = LocalDate.parse(iso)
    val now = LocalDate.now()
    return when (d) {
        now -> "Today"
        now.minusDays(1) -> "Yesterday"
        else -> d.format(if (d.year == now.year) shortDay else dayFormat)
    }
}

/** "just now", "5 minutes ago", "Yesterday", "8 Dec". */
fun ago(millis: Long): String {
    val now = System.currentTimeMillis()
    return if (now - millis < DateUtils.MINUTE_IN_MILLIS) "just now"
    else DateUtils.getRelativeTimeSpanString(millis, now, DateUtils.MINUTE_IN_MILLIS).toString()
}

/** What you owe a party, in words. Positive due: you owe them. Negative: you paid them in advance. */
fun dueText(due: Long): String = when {
    due > 0 -> "You owe ${money(due)}"
    due < 0 -> "Advance ${money(-due)}"
    else -> "Settled"
}

@Composable
fun dueColor(due: Long): Color = when {
    due > 0 -> MaterialTheme.colorScheme.red
    due < 0 -> MaterialTheme.colorScheme.green
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

// ---- Building blocks ----

/** A white card on the grey background. */
@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    if (onClick == null) Card(modifier.fillMaxWidth(), shape = shape, colors = colors, content = content)
    else Card(onClick, modifier.fillMaxWidth(), shape = shape, colors = colors, content = content)
}

/**
 * The card at the top of every list: one headline amount, then a breakdown.
 * [rows] are label, amount and the amount's color.
 */
@Composable
fun TotalsCard(title: String, amount: String, amountColor: Color = Color.Unspecified, rows: List<Triple<String, String, Color>> = emptyList(), footer: String? = null) {
    Panel {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(amount, style = MaterialTheme.typography.titleLarge.merge(Tabular), fontWeight = FontWeight.Bold, color = amountColor)
            }
            if (rows.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { (label, value, color) ->
                        Row {
                            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.bodyLarge.merge(Tabular), fontWeight = FontWeight.Medium, color = color)
                        }
                    }
                }
            }
            if (footer != null) Text(
                footer,
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A date or month above a group of entries, with the group's total on the right. */
@Composable
fun GroupHeader(text: String, trailing: String? = null) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 8.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelLarge.merge(Tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A small label: "2 Mistri", "Credit · taken". */
@Composable
fun Tag(text: String, color: Color = MaterialTheme.colorScheme.onSecondaryContainer, container: Color = MaterialTheme.colorScheme.secondaryContainer) {
    Surface(color = container, shape = RoundedCornerShape(6.dp)) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** First letter of a name in a circle. */
@Composable
fun Avatar(name: String, color: Color = MaterialTheme.colorScheme.primaryContainer, content: Color = MaterialTheme.colorScheme.onPrimaryContainer) {
    Box(Modifier.size(42.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = content, fontWeight = FontWeight.SemiBold)
    }
}

/** A list row: title and subtitle on the left, amount and a small line under it on the right. */
@Composable
fun EntryRow(
    title: String,
    subtitle: String?,
    amount: String,
    amountColor: Color,
    modifier: Modifier = Modifier,
    below: String? = null,
    leading: (@Composable () -> Unit)? = null,
    tags: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) { leading(); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (tags != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), content = tags)
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(amount, style = MaterialTheme.typography.titleMedium.merge(Tabular), fontWeight = FontWeight.SemiBold, color = amountColor)
            if (below != null) Text(below, style = MaterialTheme.typography.bodySmall.merge(Tabular), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun RowDivider() = HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

/** The fixed bar of big buttons at the bottom of a list. */
@Composable
fun ActionBar(content: @Composable RowScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 12.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun RowScope.ActionButton(text: String, icon: ImageVector?, color: Color, onClick: () -> Unit, iconText: String? = null) {
    Button(
        onClick = onClick,
        modifier = Modifier.weight(1f).height(52.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
    ) {
        when {
            icon != null -> Icon(icon, null, Modifier.size(20.dp))
            iconText != null -> Text(iconText, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.width(8.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** A line of muted text, for hints and empty states. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = textAlign)
}

@Composable
fun EmptyState(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Hint(text, textAlign = TextAlign.Center)
    }
}

/** A row with text on the left and an amount on the right. */
@Composable
fun AmountRow(text: String, amount: String, style: TextStyle = MaterialTheme.typography.bodyMedium, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = style)
        Text(amount, style = style.merge(Tabular), color = color)
    }
}

// ---- Forms ----

@Composable
fun FormSheet(title: String, onDismiss: () -> Unit, accent: Color = Color.Unspecified, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = accent)
            content()
        }
    }
}

/**
 * Save, an optional "Save & add new" for adding several in a row, and Delete with a
 * confirmation when [deleteMessage] is given.
 */
@Composable
fun SheetActions(
    saveEnabled: Boolean,
    onSave: () -> Unit,
    deleteMessage: String? = null,
    onDelete: () -> Unit = {},
    onSaveAndNew: (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    var confirm by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (deleteMessage != null) {
            TextButton(onClick = { confirm = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text("Delete")
            }
            Spacer(Modifier.weight(1f))
        }
        if (onSaveAndNew != null) OutlinedButton(
            onClick = onSaveAndNew,
            enabled = saveEnabled,
            modifier = Modifier.weight(1f).height(50.dp),
            shape = RoundedCornerShape(12.dp),
        ) { Text("Save & add new", maxLines = 1) }
        Button(
            onClick = onSave,
            enabled = saveEnabled,
            modifier = (if (deleteMessage == null) Modifier.weight(1f) else Modifier.widthIn(min = 120.dp)).height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        ) { Text("Save", fontWeight = FontWeight.Bold) }
    }
    if (confirm && deleteMessage != null) ConfirmDelete(deleteMessage, onDismiss = { confirm = false }, onDelete = { confirm = false; onDelete() })
}

@Composable
fun ConfirmDelete(message: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete?") },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private const val DAY_MS = 86_400_000L

/** A chip showing the date; tap to pick another. */
@Composable
fun DateButton(date: String, onChange: (String) -> Unit, enabled: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    AssistChip(
        onClick = { open = true },
        enabled = enabled,
        label = {
            val h = dayHeading(date)
            Text(if (h == "Today" || h == "Yesterday") "$h · ${LocalDate.parse(date).format(shortDay)}" else dateLabel(date))
        },
        leadingIcon = { Icon(Icons.Default.DateRange, null, Modifier.size(18.dp)) },
        modifier = Modifier.semantics { contentDescription = "Date, ${dateLabel(date)}. Change date" },
    )
    if (open) {
        // The picker works in UTC midnight millis.
        val state = rememberDatePickerState(initialSelectedDateMillis = LocalDate.parse(date).toEpochDay() * DAY_MS)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(LocalDate.ofEpochDay(it / DAY_MS).toString()) }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    error: String? = null,
    imeAction: ImeAction = ImeAction.Next,
) {
    OutlinedTextField(
        value, onChange, modifier,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = imeAction),
    )
}

@Composable
fun MoneyField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    error: Boolean = false,
    imeAction: ImeAction = ImeAction.Next,
) {
    OutlinedTextField(
        value, onChange, modifier,
        label = { Text(label) },
        prefix = { Text("₹") },
        singleLine = true,
        isError = error,
        shape = RoundedCornerShape(12.dp),
        textStyle = LocalTextStyle.current.merge(Tabular),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
    )
}

/** The amount at the top of an entry form: large, and focused when the form opens so the keypad is up. */
@Composable
fun BigAmountField(value: String, onChange: (String) -> Unit, error: Boolean, color: Color, focus: Boolean) {
    val requester = remember { FocusRequester() }
    OutlinedTextField(
        value, onChange,
        Modifier.fillMaxWidth().focusRequester(requester),
        label = { Text("Amount") },
        prefix = { Text("₹ ", style = MaterialTheme.typography.headlineSmall, color = color) },
        singleLine = true,
        isError = error,
        shape = RoundedCornerShape(12.dp),
        textStyle = MaterialTheme.typography.headlineSmall.merge(Tabular).copy(color = color, fontWeight = FontWeight.SemiBold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
    )
    LaunchedEffect(Unit) { if (focus) requester.requestFocus() }
}

/** Count in half steps: 0, 0.5, 1, 1.5... */
@Composable
fun Stepper(value: Double, onChange: (Double) -> Unit, what: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(
            onClick = { onChange((value - 0.5).coerceAtLeast(0.0)) },
            enabled = value > 0,
            modifier = Modifier.semantics { contentDescription = "Fewer $what" },
        ) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text(
            qtyText(value),
            Modifier.widthIn(min = 44.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium.merge(Tabular),
        )
        FilledTonalIconButton(onClick = { onChange(value + 0.5) }) { Icon(Icons.Default.Add, "More $what") }
    }
}
