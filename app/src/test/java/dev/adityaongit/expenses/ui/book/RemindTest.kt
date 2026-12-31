package dev.adityaongit.expenses.ui.book

import org.junit.Assert.assertEquals
import org.junit.Test

class RemindTest {
    @Test
    fun numbersGetTheirCountryAndNonsenseIsLeftOut() {
        mapOf(
                "98765 43210" to "919876543210",
                "098765-43210" to "919876543210",
                "+91 98765 43210" to "919876543210",
                "+1 (415) 555-0100" to "14155550100",
                "0044 20 7946 0958" to "442079460958",
                "1234" to null,
                "Ravi" to null,
                "" to null,
            )
            .forEach { (typed, number) -> assertEquals(typed, number, whatsappNumber(typed)) }
    }
}
