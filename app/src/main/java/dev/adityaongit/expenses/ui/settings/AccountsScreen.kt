package dev.adityaongit.expenses.ui.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import dev.adityaongit.expenses.AccountRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.data.Account
import dev.adityaongit.expenses.data.CASH
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.balanceNow
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.ui.kit.AddRow
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.MoneyRow
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.Stat
import dev.adityaongit.expenses.ui.kit.StatGrid
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.watch
import dev.adityaongit.expenses.ui.theme.Money

/**
 * The user's accounts and cards. Ones that bank messages brought in but are not saved yet are
 * listed below.
 */
@Composable
fun AccountsScreen(nav: NavController) {
    val app = LocalApp.current
    val pockets = watch<List<Account>?>(initial = null) { app.store.pockets() } ?: return
    val entries = watch(initial = emptyList()) { app.store.allEntries() }
    val used = watch(initial = emptyList()) { app.store.accountUse() }
    var adding by remember { mutableStateOf<String?>(null) }
    val balances =
        remember(pockets, entries) {
            pockets.mapNotNull { a -> a.balanceNow(entries)?.let { a to it } }.toMap()
        }
    val saved = pockets.filter { it.mode != PayMode.CASH }
    val cash = pockets.find { it.mode == PayMode.CASH } ?: Account(name = CASH, mode = PayMode.CASH)
    val names = saved.map { it.name }
    val counts = used.associate { it.name to it.entries }
    val found = used.filter { it.name !in names }

    Screen("Accounts", onBack = { nav.back() }) { pad ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(pad)) {
            item {
                LargeTitle("Accounts")
                Hint(
                    "They come first when you choose how you paid, and messages from your bank " +
                        "are matched to them by the last digits.",
                    Modifier.padding(bottom = 12.dp),
                )
                if (balances.isNotEmpty()) BalanceSums(balances)
            }
            items(listOf(cash) + saved, key = { "s:${it.name}" }) { a ->
                AccountRow(
                    a.name,
                    a.mode,
                    counts[a.name],
                    Modifier.animateItem(),
                    balances[a]?.let { a.balanceTitle(it).second },
                ) {
                    nav.navigate(AccountRoute(a.name))
                }
            }
            item(key = "new") {
                AddRow("Add account or card", Modifier.animateItem()) { adding = "" }
            }
            if (found.isNotEmpty()) item(key = "found") { GroupHeader("Found in your entries") }
            items(found, key = { "f:${it.name}" }) {
                AccountRow(it.name, null, it.entries, Modifier.animateItem()) {
                    adding = it.name
                }
            }
        }
    }

    adding?.let { name ->
        AccountSheet(Account(name = name), isSaved = false, onDismiss = { adding = null }) {
            adding = null
        }
    }
}

/** What there is in all, and what the cards still have to pay. */
@Composable
private fun BalanceSums(balances: Map<Account, Long>) {
    val (cards, accounts) = balances.toList().partition { it.first.mode == PayMode.CARD }
    PlainCard(Modifier.padding(bottom = 12.dp)) {
        StatGrid(
            listOf(
                Stat("In accounts", money(accounts.sumOf { it.second })),
                Stat("To pay on cards", money(-cards.sumOf { it.second })),
            ),
            top = false,
        )
    }
}

/** An account with its [balance]. One found in the entries has a word to save it instead. */
@Composable
private fun AccountRow(
    name: String,
    mode: PayMode?,
    entries: Int?,
    modifier: Modifier,
    balance: Long? = null,
    onClick: () -> Unit,
) {
    PageRow(modifier, onClick) {
        MoneyRow(
            name.shortAccount(),
            if (name == CASH) "What you carry"
            else
                listOfNotNull(accountType(name).label, entries?.let(::entriesLabel))
                    .joinToString(" · "),
            if (mode == null) "Save" else balance?.let(::money),
            if (mode == null) MaterialTheme.colorScheme.primary
            else if (mode != PayMode.CARD && (balance ?: 0) < 0) Money.owe
            else MaterialTheme.colorScheme.onSurface,
            leading = { AccountDisc(name, mode) },
        )
    }
}
