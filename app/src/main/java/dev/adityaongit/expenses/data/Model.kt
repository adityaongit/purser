package dev.adityaongit.expenses.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

/** One expense book: a renovation, a wedding, a construction site. */
@Entity(tableName = "projects")
data class Project(
    @PrimaryKey val id: String = newId(),
    val name: String,
    /** [ProjectSettings] as JSON, so new settings need no table migration. */
    val settingsJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val settings: ProjectSettings get() = ProjectSettings.decode(settingsJson)
}

/** Someone the project buys from on credit and pays: cement shop, thekedar, caterer. */
@Entity(
    tableName = "parties",
    foreignKeys = [ForeignKey(Project::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("projectId")],
)
data class Party(
    @PrimaryKey val id: String = newId(),
    val projectId: String,
    val name: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

enum class Kind {
    /** Rate item counted for a day: 2 mistri at ₹1,000. amount = qty × rate. */
    WORK,

    /** Money spent: tea, rassi, catering. */
    EXPENSE,

    /**
     * Taken from a party on credit (material, work). Adds to what you owe them.
     * In your books the party's account is credited: you owe them more.
     */
    CREDIT,

    /**
     * Money paid to a party. Reduces what you owe them.
     * In your books the party's account is debited: you owe them less.
     */
    DEBIT,
}

/** Every amount is one row. A day is the WORK and EXPENSE rows with the same date. */
@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(Project::class, ["id"], ["projectId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Party::class, ["id"], ["partyId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("projectId", "date"), Index("partyId")],
)
data class Entry(
    @PrimaryKey val id: String = newId(),
    val projectId: String,
    /** ISO yyyy-MM-dd: sorts as text and reads as-is in CSV. */
    val date: String,
    val kind: Kind,
    /** Set for CREDIT and DEBIT only. */
    val partyId: String? = null,
    /** WORK: rate item name. EXPENSE: reason or category. */
    val item: String = "",
    /** WORK only. Half days are 0.5. */
    val qty: Double = 0.0,
    /** WORK only, in paise: the rate on that day, so changing a rate never rewrites past days. */
    val rate: Long = 0,
    /** Paise. Never negative: the kind says which way the money goes. */
    val amount: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

enum class Screen(val label: String) { Daily("Daily"), Expenses("Expenses"), Ledger("Ledger") }

@Serializable
data class RateItem(val name: String, val rate: Long)

@Serializable
data class ProjectSettings(
    /** Tabs shown, in this order. Never empty. */
    val screens: List<Screen> = listOf(Screen.Expenses),
    /** Things counted per day, with their current rate in paise. */
    val rateItems: List<RateItem> = emptyList(),
    /** Quick picks for expense reasons. */
    val categories: List<String> = emptyList(),
    /** Every day's total counts as a credit in this party's ledger (the thekedar who covers them). */
    val dailyPartyId: String? = null,
    /** What parties are called here: Vendor, Thekedar, Supplier. */
    val partyLabel: String = "Vendor",
) {
    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fun decode(s: String): ProjectSettings = json.decodeFromString(serializer(), s)
    }
}

/** A template is a starting value for [ProjectSettings]. A new project copies it and never refers to it again. */
val Templates: List<Pair<String, ProjectSettings>> = listOf(
    "Renovation / construction" to ProjectSettings(
        screens = listOf(Screen.Daily, Screen.Ledger),
        rateItems = listOf(RateItem("Mistri", 1000_00), RateItem("Majdoor", 600_00)),
        categories = listOf("Tea", "Rassi", "Brush", "Transport"),
    ),
    "Wedding" to ProjectSettings(
        screens = listOf(Screen.Expenses, Screen.Ledger),
        categories = listOf("Venue", "Catering", "Decor", "Clothes", "Jewellery", "Gifts", "Travel"),
    ),
    "Blank" to ProjectSettings(),
)
