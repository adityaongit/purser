package dev.adityaongit.expenses.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import java.io.File
import java.io.InputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The longest side of a stored photo: a bill stays readable, at about 200 KB. */
private const val MAX_SIDE = 1600

private const val DAY = 86_400_000L

/**
 * Photos of bills, in a folder that backups carry with the database. An entry has a file's name.
 */
object Bills {
    fun dir(context: Context) = File(context.filesDir, "bills")

    /** Only the last part of [name] counts: one from a backup can't point outside the folder. */
    private fun file(context: Context, name: String) =
        File(dir(context).apply { mkdirs() }, File(name).name)

    /** Copies a picked or captured image in, scaled down and upright. Returns its file name. */
    suspend fun import(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val open = { context.contentResolver.openInputStream(uri)!! }
                val bitmap =
                    if (Build.VERSION.SDK_INT >= 28)
                        decodeUpright(ImageDecoder.createSource(context.contentResolver, uri))
                    // Android 8: sideways photos stay so without another library; rare enough.
                    else decodeSmall(MAX_SIDE, open)!!
                val name = "${UUID.randomUUID()}.jpg"
                file(context, name).outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it)
                }
                name
            }
                .getOrNull()
        }

    /** The photo called [name], about as large as [maxSide], or null when it is gone. */
    suspend fun load(context: Context, name: String, maxSide: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            file(context, name).takeIf { it.isFile }?.let { decodeSmall(maxSide, it::inputStream) }
        }

    /**
     * Deletes photos no entry points at any more, once they are a day old (so Undo can still bring
     * them back).
     */
    fun cleanup(context: Context, inUse: Set<String>) {
        val dayAgo = System.currentTimeMillis() - DAY
        dir(context).listFiles()?.forEach {
            if (it.name !in inUse && it.lastModified() < dayAgo) it.delete()
        }
    }
}

@RequiresApi(28)
private fun decodeUpright(source: ImageDecoder.Source): Bitmap =
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val scale = MAX_SIDE.toFloat() / max(info.size.width, info.size.height)
        if (scale < 1)
            decoder.setTargetSize(
                (info.size.width * scale).roundToInt().coerceAtLeast(1),
                (info.size.height * scale).roundToInt().coerceAtLeast(1),
            )
    }

/** Decodes at a half, a quarter and so on, so a large photo is never in memory whole. */
private fun decodeSmall(maxSide: Int, open: () -> InputStream): Bitmap? {
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, size) }
    val times = max(size.outWidth, size.outHeight) / maxSide
    val options =
        BitmapFactory.Options().apply { inSampleSize = Integer.highestOneBit(max(times, 1)) }
    return open().use { BitmapFactory.decodeStream(it, null, options) }
}
