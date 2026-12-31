package dev.adityaongit.expenses.ui.book

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.money

// Reminding a party on WhatsApp of what they owe. The user sends the message; the app only writes
// it.

/** WhatsApp, then WhatsApp Business. */
private val WhatsApps = listOf("com.whatsapp", "com.whatsapp.w4b")

/**
 * [typed] as WhatsApp wants it: digits with the country in front, India when none is given. Null
 * when it can't be a phone number.
 */
fun whatsappNumber(typed: String): String? {
    val digits = typed.filter { it.isDigit() }.trimStart('0')
    return when {
        digits.length == 10 && !typed.trim().startsWith('+') -> "91$digits"
        digits.length in 8..15 -> digits
        else -> null
    }
}

/** What the reminder says. The user can change it before sending. */
fun reminderText(party: String, owes: Long): String =
    "Hi $party, a reminder that ${money(owes)} is still to be paid. Thank you."

/**
 * Opens the chat with [party] with the reminder typed in, or a choice of chats without a number.
 */
fun Context.remind(party: Party, owes: Long) {
    val text = reminderText(party.name, owes)
    val number = party.phone?.let(::whatsappNumber).orEmpty()
    val chat =
        Uri.parse("https://wa.me/$number").buildUpon().appendQueryParameter("text", text).build()
    val opened = WhatsApps.any { app ->
        try {
            startActivity(Intent(Intent.ACTION_VIEW, chat).setPackage(app))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
    if (opened) return
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, "Send reminder"))
}

/**
 * Picks one number from the phone's contacts. Android hands over just that one, so the app needs no
 * permission to read them.
 */
@Composable
fun rememberNumberPicker(onPick: (String) -> Unit): () -> Unit {
    val app = LocalApp.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val picked = r.data?.data ?: return@rememberLauncherForActivityResult
            val number = runCatching {
                app.contentResolver.query(picked, arrayOf(Phone.NUMBER), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }
            number.getOrNull()?.let(onPick)
        }
    return { launcher.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)) }
}
