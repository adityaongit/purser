package dev.adityaongit.expenses.ui.settings

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Bell
import com.adamglin.phosphoricons.bold.BellRinging
import com.adamglin.phosphoricons.bold.BookOpen
import com.adamglin.phosphoricons.bold.ChatText
import com.adamglin.phosphoricons.bold.CreditCard
import com.adamglin.phosphoricons.bold.Lightning
import com.adamglin.phosphoricons.bold.Money
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.AccountsRoute
import dev.adityaongit.expenses.EntryRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.canNotify
import dev.adityaongit.expenses.data.Account
import dev.adityaongit.expenses.data.AutoLogAccess
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Capture
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.entry
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.ui.category.CategoryDisc
import dev.adityaongit.expenses.ui.category.guessCategory
import dev.adityaongit.expenses.ui.entry.sign
import dev.adityaongit.expenses.ui.home.BookSheet
import dev.adityaongit.expenses.ui.kit.Avatar
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.MoneyRow
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.ToggleRow
import dev.adityaongit.expenses.ui.kit.ago
import dev.adityaongit.expenses.ui.kit.bankLogo
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.shopLogo
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.theme.Money
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** How many of the payments read last are listed. */
private const val RECENT = 10

/** Turns reading payment messages on, picks the book they go to, and shows what was read. */
@Composable
fun AutoLogScreen(nav: NavController) {
    val app = LocalApp.current
    val prefs = app.prefs
    val books = watch(initial = emptyList()) { app.store.books() }
    // The bank, its app and the UPI app can each tell of one payment: list it once.
    val read =
        watch(initial = emptyList()) { app.store.captures(RECENT * 3) }
            .distinctBy { it.entryId }
            .take(RECENT)
    val access = rememberAccess()
    val accounts = watch(initial = emptyList()) { app.store.accounts() }
    var choosing by remember { mutableStateOf(false) }
    // The account whose own book is being chosen.
    var choosingFor by remember { mutableStateOf<Account?>(null) }
    val book = books.find { it.id == prefs.autoLogBook }
    val ask = access.rememberAsk { if (book == null) choosing = true }

    Screen("Auto-log", onBack = { nav.back() }) { pad ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(pad)) {
            item {
                LargeTitle("Auto-log payments")
                val missing =
                    when {
                        !prefs.autoLog -> "Turns payment messages from your bank into entries."
                        !access.any -> "One step left: let $APP_NAME read bank SMS."
                        book == null -> "One step left: choose the book to log to."
                        else -> null
                    }
                if (missing != null) Hint(missing, Modifier.padding(bottom = 12.dp))
            }
            item {
                PageRow {
                    ToggleRow(
                        PhosphorIcons.Bold.Lightning,
                        "Auto-log payments",
                        null,
                        prefs.autoLog,
                    ) { on ->
                        prefs.autoLog = on
                        if (on && !(access.sms && access.notify)) ask(SmsAndNotify)
                        else if (on && book == null) choosing = true
                    }
                }
                if (prefs.autoLog) AccessRows(access, ask)
            }
            if (prefs.autoLog) item { AccessHelp(access) }
            if (prefs.autoLog)
                item {
                    Destinations(books, book, accounts, nav, { choosing = true }) {
                        choosingFor = it
                    }
                }
            if (read.isNotEmpty()) item { GroupHeader("Recently read") }
            items(read, key = { it.id }) { CaptureRow(it, nav) }
        }
    }

    if (choosing)
        BookSheet("Log payments to", books, { choosing = false }, book, canAdd = true) {
            prefs.autoLogBook = it.id
            choosing = false
        }
    choosingFor?.let { account ->
        fun choose(own: Book?) {
            app.write { save(account.copy(bookId = own?.id)) }
            choosingFor = null
        }
        BookSheet(
            "Log ${account.name.shortAccount()} to",
            books,
            { choosingFor = null },
            books.find { it.id == account.bookId },
            canAdd = true,
            onDefault = { choose(null) },
        ) {
            choose(it)
        }
    }
}

private val SmsAndNotify =
    listOfNotNull(
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.POST_NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= 33 },
    )

/** What Android lets the app do for auto-log, as last looked at. */
private class Access(private val context: Context, private val activity: Activity?) {
    var sms by mutableStateOf(false)
    var apps by mutableStateOf(false)
    var notify by mutableStateOf(false)
    /** Android won't ask about SMS again, so only its settings can allow it. */
    var smsBlocked by mutableStateOf(false)

    val any: Boolean
        get() = sms || apps

    init {
        look()
    }

    fun look() {
        sms = AutoLogAccess.sms(context)
        apps = AutoLogAccess.notifications(context)
        notify = context.canNotify()
    }

    /** Refused before, or held back by Android: asking again would show nothing. */
    fun refused(permission: String) =
        activity?.shouldShowRequestPermissionRationale(permission) == false

    /** Asks for permissions. [onSms] runs when the one for SMS was answered. */
    @Composable
    fun rememberAsk(onSms: () -> Unit): (List<String>) -> Unit {
        val launcher =
            rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { answers ->
                look()
                val allowed =
                    answers[Manifest.permission.RECEIVE_SMS]
                        ?: return@rememberLauncherForActivityResult
                smsBlocked = !allowed && refused(Manifest.permission.RECEIVE_SMS)
                onSms()
            }
        return { launcher.launch(it.toTypedArray()) }
    }
}

@Composable
private fun rememberAccess(): Access {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val access = remember { Access(context, activity) }
    // Access is given on Android's own pages, so look again on the way back.
    LifecycleResumeEffect(Unit) {
        access.look()
        onPauseOrDispose {}
    }
    return access
}

