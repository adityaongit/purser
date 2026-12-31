package dev.adityaongit.expenses.ui.book

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodTest {
    @Test
    fun eachRangeHoldsItsOwnDays() {
        val today = LocalDate.now()
        fun ranges(day: LocalDate) =
            (Range.entries - Range.Custom).filter { Period(it).has("$day") }.toSet()
        assertEquals(
            setOf(Range.All, Range.Today, Range.ThisMonth, Range.ThisYear),
            ranges(today),
        )
        assertEquals(setOf(Range.All), ranges(today.minusYears(2)))
        val lastMonth = today.withDayOfMonth(1).minusDays(1)
        assertEquals(true, Range.LastMonth in ranges(lastMonth))
        assertEquals(false, Range.ThisMonth in ranges(lastMonth))
    }

    @Test
    fun aMonthEndsOnItsLastDay() {
        val february = Period.month("2028-02")
        assertEquals("2028-02-01", february.start)
        assertEquals(true, february.has("2028-02-29"))
        assertEquals(false, february.has("2028-03-01"))
        assertEquals("Tue, 1 Feb 2028 – Tue, 29 Feb 2028", february.label)
    }
}
