package dev.adityaongit.expenses

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.money

/** Asks for a new entry, of the kind that [ADD_KIND] names. */
const val ADD_ENTRY = "dev.adityaongit.expenses.ADD"

const val ADD_KIND = "kind"

/** Asks to look through every entry. */
const val SEARCH = "dev.adityaongit.expenses.SEARCH"

const val OPEN_BOOK = "book"

const val OPEN_ENTRY = "entry"

private const val LOGGED = "logged"
private const val REMINDER = "reminder"

/** One of its own, so a new reminder takes the place of yesterday's. */
private const val REMINDER_ID = 1

/** Whether Android lets the app notify. Before version 13 it always does. */
fun Context.canNotify(): Boolean =
    Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

/**
 * Says a payment was logged, so a wrong category is fixed while it is fresh. Quiet: the bank's own
 * message made the sound.
 */
fun Context.notifyLogged(e: Entry, who: String, book: Book, over: Long) {
    if (!canNotify()) return
    val title =
        when (e.kind) {
            Kind.IN -> money(e.amount) + (if (who.isEmpty()) " received" else " from $who")
            Kind.MOVE -> money(e.amount) + " card bill paid"
            else -> money(e.amount) + (if (who.isEmpty()) " spent" else " to $who")
        }
    val open =
        Intent(this, MainActivity::class.java)
            .putExtra(OPEN_BOOK, book.id)
            .putExtra(OPEN_ENTRY, e.id)
    val text =
        listOfNotNull(
                "Added to ${book.name}",
                e.item.ifBlank { null },
                if (over > 0) "${money(over)} over budget" else null,
            )
            .joinToString(" · ")
    val channel = NotificationChannel(LOGGED, "Payments logged", NotificationManager.IMPORTANCE_LOW)
    show(channel, e.id.hashCode(), title, text, open)
}

/** The daily reminder to add entries: [entered] is how many there are today. A tap adds one. */
fun Context.notifyReminder(entered: Int) {
    if (!canNotify()) return
    show(
        NotificationChannel(REMINDER, "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT),
        REMINDER_ID,
        "What did you spend today?",
        if (entered == 0) "Nothing added yet"
        else "${entriesLabel(entered)} so far. Anything else?",
        Intent(this, MainActivity::class.java).setAction(ADD_ENTRY),
    )
}

private fun Context.show(
    channel: NotificationChannel,
    id: Int,
    title: String,
    text: String,
    open: Intent,
) {
    val manager = getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(channel)
    manager.notify(
        id,
        NotificationCompat.Builder(this, channel.id)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(getColor(R.color.brand))
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(opening(open, id))
            .setAutoCancel(true)
            .build(),
    )
}

/** Opens the app with [intent] from a notification or the widget. [code] tells them apart. */
fun Context.opening(intent: Intent, code: Int): PendingIntent =
    PendingIntent.getActivity(
        this,
        code,
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        ),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
