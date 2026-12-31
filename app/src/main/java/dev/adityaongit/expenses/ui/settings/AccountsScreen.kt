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
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.entriesLabel
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.ui.kit.AddRow
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.MoneyRow
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.watch

/**
 * The user's accounts and cards. Ones that bank messages brought in but are not saved yet are
 * listed below.
 */
@Composable
fun AccountsScreen(nav: NavController) {
    val app = LocalApp.current
    val saved = watch<List<Account>?>(initial = null) { app.store.accounts() } ?: return
    val used = watch(initial = emptyList()) { app.store.accountUse() }
    var adding by remember { mutableStateOf<String?>(null) }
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
            }
            items(saved, key = { "s:${it.id}" }) { a ->
                AccountRow(a.name, a.mode, counts[a.name], Modifier.animateItem()) {
                    nav.navigate(AccountRoute(a.name))
                }
            }
            item(key = "new") {
                AddRow("Add account or card", Modifier.animateItem()) { adding = "" }
            }
            if (found.isNotEmpty()) item(key = "found") { GroupHeader("Found in your entries") }
            items(found, key = { "f:${it.name}" }) {
                AccountRow(it.name, null, it.entries, Modifier.animateItem(), action = "Save") {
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

@Composable
private fun AccountRow(
    name: String,
    mode: PayMode?,
    entries: Int?,
    modifier: Modifier,
    action: String? = null,
    onClick: () -> Unit,
) {
    PageRow(modifier, onClick) {
        MoneyRow(
            name.shortAccount(),
            listOfNotNull(accountType(name).label, entries?.let(::entriesLabel))
                .joinToString(" · "),
            action,
            MaterialTheme.colorScheme.primary,
            leading = { AccountDisc(name, mode) },
        )
    }
}
