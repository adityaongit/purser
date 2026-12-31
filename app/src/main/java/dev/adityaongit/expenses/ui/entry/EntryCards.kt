package dev.adityaongit.expenses.ui.entry

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Telephony
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CaretRight
import com.adamglin.phosphoricons.bold.Check
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.AccountRoute
import dev.adityaongit.expenses.EntryRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.PartyRoute
import dev.adityaongit.expenses.RepeatsRoute
import dev.adityaongit.expenses.data.CASH
import dev.adityaongit.expenses.data.Capture
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.Repeat
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.pocket
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.bankLogo
import dev.adityaongit.expenses.ui.kit.stamp
import dev.adityaongit.expenses.ui.kit.tap
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular
import kotlinx.coroutines.delay

// The cards of the entry page.

/** One line of a [Facts] card. */
private class Fact(
    val label: String,
    val value: String,
    val logo: Int? = null,
    /** Read out: what a tap does. */
    val tap: String = "",
    /** What a tap copies, instead of opening something. */
    val copies: String? = null,
    val onClick: (() -> Unit)? = null,
)

/**
 * What is known about an entry: each label on the left, its value on the right. An account, a party
 * or a repeat opens its own page; a payment's number is copied.
 */
@Composable
fun FactCard(
    entry: Entry,
    party: Party?,
    repeat: Repeat?,
    messages: List<Capture>,
    nav: NavController,
) {
    fun account(label: String, name: String) =
        Fact(label, name, bankLogo(name), "Open the account") { nav.navigate(AccountRoute(name)) }
    val facts = buildList {
        if (entry.item.isNotBlank()) add(Fact("Category", entry.item))
        if (entry.kind == Kind.MOVE) {
            add(account("From", entry.pocket ?: CASH))
            entry.toAccount?.let { add(account("To", it)) }
        } else {
            entry.mode?.let {
                add(Fact(if (entry.kind == Kind.IN) "Received by" else "Paid by", it.label))
            }
            entry.account?.let {
                add(account(if (entry.mode == PayMode.CARD) "Card" else "Account", it))
            }
        }
        if (party != null)
            add(
                Fact("Party", party.name, tap = "Open the party") {
                    nav.navigate(PartyRoute(entry.bookId, party.id))
                }
            )
        if (repeat != null)
            add(
                Fact("Repeats", repeat.every.label, tap = "Open repeating entries") {
                    nav.navigate(RepeatsRoute)
                }
            )
        messages
            .firstNotNullOfOrNull { it.ref }
            ?.let {
                add(Fact("Reference", it.chunked(4).joinToString(" "), copies = it))
            }
    }
    Facts(facts)
}

/** The other [parts] of a payment that was split, and what it came to. Each opens its page. */
@Composable
fun SplitCard(
    entry: Entry,
    parts: List<Entry>,
    partyNames: Map<String, String>,
    nav: NavController,
) {
    val others = parts.filter { it.id != entry.id }
    if (others.isEmpty()) return
    val whole = Fact("Part of", money(parts.sumOf { it.amount }))
    Facts(
        listOf(whole) +
            others.map {
                Fact(it.title(partyNames[it.partyId]), money(it.amount), tap = "Open this part") {
                    nav.navigate(EntryRoute(it.bookId, it.id))
                }
            }
    )
}

/** [facts] in a card, ruled like a statement. */
@Composable
private fun Facts(facts: List<Fact>) {
    if (facts.isEmpty()) return
    PlainCard {
        facts.forEachIndexed { i, fact ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FactRow(fact)
        }
    }
}

