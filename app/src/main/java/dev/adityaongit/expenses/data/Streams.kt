package dev.adityaongit.expenses.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream

// Reading files from outside, which can be any size.

/** Copies what is left of this to [out], and throws once that is more than [max] bytes. */
fun InputStream.copyAtMost(max: Long, out: OutputStream) {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val n = read(buffer)
        if (n < 0) return
        total += n
        if (total > max) error("This file is too big")
        out.write(buffer, 0, n)
    }
}

/** What is left of this, which must be no more than [max] bytes. */
fun InputStream.readAtMost(max: Long): ByteArray =
    ByteArrayOutputStream().also { copyAtMost(max, it) }.toByteArray()
