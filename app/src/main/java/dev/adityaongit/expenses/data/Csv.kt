package dev.adityaongit.expenses.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.first

/** Makes Excel read names in Hindi and other scripts correctly. */
const val BYTE_ORDER_MARK = "\uFEFF"

// ---- Export ----

// Time and ID let an import bring rows back as they were: a row whose ID exists updates it.
private val Header =
    ("Date,Time,Type,Party,Category,Amount,Mode,Account,To account,Note,Balance,ID").split(',')

private fun rows(lines: List<Line>, partyNames: Map<String, String>): List<List<String>> =
    lines.asReversed().map { (e, balance) ->
        listOf(
            e.date,
            e.clock,
            e.kind.label,
            partyNames[e.partyId].orEmpty(),
            e.item,
            plainMoney(e.amount),
            e.mode?.label.orEmpty(),
            e.account.orEmpty(),
            e.toAccount.orEmpty(),
            e.note,
            plainMoney(balance),
            e.id,
        )
    }

fun csvText(rows: List<List<String>>): String =
    rows.joinToString("\r\n", postfix = "\r\n") { row ->
        row.joinToString(",", transform = ::csvCell)
    }

/** The [lines] of a book, oldest first. Opens in Sheets and Excel. */
fun csv(lines: List<Line>, parties: List<Party>): String =
    csvText(listOf(Header) + rows(lines, parties.names()))

/** Every book in one file, with the book's name first on each row. */
fun csvAll(books: List<Book>, entries: List<Entry>, parties: List<Party>): String {
    val byBook = entries.groupBy { it.bookId }
    val names = parties.names()
    val rows = books.flatMap { b ->
        rows(lines(byBook[b.id].orEmpty()), names).map { listOf(b.name) + it }
    }
    return csvText(listOf(listOf("Book") + Header) + rows)
}

/** [books] with all their entries, as the one file that Settings and Drive write. */
suspend fun Store.csvOf(books: List<Book>): String =
    csvAll(books, allEntries().first(), allParties().first())

/** What a spreadsheet takes for the start of a formula. */
private const val FORMULA = "=+-@\t\r\n"

/** Spaces in front don't stop one. */
private fun String.startsFormula() = firstOrNull { it != ' ' }?.let { it in FORMULA } ?: false

/** Quotes when needed, and keeps text that starts like a formula from running as one. */
fun csvCell(value: String): String {
    val v = if (value.startsFormula() && value.toBigDecimalOrNull() == null) "'$value" else value
    return if (v.any { it in ",\"\n\r" }) "\"" + v.replace("\"", "\"\"") + "\"" else v
}

// ---- Import ----

/** Splits CSV text into rows of cells: quotes, doubled quotes and line breaks in quotes. */
fun parseCsv(text: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    fun endCell() {
        row += cell.toString()
        cell.clear()
    }
    fun endRow() {
        endCell()
        if (row.any { it.isNotBlank() }) rows += row
        row = mutableListOf()
    }
    val s = text.removePrefix(BYTE_ORDER_MARK)
    var i = 0
    while (i < s.length) {
        val c = s[i++]
        when {
            quoted && c == '"' && s.getOrNull(i) == '"' -> {
                cell.append('"')
                i++
            }
            c == '"' -> quoted = !quoted
            quoted -> cell.append(c)
            c == ',' -> endCell()
            // "\r\n" ends the row twice; the second one is blank, so it is dropped.
            c == '\n' || c == '\r' -> endRow()
            else -> cell.append(c)
        }
    }
    endRow()
    return rows
}

/** True when the file names each row's book, as "Export CSV" in Settings writes it. */
fun hasBooks(rows: List<List<String>>): Boolean =
    rows.firstOrNull().orEmpty().any { it.trim().equals("Book", ignoreCase = true) }

/** What a CSV import will save: new books and parties, and entries to add or update. */
data class CsvPlan(
    val books: List<Book> = emptyList(),
    val parties: List<Party> = emptyList(),
    val added: List<Entry> = emptyList(),
    val updated: List<Entry> = emptyList(),
    /** "Row 7: no amount", for the rows left out. */
    val skipped: List<String> = emptyList(),
) {
    val entries: List<Entry>
        get() = added + updated
}

/** The longest text a cell may have. Android can't read back a row of megabytes. */
private const val MAX_CELL = 10_000

/** Why a row is left out. */
private class Skip(val why: String) : Exception(why)

/**
 * Plans the import of a CSV's [rows] as this app exports it. Other column orders work too: they are
 * found by name. Rows go to the book in their Book column, or to [into]. A row whose ID is already
 * in that book updates it, so importing the same file twice adds nothing. What the file has no
 * column for stays as it is. [books] are those of every business; new ones go to [business].
 */
