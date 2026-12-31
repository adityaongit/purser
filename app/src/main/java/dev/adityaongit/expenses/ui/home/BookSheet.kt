package dev.adityaongit.expenses.ui.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Bold
import com.adamglin.phosphoricons.bold.Equals
import com.adamglin.phosphoricons.bold.Plus
import dev.adityaongit.expenses.LocalApp
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Business
import dev.adityaongit.expenses.ui.kit.BookIcon
import dev.adityaongit.expenses.ui.kit.Choice
import dev.adityaongit.expenses.ui.kit.ChoiceRow
import dev.adityaongit.expenses.ui.kit.GroupHeader
import dev.adityaongit.expenses.ui.kit.IconDisc
import dev.adityaongit.expenses.ui.kit.NameSheet
import dev.adityaongit.expenses.ui.kit.SearchField
import dev.adityaongit.expenses.ui.kit.Sheet
import dev.adityaongit.expenses.ui.kit.watch

/**
 * Picks one of [books], under the name of its business when there are several. [canAdd] offers a
 * new book in each business. [onDefault] is a first choice, for no book in particular.
 */
@Composable
fun BookSheet(
    title: String,
    books: List<Book>,
    onDismiss: () -> Unit,
    current: Book? = null,
    canAdd: Boolean = false,
    onDefault: (() -> Unit)? = null,
    onPick: (Book) -> Unit,
) {
    val app = LocalApp.current
    val businesses = watch(initial = emptyList()) { app.store.businesses() }
    var query by remember { mutableStateOf("") }
    var addingTo by remember { mutableStateOf<Business?>(null) }
    addingTo?.let { business ->
        val name = if (businesses.size > 1) "New book in ${business.name}" else "New book"
        return NameSheet(name, null, "Book name", null, { addingTo = null }) {
            val new = newBook(it, books, business.id)
            app.make(new)
            onPick(new)
        }
    }
    val found = findBooks(query, books, businesses)
    Sheet(title, onDismiss) {
        if (businesses.size > 1 || books.size > 7) SearchField(query, "Search books") { query = it }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            if (onDefault != null && query.isBlank())
                item {
                    val default =
                        Choice(
                            "Use the default",
                            leading = { IconDisc(PhosphorIcons.Bold.Equals) },
                        )
                    ChoiceRow(default, current == null, onDefault)
                }
            businesses.forEach { business ->
                val own = found.filter { it.businessId == business.id }
                // A new book is offered while browsing, and when the search finds none.
                val offerNew = canAdd && (query.isBlank() || found.isEmpty())
                if (own.isEmpty() && !offerNew) return@forEach
                if (businesses.size > 1)
                    item { GroupHeader(business.name, modifier = Modifier.padding(start = 16.dp)) }
                items(own, key = { it.id }) {
                    val choice = Choice(it.name, leading = { BookIcon(it) })
                    ChoiceRow(choice, it.id == current?.id) { onPick(it) }
                }
                if (offerNew)
                    item {
                        val new =
                            Choice("New book", leading = { IconDisc(PhosphorIcons.Bold.Plus) })
                        ChoiceRow(new, false) { addingTo = business }
                    }
            }
        }
    }
}

/** The books whose own name, or that of their business, has [typed] in it. */
fun findBooks(typed: String, books: List<Book>, businesses: List<Business>): List<Book> {
    val q = typed.trim()
    val whole = businesses.filter { it.name.contains(q, ignoreCase = true) }.map { it.id }
    return books.filter { it.name.contains(q, ignoreCase = true) || it.businessId in whole }
}
