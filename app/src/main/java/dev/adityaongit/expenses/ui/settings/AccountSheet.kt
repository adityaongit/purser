package dev.adityaongit.expenses.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.R
import dev.adityaongit.expenses.data.Account
import dev.adityaongit.expenses.data.BankName
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.readBanks
import dev.adityaongit.expenses.data.sameAccount
import dev.adityaongit.expenses.ui.kit.Field
import dev.adityaongit.expenses.ui.kit.FormSheet
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.Segmented
import dev.adityaongit.expenses.ui.kit.SheetActions
import dev.adityaongit.expenses.ui.kit.tap
import dev.adityaongit.expenses.ui.kit.watch

/**
 * Adds an account, or edits [a]. Names on entries that are this account by another name move to it,
 * so its history stays together. [onSave] gets the saved account.
 */
@Composable
fun AccountSheet(
    a: Account,
    isSaved: Boolean,
    onDismiss: () -> Unit,
    onRemove: () -> Unit = {},
    onSave: (Account) -> Unit,
) {
    val app = LocalApp.current
    val taken = watch(initial = emptyList()) { app.store.accounts() }.map { it.name } - a.name
    val used = watch(initial = emptyList()) { app.store.accountUse() }.map { it.name }
    val banks = rememberBanks()
    var type by remember { mutableStateOf(accountType(a.name)) }
    var bank by remember {
        mutableStateOf(a.name.substringBefore(" ··").removeSuffix(accountType(a.name).word))
    }
    var digits by remember { mutableStateOf(a.name.substringAfter("··", "")) }
    var picking by remember { mutableStateOf(bank.isEmpty()) }
    if (picking)
        return BankSheet(
            banks,
            onDismiss = { if (bank.isEmpty()) onDismiss() else picking = false },
        ) {
            bank = it
            picking = false
        }

    // "OneCard" already says it is one.
    val saysCard = type == AccountType.Credit && bank.contains("card", ignoreCase = true)
    val base = if (saysCard) bank else bank + type.word
    val name = if (digits.isEmpty()) base else "$base ··$digits"
    val clash = taken.any { it.equals(name, ignoreCase = true) }

    FormSheet(if (isSaved) "Account" else "Add account", onDismiss) {
        BankRow(bank, banks.find { it.short == bank }?.full ?: bank) { picking = true }
        Segmented(
            AccountType.entries.map { it.label },
            type.ordinal,
            Modifier.fillMaxWidth(),
        ) {
            type = AccountType.entries[it]
        }
        Field(
            digits,
            { t -> digits = t.filter { it.isDigit() }.takeLast(4) },
            "Last 4 digits",
            error = if (clash) "This account is already saved" else null,
            keyboard = KeyboardType.Number,
        )
        Hint("Never the full number. The digits let a bank message find this account.")
        SheetActions(
            // Banks write three or four of the last digits.
            saveEnabled =
                !clash && (digits.isEmpty() || digits.length >= 3) && (!isSaved || name != a.name),
            onSave = {
                val mode = if (type == AccountType.Bank) PayMode.BANK else PayMode.CARD
                val saved = a.copy(name = name, mode = mode)
                val same = used.filter {
                    it != name && (it == a.name || it !in taken && sameAccount(it, name))
                }
                app.write { saveAccount(saved, from = same) }
                onSave(saved)
            },
            onDelete = if (isSaved) onRemove else null,
            deleteLabel = "Remove",
        )
    }
}

@Composable
private fun rememberBanks(): List<BankName> {
    val resources = LocalResources.current
    return remember {
        readBanks(resources.openRawResource(R.raw.banks).bufferedReader().use { it.readText() })
    }
}

/** The bank picked, tapped to pick another. */
@Composable
private fun BankRow(bank: String, fullName: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().tap("Change bank", onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AccountDisc(bank, size = 48.dp)
        Text(
            fullName,
            Modifier.weight(1f).padding(horizontal = 16.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "Change",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
