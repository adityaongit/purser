package dev.adityaongit.expenses.ui.kit

import android.text.format.DateUtils
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

// How dates and times read on screen, and the dialogs that pick them. Entries keep dates as ISO
// text ("2026-12-31") and times as "HH:mm".

private fun format(pattern: String) = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)

private val ShortDay = format("d MMM")
private val Day = format("d MMM yyyy")
private val WeekDay = format("EEE, d MMM")
private val WeekDayYear = format("EEE, d MMM yyyy")
private val Month = format("MMMM yyyy")
private val ShortMonth = format("MMM")
private val Clock = format("h:mm a")

fun today(): String = "${LocalDate.now()}"

/** "2026-12", how every ISO date in this month starts. */
fun thisMonth(): String = "${YearMonth.now()}"

/** "31 Dec". */
fun shortDayLabel(iso: String): String = LocalDate.parse(iso).format(ShortDay)

/** "31 Dec 2026". */
fun dayLabel(iso: String): String = LocalDate.parse(iso).format(Day)

/** "Thu, 31 Dec 2026". */
fun dateLabel(iso: String): String = LocalDate.parse(iso).format(WeekDayYear)

/** "December 2026" for "2026-12". */
fun monthLabel(isoMonth: String): String = YearMonth.parse(isoMonth).format(Month)

/** "Dec" for "2026-12". */
fun shortMonthLabel(isoMonth: String): String = YearMonth.parse(isoMonth).format(ShortMonth)

/** "7:45 pm" for "19:45". */
fun clockLabel(time: String): String = LocalTime.parse(time).format(Clock).lowercase()

/** "Today" or "Yesterday", or null for any other day. */
fun nearDay(iso: String): String? =
    when (LocalDate.parse(iso)) {
        LocalDate.now() -> "Today"
        LocalDate.now().minusDays(1) -> "Yesterday"
        else -> null
    }

/** "Today", "Yesterday", "Mon, 8 Dec", or with the year when it is not this year. */
fun dayHeading(iso: String): String {
    val day = LocalDate.parse(iso)
    return nearDay(iso)
        ?: day.format(if (day.year == LocalDate.now().year) WeekDay else WeekDayYear)
}

private fun Long.local() = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())

/** The day of a moment, as an ISO date. */
fun dayOf(millis: Long): String = "${millis.local().toLocalDate()}"

/** "31 Dec 2026, 7:45 pm". */
fun stamp(millis: Long): String =
    millis.local().let { "${it.format(Day)}, ${it.format(Clock).lowercase()}" }

/** "just now", "5 minutes ago", "Yesterday", "Mon, 8 Dec". */
fun ago(millis: Long): String {
    val now = System.currentTimeMillis()
    return when {
        now - millis < DateUtils.MINUTE_IN_MILLIS -> "just now"
        // Android would write "Dec 8, 2026" here, unlike every other date in the app.
        now - millis >= DateUtils.WEEK_IN_MILLIS -> dayHeading(dayOf(millis))
        else ->
            DateUtils.getRelativeTimeSpanString(
                    millis,
                    now,
                    DateUtils.MINUTE_IN_MILLIS,
                    DateUtils.FORMAT_ABBREV_RELATIVE,
                )
                .toString()
    }
}

// Material's pickers work in UTC midnights.
private fun utcMillis(iso: String): Long =
    LocalDate.parse(iso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun utcDay(millis: Long): String =
    "${Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()}"

/** Material's calendar for one day, opened at [date] when there is one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(date: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val state = rememberDatePickerState(date?.let(::utcMillis))
    val picked = state.selectedDateMillis?.let(::utcDay)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onPick(picked!!) }, enabled = picked != null) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state)
    }
}

/** Material's calendar for a range of days. With only one tapped, the range is that day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeDialog(onDismiss: () -> Unit, onPick: (from: String, to: String) -> Unit) {
    val state = rememberDateRangePickerState()
    val from = state.selectedStartDateMillis?.let(::utcDay)
    val to = state.selectedEndDateMillis?.let(::utcDay) ?: from
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onPick(from!!, to!!) }, enabled = from != null) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DateRangePicker(
            state,
            Modifier.weight(1f),
            title = { Text("Pick dates", Modifier.padding(start = 24.dp, top = 16.dp)) },
        )
    }
}

/** Material's clock, for a "HH:mm" time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(time: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val start = LocalTime.parse(time)
    val state = rememberTimePickerState(start.hour, start.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onPick("${LocalTime.of(state.hour, state.minute)}") }) {
                Text("Done")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = { TimePicker(state) },
    )
}
