package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceRow
import dev.adityaongit.expenses.ui.kit.DateDialog
import dev.adityaongit.expenses.ui.kit.DateRangeDialog
import dev.adityaongit.expenses.ui.kit.Sheet
import dev.adityaongit.expenses.ui.kit.dateLabel
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters.firstDayOfYear
import java.time.temporal.TemporalAdjusters.lastDayOfYear
import kotlinx.serialization.Serializable

enum class Range(val label: String) {
    All("All time"),
    Today("Today"),
    Yesterday("Yesterday"),
    ThisMonth("This month"),
    LastMonth("Last month"),
    ThisYear("This year"),
    Custom("Custom range"),
}

/** A range of days: one of [Range], or [from] and [to] (both included) for [Range.Custom]. */
@Serializable
data class Period(
    val range: Range = Range.All,
    private val from: String? = null,
    private val to: String? = null,
) {
    private val days: Pair<LocalDate, LocalDate>? by lazy {
        val today = LocalDate.now()
        when (range) {
            Range.All,
            Range.Custom -> null
            Range.Today -> today to today
            Range.Yesterday -> today.minusDays(1).let { it to it }
            Range.ThisMonth -> YearMonth.from(today).days
            Range.LastMonth -> YearMonth.from(today).minusMonths(1).days
            Range.ThisYear -> today.with(firstDayOfYear()) to today.with(lastDayOfYear())
        }
    }

    /** The first day in it, or null for all time. Entries before it make the opening balance. */
    val start: String? by lazy { days?.let { "${it.first}" } ?: from }

    private val end: String? by lazy { days?.let { "${it.second}" } ?: to }

    val isAll: Boolean
        get() = range == Range.All

    val label: String
        get() =
            when {
                range != Range.Custom || from == null || to == null -> range.label
                from == to -> dateLabel(from)
                else -> "${dateLabel(from)} – ${dateLabel(to)}"
            }

    fun has(date: String): Boolean = date >= (start ?: date) && date <= (end ?: date)

    companion object {
        /** All of a "2026-12". */
        fun month(isoMonth: String): Period =
            YearMonth.parse(isoMonth).days.let { (first, last) ->
                Period(Range.Custom, "$first", "$last")
            }
    }
}

private val YearMonth.days: Pair<LocalDate, LocalDate>
    get() = atDay(1) to atEndOfMonth()

/** Quick ranges, one day or a range of days. */
@Composable
fun PeriodSheet(period: Period, onDismiss: () -> Unit, onPick: (Period) -> Unit) {
    var pickingDay by remember { mutableStateOf(false) }
    var pickingDays by remember { mutableStateOf(false) }
    Sheet("Show entries from", onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            (Range.entries - Range.Custom).forEach { range ->
                ChoiceRow(Choice(range.label), period.range == range) { onPick(Period(range)) }
            }
            Spacer(Modifier.height(16.dp))
            ChoiceRow(Choice("A day…"), false) { pickingDay = true }
            ChoiceRow(Choice("A range of days…"), false) { pickingDays = true }
        }
    }
    if (pickingDay)
        DateDialog(null, { pickingDay = false }) { onPick(Period(Range.Custom, it, it)) }
    if (pickingDays)
        DateRangeDialog({ pickingDays = false }) { from, to ->
            onPick(Period(Range.Custom, from, to))
        }
}
