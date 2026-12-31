package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Money
import com.adamglin.phosphoricons.bold.PiggyBank
import dev.adityaongit.expenses.data.BookSummary
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.ui.entry.arrow
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular

val BookSummary.budgetTitle: String
    get() = if (month != null) "Budget this month" else "Budget"

/** "₹2,000 left", or how much it is over. */
val BookSummary.budgetLeft: String
    get() = if (left < 0) "${money(-left)} over" else "${money(left)} left"

/** How much of a budget is used. */
@Composable
fun BudgetBar(used: Long, budget: Long) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.padding(top = 12.dp, bottom = 3.dp)
            .fillMaxWidth()
            .height(6.dp)
            .background(c.surfaceContainerHighest, CircleShape)
    ) {
        Box(
            Modifier.fillMaxWidth((used.toFloat() / budget).coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(if (used > budget) Money.owe else c.primary, CircleShape)
        )
    }
}

/**
 * The book's budget: how much is used, a bar, and what is left or over. For a whole-book budget the
 * bar splits what is paid from what is still owed.
 */
@Composable
fun BudgetCard(s: BookSummary, onEdit: () -> Unit) {
    val c = MaterialTheme.colorScheme
    if (s.budget <= 0) {
        PlainCard(Modifier.clip(MaterialTheme.shapes.large).clickable(onClick = onEdit)) {
            SettingRow(
                PhosphorIcons.Bold.PiggyBank,
                "Set a budget",
                "See what's left as you spend",
                arrow = true,
            )
        }
        return
    }
    val over = s.left < 0
    val total = maxOf(s.cost, s.budget).toFloat()
    PlainCard(Modifier.clip(MaterialTheme.shapes.large).clickable(onClick = onEdit)) {
        Column(Modifier.padding(16.dp).semantics(mergeDescendants = true) {}) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.budgetTitle,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    s.budgetLeft,
                    style = MaterialTheme.typography.titleMedium.merge(Tabular),
                    color = if (over) Money.owe else c.onSurface,
                )
            }
            Row(
                Modifier.padding(top = 12.dp, bottom = 10.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(c.surfaceContainerHighest)
            ) {
                val paid = s.month ?: s.cashOut
                if (paid > 0)
                    Box(Modifier.weight(paid / total).fillMaxHeight().background(c.tertiary))
                if (s.month == null && s.owed > 0)
                    Box(Modifier.weight(s.owed / total).fillMaxHeight().background(Money.owe))
                if (total > s.cost) Spacer(Modifier.weight((total - s.cost) / total))
            }
            Text(
                if (s.month != null) "${money(s.month)} spent of ${money(s.budget)}"
                else
                    "${money(s.cashOut)} paid" +
                        (if (s.owed > 0) " + ${money(s.owed)} owed" else "") +
                        " of ${money(s.budget)}",
                style = MaterialTheme.typography.bodyMedium.merge(Tabular),
                color = c.onSurfaceVariant,
            )
        }
    }
}