@Composable
private fun FactRow(fact: Fact) {
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val copying = rememberCopying(fact.copies)
    val onClick = fact.onClick ?: copying.copy.takeIf { fact.copies != null }
    val label = if (fact.onClick != null) fact.tap else COPY
    Row(
        (if (onClick == null) Modifier
            else Modifier.clickable(onClickLabel = label, onClick = onClick))
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(fact.label, style = type.bodyMedium, color = c.onSurfaceVariant)
        Row(
            Modifier.weight(1f).padding(start = 20.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (fact.logo != null)
                Image(painterResource(fact.logo), null, Modifier.padding(end = 8.dp).size(18.dp))
            Text(fact.value, style = type.titleSmall.merge(Tabular), textAlign = TextAlign.End)
        }
        if (fact.copies != null) CopyWord(copying.done)
        else if (onClick != null)
            Icon(
                PhosphorIcons.Bold.CaretRight,
                null,
                Modifier.padding(start = 6.dp).size(14.dp),
                tint = c.onSurfaceVariant,
            )
    }
}

/** What the user wrote about the entry. */
@Composable
fun NoteCard(note: String) =
    TextCard("Note") {
        Text(note, style = MaterialTheme.typography.bodyLarge)
    }

/** The photo of the bill, tapped to see it whole. */
@Composable
fun BillCard(photo: String) {
    var viewing by remember { mutableStateOf(false) }
    TextCard("Bill") { BillThumb(photo, 120.dp) { viewing = true } }
    if (viewing) BillViewer(photo) { viewing = false }
}

/** The message a payment was read from, as proof of what the bank or app said. */
@Composable
fun MessageCard(message: Capture) {
    val context = LocalContext.current
    val copying = rememberCopying(message.text)
    val chat = remember(message.sender) { context.chatWith(message.sender) }
    TextCard(
        message.source,
        bankLogo(message.source),
        trailing = {
            if (chat != null)
                Box(
                    Modifier.tap("Open in Messages") { context.startActivity(chat) }
                        .padding(horizontal = 6.dp, vertical = 12.dp)
                ) {
                    ActionWord("Open")
                }
            Box(
                Modifier.tap("Copy the message", onClick = copying.copy).padding(vertical = 12.dp)
            ) {
                CopyWord(copying.done)
            }
        },
    ) {
        Text(message.text, style = MaterialTheme.typography.bodyMedium)
        Text(
            stamp(message.at),
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall.merge(Tabular),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A card with a small title over its content. */
@Composable
private fun TextCard(
    title: String,
    logo: Int? = null,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    PlainCard {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (logo != null)
                Image(painterResource(logo), null, Modifier.padding(end = 8.dp).size(18.dp))
            Text(
                title,
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            trailing()
        }
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp), content = content)
    }
}

private const val GOOGLE_MESSAGES = "com.google.android.apps.messaging"

/** Opens the chat with [sender] in Google Messages. Null when the phone's SMS app is another. */
private fun Context.chatWith(sender: String?): Intent? =
    if (sender == null || Telephony.Sms.getDefaultSmsPackage(this) != GOOGLE_MESSAGES) null
    else
        Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", sender, null))
            .setPackage(GOOGLE_MESSAGES)

@Composable
private fun ActionWord(text: String, color: Color = MaterialTheme.colorScheme.primary) =
    Text(text, style = MaterialTheme.typography.labelLarge, color = color)

private const val COPY = "Copy"

/** Says Copy, and for a moment after a tap that it is [done]. */
@Composable
private fun CopyWord(done: Boolean) =
    AnimatedContent(
        done,
        Modifier.padding(start = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(80)) },
        contentAlignment = Alignment.CenterEnd,
        label = "copy",
    ) { copied ->
        if (!copied) ActionWord(COPY)
        else
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    PhosphorIcons.Bold.Check,
                    null,
                    Modifier.padding(end = 4.dp).size(16.dp),
                    tint = Money.paid,
                )
                ActionWord("Copied", Money.paid)
            }
    }

/** How long a copy stays confirmed. */
private const val COPIED_MILLIS = 1_600L

/** [copy] puts the text on the clipboard, and [done] is true for a moment after. */
private class Copying(val done: Boolean, val copy: () -> Unit)

@Composable
private fun rememberCopying(text: String?): Copying {
    val app = LocalApp.current
    val haptic = LocalHapticFeedback.current
    var copies by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(false) }
    // Another tap starts the wait again.
    LaunchedEffect(copies) {
        if (copies == 0) return@LaunchedEffect
        done = true
        delay(COPIED_MILLIS)
        done = false
    }
    return Copying(done) {
        app.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText(APP_NAME, text))
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        copies++
    }
}
