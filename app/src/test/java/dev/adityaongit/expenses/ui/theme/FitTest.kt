package dev.adityaongit.expenses.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class FitTest {
    @Test
    fun `narrow screens draw smaller, but never too small`() {
        assertEquals(420, fitDensity(420, 411))
        assertEquals(420, fitDensity(420, 800))
        assertEquals(420, fitDensity(480, 360))
        assertEquals(408, fitDensity(480, 300))
    }
}
