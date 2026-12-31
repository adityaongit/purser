package dev.adityaongit.expenses.ui.entry

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.adityaongit.expenses.data.QuickPick
import dev.adityaongit.expenses.ui.category.CategoryDisc
import dev.adityaongit.expenses.ui.category.Tile
import dev.adityaongit.expenses.ui.category.TileGrid
import dev.adityaongit.expenses.ui.category.categoryChoices
import dev.adityaongit.expenses.ui.home.icon
import dev.adityaongit.expenses.ui.kit.CalcPad
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.settings.AccountDisc
import dev.adityaongit.expenses.ui.settings.icon
import dev.adityaongit.expenses.ui.settings.shortAccount

/** How much room the panel takes, the same for each step so the form above never jumps. */
private val PanelHeight = 296.dp

/**
 * The panel under the form, one [step] at a time: the keypad, then categories, then accounts.
 * Closed when [step] is null. [onFilled] gets the draft with what was tapped, and [onNew] asks for
 * a category or account that is not there yet.
 */
@Composable
fun EntryPanel(
    step: Step?,
    draft: EntryDraft,
    picks: List<QuickPick>,
    ways: List<Way>,
    onAmount: (String) -> Unit,
    onNew: () -> Unit,
    onFilled: (Step, EntryDraft) -> Unit,
) {
    AnimatedVisibility(
        step != null,
        enter = expandVertically(spring(1f, 500f)) + fadeIn(),
        exit = shrinkVertically(spring(1f, 500f)) + fadeOut(),
    ) {
        // Keeps showing the last step while the panel closes.
        var last by remember { mutableStateOf(Step.Amount) }
        step?.let { last = it }
        AnimatedContent(
            last,
            Modifier.height(PanelHeight),
            label = "panel",
            transitionSpec = { slideOver(if (targetState > initialState) 1 else -1) },
        ) { panel ->
            when (panel) {
                Step.Amount -> CalcPad(draft.amount, onAmount) { onFilled(panel, draft) }
                Step.Category -> CategoryTiles(draft, picks, onNew) { onFilled(panel, it) }
                Step.Account ->
                    WayTiles(
                        if (draft.isTransfer) ways.filter { it.pocket != null } else ways,
                        {
                            it.account == draft.account &&
                                (it.account != null || it.mode == draft.mode)
                        },
                        onNew,
                    ) {
                        onFilled(panel, draft.paidBy(it))
                    }
                Step.To ->
                    WayTiles(
                        ways.filter { it.pocket != null && it.pocket != draft.from },
                        { it.pocket == draft.to },
                        onNew,
                    ) {
                        onFilled(panel, draft.copy(to = it.pocket))
                    }
            }
        }
    }
}

/** The next step comes in from the right as the last one leaves; [way] is -1 for going back. */
private fun slideOver(way: Int): ContentTransform =
    (slideInHorizontally(tween(260)) { it / 4 * way } + fadeIn(tween(200))) togetherWith
        (slideOutHorizontally(tween(200)) { -it / 5 * way } + fadeOut(tween(120)))

@Composable
private fun CategoryTiles(
    draft: EntryDraft,
    picks: List<QuickPick>,
    onNew: () -> Unit,
    onPick: (EntryDraft) -> Unit,
) {
    val out = draft.direction == Direction.Out
    val choices = remember(picks, out) { categoryChoices(picks, out) }
    TileGrid(
        choices.map { Tile(it.name, { CategoryDisc(it.name, 48.dp) }) },
        choices.indexOfFirst { it.name.equals(draft.category.trim(), ignoreCase = true) },
        onNew = onNew,
    ) {
        onPick(draft.picked(choices[it]))
    }
}

/** Ways to pay, or pockets to move money between. */
@Composable
private fun WayTiles(
    ways: List<Way>,
    isPicked: (Way) -> Boolean,
    onNew: () -> Unit,
    onPick: (Way) -> Unit,
) =
    TileGrid(
        ways.map { way ->
            if (way.account == null) Tile(way.mode.label, { IconDisc(way.mode.icon, 48.dp) })
            else
                Tile(
                    way.account.shortAccount(),
                    { AccountDisc(way.account, way.mode, 48.dp) },
                    way.mode.label,
                )
        },
        ways.indexOfFirst(isPicked),
        newLabel = "Add account",
        onNew = onNew,
    ) {
        onPick(ways[it])
    }
