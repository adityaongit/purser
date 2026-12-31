package dev.adityaongit.expenses.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.ArrowsSplit
import com.adamglin.phosphoricons.bold.Clock
import com.adamglin.phosphoricons.bold.Handshake
import com.adamglin.phosphoricons.bold.Repeat
import com.adamglin.phosphoricons.bold.Shapes
import com.adamglin.phosphoricons.bold.User
import dev.adityaongit.expenses.data.Account
import dev.adityaongit.expenses.data.BookSettings
import dev.adityaongit.expenses.data.Every
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.Repeat
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.ui.book.dueText
import dev.adityaongit.expenses.ui.category.categoryIcon
import dev.adityaongit.expenses.ui.kit.Avatar
import dev.adityaongit.expenses.ui.kit.Chip
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceSheet
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.ToggleRow
import dev.adityaongit.expenses.ui.kit.clockLabel
import dev.adityaongit.expenses.ui.kit.nearDay
import dev.adityaongit.expenses.ui.kit.shortDayLabel

/** What the form can ask for in a sheet or dialog of its own. */
enum class Asking {
    Category,
    Account,
    Party,
    Split,
    Repeat,
    Date,
    Time,
}

/**
 * Everything about an entry but its amount, a row each, as the book is set up. [onPanel] opens the
 * choices of a row in the panel, and [onAsk] over the form.
 */
@Composable
fun FormRows(
    draft: EntryDraft,
    book: BookSettings,
    open: Step?,
    onChange: (EntryDraft) -> Unit,
    onPanel: (Step) -> Unit,
    onAsk: (Asking) -> Unit,
) = Column {
    PanelRows(draft, draft.asks(book), open, onChange, onPanel)
    if (!draft.isTransfer && (book.showParty || draft.hasParty))
        FormRow(
            "Party",
            draft.party,
            "None",
            PhosphorIcons.Bold.User,
            onClear = { onChange(draft.copy(party = "")) },
        ) {
            onAsk(Asking.Party)
        }
    if (draft.hasParty) {
        val given = draft.direction == Direction.In
        PageRow {
            ToggleRow(
                PhosphorIcons.Bold.Handshake,
                if (given) "Udhaar given" else "Udhaar taken",
                if (given) "They pay you later. Cash stays the same."
                else "You pay later. Cash stays the same.",
                draft.udhaar,
            ) {
                onChange(draft.copy(udhaar = it))
            }
        }
    }
    if (draft.canSplit)
        FormRow(
            "Split",
            if (draft.parts.isEmpty()) "" else "Your share ${money(draft.share)}",
            "No",
            PhosphorIcons.Bold.ArrowsSplit,
            onClear = { onChange(draft.copy(parts = emptyList())) },
        ) {
            onAsk(Asking.Split)
        }
    PageRow {
        SettingRow(PhosphorIcons.Bold.Clock, "When") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(nearDay(draft.date) ?: shortDayLabel(draft.date)) { onAsk(Asking.Date) }
                Chip(clockLabel(draft.time)) { onAsk(Asking.Time) }
            }
        }
    }
    if (draft.split.isEmpty())
        FormRow(
            "Repeat",
            draft.every?.label.orEmpty(),
            "Never",
            PhosphorIcons.Bold.Repeat,
            onClear = { onChange(draft.copy(every = null)) },
        ) {
            onAsk(Asking.Repeat)
        }
}

/** The rows whose choices open in the panel: the category, and the accounts it moves through. */
@Composable
private fun PanelRows(
    draft: EntryDraft,
    asked: Set<Step>,
    open: Step?,
    onChange: (EntryDraft) -> Unit,
    onOpen: (Step) -> Unit,
) {
    if (Step.Category in asked)
        FormRow(
            "Category",
            draft.category,
            "Choose",
            if (draft.category.isBlank()) PhosphorIcons.Bold.Shapes
            else categoryIcon(draft.category),
            open == Step.Category,
            onClear = { onChange(draft.copy(category = "")) },
        ) {
            onOpen(Step.Category)
        }
    if (Step.Account in asked)
        AccountFormRow(
            when (draft.direction) {
                Direction.Out -> "Paid with"
                Direction.In -> "Received in"
                Direction.Transfer -> "From"
            },
            if (draft.isTransfer) draft.from else draft.account ?: draft.mode?.label,
            draft.mode,
            open == Step.Account,
            onClear = { onChange(draft.paidBy(null)) },
        ) {
            onOpen(Step.Account)
        }
    if (Step.To in asked)
        AccountFormRow(
            "To",
            draft.to,
            PayMode.CASH.takeIf { draft.to == it.label },
            open == Step.To,
            onClear = { onChange(draft.copy(to = null)) },
        ) {
            onOpen(Step.To)
        }
}

/** Picks a party by name, or names a new one. */
@Composable
fun PartyPicker(
    parties: List<Party>,
    party: Party?,
    owed: Map<String, Long>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    fun pick(name: String) {
        onPick(name)
        onDismiss()
    }
    ChoiceSheet(
        "Who with?",
        parties.map { Choice(it.name, dueText(owed[it.id] ?: 0), leading = { Avatar(it.name) }) },
        parties.indexOf(party),
        onDismiss,
        onNew = ::pick,
    ) {
        pick(parties[it].name)
    }
}

@Composable
fun RepeatPicker(every: Every?, onDismiss: () -> Unit, onPick: (Every?) -> Unit) {
    val choices = listOf(null) + Every.entries
    ChoiceSheet(
        "Repeat",
        choices.map { Choice(it?.label ?: "Never") },
        choices.indexOf(every),
        onDismiss,
    ) {
        onPick(choices[it])
        onDismiss()
    }
}
