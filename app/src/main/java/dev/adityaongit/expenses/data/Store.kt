package dev.adityaongit.expenses.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * How many days from its date a repeat still counts as entered: banks debit late, people pay early.
 */
const val REPEAT_SLACK = 3L

/** The most entries repeats add at once. What is left is made the next time the app opens. */
private const val MAX_DUE = 500

/** Newest first: by when the money moved, then by when it was entered. */
private const val NEWEST_FIRST =
    """
    ORDER BY date DESC,
        COALESCE(time, strftime('%H:%M', createdAt / 1000, 'unixepoch', 'localtime')) DESC,
        createdAt DESC
    """

/** An account that entries name: how many do, and how the last one of them was paid. */
data class AccountUse(val name: String, val entries: Int, val mode: PayMode?, val lastAt: Long)

/** See [Store.totals]. */
data class Totals(val balance: Long, val spent: Long)

/** Everything the app keeps. The table of books is still called projects, their first name. */
@Dao
interface Store {

    /** Saves what a CSV brings, with [said] in the activity of each book it changes. */
    @Transaction
    suspend fun importCsv(plan: CsvPlan, said: String) {
        plan.books.forEach { save(it) }
        plan.parties.forEach { save(it) }
        save(plan.entries)
        plan.entries.map { it.bookId }.toSet().forEach { log(Activity(bookId = it, text = said)) }
    }

    // ---- Businesses ----

    @Query("SELECT * FROM businesses ORDER BY createdAt") fun businesses(): Flow<List<Business>>

    @Upsert suspend fun save(business: Business)

    /** Deletes the business with all its books, and so their parties and entries. */
    @Transaction
    suspend fun delete(business: Business) {
        deleteBooks(business.id)
        deleteBusiness(business.id)
    }

    @Query("DELETE FROM projects WHERE businessId = :id") suspend fun deleteBooks(id: String)

    @Query("DELETE FROM businesses WHERE id = :id") suspend fun deleteBusiness(id: String)

    // ---- Books ----

    @Query("SELECT * FROM projects ORDER BY createdAt") fun books(): Flow<List<Book>>

    @Query("SELECT * FROM projects WHERE id = :id") fun book(id: String): Flow<Book?>

    @Query("SELECT COUNT(*) FROM projects") suspend fun bookCount(): Int

    @Upsert suspend fun save(book: Book)

    @Delete suspend fun delete(book: Book)

    /** Saves book settings and moves past expenses to renamed categories, in one go. */
    @Transaction
    suspend fun saveSettings(book: Book, renames: Map<String, String>) {
        renames.forEach { (from, to) ->
            renameCategory(book.id, from, to)
            renameRepeatCategory(book.id, from, to)
        }
        save(book)
    }

