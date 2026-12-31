package dev.adityaongit.expenses.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerTest {
    @Test
    fun balanceRunsInDateOrderAndUdhaarMovesNoCash() {
        val rows =
            listOf(
                entry("2026-12-02", Kind.OUT, 200_00, at = 5),
                entry("2026-12-01", Kind.IN, 1000_00, at = 9),
                entry("2026-12-02", Kind.CREDIT, 5000_00, "shop", at = 6),
                entry("2026-12-02", Kind.OUT, 50_00, at = 7),
            )
        // Newest first; each balance is after that entry.
        assertEquals(listOf(750_00L, 800_00L, 800_00L, 1000_00L), lines(rows).map { it.balance })
        assertEquals(
            listOf(50_00L, 5000_00L, 200_00L, 1000_00L),
            lines(rows).map { it.entry.amount },
        )
    }

    @Test
    fun udhaarAndReceivedAddToDuePaidLowersIt() {
        val rows =
            listOf(
                entry("2026-12-01", Kind.CREDIT, 50_000_00, "cement"),
                entry("2026-12-02", Kind.OUT, 20_000_00, "cement"),
                entry(
                    "2026-12-03",
                    Kind.IN,
                    1_000_00,
                    "cement",
                ), // they returned money: you owe that back
                entry("2026-12-02", Kind.CREDIT, 5_000_00, "steel"),
                entry("2026-12-02", Kind.OUT, 99_00), // no party: no due
            )
        assertEquals(31_000_00L, dues(rows)["cement"])
        assertEquals(
            listOf(31_000_00L, 30_000_00L, 50_000_00L),
            partyLedger("cement", rows).map { it.dueAfter },
        )
    }

    @Test
    fun sameDateTakenBeforePaidEvenWhenPaidWasEnteredFirst() {
        val rows =
            listOf(
                entry("2026-12-01", Kind.OUT, 100_00, "v", at = 1),
                entry("2026-12-01", Kind.CREDIT, 300_00, "v", at = 2),
            )
        // Taken 300 (due 300), then paid 100 (due 200). Newest first:
        assertEquals(listOf(200_00L, 300_00L), partyLedger("v", rows).map { it.dueAfter })
    }

    @Test
    fun searchMatchesWordsAmountsPartyAndType() {
        val x =
            entry("2026-12-01", Kind.OUT, 1250_00, "shop")
                .copy(note = "Cement bags", mode = PayMode.UPI)
        assertEquals(true, x.matches("cement", "Shop"))
        assertEquals(true, x.matches("₹1,250 upi", "Shop"))
        assertEquals(true, x.matches("shop cash out", "Shop"))
        assertEquals(false, x.matches("steel", "Shop"))
        assertEquals(true, x.matches("  ", null))
    }

    @Test
    fun quickPicksPutMostUsedFirstWithTheLatestEntry() {
        fun x(
            item: String,
            date: String,
            amount: Long,
            mode: PayMode?,
            at: Long = 0,
            kind: Kind = Kind.OUT,
            party: String? = null,
        ) =
            Entry(
                bookId = "p",
                date = date,
                kind = kind,
                item = item,
                amount = amount,
                mode = mode,
                createdAt = at,
                partyId = party,
            )
        val rows =
            listOf(
                x("Tea", "2026-12-01", 40_00, PayMode.CASH),
                x("Tea", "2026-12-02", 50_00, PayMode.UPI, at = 1),
                x("Tea", "2026-12-02", 60_00, PayMode.CASH, at = 0),
                x("Cement", "2026-12-01", 5000_00, null, kind = Kind.CREDIT, party = "shop"),
            )
        assertEquals(
            listOf(
                QuickPick("Tea", 50_00, PayMode.UPI),
                QuickPick("Cement", 5000_00, null, Kind.CREDIT),
                QuickPick("Rent"),
            ),
            quickPicks(listOf("Rent", "Cement", "Tea"), rows),
        )
    }

    @Test
    fun withCategoryAddsOnlyNewNames() {
        val s = BookSettings(categories = listOf("Tea"))
        assertEquals(listOf("Tea"), s.withCategory(" tea ").categories)
        assertEquals(listOf("Tea"), s.withCategory("  ").categories)
        assertEquals(listOf("Tea", "Milk"), s.withCategory(" Milk ").categories)
    }

    @Test
    fun oldSettingsJsonStillDecodes() {
        val old =
            """{"screens":["Daily","Ledger"],"rateItems":[{"name":"Mistri","rate":100000}],"categories":["Tea"],"dailyPartyId":"t","partyLabel":"Vendor","budget":500000}"""
        assertEquals(
            BookSettings(categories = listOf("Tea"), budget = 5000_00),
            BookSettings.decode(old),
        )
    }

    @Test
    fun timeSetByHandOrdersTheDay() {
        val rows =
            listOf(
                entry("2026-12-01", Kind.IN, 100_00, at = 1).copy(time = "18:00"),
                entry("2026-12-01", Kind.OUT, 30_00, at = 2).copy(time = "09:00"),
            )
        // The 09:00 cash out came first, so the balance dips below zero before the evening's cash
        // in.
        assertEquals(listOf(70_00L, -30_00L), lines(rows).map { it.balance })
        assertEquals("18:00", rows[0].clock)
    }

    @Test
    fun oppositeSwapsEveryKindButATransfer() {
        assertEquals(Kind.OUT, Kind.IN.opposite())
        assertEquals(Kind.IN, Kind.OUT.opposite())
        assertEquals(Kind.LENT, Kind.CREDIT.opposite())
        assertEquals(Kind.CREDIT, Kind.LENT.opposite())
        assertNull(Kind.MOVE.opposite())
    }

    @Test
    fun udhaarGivenIsOwedToYouUntilTheyPay() {
        val rows =
            listOf(
                entry("2026-12-01", Kind.LENT, 900_00, "ravi"),
                entry("2026-12-02", Kind.IN, 400_00, "ravi"),
            )
        assertEquals(-500_00L, dues(rows)["ravi"])
        assertEquals(listOf(-500_00L, -900_00L), partyLedger("ravi", rows).map { it.dueAfter })
        // Giving it moved no cash; only what they paid did.
        assertEquals(400_00L, lines(rows).first().balance)
    }

    @Test
    fun transfersMoveNothingAndSurviveTheCsv() {
        val spent =
            entry("2026-12-01", Kind.OUT, 300_00, item = "Food").copy(account = "HDFC Bank ··1234")
        val bill =
            entry("2026-12-02", Kind.MOVE, 5000_00)
                .copy(
                    id = "m",
                    account = "HDFC Bank ··1234",
                    toAccount = "SBI Credit Card ··5678",
                    mode = PayMode.BANK,
                )
        val rows = listOf(spent, bill)
        assertEquals(-300_00L, lines(rows).first().balance)
        assertEquals(listOf("Food" to 300_00L), categories(rows))
        assertEquals(listOf("HDFC Bank ··1234" to 300_00L), accountSpends(rows))
        assertEquals(listOf("2026-12" to 300_00L), monthly(rows))
        assertEquals(1, dayWise(rows).size)
        val book = Book(id = "p", name = "Ghar", settingsJson = BookSettings().encode())
        val back =
            planCsvImport(
                    parseCsv(csv(lines(rows), emptyList())),
                    listOf(book),
                    emptyList(),
                    emptyList(),
                    book,
                )
                .added
                .first { it.id == "m" }
        assertEquals(Kind.MOVE to "SBI Credit Card ··5678", back.kind to back.toAccount)
    }

    @Test
    fun onlyRealDaysOfOurTimeAreDays() {
        assertTrue(isDay("2026-12-31"))
        listOf("2026-02-30", "9999-01-01", "", "31/12/2026").forEach { assertFalse(it, isDay(it)) }
    }
}
