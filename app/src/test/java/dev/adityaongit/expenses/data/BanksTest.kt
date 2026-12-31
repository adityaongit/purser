package dev.adityaongit.expenses.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BanksTest {
    private val banks = readBanks(File("src/main/res/raw/banks.txt").readText())

    private fun first(q: String) = banks.search(q).firstOrNull()?.full

    @Test
    fun aBankIsFoundHoweverItIsTyped() {
        mapOf(
                "axis bank" to "Axis Bank",
                "AXI" to "Axis Bank",
                "sbi" to "State Bank of India",
                "state bank" to "State Bank of India",
                "hdfcbank" to "HDFC Bank",
                "bob" to "Bank of Baroda",
                "baroda" to "Bank of Baroda",
                "boi" to "Bank of India",
                "iob" to "Indian Overseas Bank",
                "kvb" to "Karur Vysya Bank",
                "mahindra" to "Kotak Mahindra Bank",
                "j&k" to "J&K Grameen Bank",
                "saraswat" to "Saraswat Co-operative Bank",
                "amex" to "American Express",
            )
            .forEach { (q, bank) -> assertEquals(q, bank, first(q)) }
        assertEquals(null, first("my wallet"))
        assertEquals(banks.size, banks.search(" ").size)
    }

    @Test
    fun theListHasEachBankOnce() {
        assertTrue(banks.size > 300)
        assertEquals(
            emptyList<String>(),
            banks.groupBy { it.full.lowercase() }.filter { it.value.size > 1 }.keys.toList(),
        )
    }
}
