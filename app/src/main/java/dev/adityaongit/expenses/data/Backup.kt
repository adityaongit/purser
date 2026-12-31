package dev.adityaongit.expenses.data

import android.content.Context
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.App
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalTime
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

/** What a full backup says about itself, so import can check it before touching anything. */
@Serializable
data class BackupInfo(
    /** The app's first name. It stays, so older backups still open. */
    val app: String = BACKUP_ID,
    val schema: Int,
    val createdAt: Long,
    val books: Int,
    val entries: Int,
)

private const val BACKUP_ID = "hisaab"
private const val MANIFEST = "manifest.json"
private const val MAX_MANIFEST = 10_000L

/** Counts what is neither a table nor an index. By its SQL, as SQLite goes by that too. */
private const val NOT_OURS =
    "SELECT COUNT(*) FROM sqlite_master WHERE sql NOT LIKE 'CREATE TABLE %' " +
        "AND sql NOT LIKE 'CREATE INDEX %' AND sql NOT LIKE 'CREATE UNIQUE INDEX %'"

/** Where a backup waits, unpacked, until the user confirms it and the app starts again. */
private class Staged(context: Context) {
    val dir = File(context.filesDir, "restore")
    val db = File(dir, DB_NAME)
    val bills = File(dir, "bills")
    /** Made when the user has confirmed. */
    val ready = File(dir, "ready")

    /** Writes one file of a backup. A small zip can hold far more than the phone has room for. */
    fun unpack(from: InputStream, to: File) {
        to.outputStream().use { from.copyAtMost(dir.usableSpace / 2, it) }
    }
}

/** Writes a full backup to [out]: the database, every bill photo and a manifest, zipped. */
suspend fun writeBackup(app: App, out: OutputStream): BackupInfo {
    val info =
        BackupInfo(
            schema = DB_VERSION,
            createdAt = System.currentTimeMillis(),
            books = app.store.bookCount(),
            entries = app.store.entryCount(),
        )
    ZipOutputStream(out.buffered()).use { zip ->
        zip.putNextEntry(ZipEntry(MANIFEST))
        zip.write(AppJson.encodeToString(BackupInfo.serializer(), info).toByteArray())
        zip.putNextEntry(ZipEntry(DB_NAME))
        app.db.copyTo(zip, app.getDatabasePath(DB_NAME))
        Bills.dir(app).listFiles()?.forEach { photo ->
            zip.putNextEntry(ZipEntry("bills/${photo.name}"))
            photo.inputStream().use { it.copyTo(zip) }
        }
    }
    return info
}

/**
 * Copies the database [file] whole: what is in the write-ahead log goes into it first, and the
 * transaction keeps other writes, and so the next checkpoint, out until the copy is done.
 */
private fun AppDatabase.copyTo(out: OutputStream, file: File) {
    val db = openHelper.writableDatabase
    db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
    db.beginTransaction()
    try {
        file.inputStream().use { it.copyTo(out) }
    } finally {
        db.endTransaction()
    }
}

/**
 * Unpacks a backup and checks it; [applyStagedBackup] swaps it in on the next start. Throws with a
 * message for the user if it is not a backup of this app, is damaged, or is from a newer app.
 */
suspend fun stageBackup(context: Context, input: InputStream): BackupInfo {
    val staged = Staged(context)
    dropStagedBackup(context)
    staged.bills.mkdirs()
    try {
        val info = unpack(input, staged)
        if (info == null || info.app != BACKUP_ID || !staged.db.exists())
            error("This is not a $APP_NAME backup")
        if (info.schema > DB_VERSION)
            error("This backup is from a newer $APP_NAME. Update the app first.")
        return runCatching { readAll(context, staged.db, info) }
            .getOrElse { error("This backup is damaged") }
    } catch (e: Exception) {
        dropStagedBackup(context)
        throw e
    }
}

private fun unpack(input: InputStream, staged: Staged): BackupInfo? {
    var info: BackupInfo? = null
    ZipInputStream(input.buffered()).use { zip ->
        generateSequence { zip.nextEntry }
            .map { it.name }
            .forEach { name ->
                val photo = name.removePrefix("bills/")
                when {
                    name == MANIFEST ->
                        info =
                            AppJson.decodeFromString(
                                BackupInfo.serializer(),
                                zip.readAtMost(MAX_MANIFEST).decodeToString(),
                            )
                    name == DB_NAME -> staged.unpack(zip, staged.db)
                    // Only plain file names, so a zip can't write outside the folder.
                    name != photo && photo.isNotEmpty() && '/' !in photo && photo != ".." ->
                        staged.unpack(zip, File(staged.bills, photo))
                }
            }
    }
    return info
}

/**
 * Opens an unpacked database as the app would and reads it, which also brings an older one up to
 * date. A damaged one throws here, where the user can be told, and not on every start after.
 * Returns [info] with what is really in it.
 */
private suspend fun readAll(context: Context, file: File, info: BackupInfo): BackupInfo {
    check(file.length() > 0)
    val db = AppDatabase.open(context, file.path)
    try {
        check(db.ask("PRAGMA quick_check") == "ok")
        // The app makes no triggers or views, and one would run with every write.
        check(db.ask(NOT_OURS) == "0")
        db.store().readAll()
        val books = db.store().bookCount()
        // Android swaps a file it can't open for an empty one.
        check(books > 0 || info.books == 0)
        return info.copy(books = books, entries = db.store().entryCount())
    } finally {
        db.close()
    }
}

private fun AppDatabase.ask(sql: String): String? =
    openHelper.writableDatabase.query(sql).use { if (it.moveToFirst()) it.getString(0) else null }

/** Reads every row there is, and every date in them, as the pages and the repeats will. */
private suspend fun Store.readAll() {
    books().first().forEach { book ->
        book.settings
        activity(book.id).first()
    }
    // Home always shows one.
    check(businesses().first().isNotEmpty())
    allParties().first()
    accounts().first()
    looks().first()
    captures(Int.MAX_VALUE).first()
    allEntries().first().forEach { e -> check(isDay(e.date) && isClock(e.time)) }
    repeats().first().forEach { r -> check(isDay(r.start) && isDay(r.next) && isClock(r.time)) }
}

private fun isClock(time: String?) = time == null || runCatching { LocalTime.parse(time) }.isSuccess

/** Forgets a staged backup the user didn't confirm. */
fun dropStagedBackup(context: Context) {
    Staged(context).dir.deleteRecursively()
}

/** Marks the staged backup as confirmed, so the next start swaps it in. */
fun confirmStagedBackup(context: Context) {
    Staged(context).ready.createNewFile()
}

/**
 * Swaps a confirmed backup in. Call before the database opens. The database goes last, so a swap
 * that is cut short is picked up again on the next start.
 */
fun applyStagedBackup(context: Context) {
    val staged = Staged(context)
    if (staged.db.exists() && staged.ready.exists()) {
        if (staged.bills.exists()) {
            Bills.dir(context).deleteRecursively()
            staged.bills.renameTo(Bills.dir(context))
        }
        val db = context.getDatabasePath(DB_NAME)
        listOf("-wal", "-shm", "-journal").forEach { File(db.path + it).delete() }
        db.parentFile?.mkdirs()
        staged.db.renameTo(db)
    }
    staged.dir.deleteRecursively()
}
