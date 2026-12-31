package dev.adityaongit.expenses.ui.report

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.adityaongit.expenses.ui.theme.LightBlue
import java.io.File

// What is printed is on white paper whatever the theme, so it takes the light theme's colours.

fun paint(size: Float, color: Color, bold: Boolean = false): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color.toArgb()
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

/** [text], cut short with an ellipsis when it is wider than [width]. */
fun Paint.fit(text: String, width: Float): String =
    TextUtils.ellipsize(text, TextPaint(this), width, TextUtils.TruncateAt.END).toString()

/** Where files made to be shared go; Android clears it when it needs the room. */
fun Context.reportsDir(): File = File(cacheDir, "reports").apply { mkdirs() }

/** Writes lines top to bottom, starting a new A4 page when one fills. */
class PdfWriter(private val doc: PdfDocument) {
    private val pageW = 595
    private val pageH = 842
    private val margin = 48f
    private var pageNo = 0
    private lateinit var page: PdfDocument.Page
    private lateinit var canvas: Canvas
    private var y = 0f

    private val body = paint(10.5f, LightBlue.onSurface)
    private val bold = paint(10.5f, LightBlue.onSurface, bold = true)
    private val muted = paint(10.5f, LightBlue.onSurfaceVariant)
    private val head = paint(13f, LightBlue.primary, bold = true)
    private val big = paint(22f, LightBlue.onSurface, bold = true)
    private val rule = paint(1f, LightBlue.outlineVariant).apply { strokeWidth = 0.7f }

    init {
        newPage()
    }

    private fun newPage() {
        if (pageNo > 0) doc.finishPage(page)
        pageNo++
        page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        canvas = page.canvas
        y = margin
        canvas.drawText(
            "Page $pageNo",
            pageW - margin - muted.measureText("Page $pageNo"),
            pageH - 24f,
            muted,
        )
    }

    private fun need(h: Float) {
        if (y + h > pageH - margin) newPage()
    }

    fun title(t: String) {
        need(30f)
        y += 22f
        canvas.drawText(t, margin, y, big)
        y += 6f
    }

    fun muted(t: String) {
        need(16f)
        y += 14f
        canvas.drawText(t, margin, y, muted)
    }

    fun gap(h: Float) {
        y += h
    }

    fun heading(t: String) {
        need(40f)
        y += 26f
        canvas.drawText(t, margin, y, head)
        y += 6f
        canvas.drawLine(margin, y, pageW - margin, y, rule)
    }

    fun row(label: String, value: String, bold: Boolean = false) {
        need(18f)
        y += 16f
        val p = if (bold) this.bold else body
        canvas.drawText(
            p.fit(label, pageW - 2 * margin - p.measureText(value) - 16f),
            margin,
            y,
            p,
        )
        canvas.drawText(value, pageW - margin - p.measureText(value), y, p)
    }

    /** Four columns: the second is wide, the last two are right-aligned. */
    fun columns(cells: List<String>, bold: Boolean = false) {
        need(18f)
        y += 16f
        val p = if (bold) this.bold else body
        // Date, details, then amount and balance right-aligned in their own columns.
        val amountRight = pageW - margin - 96f
        canvas.drawText(p.fit(cells[0], 72f), margin, y, p)
        canvas.drawText(p.fit(cells[1], amountRight - 90f - (margin + 78f)), margin + 78f, y, p)
        canvas.drawText(cells[2], amountRight - p.measureText(cells[2]), y, p)
        canvas.drawText(cells[3], pageW - margin - p.measureText(cells[3]), y, p)
    }

    /** A label column, then three amounts right-aligned in 110-wide columns. */
    fun table(cells: List<String>, bold: Boolean = false) {
        need(18f)
        y += 16f
        val p = if (bold) this.bold else body
        val col = 110f
        canvas.drawText(p.fit(cells[0], pageW - 2 * margin - 3 * col - 8f), margin, y, p)
        for (i in 1..3) {
            val right = pageW - margin - (3 - i) * col
            canvas.drawText(cells[i], right - p.measureText(cells[i]), y, p)
        }
    }

    fun finish() = doc.finishPage(page)
}
