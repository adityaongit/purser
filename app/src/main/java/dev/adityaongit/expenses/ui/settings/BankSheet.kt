package dev.adityaongit.expenses.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.MagnifyingGlass
import com.adamglin.phosphoricons.bold.Plus
import com.adamglin.phosphoricons.bold.X
import dev.adityaongit.expenses.data.BankName
import dev.adityaongit.expenses.data.search
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceRow
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.kit.PillIcon
import dev.adityaongit.expenses.ui.kit.Sheet
import dev.adityaongit.expenses.ui.kit.bankLogo
import dev.adityaongit.expenses.ui.kit.fieldColors

/** How many of the banks show as popular before anything is typed. */
private const val POPULAR = 8

/**
 * Finds a bank as Google Pay does: type to narrow the list, then tap one. A name that is not in it
 * can be used as typed.
 */
@Composable
fun BankSheet(banks: List<BankName>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val found = remember(q) { banks.search(q) }
    val all = remember { banks.drop(POPULAR).sortedBy { it.full.lowercase() } }
    val focus = remember { FocusRequester() }
    val list = rememberLazyListState()
    val c = MaterialTheme.colorScheme
    LaunchedEffect(Unit) { focus.requestFocus() }
    // The best match is at the top, wherever the list was.
    LaunchedEffect(q) { list.scrollToItem(0) }
    Sheet("Choose your bank", onDismiss) {
        TextField(
            query,
            { query = it },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(focus),
            placeholder = { Text("Search bank name") },
            leadingIcon = { Icon(PhosphorIcons.Bold.MagnifyingGlass, null) },
            trailingIcon =
                if (query.isEmpty()) null
                else ({ PillIcon(PhosphorIcons.Bold.X, "Clear") { query = "" } }),
            singleLine = true,
            shape = CircleShape,
            colors = fieldColors(),
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Search,
                ),
            keyboardActions =
                KeyboardActions { if (q.isNotEmpty()) onPick(found.firstOrNull()?.short ?: q) },
        )
        // Keeps its height as the list gets shorter, so the search box stays where it is.
        LazyColumn(
            Modifier.fillMaxHeight().imePadding(),
            list,
            PaddingValues(top = 8.dp, bottom = 24.dp),
        ) {
            fun rows(banks: List<BankName>) =
                items(banks, key = { it.full }) { b ->
                    ChoiceRow(
                        Choice(
                            b.full,
                            leading = {
                                IconDisc(
                                    accountIcon(b.full),
                                    ink = c.onSurfaceVariant,
                                    disc = c.surfaceContainer,
                                    bank = bankLogo(b.full),
                                )
                            },
                        ),
                        false,
                    ) {
                        onPick(b.short)
                    }
                }
            if (q.isEmpty()) {
                item {
                    GroupHeader("Popular banks", modifier = Modifier.padding(horizontal = 16.dp))
                }
                rows(banks.take(POPULAR))
                item { GroupHeader("All banks", modifier = Modifier.padding(horizontal = 16.dp)) }
                rows(all)
            } else {
                rows(found)
                if (
                    found.none {
                        it.full.equals(q, ignoreCase = true) ||
                            it.short.equals(q, ignoreCase = true)
                    }
                )
                    item(key = "own") {
                        ChoiceRow(
                            Choice(
                                "Use “$q”",
                                "If your bank is not listed",
                                leading = { IconDisc(PhosphorIcons.Bold.Plus) },
                            ),
                            false,
                        ) {
                            onPick(q)
                        }
                    }
            }
        }
    }
}
