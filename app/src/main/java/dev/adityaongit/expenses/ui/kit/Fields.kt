package dev.adityaongit.expenses.ui.kit

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.adityaongit.expenses.data.groupIndian
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.ui.theme.Tabular

/**
 * Text fields are filled blocks like the rows around them, with no outline until there is an error.
 */
@Composable
fun fieldColors() =
    MaterialTheme.colorScheme.let { c ->
        TextFieldDefaults.colors(
            focusedContainerColor = c.surfaceContainer,
            unfocusedContainerColor = c.surfaceContainer,
            errorContainerColor = c.surfaceContainer,
            unfocusedIndicatorColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
        )
    }

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    error: String? = null,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    TextField(
        value,
        onChange,
        modifier,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(),
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                keyboardType = keyboard,
                imeAction = ImeAction.Done,
            ),
    )
}

@Composable
fun MoneyField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    error: Boolean = false,
    supporting: String? = null,
) {
    TextField(
        value,
        { if (isAmount(it)) onChange(it) },
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        prefix = { Text("₹") },
        visualTransformation = Commas,
        singleLine = true,
        isError = error,
        supportingText = supporting?.let { { Text(it) } },
        textStyle = MaterialTheme.typography.bodyLarge.merge(Tabular),
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(),
        keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
    )
}

/**
 * Shows "1,25,000" while the value stays "125000". The offset maps count digits, so the cursor
 * never lands inside a comma.
 */
private val Commas = VisualTransformation { text ->
    val shown = groupIndian(text.text)
    // The place after each digit, and how many digits come before each place.
    val after = listOf(0) + shown.indices.filter { shown[it] != ',' }.map { it + 1 }
    val before = (0..shown.length).map { end -> shown.take(end).count { it != ',' } }
    TransformedText(
        AnnotatedString(shown),
        object : OffsetMapping {
            override fun originalToTransformed(offset: Int) =
                after[offset.coerceAtMost(text.length)]

            override fun transformedToOriginal(offset: Int) =
                before[offset.coerceAtMost(shown.length)]
        },
    )
}

/** Digits with at most one dot, short enough to group. */
private fun isAmount(v: String) =
    v.length <= 12 && v.all { it.isDigit() || it == '.' } && v.count { it == '.' } <= 1

@Composable
fun Chip(text: String, onClick: () -> Unit) {
    Text(
        text,
        Modifier.tap(text, onClick = onClick)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge.merge(Tabular),
        maxLines = 1,
    )
}
