package dev.adityaongit.expenses.data

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class ReportsTest {
    @Test
    fun summaryCountsPaymentsOnceAndAdvanceNeverCancelsADue() {
        val rows =
            listOf(
                entry("2026-12-01", Kind.IN, 20_000_00),
                entry("2026-12-01", Kind.OUT, 1000_00),
                entry("2026-12-01", Kind.CREDIT, 8000_00, "shop"),
                entry("2026-12-02", Kind.OUT, 3000_00, "shop"),
                entry("2026-12-02", Kind.OUT, 2000_00, "thekedar"), // advance, nothing taken yet
            )
        val s = summary(rows, BookSettings(budget = 20_000_00))
        assertEquals(20_000_00L, s.cashIn)
        assertEquals(6000_00L, s.cashOut)
        assertEquals(14_000_00L, s.net)
        assertEquals(5000_00L, s.owed)
        assertEquals(2000_00L, s.advance)
        assertEquals(11_000_00L, s.cost) // 1000 spent + shop's 8000 + the 2000 advance
        assertEquals(9000_00L, s.left)
    }

    @Test
    fun monthlyIsCashOutAndCategoriesAreSpending() {
        val rows =
            listOf(
                entry("2026-10-05", Kind.OUT, 100_00, item = "Tea"),
                entry("2026-12-01", Kind.OUT, 300_00, item = "Decor"),
                entry("2026-12-02", Kind.OUT, 50_00, item = "Tea"),
                entry("2026-12-02", Kind.IN, 9_000_00, item = "Salary"),
                entry("2026-12-03", Kind.CREDIT, 9_999_00, "shop", item = "Cement"),
            )
        assertEquals(
            listOf("2026-10" to 100_00L, "2026-11" to 0L, "2026-12" to 350_00L),
            monthly(rows),
        )
        // Udhaar counts when taken; the uncategorised payment that settles it does not count again.
        val settled = rows + entry("2026-12-04", Kind.OUT, 9_999_00, "shop")
        assertEquals(
            listOf("Cement" to 9_999_00L, "Decor" to 300_00L, "Tea" to 150_00L),
            categories(settled),
        )
    }

    @Test
    fun categoryBudgetsIncludeUnspentAndCountOverspend() {
        val rows =
            listOf(
                entry("2026-01-01", Kind.OUT, 1200_00, item = "Catering"),
                entry("2026-01-01", Kind.OUT, 300_00, item = "Decor"),
            )
        val got = categorySpends(rows, mapOf("Catering" to 1000_00, "Venue" to 5000_00))
        assertEquals(
            listOf(
                CategorySpend("Catering", 1200_00, 1000_00),
                CategorySpend("Decor", 300_00, 0),
                CategorySpend("Venue", 0, 5000_00),
            ),
            got,
        )
        assertEquals(200_00L, got[0].over)
        assertEquals(0L, got[1].over)
    }

    @Test
    fun summaryReportsSplitInAndOut() {
        val rows =
            listOf(
                entry("2026-12-01", Kind.IN, 1000_00).copy(mode = PayMode.UPI),
                entry("2026-12-01", Kind.OUT, 200_00, item = "Tea").copy(mode = PayMode.CASH),
                entry("2026-12-02", Kind.OUT, 300_00, "shop", item = "Cement"),
                entry("2026-12-02", Kind.CREDIT, 900_00, "shop", item = "Cement"),
            )
        assertEquals(
            listOf(
                SummaryRow("2026-12-01", 1000_00, 200_00, 800_00),
                SummaryRow("2026-12-02", 0, 300_00, 500_00),
            ),
            dayWise(rows),
        )
        assertEquals(
            listOf(SummaryRow("Shop", 0, 300_00, 600_00)),
            partyWise(rows, listOf(Party("shop", "p", "Shop"))),
        )
        assertEquals(listOf("Other", "Cement", "Tea"), categoryWise(rows).map { it.label })
        assertEquals(
            SummaryRow("Not noted", 0, 300_00),
            modeWise(rows).first { it.label == "Not noted" },
        )
    }

    @Test
    fun monthlyBudgetCountsOnlyThisMonth() {
        val rows =
            listOf(
                entry("2026-11-20", Kind.OUT, 900_00, item = "Food"),
                entry("2026-12-01", Kind.OUT, 300_00, item = "Food"),
                entry("2026-12-03", Kind.CREDIT, 200_00, "shop", item = "Milk"),
                entry("2026-12-04", Kind.OUT, 200_00, "shop"), // settles it, so not spent again
                entry("2026-12-05", Kind.MOVE, 700_00),
            )
        val now = YearMonth.of(2026, 12)
        val s = summary(rows, BookSettings(budget = 1000_00, budgetMonthly = true), now)
        assertEquals(500_00L, s.cost)
        assertEquals(500_00L, s.left)
        assertEquals(1400_00L, summary(rows, BookSettings(budget = 1000_00), now).cost)
    }

    @Test
    fun aFilteredReportStillBalancesAgainstTheWholeBook() {
        val all =
            listOf(
                entry("2026-11-30", Kind.IN, 1000_00),
                entry("2026-11-30", Kind.CREDIT, 500_00, "shop"),
                entry("2026-12-01", Kind.OUT, 200_00, "shop"),
            )
        val december = all.takeLast(1)
        assertEquals(800_00L, dayWise(december, all).single().balance)
        val shop = listOf(Party("shop", "p", "Shop"))
        assertEquals(300_00L, partyWise(december, shop, all).single().balance)
    }
}