    @Query(
        "UPDATE entries SET item = :to, updatedAt = :now WHERE projectId = :bookId AND item = :from"
    )
    suspend fun renameCategory(
        bookId: String,
        from: String,
        to: String,
        now: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE repeats SET item = :to WHERE projectId = :bookId AND item = :from")
    suspend fun renameRepeatCategory(bookId: String, from: String, to: String)

    // ---- Parties ----

    @Query("SELECT * FROM parties ORDER BY name COLLATE NOCASE") fun allParties(): Flow<List<Party>>

    @Query("SELECT * FROM parties WHERE projectId = :bookId ORDER BY name COLLATE NOCASE")
    fun parties(bookId: String): Flow<List<Party>>

    @Upsert suspend fun save(party: Party)

    /** Also deletes the party's entries (foreign key cascade). */
    @Delete suspend fun delete(party: Party)

    /** Puts back a deleted party with its entries and what repeats with it (Undo). */
    @Transaction
    suspend fun restore(party: Party, entries: List<Entry>, repeats: List<Repeat>) {
        save(party)
        save(entries)
        repeats.forEach { save(it) }
    }

    // ---- Entries ----

    // ponytail: a book's page loads all of its entries and sums them in memory. Fine for years of
    // daily rows: 50,000 start, scroll and search as fast as 200. Move sums into SQL if it ever
    // lags.
    @Query("SELECT * FROM entries WHERE projectId = :bookId $NEWEST_FIRST")
    fun entries(bookId: String): Flow<List<Entry>>

    @Query("SELECT * FROM entries $NEWEST_FIRST") fun allEntries(): Flow<List<Entry>>

    @Query("SELECT * FROM entries WHERE id = :id") fun entry(id: String): Flow<Entry?>

    /** Every part of a payment that was split, the largest first. */
    @Query("SELECT * FROM entries WHERE splitId = :splitId ORDER BY amount DESC")
    fun partsOf(splitId: String): Flow<List<Entry>>

    /** The entries that moved money in or out of [account], or of the cash when it is [CASH]. */
    @Query(
        """
        SELECT * FROM entries WHERE account = :account OR toAccount = :account
            OR (:account = '$CASH' AND mode = 'CASH' AND account IS NULL)
        $NEWEST_FIRST
        """
    )
    fun entriesOfAccount(account: String): Flow<List<Entry>>

    @Query("SELECT COUNT(*) FROM entries") suspend fun entryCount(): Int

    @Query("SELECT COUNT(*) FROM entries WHERE date = :date")
    suspend fun entriesOn(date: String): Int

    /** The balance of a business's books and what was paid out in [month], for the widget. */
    @Query(
        """
        SELECT
            COALESCE(SUM(CASE kind WHEN 'IN' THEN amount WHEN 'OUT' THEN -amount ELSE 0 END), 0)
                AS balance,
            COALESCE(SUM(CASE WHEN kind = 'OUT' AND date LIKE :month || '%' THEN amount END), 0)
                AS spent
        FROM entries JOIN projects ON projects.id = entries.projectId
        WHERE businessId = :business
        """
    )
    suspend fun totals(business: String, month: String): Totals

    /** The bill photos that entries show. */
    @Query("SELECT photo FROM entries WHERE photo IS NOT NULL") suspend fun photos(): List<String>

    @Upsert suspend fun save(entries: List<Entry>)

    @Delete suspend fun delete(entry: Entry)

    @Delete suspend fun delete(entries: List<Entry>)

    @Query("DELETE FROM entries WHERE projectId = :bookId")
    suspend fun deleteEntries(bookId: String)

    /**
     * Saves an entry from the form: [old] is what it was, and [every] how often it comes back. A
     * new party, the repeat and a new category are saved with it, and so are the [parts] split off
     * it.
     */
    @Transaction
    suspend fun saveEntry(
        book: Book,
        entry: Entry,
        old: Entry?,
        newParties: List<Party>,
        every: Every?,
        parts: List<Entry>,
    ) {
        newParties.forEach { save(it) }
        val was = old?.repeatId?.let { repeat(it) }
        val repeat = every?.let {
            if (old == null || was == null || was.follows(old))
                repeatOf(entry, it, was, entry.date == old?.date)
            // ponytail: an old entry's other changes are its own; the repeat has no page to edit
            // yet.
            else was.at(it)
        }
        if (repeat != null) save(repeat) else if (was != null) delete(was)
        save(parts + entry.copy(repeatId = repeat?.id))
        // Begun in the past, it may be due already.
        if (repeat != null) runRepeats(LocalDate.now())
        addCategories(book, (parts + entry).map { it.item })
    }

    /**
     * Puts [entries] in the book [to], with their categories and parties of the same names there.
     * With [keep] the ones in [from] stay, so this is a copy, or with [opposite] what the other
     * side of each would enter.
     */
    @Transaction
    suspend fun putEntries(
        entries: List<Entry>,
        from: Book,
        to: Book,
        keep: Boolean,
        opposite: Boolean = false,
    ) {
        val there = partiesIn(to, entries.mapNotNull { it.partyId }.toSet(), from)
        val now = System.currentTimeMillis()
        val put = entries.map { e ->
            val moved =
                e.copy(
                    bookId = to.id,
                    partyId = there[e.partyId],
                    kind = if (opposite) e.kind.opposite() ?: e.kind else e.kind,
                    time = e.clock,
                    updatedAt = now,
                )
            if (!keep) moved
            else moved.copy(id = newId(), createdAt = now, repeatId = null, splitId = null)
        }
        save(put)
        // What repeats goes on in the book it was moved to.
        if (!keep)
            entries.forEach { e ->
                val repeat = e.repeatId?.let { repeat(it) }
                if (repeat != null)
                    save(repeat.copy(bookId = to.id, partyId = there[repeat.partyId]))
            }
        addCategories(to, entries.map { it.item })
        val what =
            put.singleOrNull()?.let { "${it.kind.label} ${money(it.amount)}" }
                ?: entriesLabel(put.size)
        val (came, went) =
            if (keep) "Copied $what" to "Copied $what" else "Moved $what in" to "Moved $what"
        log(Activity(bookId = to.id, text = "$came from ${from.name}"))
        log(Activity(bookId = from.id, text = "$went to ${to.name}"))
    }

    /** The parties of [from] with these [ids], each to its namesake in [to], made if missing. */
    suspend fun partiesIn(to: Book, ids: Set<String>, from: Book): Map<String?, String> {
        val known = parties(to.id).first().toMutableList()
        return parties(from.id)
            .first()
            .filter { it.id in ids }
            .associate { p ->
                val same = known.find { it.name.equals(p.name, ignoreCase = true) }
                val there =
                    same
                        ?: p.copy(id = newId(), bookId = to.id).also {
                            save(it)
                            known += it
                        }
                p.id to there.id
            }
    }

    /** Lists the [names] that are new to the book in its settings. */
    suspend fun addCategories(book: Book, names: List<String>) {
        val settings = names.fold(book.settings, BookSettings::withCategory)
        if (settings != book.settings) save(book.with(settings))
    }

    // ---- Repeats ----

    @Query("SELECT * FROM repeats ORDER BY next") fun repeats(): Flow<List<Repeat>>

    @Query("SELECT * FROM repeats WHERE id = :id") suspend fun repeat(id: String): Repeat?

    @Query("SELECT * FROM repeats WHERE next <= :today ORDER BY next")
    suspend fun repeatsDue(today: String): List<Repeat>

    @Upsert suspend fun save(repeat: Repeat)

    @Delete suspend fun delete(repeat: Repeat)

    /**
     * Makes every repeating entry that is due up to [today]. One already entered is tied to its
     * repeat instead.
     */
    @Transaction
    suspend fun runRepeats(today: LocalDate) {
        var left = MAX_DUE
        repeatsDue("$today").forEach { repeat ->
            var due = repeat
            while (due.next <= "$today" && left-- > 0) {
                val day = LocalDate.parse(due.next)
                val from = day.minusDays(REPEAT_SLACK)
                val to = day.plusDays(REPEAT_SLACK)
                val same =
                    enteredAlready(due.bookId, due.kind, due.amount, due.item, "$from", "$to")
                save(listOf(same?.copy(repeatId = due.id) ?: due.entry()))
                due = due.copy(next = due.every.next(due.start, due.next))
            }
            save(due)
        }
    }

    /** The same thing entered by hand, or read from a bank message, around a repeat's date. */
    @Query(
        """
        SELECT * FROM entries
        WHERE repeatId IS NULL AND kind = :kind AND amount = :amount
            AND date BETWEEN :from AND :to
            AND ((projectId = :bookId AND item = :item) OR id IN (SELECT entryId FROM captures))
        ORDER BY date LIMIT 1
        """
    )
    suspend fun enteredAlready(
        bookId: String,
        kind: Kind,
        amount: Long,
        item: String,
        from: String,
        to: String,
    ): Entry?

    /** An entry a repeat made that no message has confirmed yet. */
    @Query(
        """
        SELECT * FROM entries
        WHERE repeatId IS NOT NULL AND kind = :kind AND amount = :amount
            AND date BETWEEN :from AND :to
            AND id NOT IN (SELECT entryId FROM captures)
        ORDER BY date DESC LIMIT 1
        """
    )
    suspend fun repeatedEntry(kind: Kind, amount: Long, from: String, to: String): Entry?

    // ---- Payments read from messages ----

    @Query("SELECT * FROM captures ORDER BY at DESC LIMIT :limit")
    fun captures(limit: Int): Flow<List<Capture>>

    @Query("SELECT * FROM captures WHERE entryId = :entryId ORDER BY at")
    fun capturesOf(entryId: String): Flow<List<Capture>>

    @Query(
        "SELECT * FROM captures WHERE amount = :amount AND kind = :kind AND at BETWEEN :from AND :to"
    )
    suspend fun capturesNear(amount: Long, kind: Kind, from: Long, to: Long): List<Capture>

    @Query("SELECT COUNT(*) FROM captures WHERE id = :id") suspend fun seen(id: String): Int

    /** The category last given to a payment with [who], so it is only ever picked once. */
    @Query(
        """
        SELECT e.item FROM captures c JOIN entries e ON e.id = c.entryId
        WHERE c.who = :who AND c.kind = :kind AND e.item != ''
        ORDER BY e.updatedAt DESC LIMIT 1
        """
    )
    suspend fun lastCategory(who: String, kind: Kind): String?

    @Upsert suspend fun save(capture: Capture)

    // ---- Accounts ----

    /** The accounts and cards, without the cash. */
    @Query("SELECT * FROM accounts WHERE mode != 'CASH' ORDER BY createdAt")
    fun accounts(): Flow<List<Account>>

    /** Everywhere money can be: the accounts, and the cash once its balance is set. */
    @Query("SELECT * FROM accounts ORDER BY createdAt") fun pockets(): Flow<List<Account>>

    /**
     * Every account that entries name, saved or not, the most used first. [AccountUse.mode] is from
     * the newest entry: with MAX in a query, SQLite takes the other columns from that row.
     */
    @Query(
        """
        SELECT name, COUNT(*) AS entries, mode, MAX(at) AS lastAt FROM (
            SELECT account AS name, mode, updatedAt AS at FROM entries
            UNION ALL
            SELECT toAccount, NULL, 0 FROM entries WHERE toAccount != '$CASH'
        ) WHERE name IS NOT NULL GROUP BY name ORDER BY entries DESC
        """
    )
    fun accountUse(): Flow<List<AccountUse>>

    @Upsert suspend fun save(account: Account)

    @Delete suspend fun delete(account: Account)

    /** Saves [account] and moves past entries under the names in [from] to it. */
    @Transaction
    suspend fun saveAccount(account: Account, from: List<String>) {
        renameAccount(from, account.name)
        renameToAccount(from, account.name)
        renameRepeatAccount(from, account.name)
        renameRepeatToAccount(from, account.name)
        renameCapturedAccount(from, account.name)
        save(account)
    }

    @Query("UPDATE entries SET account = :to, updatedAt = :now WHERE account IN (:from)")
    suspend fun renameAccount(
        from: List<String>,
        to: String,
        now: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE entries SET toAccount = :to, updatedAt = :now WHERE toAccount IN (:from)")
    suspend fun renameToAccount(
        from: List<String>,
        to: String,
        now: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE repeats SET account = :to WHERE account IN (:from)")
    suspend fun renameRepeatAccount(from: List<String>, to: String)

    @Query("UPDATE repeats SET toAccount = :to WHERE toAccount IN (:from)")
    suspend fun renameRepeatToAccount(from: List<String>, to: String)

    @Query("UPDATE captures SET account = :to WHERE account IN (:from)")
    suspend fun renameCapturedAccount(from: List<String>, to: String)

    // ---- Category looks and activity ----

    @Query("SELECT * FROM category_looks") fun looks(): Flow<List<CategoryLook>>

    @Upsert suspend fun save(look: CategoryLook)

    @Query("SELECT * FROM activity WHERE projectId = :bookId ORDER BY at DESC")
    fun activity(bookId: String): Flow<List<Activity>>

    @Upsert suspend fun log(activity: Activity)
}
