package dev.adityaongit.expenses.ui.entry

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.CaretRight
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.AccountRoute
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.PartyRoute
import dev.adityaongit.expenses.RepeatsRoute
import dev.adityaongit.expenses.data.Capture
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.Repeat
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.bankLogo
import dev.adityaongit.expenses.ui.kit.stamp
import dev.adityaongit.expenses.ui.kit.tap
import dev.adityaongit.expenses.ui.theme.Tabular

// The cards of the entry page.

/** One line of a [FactCard]. */
private const val COPY = "Copy"

private class Fact(
    val label: String,
    val value: String,
    val logo: Int? = null,
    /** Shown on hold and read out: what a tap does. */
    val tap: String = "",
    val onClick: (() -> Unit)? = null,
)

/**
 * What is known about an entry, ruled like a statement: each label on the left, its value on the
 * right. An account, a party or a repeat opens its own page; a payment's number is copied.
 */
@Composable
fun FactCard(
    entry: Entry,
    party: Party?,
    repeat: Repeat?,
    messages: List<Capture>,
    nav: NavController,
) {
    val copy = rememberCopy()
    fun account(label: String, name: String) =
        Fact(label, name, bankLogo(name), "Open the account") { nav.navigate(AccountRoute(name)) }
    val facts = buildList {
        if (entry.item.isNotBlank()) add(Fact("Category", entry.item))
        if (entry.kind == Kind.MOVE) {
            add(entry.account?.let { account("From", it) } ?: Fact("From", PayMode.CASH.label))
            entry.toAccount?.let {
                add(if (it == PayMode.CASH.label) Fact("To", it) else account("To", it))
            }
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
                add(Fact("Reference", it.chunked(4).joinToString(" "), tap = COPY) { copy(it) })
            }
    }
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
    Row(
        (if (fact.onClick == null) Modifier
            else Modifier.clickable(onClickLabel = fact.tap, onClick = fact.onClick))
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
        if (fact.onClick != null)
            if (fact.tap == COPY) CopyWord()
            else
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
    val copy = rememberCopy()
    TextCard(
        message.source,
        bankLogo(message.source),
        trailing = {
            Box(Modifier.tap("Copy the message") { copy(message.text) }.padding(vertical = 12.dp)) {
                CopyWord()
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

@Composable
private fun CopyWord() =
    Text(
        COPY,
        Modifier.padding(start = 12.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )

/** Copies text, and says so where Android doesn't. */
@Composable
private fun rememberCopy(): (String) -> Unit {
    val app = LocalApp.current
    val notifier = LocalNotifier.current
    return remember(notifier) {
        { text ->
            app.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText(APP_NAME, text))
            if (Build.VERSION.SDK_INT < 33) notifier.show("Copied")
        }
    }
}
