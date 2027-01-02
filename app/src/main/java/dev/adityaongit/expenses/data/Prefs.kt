package dev.adityaongit.expenses.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.edit
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

enum class ThemeMode {
    System,
    Light,
    Dark,
}

/** How home lists the books. */
enum class BookSort(val label: String) {
    Updated("Last updated"),
    Name("Name"),
    High("Highest balance"),
    Low("Lowest balance"),
    Created("Newest"),
}

/**
 * Every setting of the app. Setting one saves it at once, and each is Compose state, so a screen
 * that shows one follows it.
 */
class Prefs(context: Context) {
    private val file = context.getSharedPreferences("app", Context.MODE_PRIVATE)

    var theme by choice("theme", ThemeMode.System)
    /** Pure black dark theme, for AMOLED screens. */
    var pureBlack by flag("black")
    var wallpaperColours by flag("wallpaper")
    /** The app asks for the phone's own lock when it opens. */
    var lock by flag("lock")

    /** The business whose books are listed. */
    var business by text("business", FIRST_BUSINESS)
    var bookSort by choice("bookSort", BookSort.Updated)
    var reopenLast by flag("reopen", true)
    /** The book that was open last, for [reopenLast]. */
    var lastBook by textOrNull("lastProject")

    /** Auto-log is on. */
    var autoLog by flag("auto.on")
    /** The book payments are logged to. */
    var autoLogBook by textOrNull("auto.book")
    /** Home's offer to turn auto-log on was closed. */
    var autoLogOfferClosed by flag("auto.hidden")

    /** "21:00", when to remind to add the day's entries. Null for never. */
    var remindAt by textOrNull("remind")

    var updateCheckedAt by long("update.checked")
    /** The newest version the user has been told of. */
    var updateOffered by textOrNull("update.offered")

    var driveOn by flag("drive.on")
    var driveAccount by textOrNull("drive.account")
    /** Days between backups, 0 for off. */
    var driveDays by number("drive.days", 7)
    var driveWifiOnly by flag("drive.wifi")
    var driveCsv by flag("drive.csv", true)
    /** Backups go over the same file, instead of a new one each time. */
    var driveReplace by flag("drive.replace", true)
    var driveError by textOrNull("drive.error")
    var driveLast by long("drive.last")
    var driveLastSize by long("drive.lastSize")
    /** Drive's ids of the folder and of the files that are replaced. */
    var driveFolder by textOrNull("drive.folder")
    var driveZip by textOrNull("drive.backup")
    var driveBooks by textOrNull("drive.books")

    /** Forgets the Drive connection. Choices like how often stay for next time. */
    fun forgetDrive() {
        driveOn = false
        driveAccount = null
        driveError = null
        driveLast = 0
        driveFolder = null
        driveZip = null
        driveBooks = null
    }

    /** Waits until everything is on disk, for when the process is about to end. */
    fun flush() = file.edit(commit = true) {}

    private fun flag(key: String, default: Boolean = false) =
        Saved(file.getBoolean(key, default)) { putBoolean(key, it) }

    private fun number(key: String, default: Int = 0) =
        Saved(file.getInt(key, default)) { putInt(key, it) }

    private fun long(key: String) = Saved(file.getLong(key, 0)) { putLong(key, it) }

    private fun text(key: String, default: String) =
        Saved(file.getString(key, null) ?: default) { putString(key, it) }

    private fun textOrNull(key: String) = Saved(file.getString(key, null)) { putString(key, it) }

    private inline fun <reified E : Enum<E>> choice(key: String, default: E): Saved<E> {
        val name = file.getString(key, null)
        return Saved(enumValues<E>().find { it.name == name } ?: default) {
            putString(key, it.name)
        }
    }

    private inner class Saved<T>(
        start: T,
        private val put: SharedPreferences.Editor.(T) -> Unit,
    ) : ReadWriteProperty<Prefs, T> {
        private val state = mutableStateOf(start)

        override fun getValue(thisRef: Prefs, property: KProperty<*>): T = state.value

        override fun setValue(thisRef: Prefs, property: KProperty<*>, value: T) {
            state.value = value
            file.edit { put(value) }
        }
    }
}
