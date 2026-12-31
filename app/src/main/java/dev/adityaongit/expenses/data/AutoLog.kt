package dev.adityaongit.expenses.data

import android.Manifest
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat.MessagingStyle
import androidx.core.app.NotificationManagerCompat
import androidx.room.withTransaction
import dev.adityaongit.expenses.App
import dev.adityaongit.expenses.notifyLogged
import java.security.MessageDigest
import java.time.LocalDate
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Auto-log: turns bank SMS and payment notifications into entries, on this phone only.
//
// Only SMS and the apps below are looked at, an SMS counts only from a bank's sender ID, and
// anything that is not a finished payment is dropped at once: not saved, not written to a log. This
// file makes no network calls.

private val SmsApps =
    setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.truecaller",
        "com.microsoft.android.smsorganizer",
    )

private val UpiApps =
    mapOf(
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.phonepe.app" to "PhonePe",
        "net.one97.paytm" to "Paytm",
        "in.org.npci.upiapp" to "BHIM",
        "in.amazon.mShop.android.shopping" to "Amazon Pay",
        "com.dreamplug.androidapp" to "CRED",
        "money.super.payments" to "super.money",
        "com.naviapp" to "Navi",
        "com.popclub.android" to "POP",
        "com.freecharge.android" to "Freecharge",
        "indwin.c3.shareapp" to "slice",
        "money.jupiter" to "Jupiter",
        "com.sbi.upi" to "BHIM SBI Pay",
    )

// Labelled as apps, so a bank's app and its SMS count as two senders of one payment.
private val BankApps =
    mapOf(
        "com.hdfcbank.android.now" to "HDFC Bank app",
        "com.csam.icici.bank.imobile" to "ICICI Bank app",
        "com.sbi.lotusintouch" to "SBI app",
        "com.axis.mobile" to "Axis Bank app",
        "com.msf.kbank.mobile" to "Kotak app",
        "com.kotak811mobilebankingapp.instantsavingsupiscanandpayrecharge" to "Kotak app",
        "com.idfcfirstbank.optimus" to "IDFC FIRST app",
        "com.indusind.indie" to "IndusInd app",
        "com.fedmobile" to "Federal Bank app",
        "com.ausmallfinancebank.amb" to "AU Bank app",
        "com.Version1" to "PNB app",
        "com.canarabank.mobility" to "Canara Bank app",
        "com.infrasoft.uboi" to "Union Bank app",
        "com.ge.capital.konysbiapp" to "SBI Card app",
    )

private const val DAY = 86_400_000L

/** The most of a message that is read. A bank's is a tenth of this. */
private const val MAX_TEXT = 2_000

/** What the user has allowed in Android's settings, and the ways there. */
object AutoLogAccess {
    /** New SMS come straight from Android, whole and at once. */
    fun sms(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun notifications(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun any(context: Context): Boolean = sms(context) || notifications(context)

    /** Android's page for giving notification access, straight to this app where it can. */
    fun notificationSettings(context: Context): Intent =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R)
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        else
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(context, PaymentListener::class.java).flattenToString(),
                )

    /**
     * The app's info page, where Android 13 and later hide "Allow restricted settings" for apps not
     * from a store.
     */
    fun appInfo(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )
}

/** One message about a payment, from a bank or an app. */
private class Message(
    /** The SMS header or the notification's title. */
    val sender: String,
    text: String,
    val at: Long,
    /** The bank or app, as the user knows it. */
    val source: String,
    val upiApp: Boolean = false,
    /** Came as an SMS, not as some app's notification. */
    val sms: Boolean = false,
) {
    val text = text.take(MAX_TEXT)

    /** The same for the same message, however often Android hands it over. */
    val id: String
        get() =
            MessageDigest.getInstance("SHA-256")
                .digest("$at|$text".toByteArray())
                .take(16)
                .joinToString("") { "%02x".format(it) }

    fun capture(pay: Payment, note: String, entryId: String) =
        Capture(
            id = id,
            at = at,
            source = source,
            text = text,
            kind = pay.kind,
            amount = pay.amount,
            who = pay.who,
            account = pay.account,
            ref = pay.ref,
            note = note,
            entryId = entryId,
            sender = sender.trim().takeIf { sms && isHeader(it) },
        )
}

/** [guess] names a category for a shop never seen before. */
class AutoLog(private val app: App, private val guess: (who: String, kind: Kind) -> String?) {
    private val store = app.store

    /** One at a time: the bank's SMS and the UPI app often arrive together. */
    private val lock = Mutex()

    /** Logs an SMS if a bank sent it and it reports a payment. */
    suspend fun sms(sender: String, text: String, at: Long) {
        if (app.prefs.autoLog && isBankSender(sender))
            log(Message(sender, text, at, bankName(sender) ?: sender, sms = true))
    }

