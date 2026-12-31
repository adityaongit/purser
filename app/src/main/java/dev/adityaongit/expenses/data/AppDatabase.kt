package dev.adityaongit.expenses.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Version 3 turned the book into Cash In and Cash Out. Days and expenses become cash out, with a
 * day's count kept in the note. Days that a book's linked thekedar paid for become udhaar from that
 * thekedar, since that money never left your pocket. Debits (paid to a party) become cash out with
 * the party.
 */
val Migration2To3 =
    object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "UPDATE entries SET note = printf('%g × ₹%d', qty, rate / 100) || CASE WHEN note = '' THEN '' ELSE ' · ' || note END WHERE kind = 'WORK'"
            )
            db.query("SELECT id, settingsJson FROM projects").use { c ->
                while (c.moveToNext()) {
                    val party =
                        runCatching {
                            Json.parseToJsonElement(c.getString(1))
                                .jsonObject["dailyPartyId"]
                                ?.jsonPrimitive
                                ?.contentOrNull
                        }
                            .getOrNull() ?: continue
                    db.execSQL(
                        "UPDATE entries SET kind = 'CREDIT', partyId = ? WHERE projectId = ? AND kind IN ('WORK', 'EXPENSE') AND EXISTS (SELECT 1 FROM parties WHERE id = ?)",
                        arrayOf(party, c.getString(0), party),
                    )
                }
            }
            db.execSQL("UPDATE entries SET kind = 'OUT' WHERE kind IN ('WORK', 'EXPENSE', 'DEBIT')")
        }
    }

/** Version 5 groups books into businesses. All existing books go into the first one, Personal. */
val Migration4To5 =
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `businesses` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
            )
            addFirstBusiness(db)
            db.execSQL(
                "ALTER TABLE projects ADD COLUMN businessId TEXT NOT NULL DEFAULT '$FIRST_BUSINESS'"
            )
        }
    }

private fun addFirstBusiness(db: SupportSQLiteDatabase) =
    db.execSQL(
        "INSERT OR IGNORE INTO businesses (id, name, createdAt) VALUES (?, 'Personal', ?)",
        arrayOf(FIRST_BUSINESS, System.currentTimeMillis()),
    )

const val DB_NAME = "expenses.db"

/** The database schema version, also written into full backups. */
const val DB_VERSION = 10

// Version 2 added Entry.mode and Entry.photo, version 4 Entry.time and the activity table,
// version 6 Entry.account and the captures table, version 7 accounts and category_looks,
// version 8 Entry.toAccount, Entry.repeatId and the repeats table, version 9 Party.phone,
// Entry.splitId, Account.balance and Capture.sender, version 10 Account.bookId: Room migrates those
// on its own.
@Database(
    entities =
        [
            Business::class,
            Book::class,
            Party::class,
            Entry::class,
            Activity::class,
            Capture::class,
            Account::class,
            CategoryLook::class,
            Repeat::class,
        ],
    version = DB_VERSION,
    autoMigrations =
        [
            AutoMigration(from = 1, to = 2),
            AutoMigration(from = 3, to = 4),
            AutoMigration(from = 5, to = 6),
            AutoMigration(from = 6, to = 7),
            AutoMigration(from = 7, to = 8),
            AutoMigration(from = 8, to = 9),
            AutoMigration(from = 9, to = 10),
        ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun store(): Store

    companion object {
        /** Opens the app's database, or another one by its full path. */
        fun open(context: Context, name: String = DB_NAME): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(Migration2To3, Migration4To5)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) = addFirstBusiness(db)
                    }
                )
                .build()
    }
}
