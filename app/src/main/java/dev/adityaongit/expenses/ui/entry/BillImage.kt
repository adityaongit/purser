package dev.adityaongit.expenses.ui.entry

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.toArgb
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.data.Book
import dev.adityaongit.expenses.data.Entry
import dev.adityaongit.expenses.data.Kind
import dev.adityaongit.expenses.data.PayMode
import dev.adityaongit.expenses.data.isUdhaar
import dev.adityaongit.expenses.data.label
import dev.adityaongit.expenses.data.money
import dev.adityaongit.expenses.ui.report.fit
import dev.adityaongit.expenses.ui.report.paint
import dev.adityaongit.expenses.ui.report.reportsDir
import dev.adityaongit.expenses.ui.theme.LightBlue
import dev.adityaongit.expenses.ui.theme.LightMoney
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val WIDTH = 1080
private const val HEIGHT = 1240
private const val EDGE = 64f

/** Draws an entry as a bill: a PNG to send on WhatsApp. */
suspend fun writeBill(context: Context, book: Book, e: Entry, partyName: String?): File =
    withContext(Dispatchers.IO) {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        Bill(Canvas(bitmap)).draw(book, e, partyName)
        val file = File(context.reportsDir(), "entry-${e.date}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        file
    }

/** A white card on blue, written from the top down. */
private class Bill(private val canvas: Canvas) {
    private val card = RectF(EDGE, EDGE, WIDTH - EDGE, HEIGHT - EDGE)
    private val left = card.left + 56f
    private val right = card.right - 56f
    private val ink = LightBlue.onSurface
    private val muted = LightBlue.onSurfaceVariant
    private var y = card.top + 300f

    fun draw(book: Book, e: Entry, partyName: String?) {
        canvas.drawColor(LightBlue.primary.toArgb())
        canvas.drawRoundRect(card, 28f, 28f, paint(1f, LightBlue.surface))

        canvas.drawText(book.name, left, card.top + 110f, paint(52f, ink, bold = true))
        canvas.drawText(e.kind.label, left, card.top + 170f, paint(36f, muted))
        endText(whenLabel(e), card.top + 170f, paint(36f, muted))
        rule(card.top + 215f)

        row("Party", partyName)
        row("For", e.item)
        if (e.kind == Kind.MOVE) {
            row("From", e.account ?: e.mode?.label)
            row("To", e.toAccount)
        } else {
            row("Mode", e.mode?.label)
            row(if (e.mode == PayMode.CARD) "Card" else "Account", e.account)
        }
        val note = e.note.lines().filter { it.isNotBlank() }.take(4)
        note.forEachIndexed { i, line -> row(if (i == 0) "Note" else "", line) }
        if (e.kind.isUdhaar) row("Status", "Not paid yet")

        rule(y - 20f)
        y += 70f
        canvas.drawText("Amount", left, y, paint(38f, muted))
        val color = if (e.kind == Kind.IN) LightMoney.paid else ink
        endText(money(e.amount), y + 10f, paint(76f, color, bold = true))

        val foot = paint(30f, muted).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("Made with $APP_NAME", WIDTH / 2f, card.bottom - 56f, foot)
    }

    private fun row(label: String, value: String?) {
        if (value.isNullOrBlank()) return
        val paint = paint(38f, ink)
        canvas.drawText(label, left, y, paint(34f, muted))
        endText(paint.fit(value, right - left - 260f), y, paint)
        y += 84f
    }

    private fun endText(text: String, y: Float, paint: Paint) =
        canvas.drawText(text, right - paint.measureText(text), y, paint)

    private fun rule(y: Float) =
        canvas.drawLine(
            left,
            y,
            right,
            y,
            paint(1f, LightBlue.outlineVariant).apply { strokeWidth = 3f },
        )
}
