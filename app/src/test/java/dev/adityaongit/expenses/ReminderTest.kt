package dev.adityaongit.expenses

import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderTest {
    private fun wait(now: String) = untilNext(LocalTime.of(21, 0), ZonedDateTime.parse(now))

    @Test
    fun theNextReminderIsTodayOrTomorrow() {
        assertEquals(Duration.ofHours(3), wait("2026-12-31T18:00+05:30[Asia/Kolkata]"))
        assertEquals(Duration.ofHours(23), wait("2026-12-31T22:00+05:30[Asia/Kolkata]"))
        // On the minute it has just been sent.
        assertEquals(Duration.ofHours(24), wait("2026-12-31T21:00+05:30[Asia/Kolkata]"))
        // The clocks go back that night, so there is an hour more to wait.
        assertEquals(Duration.ofHours(24), wait("2026-10-24T22:00+02:00[Europe/Paris]"))
    }
}
