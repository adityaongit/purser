package dev.adityaongit.expenses

import android.app.Application
import android.os.Handler
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import dev.adityaongit.expenses.data.Activity
import dev.adityaongit.expenses.data.AppDatabase
import dev.adityaongit.expenses.data.AutoLog
import dev.adityaongit.expenses.data.Bills
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Prefs
import dev.adityaongit.expenses.data.Store
import dev.adityaongit.expenses.data.applyStagedBackup
import dev.adityaongit.expenses.ui.category.categoryLooks
import dev.adityaongit.expenses.ui.category.guessCategory
import java.time.LocalDate
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The app's name in its own text. Change it here and in strings.xml. */
const val APP_NAME = "Purser"

/** What can be asked of the home page from outside the app. */
sealed interface Asked {
    data class Add(val kind: Kind) : Asked

    data object Search : Asked
}

/** Holds what lives as long as the app does. Screens reach it through [LocalApp]. */
class App : Application() {
    lateinit var prefs: Prefs
        private set

    val db by lazy { AppDatabase.open(this) }
    val store by lazy { db.store() }
    val autoLog by lazy { AutoLog(this, ::guessCategory) }
    val lock by lazy { Lock(this) }

    /** What a shortcut or the widget asked for; the home page takes it from here. */
    var asked by mutableStateOf<Asked?>(null)

    /** Writes run here, so closing a sheet or leaving a screen never cancels a save. */
    private val scope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> failed(e) }
        )

    /** One write that fails says so, instead of closing the app, maybe on every start. */
    private fun failed(e: Throwable) {
        Log.e(APP_NAME, "A write failed", e)
        Handler(mainLooper).post {
            Toast.makeText(this, "Could not save. ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Both hold Compose state, and a reader on another thread fails on state made after it
        // began. So they are made here, before any of the work below starts.
        prefs = Prefs(this)
        categoryLooks = emptyMap()
        // A backup the user chose to import is swapped in here, before the database opens.
        applyStagedBackup(this)
        write { looks().collect { l -> categoryLooks = l.associateBy { it.name } } }
        write { keepWidgetFresh() }
        // Android may have brought the settings to a new phone, but not the alarm.
        scheduleReminder(keep = true)
        // Bill photos picked for a form that was never saved, or left by a deleted entry.
        write { Bills.cleanup(this@App, inUse = photos().toSet()) }
    }

    fun write(block: suspend Store.() -> Unit) {
        scope.launch { store.block() }
    }

    /**
     * Adds what repeats and is due. Runs when the app opens: until then nobody looks at the
     * entries.
     */
    fun runRepeats() = write { runRepeats(LocalDate.now()) }

    /** Adds a line to the book's activity. */
    fun log(bookId: String, text: String) = write { log(Activity(bookId = bookId, text = text)) }
}

val LocalApp = staticCompositionLocalOf<App> { error("App not provided") }
