package dev.adityaongit.expenses.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface Store {
    @Query("SELECT * FROM projects ORDER BY createdAt")
    fun projects(): Flow<List<Project>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun project(id: String): Flow<Project?>

    @Upsert
    suspend fun save(project: Project)

    @Delete
    suspend fun delete(project: Project)

    @Query("SELECT * FROM parties ORDER BY name COLLATE NOCASE")
    fun allParties(): Flow<List<Party>>

    @Query("SELECT * FROM parties WHERE projectId = :projectId ORDER BY name COLLATE NOCASE")
    fun parties(projectId: String): Flow<List<Party>>

    @Upsert
    suspend fun save(party: Party)

    /** Also deletes the party's entries (foreign key cascade). */
    @Delete
    suspend fun delete(party: Party)

    // ponytail: every screen loads all of a project's entries and sums in memory.
    // Fine for years of daily rows (tens of thousands); move sums into SQL if it ever lags.
    @Query("SELECT * FROM entries")
    fun allEntries(): Flow<List<Entry>>

    @Query("SELECT * FROM entries WHERE projectId = :projectId")
    fun entries(projectId: String): Flow<List<Entry>>

    @Upsert
    suspend fun save(entries: List<Entry>)

    @Delete
    suspend fun delete(entry: Entry)

    @Query("DELETE FROM entries WHERE projectId = :projectId AND date = :date AND kind IN ('WORK', 'EXPENSE')")
    suspend fun deleteDay(projectId: String, date: String)

    /** Saves an edited day: its WORK and EXPENSE rows become exactly [rows]. */
    @Transaction
    suspend fun replaceDay(projectId: String, date: String, rows: List<Entry>) {
        deleteDay(projectId, date)
        save(rows)
    }

    /** Clears the daily link too, so no project points at a deleted party. */
    @Transaction
    suspend fun deleteParty(project: Project, party: Party) {
        val s = project.settings
        if (s.dailyPartyId == party.id) {
            save(project.copy(settingsJson = s.copy(dailyPartyId = null).encode(), updatedAt = System.currentTimeMillis()))
        }
        delete(party)
    }
}

@Database(entities = [Project::class, Party::class, Entry::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
    abstract fun store(): Store

    companion object {
        fun open(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "expenses.db").build()
    }
}
