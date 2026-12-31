package dev.adityaongit.expenses.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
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
    }

    @Test
    fun calculatorDoesTimesBeforePlus() {
        assertEquals(110_00L, calcMoney("50+30×2"))
        assertEquals(12_50L, calcMoney("100÷8"))
        assertEquals(1250_50L, calcMoney("1250.5"))
        assertEquals(80_00L, calcMoney("100−20+"))
        assertNull(calcMoney("20−50"))
        assertNull(calcMoney("5÷0"))
        assertNull(calcMoney("+5"))
    }

    @Test
    fun calculatorKeys() {
        fun type(vararg keys: String) = keys.fold("") { e, k -> calcKey(e, k) }
        assertEquals("50+30", type("5", "0", "×", "+", "3", "0"))
        assertEquals("", type("+", "−"))
        assertEquals("0.25", type(".", "2", "5", "9", "."))
        assertEquals("7", type("0", "0", "7"))
        assertEquals("1200", type("1", "2", "00"))
        assertEquals("110", type("5", "0", "+", "3", "0", "×", "2", "="))
        assertEquals("4", type("4", "5", "⌫"))
        assertEquals("18%", type("1", "8", "%", "%", "5"))
        assertEquals(900_00L, calcMoney("5000×18%"))
    }

    @Test
    fun groupsTheIndianWay() {
        assertEquals("950", groupIndian("950"))
        assertEquals("2,500", groupIndian("2500"))
        assertEquals("1,25,000.5", groupIndian("125000.5"))
        assertEquals("12,34,56,789", groupIndian("123456789"))
        assertEquals("1,000.", groupIndian("1000."))
    }

    @Test
    fun amountsTooLargeToAddUpAreRefused() {
        assertNull(parseMoney("9".repeat(30)))
        assertNull(calcMoney("999999999999×999999999999"))
        assertEquals(1_000_000_000_000_00L, parseMoney("1000000000000"))
    }
}
