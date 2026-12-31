package dev.adityaongit.expenses.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Equals
import com.adamglin.phosphoricons.bold.Plus
import com.adamglin.phosphoricons.bold.Shapes
import com.adamglin.phosphoricons.bold.User
import com.adamglin.phosphoricons.bold.UserPlus
import com.adamglin.phosphoricons.bold.X
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.plainMoney
import dev.adityaongit.expenses.ui.book.dueText
import dev.adityaongit.expenses.ui.category.CategoryDisc
import dev.adityaongit.expenses.ui.kit.Avatar
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceSheet
import dev.adityaongit.expenses.ui.kit.Commas
import dev.adityaongit.expenses.ui.kit.FormSheet
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.kit.Pill
import dev.adityaongit.expenses.ui.kit.PillIcon
import dev.adityaongit.expenses.ui.kit.SheetActions
import dev.adityaongit.expenses.ui.kit.isAmount
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular

/** What a [SplitSheet] adds a part for. */
private enum class PartFor {
    Person,
    Category,
}

/**
 * Splits a payment: what friends owe you for theirs, or a bill that was for two categories. What is
 * not given to a part is your own share. Shares are equal until one is typed.
 */
@Composable
fun SplitSheet(
    draft: EntryDraft,
    parties: List<Party>,
    categories: List<String>,
    owed: Map<String, Long>,
    onDismiss: () -> Unit,
    onSave: (List<Part>) -> Unit,
) {
    var parts by remember { mutableStateOf(draft.parts) }
    var equal by remember { mutableStateOf(draft.parts.isEmpty()) }
    var adding by remember { mutableStateOf<PartFor?>(null) }

    fun set(now: List<Part>, share: Boolean = equal) {
        val each = plainMoney(equalShare(draft.paise, now.size + 1))
        equal = share
        parts = if (share && draft.paise > 0) now.map { it.copy(amount = each) } else now
    }
    fun add(part: Part) {
        adding = null
        set(parts + part)
    }
    when (adding) {
        PartFor.Person -> {
            val others = parties.filter { p -> parts.none { it.party.equals(p.name, true) } }
            return ChoiceSheet(
                "Split with",
                others.map {
                    Choice(it.name, dueText(owed[it.id] ?: 0), leading = { Avatar(it.name) })
                },
                current = -1,
                onDismiss = { adding = null },
                onNew = { add(Part(party = it)) },
                newLabel = "New person",
            ) {
                add(Part(party = others[it].name))
            }
        }
        PartFor.Category ->
            return ChoiceSheet(
                "Category",
                categories.map { Choice(it, leading = { CategoryDisc(it) }) },
                current = -1,
                onDismiss = { adding = null },
                onNew = { add(Part(category = it)) },
                newLabel = "New category",
                newIcon = PhosphorIcons.Bold.Plus,
            ) {
                add(Part(category = categories[it]))
            }
        null -> {}
    }

    val now = draft.copy(parts = parts)
    FormSheet("Split ${money(draft.paise)}", onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OwnShare(draft.category, now.share)
            parts.forEachIndexed { i, part ->
                PartRow(
                    part,
                    onAmount = {
                        set(parts.toMutableList().apply { this[i] = part.copy(amount = it) }, false)
                    },
                    onRemove = { set(parts - part) },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Person", PhosphorIcons.Bold.UserPlus) { adding = PartFor.Person }
            Pill("Category", PhosphorIcons.Bold.Shapes) { adding = PartFor.Category }
            if (parts.isNotEmpty() && !equal)
                Pill("Equally", PhosphorIcons.Bold.Equals) { set(parts, true) }
        }
        if (parts.isEmpty())
            Hint("A person owes you their part. A category splits one bill in two.")
        SheetActions(
            saveEnabled = parts != draft.parts && (parts.isEmpty() || now.ready),
            onSave = { onSave(parts) },
        )
    }
}

/** What is left for yourself, which follows from the parts. */
@Composable
private fun OwnShare(category: String, share: Long) =
    ShareRow(
        "You",
        category.ifBlank { null },
        leading = { IconDisc(PhosphorIcons.Bold.User) },
    ) {
        Text(
            money(share),
            Modifier.padding(end = 44.dp),
            style = MaterialTheme.typography.titleMedium.merge(Tabular),
            color = if (share > 0) MaterialTheme.colorScheme.onSurface else Money.owe,
        )
    }

@Composable
private fun PartRow(part: Part, onAmount: (String) -> Unit, onRemove: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val name = part.party.ifBlank { part.category }
    val style = MaterialTheme.typography.titleMedium.merge(Tabular)
    ShareRow(
        name,
        if (part.party.isBlank()) null else "Owes you",
        leading = { if (part.party.isBlank()) CategoryDisc(name) else Avatar(name) },
    ) {
        Row(
            Modifier.width(112.dp)
                .background(c.surfaceContainerHigh, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text("₹", style = style, color = c.onSurfaceVariant)
            BasicTextField(
                part.amount,
                { if (isAmount(it)) onAmount(it) },
                Modifier.weight(1f).semantics { contentDescription = "Share of $name" },
                textStyle = style.copy(color = c.onSurface, textAlign = TextAlign.End),
                cursorBrush = SolidColor(c.primary),
                visualTransformation = Commas,
                singleLine = true,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
            )
        }
        PillIcon(PhosphorIcons.Bold.X, "Remove $name", 18.dp, onRemove)
    }
}

@Composable
private fun ShareRow(
    name: String,
    about: String?,
    leading: @Composable () -> Unit,
    amount: @Composable () -> Unit,
) {
    val type = MaterialTheme.typography
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(
                name,
                style = type.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (about != null)
                Text(
                    about,
                    style = type.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
        }
        amount()
    }
}
