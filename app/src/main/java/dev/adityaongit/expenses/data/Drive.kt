package dev.adityaongit.expenses.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import dev.adityaongit.expenses.APP_NAME
import dev.adityaongit.expenses.App
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val SCOPE = "https://www.googleapis.com/auth/drive.file"
private const val API = "https://www.googleapis.com/drive/v3/files"
private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
private const val FOLDER = "application/vnd.google-apps.folder"
private const val JSON = "application/json; charset=UTF-8"
private const val WORK = "drive-backup"

/** The app's names, newest first: backups made under the old one are still found. */
private val AppNames = listOf(APP_NAME, "Hisaab")

/** How many dated backups are kept of each kind. */
const val KEEP_BACKUPS = 10

/** A file in Drive. Each request asks only for the fields it needs. */
@Serializable
data class DriveFile(
    val id: String,
    val name: String = "",
    /** ISO time in UTC. */
    val modifiedTime: String = "",
    val size: Long = 0,
    val trashed: Boolean = false,
)

@Serializable internal data class DriveFiles(val files: List<DriveFile> = emptyList())

@Serializable
private data class NewFile(
    val name: String,
    val parents: List<String>? = null,
    val mimeType: String? = null,
)

/** How Drive's answers are read. It sends numbers as text, which Json takes as well. */
internal val DriveJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

/**
 * Asks Google for a Drive token. If the user has to agree first, the result has a resolution to
 * show. Only the drive.file permission is used: the app sees the files it made and nothing else.
 * The Google Cloud project knows the app by package name and signing key, so no key lives in the
 * app.
 */
suspend fun authorizeDrive(context: Context): AuthorizationResult =
    suspendCancellableCoroutine { c ->
        val request =
            AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()
        Identity.getAuthorizationClient(context)
            .authorize(request)
            .addOnSuccessListener { c.resume(it) }
            .addOnFailureListener { c.resumeWithException(it) }
    }

/** The user's Google Drive, with a "Purser Backups" folder in it that they can see. */
class Drive(private val token: String, private val prefs: Prefs) {
    private class NotFound : IOException("Not found in Google Drive")

    private fun <T> request(
        method: String,
        url: String,
        type: String? = null,
        body: ((OutputStream) -> Unit)? = null,
        read: (InputStream) -> T,
    ): T {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection has no PATCH; Google's APIs accept it as an override.
            if (method == "PATCH") {
                c.requestMethod = "POST"
                c.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else c.requestMethod = method
            c.setRequestProperty("Authorization", "Bearer $token")
            c.connectTimeout = 20_000
            c.readTimeout = 60_000
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", type)
                c.setChunkedStreamingMode(0)
                c.outputStream.use(body)
            }
            val code = c.responseCode
            if (code == 404) throw NotFound()
            if (code !in 200..299) throw IOException("Google Drive said no ($code)")
            return c.inputStream.use(read)
        } finally {
            c.disconnect()
        }
    }

    private fun file(s: InputStream): DriveFile = DriveJson.decodeFromString(s.reader().readText())

    private fun find(query: String, max: Int): List<DriveFile> {
        val q = URLEncoder.encode("$query and trashed=false", "UTF-8")
        val fields = "files(id,name,modifiedTime,size)"
        return request(
            "GET",
            "$API?q=$q&orderBy=modifiedTime%20desc&pageSize=$max&fields=$fields",
        ) {
            DriveJson.decodeFromString<DriveFiles>(it.reader().readText()).files
        }
    }

    /** Whether the file [id] is still in Drive and not in its bin. */
    private fun isThere(id: String): Boolean =
        try {
            !request("GET", "$API/$id?fields=id,trashed", read = ::file).trashed
        } catch (_: NotFound) {
            false
        }

    /**
     * The backups folder: the saved one if it is still there, else the one an earlier install made,
     * so a new phone finds the old backups, else a new one.
     */
    private fun folder(): String {
        prefs.driveFolder?.takeIf(::isThere)?.let {
            return it
        }
        val names = AppNames.joinToString(" or ") { "name='$it Backups'" }
        val folder =
            // Not one that someone else made and shared.
            find("mimeType='$FOLDER' and ($names) and 'me' in owners", max = 1).firstOrNull()
                ?: request(
                    "POST",
                    "$API?fields=id",
                    JSON,
                    { it.writeJson(NewFile("$APP_NAME Backups", mimeType = FOLDER)) },
                    ::file,
                )
        prefs.driveFolder = folder.id
        return folder.id
    }

    private fun OutputStream.writeJson(file: NewFile) =
        write(DriveJson.encodeToString(file).toByteArray())

    /**
     * Puts [file] in the folder: over the file [replaceId] names if it is still there, else as a
     * new file. Returns its id.
     */
    fun upload(name: String, mime: String, file: File, replaceId: String?): String {
        if (replaceId != null && isThere(replaceId)) {
            val url = "$UPLOAD/$replaceId?uploadType=media&fields=id"
            return request("PATCH", url, mime, { file.sendTo(it) }, ::file).id
        }
        val folder = folder()
        val part = "part${System.nanoTime()}"
        val send = { out: OutputStream ->
            out.write("--$part\r\nContent-Type: $JSON\r\n\r\n".toByteArray())
            out.writeJson(NewFile(name, parents = listOf(folder)))
            out.write("\r\n--$part\r\nContent-Type: $mime\r\n\r\n".toByteArray())
            file.sendTo(out)
            out.write("\r\n--$part--\r\n".toByteArray())
        }
        val url = "$UPLOAD?uploadType=multipart&fields=id"
        return request("POST", url, "multipart/related; boundary=$part", send, ::file).id
    }

    private fun File.sendTo(out: OutputStream) {
        inputStream().use { it.copyTo(out) }
    }

    /** The backups in the folder whose name ends with [suffix], newest first. */
    fun backups(suffix: String): List<DriveFile> =
        find("'${folder()}' in parents", max = 200).filter { it.name.endsWith(suffix) }

    fun delete(id: String) {
        try {
            request("DELETE", "$API/$id") {}
        } catch (_: NotFound) {}
    }

    fun download(id: String, to: File) {
        request("GET", "$API/$id?alt=media") { input ->
            to.outputStream().use { input.copyTo(it) }
        }
    }
}

