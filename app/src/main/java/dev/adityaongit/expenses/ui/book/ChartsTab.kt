package dev.adityaongit.expenses.ui.book

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.ChartPieSlice
import com.adamglin.phosphoricons.bold.Money
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.CategorySpend
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.accountSpends
import dev.adityaongit.expenses.data.categories
import dev.adityaongit.expenses.data.categorySpends
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.monthly
import dev.adityaongit.expenses.data.spent
import dev.adityaongit.expenses.data.summary
import dev.adityaongit.expenses.ui.category.CategoryDisc
import dev.adityaongit.expenses.ui.kit.BigMoney
import dev.adityaongit.expenses.ui.kit.EmptyState
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.Gutter
import dev.adityaongit.expenses.ui.kit.Hint
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.MoneyRow
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.Pill
import dev.adityaongit.expenses.ui.kit.PlainCard
import dev.adityaongit.expenses.ui.kit.bleed
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.monthLabel
import dev.adityaongit.expenses.ui.kit.shortMonthLabel
import dev.adityaongit.expenses.ui.kit.thisMonth
import dev.adityaongit.expenses.ui.settings.AccountDisc
import dev.adityaongit.expenses.ui.settings.icon
import dev.adityaongit.expenses.ui.settings.shortAccount
import dev.adityaongit.expenses.ui.theme.Money
import dev.adityaongit.expenses.ui.theme.Tabular
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * The book's Charts tab: where the money went by category and account, this month or in all, and
 * cash out month by month. Tap a category or account to see its entries through [onOpen].
 */
