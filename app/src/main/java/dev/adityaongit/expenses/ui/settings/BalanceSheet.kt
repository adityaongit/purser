package dev.adityaongit.expenses.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Account
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.parseMoney
import dev.adityaongit.expenses.data.plainMoney
import dev.adityaongit.expenses.ui.kit.FormSheet
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.MoneyField
import dev.adityaongit.expenses.ui.kit.SheetActions
import kotlin.math.abs

/** Whether the account can have a balance. A debit card only spends its bank account's. */
val Account.canHold: Boolean
    get() = accountType(name) != AccountType.Debit

private val Account.isCredit: Boolean
    get() = mode == PayMode.CARD

/** What [balance] of this account is called, and how much of it to show: a card's is a debt. */
fun Account.balanceTitle(balance: Long): Pair<String, Long> =
    when {
        !isCredit -> "Balance" to balance
        balance <= 0 -> "To pay" to -balance
        else -> "Paid ahead" to balance
    }

/** Sets what is in [account] now, which is [balance] as far as the app knows. */
@Composable
fun BalanceSheet(account: Account, balance: Long?, onDismiss: () -> Unit) {
    val app = LocalApp.current
    var typed by remember { mutableStateOf(balance?.let { plainMoney(abs(it)) }.orEmpty()) }
    val amount = parseMoney(typed)

    fun save(balance: Long?) {
        val now = System.currentTimeMillis()
        app.write {
            save(account.copy(balance = balance, balanceAt = now.takeIf { balance != null }))
        }
        onDismiss()
    }
    FormSheet(account.name.shortAccount(), onDismiss) {
        MoneyField(typed, { typed = it }, if (account.isCredit) "To pay now" else "Balance now")
        Hint(
            when (account.mode) {
                PayMode.CASH -> "Count what you carry. Cash entries from now on change it."
                PayMode.CARD -> "Spends on the card add to it, and paying its bill takes it off."
                else ->
                    "Entries from now on change it. When your bank's SMS gives the balance, it is " +
                        "corrected to that."
            }
        )
        SheetActions(
            saveEnabled = amount != null,
            onSave = { save(if (account.isCredit) -amount!! else amount) },
            onDelete = if (account.balance == null) null else ({ save(null) }),
            deleteLabel = "Stop tracking",
        )
    }
}