/** Runs or stops the scheduled backup, as [Prefs] has it now. */
fun scheduleDriveBackup(app: App) {
    val work = WorkManager.getInstance(app)
    val days = app.prefs.driveDays
    if (!app.prefs.driveOn || days <= 0) {
        work.cancelUniqueWork(WORK)
        return
    }
    val network = if (app.prefs.driveWifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
    val constraints =
        Constraints.Builder().setRequiredNetworkType(network).setRequiresBatteryNotLow(true).build()
    val request =
        PeriodicWorkRequestBuilder<BackupWorker>(days.toLong(), TimeUnit.DAYS)
            .setConstraints(constraints)
            // Connecting makes the first backup itself.
            .setInitialDelay(days.toLong(), TimeUnit.DAYS)
            .build()
    work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
}

/** One at a time: a scheduled backup and one asked for would each make a folder and files. */
private val backingUp = Mutex()

/**
 * One backup to Drive: the full backup and, if chosen, the CSV of every book, each over the same
 * file or as a new dated one. Returns a line for Settings. Never lets an empty book replace a
 * backup that had entries: that is how a wiped phone would wipe its backup.
 */
suspend fun backUpToDrive(app: App, token: String): String = backingUp.withLock {
    withContext(Dispatchers.IO) {
        val prefs = app.prefs
        if (app.store.entryCount() == 0)
            error("No entries on this phone yet, so any backup in Drive was left as it is.")
        val dir = File(app.cacheDir, "drive").apply { mkdirs() }
        try {
            val zip = File(dir, "backup.zip")
            val info = zip.outputStream().use { writeBackup(app, it) }
            val drive = Drive(token, prefs)
            val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm"))

            /** Uploads one [file] and returns the id to replace next time. */
            fun put(kind: String, file: File, mime: String, old: String?): String? {
                val ext = file.extension
                if (prefs.driveReplace) return drive.upload("$APP_NAME $kind.$ext", mime, file, old)
                drive.upload("$APP_NAME $kind $stamp.$ext", mime, file, null)
                drive
                    .backups(".$ext")
                    // Dated ones only: the year starts with a 2.
                    .filter { f -> AppNames.any { f.name.startsWith("$it $kind 2") } }
                    .drop(KEEP_BACKUPS)
                    .forEach { drive.delete(it.id) }
                return old
            }

            prefs.driveZip = put("backup", zip, "application/zip", prefs.driveZip)
            if (prefs.driveCsv) {
                val csv = File(dir, "books.csv")
                csv.writeText(BYTE_ORDER_MARK + app.store.csvOf(app.store.books().first()))
                prefs.driveBooks = put("books", csv, "text/csv", prefs.driveBooks)
            }
            prefs.driveLast = System.currentTimeMillis()
            prefs.driveLastSize = dir.listFiles().orEmpty().sumOf { it.length() }
            prefs.driveError = null
            "Backed up ${plural(info.books, "book")}, ${entriesLabel(info.entries)}"
        } finally {
            dir.deleteRecursively()
        }
    }
}

/** The scheduled backup. If Google wants the user to agree again, it says so in Settings. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val app = applicationContext as App

    override suspend fun doWork(): Result {
        val access =
            try {
                authorizeDrive(app)
            } catch (_: Exception) {
                return Result.retry()
            }
        val token = access.accessToken
        if (access.hasResolution() || token == null)
            return failed("Google Drive needs you to connect again")
        return try {
            backUpToDrive(app, token)
            Result.success()
        } catch (e: IOException) {
            failed(e.message ?: "Network error")
            Result.retry()
        } catch (e: Exception) {
            failed(e.message ?: "Backup failed")
        }
    }

    private fun failed(why: String): Result {
        app.prefs.driveError = why
        return Result.failure()
    }
}
