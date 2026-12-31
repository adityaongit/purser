package dev.adityaongit.expenses.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.ArrowRight
import com.adamglin.phosphoricons.bold.Backspace
import dev.adityaongit.expenses.data.CALC_OPS
import dev.adityaongit.expenses.data.calcKey
import dev.adityaongit.expenses.ui.theme.ButtonGlow
import dev.adityaongit.expenses.ui.theme.glassGlow

/**
 * A calculator keypad in place of the keyboard, for amounts: digits, + − × ÷, = for the result, ⌫
 * (hold to clear) and a tick to move on.
 */
@Composable
fun CalcPad(value: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    // Keys read the latest value when pressed, so they don't change (and drop a fast tap) as it
    // does.
    val latest by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val press = remember { { k: String -> if (k == "✓") done() else change(calcKey(latest, k)) } }
    val clear = remember { { change("") } }
    // The last key is = while there is a sum to work out, and moves on once there isn't.
    val sum = value.any { it in CALC_OPS || it == '%' }
    // Each key carries its own gap, so the double-width one lines up with the columns above it.
    Column(Modifier.fillMaxWidth().padding(horizontal = Gutter - 3.dp)) {
        CalcRows.forEach { row ->
            Row {
                row.forEach { k ->
                    CalcKey(
                        if (k == "=") (if (sum) "=" else "✓") else k,
                        Modifier.weight(if (k == "=") 2f else 1f).padding(3.dp),
                        press,
                        clear,
                    )
                }
            }
        }
    }
}

private val CalcRows =
    listOf(
        listOf("7", "8", "9", "÷"),
        listOf("4", "5", "6", "×"),
        listOf("1", "2", "3", "−"),
        listOf(".", "0", "00", "+"),
        listOf("%", "⌫", "="),
    )

@Composable
private fun CalcKey(k: String, modifier: Modifier, press: (String) -> Unit, clear: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val go = k == "=" || k == "✓"
    val quiet = k == "%" || (k.length == 1 && k[0] in CALC_OPS)
    val hit = {
        haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        press(k)
    }
    Box(
        modifier
            .press(source, if (go) ButtonGlow else glassGlow)
            .height(52.dp)
            .background(
                if (go) c.primary else if (quiet) c.primaryContainer else c.surfaceContainer,
                CircleShape,
            )
            .combinedClickable(
                source,
                indication = null,
                onClickLabel =
                    when (k) {
                        "⌫" -> "Delete"
                        "✓" -> "Next"
                        else -> k
                    },
                onLongClick = if (k == "⌫") clear else null,
                onClick = hit,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when (k) {
            "⌫" -> Icon(PhosphorIcons.Bold.Backspace, "Delete", Modifier.size(22.dp))
            "✓" -> Icon(PhosphorIcons.Bold.ArrowRight, "Next", tint = c.onPrimary)
            else ->
                Text(
                    k,
                    style = MaterialTheme.typography.headlineSmall,
                    color =
                        if (go) c.onPrimary else if (quiet) c.onPrimaryContainer else c.onSurface,
                )
        }
    }
}
