package dev.adityaongit.expenses.ui.entry

import dev.adityaongit.expenses.data.Account
import dev.adityaongit.expenses.data.AccountUse
import dev.adityaongit.expenses.data.BookSettings
import dev.adityaongit.expenses.data.Every
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.QuickPick
import dev.adityaongit.expenses.data.entry
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryDraftTest {
    private val hdfc = Account(name = "HDFC Bank ··1234")
    private val blank = newDraft(Kind.OUT)

    @Test
    fun editingWithoutAChangeSavesTheSameEntry() {
        val old =
            entry("2026-12-02", Kind.OUT, 1250_50, "shop", item = "Cement")
                .copy(time = "18:30", mode = PayMode.UPI, account = hdfc.name, note = "10 bags")
        val again = old.toDraft("Shop", null).toEntry("p", "shop", old)
        assertEquals(old, again.copy(updatedAt = old.updatedAt))
    }

    @Test
    fun udhaarNeedsAPartyAndIsPaidByNothing() {
        val draft = blank.copy(amount = "500", udhaar = true, mode = PayMode.CASH)
        assertEquals(Kind.OUT, draft.kind)
        val taken = draft.copy(party = "Shop").toEntry("p", "shop")
        assertEquals(Kind.CREDIT to null, taken.kind to taken.mode)
    }

    @Test
    fun udhaarOnMoneyInIsGivenAndKeepsItsWay() {
        val given = blank.copy(direction = Direction.In, amount = "500", udhaar = true, party = "A")
        assertEquals(Kind.LENT, given.kind)
        assertEquals(Kind.LENT, given.toEntry("p", "a").toDraft("A", null).kind)
    }

    @Test
    fun aSplitLeavesYourShareAndMakesOneEntryForEachPart() {
        val dinner =
            blank.copy(
                amount = "1000",
                category = "Food",
                mode = PayMode.UPI,
                parts = listOf(Part(party = "Ravi", amount = "400"), Part("", "Tips", "100")),
            )
        assertTrue(dinner.ready)
        val mine = dinner.toEntry("p", null)
        val (ravi, tips) = dinner.partEntries(mine) { "id of $it" }
        assertEquals(500_00L, mine.amount)
        assertEquals(400_00L to "id of Ravi", ravi.amount to ravi.partyId)
        assertEquals("", ravi.item)
        assertEquals(100_00L to "Tips", tips.amount to tips.item)
        assertNull(tips.partyId)
        // One payment: all of them can be found again, and each is an entry of its own.
        assertEquals(setOf(mine.splitId), setOf(ravi.splitId, tips.splitId))
        assertEquals(3, setOf(mine.id, ravi.id, tips.id).size)
        // Nothing left for the entry itself, or a part with no amount.
        assertFalse(dinner.copy(amount = "500").ready)
        assertFalse(dinner.copy(parts = listOf(Part(party = "Ravi"))).ready)
        // Money in is not split, whatever was typed before.
        assertEquals(1000_00L, dinner.copy(direction = Direction.In).share)
    }

    @Test
    fun equalSharesNeverAddUpToMore() {
        assertEquals(33_33L, equalShare(100_00, 3))
    }

    @Test
    fun aTransferNeedsTwoAccountsAndDropsTheRest() {
        val draft = blank.copy(direction = Direction.Transfer, amount = "100", category = "Tea")
        assertFalse(draft.ready)
        val from = draft.paidBy(Way(PayMode.BANK, hdfc.name))
        assertFalse(from.copy(to = hdfc.name).ready)
        val whole = from.copy(to = "Cash")
        assertTrue(whole.ready)
        assertEquals("", whole.toEntry("p", null).item)
        // The account it goes to can't also be where it comes from.
        assertNull(whole.paidBy(Way(PayMode.CASH)).to)
    }

    @Test
    fun stepsGoToTheNextBlank() {
        val asked = blank.asks(BookSettings())
        assertEquals(Step.Category, blank.stepAfter(Step.Amount, asked, askAccount = false))
        val tea = blank.picked(QuickPick("Tea", 50_00, PayMode.UPI))
        assertEquals("50", tea.amount)
        assertNull(tea.stepAfter(Step.Category, asked, askAccount = false))
        // UPI says how, not from where.
        assertEquals(Step.Account, tea.stepAfter(Step.Category, asked, askAccount = true))
        val cash = tea.paidBy(Way(PayMode.CASH))
        assertNull(cash.stepAfter(Step.Category, asked, askAccount = true))
    }

    @Test
    fun aPickNeverReplacesATypedAmount() {
        assertEquals("80", blank.copy(amount = "80").picked(QuickPick("Tea", 50_00)).amount)
    }

    @Test
    fun savedAccountsComeAfterCashMostUsedFirst() {
        val sbi = Account(name = "SBI ··9")
        val used = listOf(AccountUse(sbi.name, 5, PayMode.UPI, 1), AccountUse("Old", 2, null, 1))
        assertEquals(
            listOf(null, sbi.name, hdfc.name, null, null, null, "Old"),
            waysToPay(listOf(hdfc, sbi), used).map { it.account },
        )
    }

    @Test
    fun aDraftSurvivesBeingSaved() {
        val draft = blank.copy(amount = "50+30", every = Every.MONTH, mode = PayMode.CARD)
        assertEquals(draft, Json.decodeFromString<EntryDraft>(Json.encodeToString(draft)))
    }
}
