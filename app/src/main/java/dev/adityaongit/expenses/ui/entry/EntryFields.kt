package dev.adityaongit.expenses.ui.entry

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.ArrowRight
import com.adamglin.phosphoricons.bold.Camera
import com.adamglin.phosphoricons.bold.CaretRight
import com.adamglin.phosphoricons.bold.Images
import com.adamglin.phosphoricons.bold.Microphone
import com.adamglin.phosphoricons.bold.Wallet
import com.adamglin.phosphoricons.bold.X
import com.adamglin.phosphoricons.bold.XCircle
import com.adamglin.phosphoricons.fill.Camera
import dev.adityaongit.expenses.data.CALC_OPS
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.calcMoney
import dev.adityaongit.expenses.data.groupIndian
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.ui.book.dueColor
import dev.adityaongit.expenses.ui.book.dueText
import dev.adityaongit.expenses.ui.home.icon
import dev.adityaongit.expenses.ui.kit.LocalNotifier
import dev.adityaongit.expenses.ui.kit.Menu
import dev.adityaongit.expenses.ui.kit.MenuItem
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.PillIcon
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.SettingRow
import dev.adityaongit.expenses.ui.kit.bankLogo
import dev.adityaongit.expenses.ui.kit.tap
import dev.adityaongit.expenses.ui.settings.accountIcon
import dev.adityaongit.expenses.ui.settings.icon
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular
import dev.adityaongit.expenses.ui.theme.faint

/** The amount, as large as it fits, with its sum worked out below. */
@Composable
fun BigAmount(draft: EntryDraft, active: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val total = calcMoney(draft.amount)
    val wrong = draft.amount.isNotBlank() && draft.paise == 0L
    val isSum = draft.amount.any { it in CALC_OPS || it == '%' }
    // Commas in each number of the sum.
    val shown = Regex("[0-9.]+").replace(draft.amount) { groupIndian(it.value) }.ifEmpty { "0" }
    val ink by
        animateColorAsState(
            when {
                draft.amount.isEmpty() -> c.onSurface.copy(alpha = 0.28f)
                wrong -> Money.owe
                draft.kind == Kind.IN -> Money.paid
                else -> c.onSurface
            },
            label = "amount",
        )
    Column(
        Modifier.fillMaxWidth()
            .tap("Edit the amount", onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Amount ${total?.let(::money) ?: "empty"}"
                selected = active
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "₹$shown",
            style = type.displayLarge.merge(Tabular),
            color = ink,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(22.sp, type.displayLarge.fontSize),
        )
        Text(
            when {
                wrong -> "Enter an amount above zero"
                isSum && total != null -> "= ${money(total)}"
                draft.paise > 0 && draft.share <= 0 -> "The split adds up to more than this"
                draft.kind == Kind.CREDIT -> "Udhaar taken, not paid yet"
                draft.kind == Kind.LENT -> "Udhaar given, not paid yet"
                draft.kind == Kind.MOVE -> "Between your accounts, not spending"
                else -> ""
            },
            style = type.bodyMedium.merge(Tabular),
            color = if (wrong) Money.owe else c.onSurfaceVariant,
        )
    }
}

/** A [FormRow] for an account or a way to pay, with the bank's logo. */
@Composable
fun AccountFormRow(
    label: String,
    value: String?,
    mode: PayMode?,
    open: Boolean,
    onClear: () -> Unit,
    onClick: () -> Unit,
) =
    FormRow(
        label,
        value.orEmpty(),
        "Choose",
        when (value) {
            null -> PhosphorIcons.Bold.Wallet
            mode?.label -> mode.icon
            else -> accountIcon(value, mode)
        },
        open,
        value?.let(::bankLogo),
        onClear,
        onClick,
    )

/**
 * A row of the entry form: what it is, and its value, tapped to change; tinted while its choices
 * are open.
 */
