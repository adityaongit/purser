package dev.adityaongit.expenses.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {
    @Test
    fun csvQuotesBlocksFormulasAndCarriesTheBalance() {
        assertEquals("'=IMPORTXML(1)", csvCell("=IMPORTXML(1)"))
        assertEquals("\"a, \"\"b\"\"\"", csvCell("a, \"b\""))
        val rows =
            listOf(
                entry("2026-12-01", Kind.IN, 2000_00, at = 1).copy(id = "i1", time = "09:05"),
                entry("2026-12-02", Kind.OUT, 1500_50, "v", item = "Cement")
                    .copy(id = "i2", mode = PayMode.UPI, time = "18:30"),
            )
        assertEquals(
            "Date,Time,Type,Party,Category,Amount,Mode,Account,To account,Note,Balance,ID\r\n" +
                "2026-12-01,09:05,Cash In,,,2000,,,,,2000,i1\r\n" +
                "2026-12-02,18:30,Cash Out,Shop,Cement,1500.5,UPI,,,,499.5,i2\r\n",
            csv(lines(rows), listOf(Party("v", "p", "Shop"))),
        )
    }

    @Test
    fun csvAllPutsTheBookFirst() {
        val a = Book(id = "a", name = "Ghar", settingsJson = BookSettings().encode())
        val b = Book(id = "b", name = "Shaadi, Delhi", settingsJson = BookSettings().encode())
        val rows =
            listOf(
                Entry(
                    id = "x",
                    bookId = "a",
                    date = "2026-01-02",
                    kind = Kind.OUT,
                    item = "Tea",
                    amount = 50_00,
                    time = "10:00",
                ),
                Entry(
                    id = "y",
                    bookId = "b",
                    date = "2026-01-01",
                    kind = Kind.OUT,
                    item = "Venue",
                    amount = 1000_00,
                    time = "11:00",
                ),
            )
        assertEquals(
            "Book,Date,Time,Type,Party,Category,Amount,Mode,Account,To account,Note,Balance,ID\r\n" +
                "Ghar,2026-01-02,10:00,Cash Out,,Tea,50,,,,,-50,x\r\n" +
                "\"Shaadi, Delhi\",2026-01-01,11:00,Cash Out,,Venue,1000,,,,,-1000,y\r\n",
            csvAll(listOf(a, b), rows, emptyList()),
        )
    }

    @Test
    fun csvImportRoundTripsAndNeverDuplicates() {
        val ghar = Book(id = "a", name = "Ghar", settingsJson = BookSettings().encode())
        val shop = Party("v", "a", "Shop")
        val rows =
            listOf(
                Entry(
                    id = "x",
                    bookId = "a",
                    date = "2026-01-02",
                    kind = Kind.OUT,
                    item = "=Tea, hot",
                    amount = 50_00,
                    time = "10:00",
                    mode = PayMode.CASH,
                    note = "2 cups",
                ),
                Entry(
                    id = "y",
                    bookId = "a",
                    date = "2026-01-03",
                    kind = Kind.CREDIT,
                    partyId = "v",
                    amount = 1200_50,
                    time = "11:00",
                ),
                Entry(
                    id = "z",
                    bookId = "a",
                    date = "2026-01-04",
                    kind = Kind.LENT,
                    partyId = "v",
                    amount = 300_00,
                    time = "12:00",
                ),
            )
        val text = "\uFEFF" + csvAll(listOf(ghar), rows, listOf(shop))
        // Into an empty phone: the book, the party and both entries come back as they were.
        val fresh = planCsvImport(parseCsv(text), emptyList(), emptyList(), emptyList(), null)
        assertEquals(listOf("Ghar"), fresh.books.map { it.name })
        assertEquals(listOf("Shop"), fresh.parties.map { it.name })
        assertEquals(emptyList<String>(), fresh.skipped)
        val back = fresh.added.associateBy { it.id }
        assertEquals("=Tea, hot", back["x"]!!.item)
        assertEquals(PayMode.CASH, back["x"]!!.mode)
        assertEquals("10:00", back["x"]!!.time)
        assertEquals(Kind.CREDIT, back["y"]!!.kind)
        assertEquals(1200_50L, back["y"]!!.amount)
        assertEquals(Kind.LENT, back["z"]!!.kind)
        assertEquals(fresh.parties.single().id, back["y"]!!.partyId)
        // Into the phone that has them: nothing new, nothing changed.
        val again = planCsvImport(parseCsv(text), listOf(ghar), listOf(shop), rows, null)
        assertEquals(
            0,
            again.added.size + again.updated.size + again.books.size + again.parties.size,
        )
    }

    @Test
    fun csvImportReadsOtherFilesAndSaysWhatItSkipped() {
        val book = Book(id = "a", name = "Ghar", settingsJson = BookSettings().encode())
        val text =
            "Remark,Amount,Date\n" +
                "Milk,-60,05/01/2026\n" +
                "Salary,\"50,000\",31-01-2026\n" +
                "Bad,abc,05/01/2026\n" +
                "Bad date,10,someday\n"
        val p = planCsvImport(parseCsv(text), listOf(book), emptyList(), emptyList(), book)
        assertEquals(
            listOf(Kind.OUT to 60_00L, Kind.IN to 50_000_00L),
            p.added.map { it.kind to it.amount },
        )
        assertEquals(listOf("2026-01-05", "2026-01-31"), p.added.map { it.date })
        assertEquals(listOf("Row 4: no amount", "Row 5: date “someday” not understood"), p.skipped)
    }

    @Test
    fun csvCellStopsEveryStartOfAFormula() {
        listOf("+1+1", "@SUM(A1)", "-1+1", "\t=1", "\r=1").forEach {
            assertEquals(it, '\'', csvCell(it).trimStart('"')[0])
        }
        // A plain negative number stays a number.
        assertEquals("-50", csvCell("-50"))
    }

    @Test
    fun csvCellGuardsAFormulaBehindSpacesOrALineBreak() {
        listOf(" =1+1", "  @SUM(A1)", "\n=1+1").forEach {
            assertEquals(it, '\'', csvCell(it).trimStart('"')[0])
        }
    }

    private val ghar = Book(id = "a", name = "Ghar", settingsJson = BookSettings().encode())
    private val tea =
        entry("2026-01-02", Kind.OUT, 50_00, item = "Tea")
            .copy(id = "x", bookId = "a", note = "2 cups", time = "10:00", mode = PayMode.UPI)

    @Test
    fun aRenamedBookIsStillTheOneItsRowsBelongTo() {
        val text = csvAll(listOf(ghar), listOf(tea), emptyList())
        val renamed = ghar.copy(name = "Home")
        val plan = planCsvImport(parseCsv(text), listOf(renamed), emptyList(), listOf(tea), null)
        assertEquals(CsvPlan(), plan)
    }

    @Test
    fun columnsTheFileLeavesOutKeepWhatWasThere() {
        val text = "ID,Date,Type,Amount\nx,2026-01-02,Cash Out,60\n"
        val plan = planCsvImport(parseCsv(text), listOf(ghar), emptyList(), listOf(tea), ghar)
        assertEquals(
            tea.copy(amount = 60_00),
            plan.updated.single().copy(updatedAt = tea.updatedAt),
        )
    }

    @Test
    fun rowsTheAppCouldNotReadBackAreSkipped() {
        val text = "Date,Amount,Note\n9999-01-01,10,a\n2026-01-01,10,${"a".repeat(10_001)}\n"
        val plan = planCsvImport(parseCsv(text), listOf(ghar), emptyList(), emptyList(), ghar)
        assertEquals(0, plan.entries.size)
        assertEquals(2, plan.skipped.size)
    }
}
