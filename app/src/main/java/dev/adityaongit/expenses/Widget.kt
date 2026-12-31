package dev.adityaongit.expenses

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.snapshotFlow
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.ui.kit.shortMonthLabel
import dev.adityaongit.expenses.ui.kit.thisMonth
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce

// The home-screen widget: the balance, this month's spending and a button to add an entry. The
// launcher draws it from what is sent here, so it is sent again whenever the numbers change.

private const val HIDDEN = "₹ ••••"

class Widget : AppWidgetProvider() {
    /** Also every few hours, as a new month starts without anything being entered. */
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as App
        val pending = goAsync()
        app.write {
            try {
                app.updateWidget()
            } finally {
                pending.finish()
            }
        }
    }
}

private fun App.widget() = ComponentName(this, Widget::class.java)

/** Sends the numbers to the launcher. With the app lock on it gets none, as anyone can see it. */
private suspend fun App.updateWidget() {
    val manager = AppWidgetManager.getInstance(this)
    if (manager.getAppWidgetIds(widget()).isEmpty()) return
    val month = thisMonth()
    val sums = store.totals(prefs.business, month)
    val spent = "${money(sums.spent)} spent in ${shortMonthLabel(month)}"
    val open = Intent(this, MainActivity::class.java)
    val views =
        RemoteViews(packageName, R.layout.widget).apply {
            setTextViewText(R.id.balance, if (prefs.lock) HIDDEN else money(sums.balance))
            setTextViewText(R.id.spent, if (prefs.lock) "App lock is on" else spent)
            setOnClickPendingIntent(R.id.widget, opening(open, R.id.widget))
            setOnClickPendingIntent(R.id.add, opening(Intent(open).setAction(ADD_ENTRY), R.id.add))
        }
    manager.updateAppWidget(widget(), views)
}

/** Updates the widget after every change to the books or to a setting it goes by. */
@OptIn(FlowPreview::class)
suspend fun App.keepWidgetFresh() =
    combine(
            db.invalidationTracker.createFlow("entries", "projects"),
            snapshotFlow { prefs.lock to prefs.business },
        ) { _, _ ->
        }
        .debounce(500)
        .collect { updateWidget() }

/** Asks the launcher to put the widget on the home screen. False when it can't. */
fun Context.askForWidget(): Boolean {
    val manager = AppWidgetManager.getInstance(this)
    val widget = ComponentName(this, Widget::class.java)
    return manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(widget, null, null)
}
