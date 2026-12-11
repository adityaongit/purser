package dev.adityaongit.expenses.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LedgerTest {
    private fun e(date: String, kind: Kind, amount: Long, party: String? = null, at: Long = 0) =
        Entry(projectId = "p", date = date, kind = kind, partyId = party, amount = amount, createdAt = at)

    @Test
    fun creditAddsToDueDebitReducesIt() {
        val rows = listOf(
            e("2026-12-01", Kind.CREDIT, 50_000_00, "cement"),
            e("2026-12-02", Kind.DEBIT, 20_000_00, "cement"),
            e("2026-12-02", Kind.CREDIT, 5_000_00, "steel"),
        )
        val lines = ledger("cement", rows, ProjectSettings())
        assertEquals(listOf(30_000_00L, 50_000_00L), lines.map { it.dueAfter })
        assertEquals(Balance(50_000_00, 20_000_00), balance(lines))
        assertEquals(30_000_00L, balance(lines).due)
    }

    @Test
    fun sameDateTakenBeforePaidEvenWhenPaidWasEnteredFirst() {
        val rows = listOf(
            e("2026-12-01", Kind.DEBIT, 100_00, "v", at = 1),
            e("2026-12-01", Kind.CREDIT, 300_00, "v", at = 2),
        )
        // Oldest first would be credit 300 (due 300), then debit 100 (due 200). Newest first:
        assertEquals(listOf(200_00L, 300_00L), ledger("v", rows, ProjectSettings()).map { it.dueAfter })
    }

    @Test
    fun linkedDailyExpensesAreCreditsInThatPartysLedger() {
        val rows = listOf(
            Entry(projectId = "p", date = "2026-12-01", kind = Kind.WORK, item = "Mistri", qty = 1.5, rate = 1000_00, amount = workAmount(1.5, 1000_00)),
            e("2026-12-01", Kind.EXPENSE, 50_00),
            e("2026-12-02", Kind.DEBIT, 1000_00, "thekedar"),
        )
        val lines = ledger("thekedar", rows, ProjectSettings(dailyPartyId = "thekedar"))
        assertEquals("2026-12-01", lines.last().dayDate)
        assertEquals(1550_00L, lines.last().entry.amount)
        assertEquals(550_00L, balance(lines).due)
        assertEquals(emptyList<LedgerLine>(), ledger("someone-else", rows, ProjectSettings(dailyPartyId = "thekedar")))
    }

    @Test
    fun advanceToOnePartyNeverCancelsWhatIsOwedToAnother() {
        val t = totals(listOf(Balance(credit = 10_000_00), Balance(debit = 4_000_00), Balance(5_00, 5_00)))
        assertEquals(LedgerTotals(owed = 10_000_00, advance = 4_000_00), t)
    }

    @Test
    fun daysGroupByDateWithRunningTotal() {
        val d = days(listOf(e("2026-12-02", Kind.EXPENSE, 200), e("2026-12-01", Kind.EXPENSE, 100), e("2026-12-01", Kind.CREDIT, 999, "v")))
        assertEquals(listOf("2026-12-02", "2026-12-01"), d.map { it.date })
        assertEquals(listOf(300L, 100L), d.map { it.runningTotal })
    }

    @Test
    fun moneyFormatsIndianGrouping() {
        assertEquals("₹0", money(0))
        assertEquals("₹999", money(999_00))
        assertEquals("₹1,000", money(1000_00))
        assertEquals("₹1,23,45,678.05", money(1_23_45_678_05))
        assertEquals("−₹2,500", money(-2500_00))
    }

    @Test
    fun parseMoneyIsExact() {
        assertEquals(125050L, parseMoney("1,250.5"))
        assertEquals(100L, parseMoney("1.00"))
        assertNull(parseMoney("1.005"))
        assertNull(parseMoney("-5"))
        assertNull(parseMoney("abc"))
        assertEquals("1250.5", plainMoney(125050))
        assertEquals("600", plainMoney(600_00))
        assertEquals(500_00L, workAmount(0.5, 1000_00))
    }

    @Test
    fun csvQuotesAndBlocksFormulas() {
        assertEquals("'=IMPORTXML(1)", csvCell("=IMPORTXML(1)"))
        assertEquals("\"a, \"\"b\"\"\"", csvCell("a, \"b\""))
        val out = csv(listOf(e("2026-12-01", Kind.DEBIT, 1500_50, "v")), listOf(Party("v", "p", "Shop")))
        assertEquals("Date,Type,Party,Item,Qty,Rate,Amount,Note\r\n2026-12-01,Debit (paid),Shop,,,,1500.5,\r\n", out)
    }
}
