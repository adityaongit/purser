package dev.adityaongit.expenses.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class StreamsTest {
    @Test
    fun aFileOverTheLimitIsRefused() {
        val file = ByteArray(20_000)
        assertEquals(20_000, file.inputStream().readAtMost(20_000).size)
        assertThrows(IllegalStateException::class.java) { file.inputStream().readAtMost(19_999) }
    }
}