    /** Logs any payment in [sbn]. Cheap and silent for everything else. */
    suspend fun notification(sbn: StatusBarNotification) {
        val summary = sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
        if (!app.prefs.autoLog || summary) return
        val from = sbn.packageName
        val name = UpiApps[from] ?: BankApps[from]
        if (name == null && !isSmsApp(from)) return
        // Another app made what is inside, and reading a broken one throws.
        val texts = runCatching { texts(sbn, chats = name == null) }.getOrNull() ?: return
        if (name != null)
            texts.forEach { (title, text, at) ->
                val whole = listOf(title, text).filter { it.isNotBlank() }.joinToString(". ")
                log(Message(title, whole, at, name, upiApp = from in UpiApps))
            }
        else
            texts
                .filter { (sender) -> isBankSender(sender) }
                .forEach { (sender, text, at) ->
                    log(Message(sender, text, at, bankName(sender) ?: sender, sms = true))
                }
    }

    private fun isSmsApp(from: String): Boolean {
        val debuggable = app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return from in SmsApps ||
            from == Telephony.Sms.getDefaultSmsPackage(app) ||
            // `adb shell cmd notification post` stands in for the SMS app in a debug build.
            debuggable && from == "com.android.shell"
    }

    /**
     * Title, text and time of each message in a notification. Only an SMS app's [chats] count: in a
     * UPI app's, anyone can write that they have paid.
     */
    private fun texts(
        sbn: StatusBarNotification,
        chats: Boolean,
    ): List<Triple<String, String, Long>> {
        val n = sbn.notification
        fun extra(key: String) = n.extras.getCharSequence(key)
        val title = extra(Notification.EXTRA_TITLE) ?: ""
        // An SMS app lists every unread message of a chat, each with its own time.
        val chat = MessagingStyle.extractMessagingStyleFromNotification(n)
        if (chat != null) {
            if (!chats || chat.isGroupConversation) return emptyList()
            return chat.messages.map { m ->
                val sender = m.person?.name ?: chat.conversationTitle ?: title
                Triple("$sender", "${m.text ?: ""}", m.timestamp)
            }
        }
        val text = extra(Notification.EXTRA_BIG_TEXT) ?: extra(Notification.EXTRA_TEXT) ?: ""
        return listOf(Triple("$title", "$text", n.`when`.takeIf { it > 0 } ?: sbn.postTime))
    }

    private suspend fun log(m: Message) {
        // An app can put any time on its notification, and a date in the year 90000 breaks charts.
        if (m.at > System.currentTimeMillis() + DAY) return
        val read =
            parsePayment(if (m.upiApp) m.source else m.sender, m.text, m.at, m.upiApp) ?: return
        lock
            .withLock {
                val book = chosenBook() ?: return
                app.db.withTransaction { save(m, read, book) }
            }
            ?.let { tell(it) }
    }

    /**
     * The book to log to. The one chosen may be deleted, or not be in a backup that was restored;
     * then it is the first book, as a payment is never dropped for that.
     */
    private suspend fun chosenBook(): Book? {
        val books = store.books().first()
        return books.find { it.id == app.prefs.autoLogBook }
            ?: books.firstOrNull()?.also { app.prefs.autoLogBook = it.id }
    }

    /** Saves a payment. Returns its entry when that is new, null when it was known already. */
    private suspend fun save(m: Message, read: Payment, chosen: Book): Entry? {
        if (store.seen(m.id) > 0) return null
        val pay = underSavedNames(read)
        val close = store.capturesNear(pay.amount, pay.kind, m.at - DAY, m.at + DAY)
        // The SMS itself and the SMS app's notification of it: the same words, moments apart.
        val twin = close.any {
            it.text.trim() == m.text.trim() && abs(it.at - m.at) <= SAME_PAYMENT_WINDOW
        }
        if (m.sms && twin) return null

        val first = close.find { samePayment(it, pay, m.source, m.at) }
        val repeated = if (first == null) store.repeatedEntry(pay) else null
        val added = if (first == null && repeated == null) add(m, pay, chosen) else null
        if (first != null) addDetails(first, m, pay)
        if (repeated != null) confirm(repeated, m, pay)
        // Last, so that this payment is part of the balance and not one after it.
        correctBalance(m, pay)
        return added
    }

    /**
     * Sets a saved account to the balance its bank gives. A message that comes late is passed over,
     * as others may have changed the balance since.
     */
    private suspend fun correctBalance(m: Message, pay: Payment) {
        val now = System.currentTimeMillis()
        if (!m.sms || pay.balance == null || now - m.at > SAME_PAYMENT_WINDOW) return
        val account = store.accounts().first().find { it.name == pay.account } ?: return
        if (account.mode == PayMode.BANK)
            store.save(account.copy(balance = pay.balance, balanceAt = now))
    }

    /** An account the user saved goes under the name they gave it. */
    private suspend fun underSavedNames(pay: Payment): Payment {
        val saved = store.accounts().first()
        val names = saved.map { it.name }
        // With no name to go by, the only card saved is the one whose bill was paid.
        val onlyCard = saved.singleOrNull { it.mode == PayMode.CARD }?.name
        return pay.copy(
            account = savedAccount(pay.account, names) ?: pay.account,
            to = pay.to?.let { savedAccount(it, names) ?: onlyCard ?: it },
        )
    }

