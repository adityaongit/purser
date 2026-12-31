package dev.adityaongit.expenses.ui.settings

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.bold.Bank
import com.adamglin.phosphoricons.bold.CreditCard
import com.adamglin.phosphoricons.fill.Bank
import com.adamglin.phosphoricons.fill.CreditCard
import com.adamglin.phosphoricons.fill.Money
import com.adamglin.phosphoricons.fill.QrCode
import dev.adityaongit.expenses.data.CASH
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.kit.bankLogo

// How an account's name reads and what stands for it. Accounts are kept by name, as banks write
// them: "HDFC Bank Credit Card ··5678".

/** What an account can be, with the [word] that says so in its name. */
enum class AccountType(val label: String, val word: String) {
    Bank("Bank account", ""),
    Credit("Credit card", " Credit Card"),
    Debit("Debit card", " Debit Card"),
}

fun accountType(name: String): AccountType =
    when {
        name.contains("debit card", ignoreCase = true) -> AccountType.Debit
        name.contains("card", ignoreCase = true) -> AccountType.Credit
        else -> AccountType.Bank
    }

/**
 * "HDFC ··1234" for "HDFC Bank ··1234": a row has no room for the rest once the number says which.
 */
fun String.shortAccount(): String =
    if ("··" !in this) this
    else
        listOf(" Bank", " Credit Card", " Debit Card").fold(this) { name, w -> name.replace(w, "") }

/** A card for a card, notes for cash, a bank for anything else. */
fun accountIcon(name: String, mode: PayMode? = null): ImageVector =
    if (name == CASH) PayMode.CASH.icon
    else if (mode == PayMode.CARD || accountType(name) != AccountType.Bank)
        PhosphorIcons.Bold.CreditCard
    else PhosphorIcons.Bold.Bank

/** An account's bank mark, or a card or bank icon, on a pale disc. */
@Composable
fun AccountDisc(name: String, mode: PayMode? = null, size: Dp = 40.dp) =
    IconDisc(accountIcon(name, mode), size, bank = bankLogo(name))

/** Filled, to stand apart from the thin icons of accounts. */
val PayMode.icon: ImageVector
    get() =
        when (this) {
            PayMode.CASH -> PhosphorIcons.Fill.Money
            PayMode.UPI -> PhosphorIcons.Fill.QrCode
            PayMode.CARD -> PhosphorIcons.Fill.CreditCard
            PayMode.BANK -> PhosphorIcons.Fill.Bank
        }
