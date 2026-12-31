package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.adamglin.phosphoricons.bold.Money
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.categories
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.parseMoney
import dev.adityaongit.expenses.data.plainMoney
import dev.adityaongit.expenses.ui.kit.FormSheet
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.MoneyField
import dev.adityaongit.expenses.ui.kit.Segmented
import dev.adityaongit.expenses.ui.kit.SheetActions
import dev.adityaongit.expenses.ui.theme.Money
import kotlinx.coroutines.flow.first

/**
 * The budget for a month or the whole book and, optionally, a budget per expense category. Saves at
 * once.
 */
@Composable
fun BudgetSheet(book: Book, entries: List<Entry>, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val s = book.settings
    // As they are when it opens: one that comes up meanwhile has no field here.
    val names = remember { (s.categories + categories(entries).map { it.first }).distinct() }
    // A budget is mostly for a month; one already set for the whole book stays that.
    var monthly by remember {
        mutableStateOf(s.budgetMonthly || s.budget == 0L && s.categoryBudgets.isEmpty())
    }
    var total by remember { mutableStateOf(if (s.budget > 0) plainMoney(s.budget) else "") }
    val perCategory = remember {
        names.associateWith { mutableStateOf(s.categoryBudgets[it]?.let(::plainMoney) ?: "") }
    }
    fun valid(t: String) = t.isBlank() || (parseMoney(t) ?: -1) >= 0
    val ok = valid(total) && perCategory.values.all { valid(it.value) }
    val categorySum = perCategory.values.sumOf { parseMoney(it.value) ?: 0 }
    val totalPaise = parseMoney(total) ?: 0

    FormSheet("Budget", onDismiss) {
        Segmented(
            listOf("Every month", "Whole book"),
            if (monthly) 0 else 1,
            Modifier.fillMaxWidth(),
        ) {
            monthly = it == 0
        }
        MoneyField(
            total,
            { total = it },
            if (monthly) "For a month" else "Whole book",
            error = !valid(total),
            supporting =
                if (monthly) "Starts again on the 1st"
                else "Paid plus still owed counts against it",
        )
        if (names.isNotEmpty()) {
            Text(
                "By category",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            names.forEach { n ->
                val v = perCategory.getValue(n)
                MoneyField(v.value, { v.value = it }, n, error = !valid(v.value))
            }
            if (totalPaise > 0 && categorySum > totalPaise) {
                Hint(
                    "Categories add up to ${money(categorySum)}, more than the budget of ${money(totalPaise)}.",
                    color = Money.owe,
                )
            } else Hint("Optional. Leave blank for no limit.")
        }
        SheetActions(
            saveEnabled = ok,
            onSave = {
                val saved =
                    s.copy(
                        budget = totalPaise,
                        budgetMonthly = monthly,
                        categoryBudgets =
                            perCategory
                                .mapValues { parseMoney(it.value.value) ?: 0 }
                                .filterValues { it > 0 },
                    )
                app.write { save(book.with(saved)) }
                notifier.show("Budget saved")
                onDismiss()
            },
        )
    }
}
