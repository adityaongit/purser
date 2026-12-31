package dev.adityaongit.expenses.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CreditCard
import com.adamglin.phosphoricons.bold.PencilSimple
import dev.adityaongit.expenses.AccountRoute
import dev.adityaongit.expenses.EntryRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.Account
import dev.adityaongit.expenses.data.CASH
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.balanceNow
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.names
import dev.adityaongit.expenses.data.pocket
import dev.adityaongit.expenses.ui.entry.entriesByDay
import dev.adityaongit.expenses.ui.entry.monthStats
import dev.adityaongit.expenses.ui.entry.namesOf
import dev.adityaongit.expenses.ui.kit.BalanceCard
import dev.adityaongit.expenses.ui.kit.BalanceLine
import dev.adityaongit.expenses.ui.kit.EmptyState
import dev.adityaongit.expenses.ui.kit.GlassButton
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.StatGrid
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.stamp
import dev.adityaongit.expenses.ui.kit.thisMonth
import dev.adityaongit.expenses.ui.kit.watch

/**
 * One saved account: what went out of it and came in this month, and every entry on it from any
 * book.
 */
@Composable
fun AccountScreen(name: String, nav: NavController) {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    val saved = watch<List<Account>?>(initial = null) { app.store.pockets() } ?: return
    val entries =
        watch<List<Entry>?>(name, initial = null) { app.store.entriesOfAccount(name) } ?: return
    val books = watch(initial = emptyList()) { app.store.books() }
    val parties = watch(initial = emptyList()) { app.store.allParties() }
    var editing by remember { mutableStateOf(false) }
    var setting by remember { mutableStateOf(false) }
    val days = remember(entries) { entries.groupBy { it.date } }
    val partyNames = remember(parties) { parties.names() }
    // Cash is there without being added.
    val account =
        saved.find { it.name == name }
            ?: Account(name = CASH, mode = PayMode.CASH).takeIf { name == CASH }
    val balance = remember(account, entries) { account?.balanceNow(entries) }

    Screen(
        name.shortAccount(),
        onBack = { nav.back() },
        actions =
            if (account == null || name == CASH) null
            else
                ({
                    GlassButton(PhosphorIcons.Bold.PencilSimple, "Edit account") { editing = true }
                }),
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(pad)) {
            item(key = "head") {
                Column {
                    AccountTitle(name, account?.mode)
                    AccountCard(name, account, balance, entries) { setting = true }
                }
            }
            if (entries.isEmpty())
                item(key = "empty") {
                    EmptyState(
                        PhosphorIcons.Bold.CreditCard,
                        "No entries yet",
                        "Entries you pay for from this account show here.",
                    )
                }
            entriesByDay(days, partyNames, namesOf(books)) {
                nav.navigate(EntryRoute(it.bookId, it.id))
            }
        }
    }

    if (setting && account != null) BalanceSheet(account, balance) { setting = false }
    if (editing && account != null)
        AccountSheet(
            account,
            isSaved = true,
            onDismiss = { editing = false },
            onRemove = {
                app.write { delete(account) }
                notifier.show("Removed ${name.shortAccount()}. Its entries stay.") {
                    app.write { save(account) }
                }
                nav.back()
            },
        ) {
            editing = false
            // The page goes by the name, which may be new.
            nav.back()
            nav.navigate(AccountRoute(it.name))
        }
}

@Composable
private fun AccountTitle(name: String, mode: PayMode?) {
    Row(
        Modifier.padding(top = 4.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountDisc(name, mode, 56.dp)
        Column(Modifier.padding(start = 16.dp)) {
            Text(name.shortAccount(), style = MaterialTheme.typography.titleLarge)
            Text(
                if (name == CASH) "What you carry" else accountType(name).label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * What is in the account [name] and what moved through it this month. One that is not saved as an
 * [account] has no balance to set.
 */
@Composable
private fun AccountCard(
    name: String,
    account: Account?,
    balance: Long?,
    entries: List<Entry>,
    onSet: () -> Unit,
) {
    val month = remember(entries) { entries.filter { it.date.startsWith(thisMonth()) } }
    val moves = month.filter { it.kind == Kind.MOVE }
    val sent = moves.filter { it.pocket == name }.sumOf { it.amount }
    val arrived = moves.filter { it.toAccount == name }.sumOf { it.amount }
    val rows: @Composable () -> Unit = {
        if (sent > 0) BalanceLine("Transferred out", money(sent))
        if (arrived > 0)
            BalanceLine(
                if (accountType(name) == AccountType.Credit) "Bill paid" else "Transferred in",
                money(arrived),
            )
        if (balance != null)
            BalanceLine(
                "Set ${stamp(account!!.balanceAt!!)}",
                "Change",
                "Set the balance",
                onClick = onSet,
            )
        else if (account?.canHold == true)
            BalanceLine("Balance", "Not set", "Set the balance", onClick = onSet)
    }
    if (balance == null)
        PlainCard {
            StatGrid(monthStats(month), top = false)
            rows()
        }
    else {
        val (label, shown) = account!!.balanceTitle(balance)
        BalanceCard(label, shown, monthStats(month)) { rows() }
    }
}
