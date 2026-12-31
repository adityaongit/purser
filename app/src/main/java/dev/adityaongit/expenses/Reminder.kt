package dev.adityaongit.expenses

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

// The daily reminder: one piece of work that waits for its time, notifies and asks for the next.

private const val WORK = "reminder"

/** From [now] to the next time the clock says [at], by the clock on the wall. */
fun untilNext(at: LocalTime, now: ZonedDateTime): Duration {
    val today = now.with(at)
    return Duration.between(now, if (today > now) today else now.plusDays(1).with(at))
}

/**
 * Sets the next reminder to the time in the settings, or stops them. With [keep] one that is
 * waiting already stays.
 */
fun App.scheduleReminder(keep: Boolean = false) =
    schedule(if (keep) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE)

private fun App.schedule(policy: ExistingWorkPolicy) {
    val work = WorkManager.getInstance(this)
    val at = prefs.remindAt ?: return run { work.cancelUniqueWork(WORK) }
    val wait = untilNext(LocalTime.parse(at), ZonedDateTime.now())
    val next = OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(wait).build()
    work.enqueueUniqueWork(WORK, policy, next)
}

class ReminderWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    private val app
        get() = applicationContext as App

    override suspend fun doWork(): Result {
        app.notifyReminder(app.store.entriesOn("${LocalDate.now()}"))
        // After this one, as replacing it would cancel what is running.
        app.schedule(ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}
