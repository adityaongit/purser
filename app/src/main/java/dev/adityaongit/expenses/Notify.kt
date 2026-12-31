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
import dev.adityaongit.expenses.data.money

const val ADD_ENTRY = "dev.adityaongit.expenses.ADD"

const val OPEN_BOOK = "book"

const val OPEN_ENTRY = "entry"

private const val CHANNEL = "logged"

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
    val manager = getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(CHANNEL, "Payments logged", NotificationManager.IMPORTANCE_LOW)
    )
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
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
    val code = e.id.hashCode()
    manager.notify(
        code,
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(getColor(R.color.brand))
            .setContentTitle(title)
            .setContentText(
                listOfNotNull(
                        "Added to ${book.name}",
                        e.item.ifBlank { null },
                        if (over > 0) "${money(over)} over budget" else null,
                    )
                    .joinToString(" · ")
            )
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    code,
                    open,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            )
            .setAutoCancel(true)
            .build(),
    )
}
