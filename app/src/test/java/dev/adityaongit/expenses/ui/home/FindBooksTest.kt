package dev.adityaongit.expenses.ui.home

import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Business
import org.junit.Assert.assertEquals
import org.junit.Test

class FindBooksTest {
    @Test
    fun `search finds a book by its own name or its business`() {
        val businesses = listOf(Business("p", "Personal"), Business("s", "Chai shop"))
        val books =
            listOf("Everyday" to "p", "Shopping" to "p", "Counter" to "s", "Stock" to "s").map {
                (name, business) ->
                Book(name = name, settingsJson = "{}", businessId = business)
            }
        fun find(typed: String) = findBooks(typed, books, businesses).map { it.name }
        assertEquals(listOf("Everyday"), find(" every "))
        assertEquals(listOf("Shopping", "Counter", "Stock"), find("shop"))
        assertEquals(4, find("").size)
        assertEquals(emptyList<String>(), find("wedding"))
    }
}