fun planCsvImport(
    rows: List<List<String>>,
    books: List<Book>,
    parties: List<Party>,
    entries: List<Entry>,
    into: Book?,
    business: String = FIRST_BUSINESS,
): CsvPlan {
    val head = rows.firstOrNull().orEmpty().map { it.trim().lowercase() }
    fun column(vararg names: String) = head.indexOfFirst { it in names }
    val bookAt = column("book")
    val dateAt = column("date")
    val timeAt = column("time")
    val typeAt = column("type", "entry type")
    val partyAt = column("party", "contact", "contact name")
    val categoryAt = column("category")
    val amountAt = column("amount")
    val modeAt = column("mode", "payment mode")
    val accountAt = column("account")
    val toAccountAt = column("to account")
    val noteAt = column("note", "remark")
    val idAt = column("id")
    if (dateAt < 0 || amountAt < 0) return CsvPlan(skipped = listOf("No Date and Amount columns"))

    // Of two books with one name, the open business's wins.
    val booksByName =
        books
            .sortedBy { it.businessId == business }
            .associateByTo(mutableMapOf()) { it.name.lowercase() }
    val booksById = books.associateBy { it.id }
    val partiesByName = parties.associateByTo(mutableMapOf()) { it.bookId to it.name.lowercase() }
    val entriesById = entries.associateBy { it.id }
    val newBooks = mutableListOf<Book>()
    val newParties = mutableListOf<Party>()
    val added = mutableListOf<Entry>()
    val updated = mutableListOf<Entry>()
    val seen = mutableSetOf<String>()

    /** The book called [name], or the one that has the row already and was renamed since. */
    fun bookOf(name: String, known: Entry?): Book {
        val has = booksById[known?.bookId]
        if (has != null && (has.name.equals(name, true) || name.lowercase() !in booksByName))
            return has
        return booksByName.getOrPut(name.lowercase()) {
            Book(name = name, settingsJson = BookSettings().encode(), businessId = business)
                .also(newBooks::add)
        }
    }

    fun partyNamed(name: String, bookId: String): Party =
        partiesByName.getOrPut(bookId to name.lowercase()) {
            Party(bookId = bookId, name = name).also(newParties::add)
        }

    fun read(row: List<String>) {
        fun cell(at: Int) = row.getOrNull(at)?.trim().orEmpty().withoutFormulaGuard()

        if (row.any { it.length > MAX_CELL }) throw Skip("a cell is too long")
        val bookName = cell(bookAt)
        val id = cell(idAt)
        val known = entriesById[id]
        val book =
            (if (bookName.isEmpty()) into else bookOf(bookName, known)) ?: throw Skip("no book")
        if (id.isNotEmpty() && !seen.add(id)) throw Skip("same ID as an earlier row")
        val date = parseDate(cell(dateAt)) ?: throw Skip("date “${cell(dateAt)}” not understood")
        val rawAmount = cell(amountAt).replace("₹", "").replace(" ", "")
        val amount = parseMoney(rawAmount.trimStart('-', '−')) ?: 0
        if (amount == 0L) throw Skip("no amount")
        val kind =
            when {
                typeAt >= 0 -> parseKind(cell(typeAt))
                // Without a Type column, a minus sign means money out.
                rawAmount.startsWith('-') || rawAmount.startsWith('−') -> Kind.OUT
                else -> Kind.IN
            }
                ?: throw Skip(
                    "type “${cell(typeAt)}” is not Cash In, Cash Out, Udhaar taken, Udhaar given or Transfer"
                )

        val old = known?.takeIf { it.bookId == book.id }
        // An ID from another book, or none, gets a fresh one.
        val freshId = if (id.isEmpty() || known != null) newId() else id
        fun <T> column(at: Int, was: T?, read: (String) -> T?): T? =
            if (at < 0) was else cell(at).ifEmpty { null }?.let(read)

        val partyId = column(partyAt, old?.partyId) { partyNamed(it, book.id).id }
        if (kind.isUdhaar && partyId == null) throw Skip("udhaar needs a party")
        val entry =
            (old ?: Entry(freshId, book.id, date, kind, amount = amount)).copy(
                date = date,
                time = parseTime(cell(timeAt)) ?: old?.time,
                kind = kind,
                amount = amount,
                partyId = partyId,
                item = column(categoryAt, old?.item) { it }.orEmpty(),
                note = column(noteAt, old?.note) { it }.orEmpty(),
                mode = column(modeAt, old?.mode, ::parseMode).takeIf { !kind.isUdhaar },
                account = column(accountAt, old?.account) { it }.takeIf { !kind.isUdhaar },
                toAccount = column(toAccountAt, old?.toAccount) { it }.takeIf { kind == Kind.MOVE },
            )
        if (old == null) added += entry
        else if (entry != old) updated += entry.copy(updatedAt = System.currentTimeMillis())
    }

    val skipped = buildList {
        rows.drop(1).forEachIndexed { i, row ->
            try {
                read(row)
            } catch (e: Skip) {
                add("Row ${i + 2}: ${e.why}")
            }
        }
    }
    return CsvPlan(newBooks, newParties, added, updated, skipped)
}

/** Takes off the quote mark that [csvCell] put before text that starts like a formula. */
private fun String.withoutFormulaGuard() =
    if (startsWith('\'') && drop(1).startsFormula()) drop(1) else this

private val DateFormats =
    listOf("yyyy-MM-dd", "d/M/yyyy", "d-M-yyyy", "d.M.yyyy").map(DateTimeFormatter::ofPattern)

private fun parseDate(s: String): String? = DateFormats.firstNotNullOfOrNull { f ->
    runCatching { LocalDate.parse(s, f) }.getOrNull()?.takeIf { it.year in Years }?.toString()
}

private val TimeFormats =
    listOf("H:mm", "h:mm a").map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }

/** "09:05" or "9:05 pm" as "HH:mm". */
private fun parseTime(s: String): String? = TimeFormats.firstNotNullOfOrNull { f ->
    runCatching { LocalTime.parse(s.uppercase(), f).toString() }.getOrNull()
}

private fun parseMode(s: String): PayMode? =
    PayMode.entries.find { it.label.equals(s, ignoreCase = true) }

private fun parseKind(s: String): Kind? =
    when (s.lowercase()) {
        "cash in",
        "in",
        "credit in",
        "+" -> Kind.IN
        "cash out",
        "out",
        "-",
        "−" -> Kind.OUT
        "udhaar",
        "udhaar taken",
        "credit" -> Kind.CREDIT
        "udhaar given",
        "lent" -> Kind.LENT
        "transfer" -> Kind.MOVE
        else -> null
    }
