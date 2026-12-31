package dev.adityaongit.expenses.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

fun newId(): String = UUID.randomUUID().toString()

/** The business every phone starts with. Books made before businesses existed belong to it. */
const val FIRST_BUSINESS = "personal"

/** A group of books, like Personal, Home or Shop. Each book belongs to one. */
@Entity(tableName = "businesses")
data class Business(
    @PrimaryKey val id: String = newId(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/** One expense book: a renovation, a wedding, a construction site. */
@Entity(tableName = "projects")
data class Book(
    @PrimaryKey val id: String = newId(),
    val name: String,
    /** [BookSettings] as JSON, so new settings need no table migration. */
    val settingsJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = FIRST_BUSINESS) val businessId: String = FIRST_BUSINESS,
) {
    @delegate:Ignore val settings: BookSettings by lazy { BookSettings.decode(settingsJson) }

    fun with(settings: BookSettings): Book = copy(settingsJson = settings.encode()).touched()

    fun named(name: String): Book = copy(name = name).touched()

    private fun touched() = copy(updatedAt = System.currentTimeMillis())
}

/** Someone the book buys from on credit and pays: cement shop, thekedar, caterer. */
@Entity(
    tableName = "parties",
    foreignKeys = [ForeignKey(Book::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("projectId")],
)
data class Party(
    @PrimaryKey val id: String = newId(),
    @ColumnInfo(name = "projectId") val bookId: String,
    val name: String,
    val updatedAt: Long = System.currentTimeMillis(),
    /** WhatsApp number to send reminders to, as typed. Null when there is none. */
    val phone: String? = null,
)

enum class Kind {
    /** Cash in: money received or added to the book. */
    IN,

    /** Cash out: money spent or paid. Paid to a party, it lowers what you owe them. */
    OUT,

    /**
     * Udhaar: taken from a party without paying. No cash moves, so the balance is unchanged, but
     * you owe that party more. Always has a party.
     */
    CREDIT,

    /**
     * Udhaar the other way: goods or work given to a party who has not paid. No cash moves, but
     * they owe you. Always has a party.
     */
    LENT,

    /**
     * Moved between your own accounts: a card bill paid from the bank, cash taken out at an ATM.
     * Nothing is spent, so the balance and every total leave it out.
     */
    MOVE,
}

/** Every amount is one row. */
@Entity(
    tableName = "entries",
    foreignKeys =
        [
            ForeignKey(Book::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE),
            ForeignKey(Party::class, ["id"], ["partyId"], onDelete = ForeignKey.CASCADE),
        ],
    indices = [Index("projectId", "date"), Index("partyId")],
)
data class Entry(
    @PrimaryKey val id: String = newId(),
    @ColumnInfo(name = "projectId") val bookId: String,
    /** ISO yyyy-MM-dd: sorts as text and reads as-is in CSV. */
    val date: String,
    val kind: Kind,
    /** Who it was with. Required for udhaar, optional otherwise. */
    val partyId: String? = null,
    /** The category, like Milk or Cement. */
    val item: String = "",
    /** Unused. Kept so old rows need no table rebuild: version 3 folded day counts into [note]. */
    val qty: Double = 0.0,
    /** Unused, see [qty]. */
    val rate: Long = 0,
    /** Paise. Never negative: the kind says which way the money goes. */
    val amount: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** How money moved: Cash, UPI, Card or Bank. Null when not noted, and always for udhaar. */
    val mode: PayMode? = null,
    /** File name of a bill photo in filesDir/bills, or null. */
    val photo: String? = null,
    /**
     * "HH:mm" the money moved, when set by hand. Null means the time it was entered ([createdAt]).
     */
    val time: String? = null,
    /**
     * Which account or card the money moved through, like "HDFC Bank ··1234". Null when not noted.
     */
    val account: String? = null,
    /** Where a [Kind.MOVE] went. Null for every other kind. */
    val toAccount: String? = null,
    /** The [Repeat] that made this entry, or that it started. The repeat may be gone. */
    val repeatId: String? = null,
    /** The same on every part of one payment that was split. */
    val splitId: String? = null,
)

enum class Every(val label: String) {
    WEEK("Every week"),
    MONTH("Every month"),
    YEAR("Every year"),
}

/** An entry that comes back, like rent or salary: what to enter and when next. */
@Entity(
    tableName = "repeats",
    foreignKeys =
        [
            ForeignKey(Book::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE),
            ForeignKey(Party::class, ["id"], ["partyId"], onDelete = ForeignKey.CASCADE),
        ],
    indices = [Index("projectId"), Index("partyId")],
)
data class Repeat(
    @PrimaryKey val id: String = newId(),
    @ColumnInfo(name = "projectId") val bookId: String,
    val kind: Kind,
    val partyId: String?,
    val item: String,
    val amount: Long,
    val note: String,
    val mode: PayMode?,
    val account: String?,
    val toAccount: String?,
    val time: String?,
    val every: Every,
    /** ISO date it counts from. */
    val start: String,
    /** ISO date of the next entry to make. */
    val next: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * A payment read from a notification. Kept after its entry is edited or deleted, so the same
 * message is never logged twice and the entry can show the message it came from.
 */
@Entity(tableName = "captures", indices = [Index("entryId"), Index("at")])
data class Capture(
    /** Hash of the message and its time. */
    @PrimaryKey val id: String,
    val at: Long,
    /** The bank or app that sent it. */
    val source: String,
    val text: String,
    val kind: Kind,
    val amount: Long,
    val who: String,
    val account: String?,
    val ref: String?,
    /** The note written on the entry, to tell later whether it was edited by hand. */
    val note: String,
    val entryId: String,
    /** The SMS header, like VM-HDFCBK, which opens the chat. Null for an app's notification. */
    val sender: String? = null,
)

/** An account or card the user pays with, or the cash they carry. The same for every book. */
@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey val id: String = newId(),
    /** As entries carry it in [Entry.account]: "HDFC Bank ··1234". */
    val name: String,
    /** [PayMode.CARD] for a card, [PayMode.CASH] for the one called [CASH], else a bank's. */
    val mode: PayMode = PayMode.BANK,
    val createdAt: Long = System.currentTimeMillis(),
    /** Paise in it at [balanceAt], below zero for what a card has to pay. Null when never set. */
    val balance: Long? = null,
    val balanceAt: Long? = null,
    /** The book its payments are auto-logged to. Null for the default one. */
    val bookId: String? = null,
)

/**
 * The icon and colour picked for a category, in every book. One without a row here follows its
 * name.
 */
@Entity(tableName = "category_looks")
data class CategoryLook(
    /** The category's name in lower case. */
    @PrimaryKey val name: String,
    val icon: String,
    /** Index of the colour. */
    val tint: Int,
)

/** One line of a book's history: what was added, changed or deleted, and when. */
@Entity(
    tableName = "activity",
    foreignKeys = [ForeignKey(Book::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("projectId")],
)
data class Activity(
    @PrimaryKey val id: String = newId(),
    @ColumnInfo(name = "projectId") val bookId: String,
    val text: String,
    val at: Long = System.currentTimeMillis(),
)

enum class PayMode(val label: String) {
    CASH("Cash"),
    UPI("UPI"),
    CARD("Card"),
    BANK("Bank"),
}

/** How the app writes its own JSON: whole, and read back by older and newer versions alike. */
val AppJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
data class BookSettings(
    /** Categories, shown as quick picks. A new one is added here when an entry is saved. */
    val categories: List<String> = emptyList(),
    /** Paise. 0 means no budget. */
    val budget: Long = 0,
    /** Whether [budget] and [categoryBudgets] start again each month, or are for the whole book. */
    val budgetMonthly: Boolean = false,
    /** Category to its budget in paise. Part of [budget], not added to it. */
    val categoryBudgets: Map<String, Long> = emptyMap(),
    /** Entry field settings: which optional fields the entry form shows. */
    val showParty: Boolean = true,
    val showCategory: Boolean = true,
    val showMode: Boolean = true,
    /** Index of the book's colour. -1 means none picked. */
    val tint: Int = -1,
) {
    fun encode(): String = AppJson.encodeToString(serializer(), this)

    companion object {
        fun decode(s: String): BookSettings = AppJson.decodeFromString(serializer(), s)
    }
}
