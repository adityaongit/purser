package dev.adityaongit.expenses.ui.report

import android.content.Context
import android.graphics.pdf.PdfDocument
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.BookSummary
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.Line
import dev.adityaongit.expenses.data.Party
import dev.adityaongit.expenses.data.categories
import dev.adityaongit.expenses.data.categoryWise
import dev.adityaongit.expenses.data.csv
import dev.adityaongit.expenses.data.csvText
import dev.adityaongit.expenses.data.dayWise
import dev.adityaongit.expenses.data.dues
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.lines
import dev.adityaongit.expenses.data.modeWise
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.data.monthly
import dev.adityaongit.expenses.data.names
import dev.adityaongit.expenses.data.partyWise
import dev.adityaongit.expenses.data.plainMoney
import dev.adityaongit.expenses.data.summary
import dev.adityaongit.expenses.ui.book.dueText
import dev.adityaongit.expenses.ui.entry.sign
import dev.adityaongit.expenses.ui.kit.dateLabel
import dev.adityaongit.expenses.ui.kit.monthLabel
import dev.adityaongit.expenses.ui.kit.today
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The most of a book's name that goes in a file's: Android stops at 255 bytes. */
private const val MAX_NAME = 60

/** What a report covers. [of] and [last] head the first and last columns of a summary. */
enum class ReportType(val title: String, val hint: String, val of: String, val last: String) {
    All("All entries report", "Every entry with the balance after it", "", ""),
    Day("Day-wise summary", "Day-wise total in, out and balance", "Date", "Balance"),
    Party("Party-wise summary", "Party-wise total in, out and what you owe", "Party", "You owe"),
    Category("Category-wise summary", "In and out for each category", "Category", "Net"),
    Mode("Payment modes summary", "In and out by cash, UPI, card and bank", "Mode", "Net"),
}

/**
 * What a report is made of: the [entries] asked for, out of [all] of the book's. Balances and dues
 * count them all, whatever is asked for.
 */
class ReportData(
    val book: Book,
    val all: List<Entry>,
    val entries: List<Entry>,
    val parties: List<Party>,
) {
    val isWhole: Boolean
        get() = entries.size == all.size

    /** The entries asked for with the book's balance after each, newest first. */
    fun lines(): List<Line> {
        val asked = entries.mapTo(HashSet()) { it.id }
        return lines(all).filter { it.entry.id in asked }
    }
}

/** A summary report: its headings, then a row for each day, party, category or mode. */
private fun ReportData.table(type: ReportType, amount: (Long) -> String): List<List<String>> {
    val rows =
        when (type) {
            ReportType.All -> error("Not a summary")
            ReportType.Day -> dayWise(entries, all)
            ReportType.Party -> partyWise(entries, parties, all)
            ReportType.Category -> categoryWise(entries)
            ReportType.Mode -> modeWise(entries)
        }
    return listOf(listOf(type.of, "Total in", "Total out", type.last)) +
        rows.map {
            listOf(it.label, amount(it.cashIn), amount(it.cashOut), amount(it.balance ?: it.net))
        }
}

/** A report as CSV, for Excel. Amounts are plain numbers so Excel can sum them. */
fun ReportData.csv(type: ReportType): String =
    if (type == ReportType.All) csv(lines(), parties) else csvText(table(type, ::plainMoney))

/** Writes a report as an A4 PDF. [filters] says which entries are in it. */
suspend fun ReportData.writePdf(context: Context, type: ReportType, filters: String): File =
    withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val pdf = PdfWriter(doc)
        pdf.title(book.name)
        pdf.muted("${type.title} · $filters · ${dateLabel(today())}")
        pdf.gap(14f)
        pdf.overview(summary(entries, book.settings), isWhole)
        if (type == ReportType.All) pdf.everything(this@writePdf)
        else {
            pdf.heading(type.title)
            table(type, ::money).forEachIndexed { i, row ->
                pdf.table(row, bold = i == 0)
            }
        }
        pdf.finish()
        val safe =
            book.name.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().take(MAX_NAME).ifBlank {
                APP_NAME
            }
        val file = File(context.reportsDir(), "$safe ${type.title}.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        file
    }

/** The totals and, for a [whole] book, what is owed and how its budget stands. */
private fun PdfWriter.overview(sum: BookSummary, whole: Boolean) {
    heading("Overview")
    row("Total in (+)", money(sum.cashIn))
    row("Total out (−)", money(sum.cashOut))
    row("Net balance", money(sum.net), bold = true)
    if (!whole) return
    if (sum.owed > 0) row("Udhaar, you owe", money(sum.owed))
    if (sum.advance > 0) row("Paid in advance", money(sum.advance))
    if (sum.budget > 0) {
        row("Cost so far (out + owed)", money(sum.cost))
        row(if (sum.month != null) "Budget for this month" else "Budget", money(sum.budget))
        row(
            if (sum.left < 0) "Over budget" else "Left in budget",
            money(abs(sum.left)),
            bold = true,
        )
    }
}

/** Months, categories and parties, then every entry with the balance after it. */
private fun PdfWriter.everything(data: ReportData) {
    val entries = data.entries
    fun section(title: String, rows: List<Pair<String, String>>) {
        if (rows.isEmpty()) return
        heading(title)
        rows.forEach { (label, value) -> row(label, value) }
    }
    val dues = dues(data.all)
    val involved = entries.mapNotNull { it.partyId }.toSet()
    section("Cash out by month", monthly(entries).map { (m, sum) -> monthLabel(m) to money(sum) })
    section("Spending by category", categories(entries).map { (c, sum) -> c to money(sum) })
    section(
        "Parties",
        data.parties.filter { it.id in involved }.map { it.name to dueText(dues[it.id] ?: 0) },
    )

    val names = data.parties.names()
    heading("All entries")
    columns(listOf("Date", "Details", "Amount", "Balance"), bold = true)
    data.lines().asReversed().forEach { (e, balance) ->
        val sign = if (e.kind == Kind.OUT) "−" else e.kind.sign
        columns(
            listOf(e.date, details(e, names[e.partyId]), sign + money(e.amount), money(balance))
        )
    }
}

/** Everything about an entry on one line. */
private fun details(e: Entry, partyName: String?): String =
    listOfNotNull(
            e.kind.label,
            e.item,
            partyName,
            e.account ?: e.mode?.label,
            e.toAccount?.let { "to $it" },
            e.note.replace("\n", " · "),
        )
        .filter { it.isNotBlank() }
        .joinToString(" · ")