@Composable
fun FormRow(
    label: String,
    value: String,
    none: String,
    icon: ImageVector,
    open: Boolean = false,
    logo: Int? = null,
    onClear: () -> Unit,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val back by
        animateColorAsState(if (open) c.surfaceContainer else Color.Transparent, label = "row")
    PageRow(onClick = onClick) {
        SettingRow(icon, label, modifier = Modifier.background(back), logo = logo) {
            Text(
                value.ifBlank { none },
                Modifier.widthIn(max = 190.dp),
                style = MaterialTheme.typography.titleMedium,
                color = if (value.isBlank()) c.onSurfaceVariant else c.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (value.isNotBlank())
                Box(
                    Modifier.tap("Clear ${label.lowercase()}", onClick = onClear).size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        PhosphorIcons.Bold.XCircle,
                        "Clear ${label.lowercase()}",
                        Modifier.size(18.dp),
                        tint = c.faint,
                    )
                }
            else
                Icon(
                    PhosphorIcons.Bold.CaretRight,
                    null,
                    Modifier.size(20.dp),
                    tint = c.faint,
                )
        }
    }
}

/** The note, typed or spoken, and a photo of the bill from the camera or gallery. */
@Composable
fun NoteAndBill(
    note: String,
    onNote: (String) -> Unit,
    photo: String?,
    onPhoto: (String?) -> Unit,
    onFocus: () -> Unit,
) {
    val notifier = LocalNotifier.current
    val c = MaterialTheme.colorScheme
    val latest by rememberUpdatedState(note)
    val speech =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
                onNote(if (latest.isBlank()) it else "$latest $it")
            }
        }
    val picker = rememberBillPicker { onPhoto(it) }
    var menu by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf(false) }
    PlainCard {
        Row(
            Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                note,
                onNote,
                Modifier.weight(1f)
                    .onFocusChanged { if (it.isFocused) onFocus() }
                    .padding(vertical = 16.dp)
                    .semantics { contentDescription = "Note" },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.onSurface),
                cursorBrush = SolidColor(c.primary),
                keyboardOptions =
                    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = 6,
            ) { field ->
                if (note.isEmpty())
                    Text(
                        "Add a note",
                        style = MaterialTheme.typography.bodyLarge,
                        color = c.onSurfaceVariant,
                    )
                field()
            }
            PillIcon(PhosphorIcons.Bold.Microphone, "Speak the note") {
                runCatching {
                    speech.launch(
                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                            )
                    )
                }
                    .onFailure { notifier.show("Voice typing isn't available on this phone") }
            }
            Box {
                PillIcon(PhosphorIcons.Bold.Camera, "Add a bill photo") { menu = true }
                Menu(menu, "Bill photo", { menu = false }) {
                    MenuItem("Take photo", PhosphorIcons.Bold.Camera) {
                        menu = false
                        picker.camera()
                    }
                    MenuItem("Choose photo", PhosphorIcons.Bold.Images) {
                        menu = false
                        picker.gallery()
                    }
                }
            }
        }
        if (photo != null)
            Row(
                Modifier.padding(start = 16.dp, end = 4.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BillThumb(photo, 64.dp) { viewing = true }
                Text(
                    "Bill photo",
                    Modifier.weight(1f).padding(start = 14.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
                PillIcon(PhosphorIcons.Bold.X, "Remove bill photo") { onPhoto(null) }
            }
    }
    if (viewing && photo != null) BillViewer(photo) { viewing = false }
}

/** What this entry does to what you owe a party, before saving. */
@Composable
fun DuePreview(before: Long, after: Long) {
    PlainCard {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Now",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    dueText(before),
                    style = MaterialTheme.typography.titleSmall.merge(Tabular),
                    color = dueColor(before),
                )
            }
            Icon(
                PhosphorIcons.Bold.ArrowRight,
                null,
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(
                    "After saving",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    dueText(after),
                    style = MaterialTheme.typography.titleSmall.merge(Tabular),
                    color = dueColor(after),
                )
            }
        }
    }
}