@Composable
fun ChartsTab(
    book: Book,
    entries: List<Entry>,
    state: LazyListState,
    pad: PaddingValues,
    onBudget: () -> Unit,
    onOpen: (EntryFilter, Period) -> Unit,
) {
    val s = book.settings
    val sum = remember(entries, s) { summary(entries, s) }
    val months = remember(entries) { monthly(entries) }
    // "2026-12", or null for everything.
    var month by rememberSaveable { mutableStateOf<String?>(thisMonth()) }
    val period = remember(month) { month?.let(Period::month) ?: Period() }
    fun of(isoMonth: String) = entries.filter { it.date.startsWith(isoMonth) }
    val some = remember(entries, month) { month?.let(::of) ?: entries }
    val before =
        remember(entries, month) {
            month?.let { "${YearMonth.parse(it).minusMonths(1)}" }?.let { spent(of(it)) } ?: 0
        }
    // A budget only makes sense against the time it is for: one month, or the whole book.
    val cats =
        remember(some, s) {
            categorySpends(
                some,
                if ((month != null) == s.budgetMonthly) s.categoryBudgets else emptyMap(),
            )
        }
    val accounts = remember(some) { accountSpends(some) }
    val modes =
        remember(some) { some.filter { it.account != null }.associate { it.account!! to it.mode } }
    val total = cats.sumOf { it.spent }

    LazyColumn(
        Modifier.fillMaxSize(),
        state,
        listPadding(pad),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") { LargeTitle("Charts") }
        if (entries.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    PhosphorIcons.Bold.ChartPieSlice,
                    "Nothing to chart yet",
                    "Charts appear once you add entries.",
                )
            }
            return@LazyColumn
        }
        item(key = "range") {
            // Newest first, so this month and the last few are in reach without scrolling.
            val all = (months.map { it.first } + thisMonth()).distinct().sortedDescending()
            LazyRow(
                Modifier.bleed(),
                contentPadding = PaddingValues(horizontal = Gutter),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(all) { m ->
                    Pill(
                        if (m == thisMonth()) "This month"
                        else monthLabel(m).removeSuffix(" ${YearMonth.now().year}"),
                        on = m == month,
                    ) {
                        month = m
                    }
                }
                item { Pill("All time", on = month == null) { month = null } }
            }
        }
        item(key = "cats") {
            Column(Modifier.bleed(16.dp)) {
                if (total == 0L)
                    Hint(
                        if (month == null) "Nothing spent yet."
                        else "Nothing spent in ${monthLabel(month!!)}.",
                        Modifier.padding(20.dp),
                    )
                else {
                    Donut(cats, total, if (before > 0) total - before else null)
                    val shades = shades()
                    cats.forEachIndexed { i, c ->
                        ShareRow(
                            c,
                            total,
                            shades.getOrElse(i) {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        ) {
                            onOpen(
                                EntryFilter(categories = setOf(c.name)),
                                period,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        if (accounts.isNotEmpty())
            item(key = "accounts") {
                PaidFrom(accounts, modes) { onOpen(it, period) }
            }
        if (months.isNotEmpty()) item(key = "months") { MonthChart(months) }
        item(key = "budget") { BudgetCard(sum, onBudget) }
    }
}

/** What went out of each account. [modes] has those that are named, by how they paid. */
@Composable
private fun PaidFrom(
    accounts: List<Pair<String, Long>>,
    modes: Map<String, PayMode?>,
    onOpen: (EntryFilter) -> Unit,
) = Column {
    GroupHeader("Paid from", large = true)
    accounts.forEach { (name, spent) ->
        if (name in modes)
            PageRow(onClick = { onOpen(EntryFilter(accounts = setOf(name))) }) {
                MoneyRow(
                    name.shortAccount(),
                    modes[name]?.label,
                    money(spent),
                    leading = { AccountDisc(name, modes[name]) },
                )
            }
        else {
            // An entry with no account named is under its mode's own name.
            val mode = PayMode.entries.find { it.label == name }
            PageRow(
                onClick = { onOpen(EntryFilter(kind = Kind.OUT, modes = setOfNotNull(mode))) }
            ) {
                MoneyRow(
                    name,
                    null,
                    money(spent),
                    leading = { IconDisc(mode?.icon ?: PhosphorIcons.Bold.Money) },
                )
            }
        }
    }
}

/** Shades for the ring, darkest for the largest share; everything past them is grey. */
@Composable
private fun shades(): List<Color> =
    MaterialTheme.colorScheme.let { c ->
        listOf(1f, 0.76f, 0.55f, 0.38f, 0.24f).map { lerp(c.surfaceContainer, c.tertiary, it) }
    }

/**
 * Spending as a ring, the five largest categories in shades of blue and the rest in grey, with the
 * total inside. [change] is the difference from the month before.
 */
@Composable
private fun Donut(cats: List<CategorySpend>, total: Long, change: Long?) {
    var shown by remember { mutableStateOf(false) }
    val sweep by
        animateFloatAsState(
            if (shown) 1f else 0f,
            tween(600, easing = FastOutSlowInEasing),
            label = "ring",
        )
    LaunchedEffect(Unit) { shown = true }
    val c = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val shades = shades()
    val top = cats.filter { it.spent > 0 }.take(shades.size)
    val slices =
        top.mapIndexed { i, x -> shades[i] to x.spent } +
            (c.surfaceContainerHighest to total - top.sumOf { it.spent })
    Box(
        Modifier.fillMaxWidth().padding(vertical = 24.dp).semantics {
            contentDescription =
                "Spent ${money(total)}: " +
                    top.joinToString { "${it.name} ${share(it.spent, total)}" }
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(190.dp)) {
            val w = 18.dp.toPx()
            val gap = if (slices.size > 1) 2.5f else 0f
            var at = -90f
            slices.forEach { (color, spent) ->
                val a = spent.toFloat() / total * 360f * sweep
                if (a > gap)
                    drawArc(
                        color,
                        at + gap / 2,
                        a - gap,
                        false,
                        Offset(w / 2, w / 2),
                        Size(size.width - w, size.height - w),
                        style = Stroke(w),
                    )
                at += a
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Spent", style = type.bodyMedium, color = c.onSurfaceVariant)
            BigMoney(total, type.headlineMedium, Modifier.widthIn(max = 138.dp))
            if (change != null && change != 0L)
                Text(
                    "${money(abs(change))} ${if (change > 0) "more" else "less"}",
                    style = type.labelMedium.merge(Tabular),
                    color = c.onSurfaceVariant,
                )
        }
    }
}

/**
 * The last six months as bars. Tap a bar to read its month; the newest is picked at first. Bars
 * grow from zero when they appear.
 */
@Composable
private fun MonthChart(all: List<Pair<String, Long>>) {
    // Always six slots ending at the latest month, so one month of data is a bar, not a slab.
    val byMonth = all.toMap()
    val last = YearMonth.parse(all.last().first)
    val months =
        (5 downTo 0).map {
            "${last.minusMonths(it.toLong())}".let { m -> m to (byMonth[m] ?: 0L) }
        }
    var picked by rememberSaveable(months.last().first) { mutableStateOf(months.last().first) }
    val max = months.maxOf { it.second }.coerceAtLeast(1)
    val (pm, pv) = months.firstOrNull { it.first == picked } ?: months.last()

    PlainCard {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Cash out by month",
                Modifier.padding(bottom = 12.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                monthLabel(pm),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(money(pv), style = MaterialTheme.typography.headlineMedium.merge(Tabular))
            Row(
                Modifier.fillMaxWidth().height(168.dp).padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                months.forEach { (m, v) ->
                    var shown by remember { mutableStateOf(false) }
                    val fraction by
                        animateFloatAsState(if (shown) v.toFloat() / max else 0f, label = "bar")
                    LaunchedEffect(Unit) { shown = true }
                    val selected = m == pm
                    Column(
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .selectable(selected, role = Role.Tab, onClick = { picked = m })
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${monthLabel(m)}, ${money(v)}"
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                Modifier.widthIn(max = 36.dp)
                                    .fillMaxWidth()
                                    .fillMaxHeight(fraction.coerceAtLeast(0.02f))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.tertiary
                                        else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.32f),
                                        MaterialTheme.shapes.small,
                                    )
                            )
                        }
                        Text(
                            shortMonthLabel(m),
                            Modifier.padding(top = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color =
                                if (selected) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/** "32%", or "<1%" for a little. */
private fun share(part: Long, total: Long): String {
    val percent = (part * 100f / total).roundToInt()
    return if (percent == 0 && part > 0) "<1%" else "$percent%"
}

/**
 * A category's spending, with its shade in the ring, its share, or how it stands against its
 * budget.
 */
@Composable
private fun ShareRow(c: CategorySpend, total: Long, shade: Color, onClick: () -> Unit) {
    val over = c.over > 0
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = "Show entries", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryDisc(c.name)
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(
                c.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(shade, CircleShape))
                Text(
                    when {
                        over -> "${money(c.over)} over budget"
                        c.budget > 0 -> "${money(c.budget - c.spent)} left"
                        else -> share(c.spent, total)
                    },
                    Modifier.padding(start = 7.dp),
                    style = MaterialTheme.typography.bodyMedium.merge(Tabular),
                    color = if (over) Money.owe else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(money(c.spent), style = MaterialTheme.typography.titleMedium.merge(Tabular))
    }
}