    /** The payment [first] told of, from a second sender: fills in what the first did not know. */
    private suspend fun addDetails(first: Capture, m: Message, pay: Payment) {
        val upiId = first.note.substringAfter("UPI ID ", "").ifEmpty { null }
        val both =
            pay.copy(
                who = first.who.ifEmpty { pay.who },
                account = betterAccount(first.account, pay.account),
                ref = first.ref?.takeIf(::isUpiRef) ?: pay.ref ?: first.ref,
                upiId = pay.upiId ?: upiId,
            )
        val note = both.narration()
        store.save(first.copy(who = both.who, account = both.account, ref = both.ref, note = note))
        store.save(m.capture(both, note, first.entryId))
        val entry = store.entry(first.entryId).first() ?: return
        // A note edited by hand is left alone.
        val newNote = if (entry.note == first.note) note else entry.note
        update(entry.copy(account = betterAccount(entry.account, both.account), note = newNote))
    }

    /** What a repeat has added already, and this message now confirms. */
    private suspend fun confirm(repeated: Entry, m: Message, pay: Payment) {
        val note = pay.narration()
        update(
            repeated.copy(
                account = betterAccount(repeated.account, pay.account),
                mode = repeated.mode ?: pay.mode,
                note = repeated.note.ifBlank { note },
            )
        )
        store.save(m.capture(pay, note, repeated.id))
    }

    private suspend fun add(m: Message, pay: Payment, chosen: Book): Entry {
        val parties = store.allParties().first()
        val books = store.books().first()
        val account = store.accounts().first().find { it.name == pay.account }
        val own = books.find { it.id == account?.bookId }
        val book = bookFor(pay.who, parties, books, own, usual = chosen)
        // Paying someone who is a party of the book settles what you owe them.
        val party = parties.find {
            it.bookId == book.id && it.name.equals(pay.who, ignoreCase = true)
        }
        val category =
            if (party != null || pay.kind == Kind.MOVE || pay.who.isEmpty()) ""
            else store.lastCategory(pay.who, pay.kind) ?: guess(pay.who, pay.kind).orEmpty()
        val note = pay.narration()
        val entry =
            Entry(
                bookId = book.id,
                date = pay.date,
                time = pay.time,
                kind = pay.kind,
                partyId = party?.id,
                item = category,
                amount = pay.amount,
                note = note,
                mode = pay.mode,
                account = pay.account,
                toAccount = pay.to,
            )
        store.save(listOf(entry))
        store.save(m.capture(pay, note, entry.id))
        store.addCategories(book, listOf(category))
        val what = "Auto-logged ${pay.kind.label} ${money(pay.amount)} from ${m.source}"
        store.log(Activity(bookId = book.id, text = what))
        return entry
    }

    private suspend fun update(entry: Entry) =
        store.save(listOf(entry.copy(updatedAt = System.currentTimeMillis())))

    /** Tells the user about a new [entry]. */
    private suspend fun tell(entry: Entry) {
        val book = store.book(entry.bookId).first() ?: return
        val who = store.capturesOf(entry.id).first().firstOrNull()?.who.orEmpty()
        val sum = summary(store.entries(book.id).first(), book.settings)
        val over = if (entry.kind == Kind.OUT && sum.budget > 0) -sum.left else 0
        app.notifyLogged(entry, who, book, over)
    }
}

/** The entry a repeat has made for [pay], a few days early or late. */
private suspend fun Store.repeatedEntry(pay: Payment): Entry? {
    val day = LocalDate.parse(pay.date)
    val from = day.minusDays(REPEAT_SLACK)
    val to = day.plusDays(REPEAT_SLACK)
    return repeatedEntry(pay.kind, pay.amount, "$from", "$to")
}

/** The one that names the account number, else whichever is known. */
private fun betterAccount(a: String?, b: String?): String? =
    listOfNotNull(a, b).let { known -> known.find { "··" in it } ?: known.firstOrNull() }

/**
 * Android calls this with each new SMS once the user has allowed it. Older messages are never read.
 */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        // A long SMS comes in parts.
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)?.filterNotNull().orEmpty()
        val sender = parts.firstOrNull()?.displayOriginatingAddress ?: return
        val text = parts.joinToString("") { it.displayMessageBody.orEmpty() }
        val app = context.applicationContext as App
        val pending = goAsync()
        app.write {
            try {
                app.autoLog.sms(sender, text, parts[0].timestampMillis)
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Android calls this with each notification once the user has given access; it only hands them on.
 */
class PaymentListener : NotificationListenerService() {
    private val app
        get() = application as App

    /** Also catches payments that came while the listener was off and are still in the shade. */
    override fun onListenerConnected() {
        runCatching { activeNotifications }.getOrNull()?.forEach(::onNotificationPosted)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        app.write { app.autoLog.notification(sbn) }
    }

    override fun onListenerDisconnected() {
        // Some phones drop the listener to save battery; ask to be bound again.
        requestRebind(ComponentName(this, PaymentListener::class.java))
    }
}
