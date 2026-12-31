package dev.adityaongit.expenses.ui.book

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.ClockCounterClockwise
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.back
import dev.adityaongit.expenses.ui.kit.EmptyState
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.LargeTitle
import dev.adityaongit.expenses.ui.kit.PageRow
import dev.adityaongit.expenses.ui.kit.Screen
import dev.adityaongit.expenses.ui.kit.ago
import dev.adityaongit.expenses.ui.kit.dayHeading
import dev.adityaongit.expenses.ui.kit.dayOf
import dev.adityaongit.expenses.ui.kit.listPadding
import dev.adityaongit.expenses.ui.kit.watch

/** Book activity: every add, edit, delete, move and copy, newest first. */
@Composable
fun ActivityScreen(bookId: String, nav: NavController) {
    val app = LocalApp.current
    val log = watch(bookId, initial = emptyList()) { app.store.activity(bookId) }
    Screen("Activity", onBack = { nav.back() }) { pad ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(pad)) {
            item { LargeTitle("Activity") }
            if (log.isEmpty())
                item {
                    EmptyState(
                        PhosphorIcons.Bold.ClockCounterClockwise,
                        "No activity yet",
                        "Adds, edits, deletes and moves show here.",
                    )
                }
            log.groupBy { dayOf(it.at) }
                .forEach { (day, list) ->
                    item(key = "d$day") { GroupHeader(dayHeading(day)) }
                    items(list, key = { "a:${it.id}" }) { a ->
                        PageRow {
                            Row(
                                Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    a.text,
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    ago(a.at),
                                    Modifier.padding(start = 12.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
        }
    }
}
