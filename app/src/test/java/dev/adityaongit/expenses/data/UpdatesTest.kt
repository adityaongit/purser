package dev.adityaongit.expenses.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val APK =
    "https://github.com/adityaongit/purser/releases/download/v1.10/purser-1.10.apk"

class UpdatesTest {
    private fun release(apk: String) =
        """
        {"tag_name": "v1.10", "draft": false,
         "body": "**Install:** open it.\r\n\r\n- Search in `books`\r\n- See [1.9](https://a.b/c)\r\n\r\nSHA-256",
         "assets": [{"name": "notes.txt", "browser_download_url": "https://a.b/notes.txt"},
                    {"name": "purser.apk", "browser_download_url": "$apk"}]}
        """

    @Test
    fun readsANewerRelease() {
        val update = Update("1.10", listOf("Search in books", "See 1.9"), APK)
        assertEquals(update, readUpdate(release(APK), current = "1.9.2"))
        assertNull(readUpdate(release(APK), current = "1.10"))
        assertNull(readUpdate(release("https://a.b/purser.apk"), current = "1.9"))
    }

    @Test
    fun comparesVersionsByNumber() {
        assertTrue(isNewer("1.10", than = "1.9"))
        assertTrue(isNewer("1.3.1", than = "1.3"))
        assertTrue(isNewer("2.0", than = "1.9.9"))
        assertFalse(isNewer("1.3", than = "1.3.1"))
        assertFalse(isNewer("1.3", than = "1.3.0"))
    }
}
