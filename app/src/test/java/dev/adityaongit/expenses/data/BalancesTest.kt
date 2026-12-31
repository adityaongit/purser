package dev.adityaongit.expenses.data

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BalancesTest {
    private fun at(hour: Int, second: Int = 0) =
        LocalDateTime.of(2026, 12, 12, hour, 0, second)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    private fun paid(date: String, kind: Kind, rupees: Long, time: String, made: Long = at(9)) =
        entry(date, kind, rupees * 100, at = made).copy(time = time, account = "HDFC")

    private val hdfc = Account(name = "HDFC", balance = 1000_00, balanceAt = at(10))

    @Test
    fun `counts what came after the balance was set`() {
        val entries =
            listOf(
                paid("2026-12-11", Kind.OUT, 500, "23:00"),
                paid("2026-12-12", Kind.OUT, 100, "09:59"),
                paid("2026-12-12", Kind.OUT, 200, "10:01"),
                paid("2026-12-13", Kind.IN, 50, "00:00"),
            )
        assertEquals(850_00L, hdfc.balanceNow(entries))
        assertNull(hdfc.copy(balance = null).balanceNow(entries))
    }

    @Test
    fun `in the same minute the one entered later came later`() {
        val before = paid("2026-12-12", Kind.OUT, 100, "10:00", made = at(10) - 1)
        val after = paid("2026-12-12", Kind.OUT, 100, "10:00", made = at(10, second = 5))
        assertEquals(900_00L, hdfc.balanceNow(listOf(before, after)))
    }

    @Test
    fun `a transfer leaves one account and reaches the other, and udhaar moves nothing`() {
        val bill = paid("2026-12-13", Kind.MOVE, 300, "12:00").copy(toAccount = "Card")
        assertEquals(-300_00L, bill.movement("HDFC"))
        assertEquals(300_00L, bill.movement("Card"))
        assertEquals(0L, bill.movement(CASH))
        assertEquals(0L, bill.copy(kind = Kind.LENT).movement("HDFC"))
        val coffee = entry("2026-12-13", Kind.OUT, 80_00).copy(mode = PayMode.CASH)
        assertEquals(-80_00L, coffee.movement(CASH))
    }
}