/** Opens one of Android's settings pages. */
@Composable
private fun rememberOpen(): (Intent) -> Unit {
    val context = LocalContext.current
    val notifier = LocalNotifier.current
    return { page ->
        runCatching { context.startActivity(page) }
            .onFailure { notifier.show("Open notification access in your phone's settings") }
    }
}

/** What auto-log needs, one row each. */
@Composable
private fun AccessRows(access: Access, ask: (List<String>) -> Unit) {
    val context = LocalContext.current
    val open = rememberOpen()

    @Composable
    fun Need(icon: ImageVector, title: String, value: String, onClick: () -> Unit) =
        PageRow(onClick = onClick) { SettingRow(icon, title, value = value, arrow = true) }

    Need(PhosphorIcons.Bold.ChatText, "Bank SMS", if (access.sms) "Allowed" else "Allow") {
        if (access.sms || access.smsBlocked) open(AutoLogAccess.appInfo(context))
        else ask(SmsAndNotify)
    }
    Need(
        PhosphorIcons.Bold.Bell,
        "UPI and bank apps",
        if (access.apps) "Allowed" else "Optional",
    ) {
        open(AutoLogAccess.notificationSettings(context))
    }
    Need(
        PhosphorIcons.Bold.BellRinging,
        "Tell me about each one",
        if (access.notify) "Allowed" else "Allow",
    ) {
        if (access.notify || access.refused(Manifest.permission.POST_NOTIFICATIONS))
            open(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        else ask(listOf(Manifest.permission.POST_NOTIFICATIONS))
    }
}

/**
 * The book payments go to, and the accounts that have one of their own: with a bank account for the
 * shop and one for home, each fills its own business.
 */
@Composable
private fun Destinations(
    books: List<Book>,
    usual: Book?,
    accounts: List<Account>,
    nav: NavController,
    onChoose: () -> Unit,
    onChooseFor: (Account) -> Unit,
) {
    val app = LocalApp.current
    val businesses = watch(initial = emptyList()) { app.store.businesses() }
    fun place(book: Book): String {
        val business = businesses.find { it.id == book.businessId }
        return if (businesses.size > 1 && business != null) "${business.name} · ${book.name}"
        else book.name
    }

    GroupHeader("Log to")
    PageRow(onClick = onChoose) {
        SettingRow(
            PhosphorIcons.Bold.BookOpen,
            "Default",
            usual?.let(::place),
            value = if (usual == null) "Choose" else null,
            arrow = true,
        )
    }
    accounts.forEach { account ->
        val own = books.find { it.id == account.bookId }
        PageRow(onClick = { onChooseFor(account) }) {
            SettingRow(
                PhosphorIcons.Bold.CreditCard,
                account.name.shortAccount(),
                own?.let(::place),
                value = if (own == null) "Default" else null,
                arrow = true,
                logo = bankLogo(account.name),
            )
        }
    }
    // Without a saved account there is nothing to tell one business's payments by.
    if (accounts.isEmpty() && businesses.size > 1)
        PageRow(onClick = { nav.navigate(AccountsRoute) }) {
            SettingRow(
                PhosphorIcons.Bold.CreditCard,
                "Choose by account",
                value = "Add account",
                arrow = true,
            )
        }
}

/** The ways past what newer Androids put in between. */
@Composable
private fun AccessHelp(access: Access) {
    val context = LocalContext.current
    val open = rememberOpen()
    // Android 13 and later grey the switch out for apps that did not come from a store.
    if (!access.sms && Build.VERSION.SDK_INT >= 33 && (access.smsBlocked || !access.apps))
        HelpCard(
            "Android will not let you allow it?",
            "In app info, tap ⋮ at the top and choose Allow restricted settings. " +
                "Then allow SMS under Permissions.",
            "Open app info",
        ) {
            open(AutoLogAccess.appInfo(context))
        }
    // Android 15 and later hide a message from other apps when its numbers look like a code, and
    // bank messages often do.
    if (!access.sms && Build.VERSION.SDK_INT >= 35 && access.apps)
        HelpCard(
            "Some payments missing?",
            "Android hides some bank messages from other apps. Allow Bank SMS above, or turn off " +
                "Enhanced notifications at the end of its Notifications page.",
            "Open notification settings",
        ) {
            open(Intent("android.settings.NOTIFICATION_SETTINGS"))
        }
}

@Composable
private fun HelpCard(title: String, text: String, action: String, onClick: () -> Unit) {
    PlainCard(Modifier.padding(top = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Hint(text, Modifier.padding(top = 4.dp))
            TextButton(
                onClick,
                Modifier.padding(top = 4.dp),
                contentPadding = PaddingValues(0.dp),
            ) {
                Text(action)
            }
        }
    }
}

/** A message that was read, opening the entry it made. */
@Composable
private fun CaptureRow(c: Capture, nav: NavController) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val scope = rememberCoroutineScope()
    PageRow(
        onClick = {
            scope.launch {
                val entry = app.store.entry(c.entryId).first()
                if (entry != null) nav.navigate(EntryRoute(entry.bookId, entry.id))
                else notifier.show("That entry was deleted")
            }
        }
    ) {
        MoneyRow(
            c.who.ifBlank { c.kind.label },
            "${c.account?.shortAccount() ?: c.source} · ${ago(c.at)}",
            c.kind.sign + money(c.amount),
            if (c.kind == Kind.IN) Money.paid else MaterialTheme.colorScheme.onSurface,
            leading = {
                val logo = shopLogo(c.who)
                val category = guessCategory(c.who, c.kind)
                // A name that says nothing about a category is a person: show their letter.
                if (logo == null && category == null && c.who.isNotBlank()) Avatar(c.who)
                else CategoryDisc(category ?: c.who, logo = logo)
            },
        )
    }
}
