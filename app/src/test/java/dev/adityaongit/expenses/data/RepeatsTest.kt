package dev.adityaongit.expenses.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatsTest {
    @Test
    fun `the 31st stays the 31st`() {
        assertEquals("2027-02-28", Every.MONTH.next("2026-12-31", "2027-01-31"))
        assertEquals("2027-03-31", Every.MONTH.next("2026-12-31", "2027-02-28"))
        assertEquals("2028-02-29", Every.YEAR.next("2024-02-29", "2027-02-28"))
        assertEquals("2027-01-07", Every.WEEK.next("2026-12-31", "2026-12-31"))
    }

    @Test
    fun `the first repeat is one step on, whatever date is asked about`() {
        assertEquals("2027-01-31", Every.MONTH.next("2026-12-31", "2026-12-31"))
        assertEquals("2027-01-31", Every.MONTH.next("2026-12-31", "2026-10-01"))
    }

    @Test
    fun `an entry comes back the same on its next date`() {
        val rent =
            Entry(
                bookId = "p",
                date = "2026-12-01",
                time = "09:00",
                kind = Kind.OUT,
                item = "Rent",
                amount = 18000_00,
                account = "HDFC Bank ··1234",
                mode = PayMode.UPI,
            )
        val r = repeatOf(rent, Every.MONTH)
        val made = r.entry()
        assertEquals("2027-01-01", made.date)
        assertEquals(
            rent.copy(id = "", date = "", createdAt = 0, updatedAt = 0, repeatId = r.id),
            made.copy(id = "", date = "", createdAt = 0, updatedAt = 0),
        )
        // Raising the rent leaves the rhythm alone; moving its date or making it weekly starts
        // again from there.
        val march = rent.copy(date = "2027-03-01", amount = 20000_00)
        assertEquals(
            "2027-01-01" to 20000_00L,
            repeatOf(march, Every.MONTH, r, sameDate = true).let { it.next to it.amount },
        )
        assertEquals("2027-04-01", repeatOf(march, Every.MONTH, r).next)
        assertEquals("2027-03-08", repeatOf(march, Every.WEEK, r, sameDate = true).next)
    }

    @Test
    fun `only the last entry it made changes what comes next`() {
        val rent = entry("2026-12-01", Kind.OUT, 18000_00)
        val due = repeatOf(rent, Every.MONTH).copy(next = "2027-04-01")
        assertTrue(due.follows(rent.copy(date = "2027-03-01")))
        assertFalse(due.follows(rent.copy(date = "2027-01-01")))
        assertEquals(due, due.at(Every.MONTH))
        assertEquals("2027-04-01" to "2027-04-01", due.at(Every.WEEK).let { it.start to it.next })
    }
}
