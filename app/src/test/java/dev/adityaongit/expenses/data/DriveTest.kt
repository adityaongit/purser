package dev.adityaongit.expenses.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DriveTest {
    @Test
    fun readsWhatDriveSends() {
        val answer =
            """
            {"kind": "drive#fileList", "files": [
                {"id": "a", "name": "Purser.zip", "modifiedTime": "2026-12-31T10:00:00.000Z", "size": "20480"},
                {"id": "b", "name": "Purser Backups"}
            ]}
            """
        assertEquals(
            listOf(
                DriveFile("a", "Purser.zip", "2026-12-31T10:00:00.000Z", 20480),
                DriveFile("b", "Purser Backups"),
            ),
            DriveJson.decodeFromString<DriveFiles>(answer).files,
        )
    }
}
