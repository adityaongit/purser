package dev.adityaongit.expenses.ui.kit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CaretRight
import com.adamglin.phosphoricons.bold.Money
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular
import dev.adityaongit.expenses.ui.theme.tint

/** The top of a screen: the one number that screen is about, on the page itself. */
@Composable
fun HeroAmount(label: String, amount: Long, color: Color, modifier: Modifier = Modifier) {
    val type = MaterialTheme.typography
    Column(modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(label, style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BigMoney(amount, type.displayMedium, Modifier.padding(top = 2.dp), color)
    }
}

/** One figure of a [StatGrid]. [icon] says which way the money went; [ink] colours the figure. */
class Stat(
    val label: String,
    val value: String,
    val icon: ImageVector? = null,
    val tint: Color = Color.Unspecified,
    val ink: Color = Color.Unspecified,
    val onClick: (() -> Unit)? = null,
)

/** What you owe and what others owe you, or nothing when both are settled. */
@Composable
fun dueStats(owed: Long, lent: Long, onClick: (() -> Unit)? = null): List<Stat> {
    fun stat(label: String, sum: Long, ink: Color) =
        Stat(label, money(sum), ink = if (sum > 0) ink else Color.Unspecified, onClick = onClick)
    return if (owed == 0L && lent == 0L) emptyList()
    else listOf(stat("You owe", owed, Money.owe), stat("Owed to you", lent, Money.paid))
}

/**
 * Figures in two equal columns ruled by hairlines, as the lower part of a card. A label and its
 * figure share the cell's left edge; the arrow sits at its right one.
 */
@Composable
fun StatGrid(stats: List<Stat>, top: Boolean = true) {
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    stats.chunked(2).forEachIndexed { i, pair ->
        if (top || i > 0) HorizontalDivider(color = c.outlineVariant)
        Row(
            Modifier.fillMaxWidth().drawBehind {
                if (pair.size == 2)
                    drawLine(
                        c.outlineVariant,
                        Offset(size.width / 2, 0f),
                        Offset(size.width / 2, size.height),
                        1.dp.toPx(),
                    )
            }
        ) {
            pair.forEach { s ->
                Column(
                    Modifier.weight(1f)
                        .then(s.onClick?.let { Modifier.clickable(onClick = it) } ?: Modifier)
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            s.label,
                            Modifier.weight(1f),
                            style = type.bodyMedium,
                            color = c.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (s.icon != null) {
                            val tint = s.tint.takeOrElse { c.onSurfaceVariant }
                            Icon(s.icon, null, Modifier.size(16.dp), tint = tint)
                        }
                    }
                    Text(
                        s.value,
                        Modifier.padding(top = 4.dp),
                        style = type.titleMedium.merge(Tabular),
                        color = s.ink,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(11.sp, type.titleMedium.fontSize),
                    )
                }
            }
        }
    }
}

/**
 * The card at the top of the home page and of a book: the balance, whose it is, and the [stats]
 * that made it. [rows] are lines below those.
 */
@Composable
fun BalanceCard(
    label: String,
    balance: Long,
    stats: List<Stat>,
    note: String? = null,
    mark: (@Composable () -> Unit)? = null,
    rows: @Composable ColumnScope.() -> Unit = {},
) = PlainCard {
    val type = MaterialTheme.typography
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = type.bodyMedium, color = soft)
            BigMoney(
                balance,
                type.displayMedium,
                Modifier.padding(top = 4.dp),
                color = if (balance < 0) Money.owe else MaterialTheme.colorScheme.onSurface,
            )
            if (note != null) Text(note, style = type.bodyMedium.merge(Tabular), color = soft)
        }
        mark?.invoke()
    }
    StatGrid(stats)
    rows()
}

/** A line of a [BalanceCard]: what it is and its amount, with [under] below them. */
@Composable
fun BalanceLine(
    label: String,
    value: String,
    tap: String? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    under: @Composable () -> Unit = {},
) {
    val c = MaterialTheme.colorScheme
    HorizontalDivider(color = c.outlineVariant)
    Column(
        (if (onClick == null) Modifier
            else Modifier.clickable(onClickLabel = tap, role = Role.Button, onClick = onClick))
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.merge(Tabular),
                color = color,
                maxLines = 1,
            )
            if (onClick != null)
                Icon(
                    PhosphorIcons.Bold.CaretRight,
                    null,
                    Modifier.padding(start = 6.dp).size(14.dp),
                    tint = c.onSurfaceVariant,
                )
        }
        under()
    }
}

/** A block of information on the page: a hairline round a slightly different surface. */
@Composable
fun PlainCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(content = content)
    }
}

/**
 * An amount as Google Pay shows a balance: the ₹ small and the paise small and grey, so the rupees
 * read first.
 */
@Composable
fun BigMoney(
    paise: Long,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val text = money(paise)
    val rupee = text.indexOf('₹')
    val dot = text.indexOf('.')
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        buildAnnotatedString {
            append(text.take(rupee + 1))
            addStyle(SpanStyle(fontSize = 0.7.em), rupee, rupee + 1)
            append("\u200A") // a hair of space, as the small ₹ sits too close
            append(text.drop(rupee + 1))
            if (dot > 0)
                addStyle(SpanStyle(fontSize = 0.6.em, color = soft), dot + 1, text.length + 1)
        },
        modifier.semantics { contentDescription = text },
        style = style,
        color = color,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(16.sp, style.fontSize),
    )
}
