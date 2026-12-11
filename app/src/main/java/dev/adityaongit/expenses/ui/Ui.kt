@file:OptIn(ExperimentalMaterial3Api::class)

package dev.adityaongit.expenses.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.adityaongit.expenses.data.Screen
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.qtyText
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

/** Money paid out (debits, advances). Fixed green so it reads the same under any wallpaper color. */
val ColorScheme.paid: Color get() = if (background.luminance() < 0.5f) Color(0xFF7DD3A0) else Color(0xFF147448)

/** Tabular digits, so amounts line up. */
val Tabular = TextStyle(fontFeatureSettings = "tnum")

/** Collects a Room flow; [keys] say when to make a new one. */
@Composable
fun <T> watch(vararg keys: Any?, initial: T, flow: () -> Flow<T>): T =
    remember(*keys) { flow() }.collectAsStateWithLifecycle(initial).value

private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
fun dateLabel(iso: String): String = LocalDate.parse(iso).format(dayFormat)
fun monthLabel(isoMonth: String): String = YearMonth.parse(isoMonth).format(monthFormat)
fun today(): String = LocalDate.now().toString()

/** What you owe a party, in words. Positive due: you owe them. Negative: you paid them in advance. */
fun dueText(due: Long): String = when {
    due > 0 -> "You owe ${money(due)}"
    due < 0 -> "Advance ${money(-due)}"
    else -> "Settled"
}

val Screen.icon
    get() = when (this) {
        Screen.Daily -> Icons.Default.DateRange
        Screen.Expenses -> Icons.AutoMirrored.Filled.List
        Screen.Ledger -> Icons.Default.Person
    }

@Composable
fun SummaryCard(label: String, amount: String, sub: String? = null, amountColor: Color = Color.Unspecified) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(amount, style = MaterialTheme.typography.headlineMedium.merge(Tabular), color = amountColor)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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

@Composable
fun FormSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

/** Save, and Delete with a confirmation when [deleteMessage] is given. */
@Composable
fun SheetActions(saveEnabled: Boolean, onSave: () -> Unit, deleteMessage: String? = null, onDelete: () -> Unit = {}) {
    var confirm by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (deleteMessage != null) {
            TextButton(onClick = { confirm = true }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text("Delete")
            }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = onSave, enabled = saveEnabled) { Text("Save") }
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

@Composable
fun DateButton(date: String, onChange: (String) -> Unit, enabled: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Default.DateRange, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(dateLabel(date), Modifier.semantics { contentDescription = "Date, ${dateLabel(date)}" })
    }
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
        textStyle = LocalTextStyle.current.merge(Tabular),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
    )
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
