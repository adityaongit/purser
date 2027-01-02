package dev.adityaongit.expenses.data

import android.content.Context
import dev.adityaongit.expenses.APP_NAME
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Looks for a newer version on GitHub, where the app is published. The request says nothing about
// the user, their books or the phone. The browser downloads the new APK and Android installs it,
// which it does only when it is signed with the same key as this one.

private const val LATEST = "https://api.github.com/repos/adityaongit/purser/releases/latest"
private const val DOWNLOADS = "https://github.com/adityaongit/purser/releases/download/"

/** The most of an answer that is read. A usual one is a hundredth of this. */
private const val MAX_ANSWER = 500_000L

/** How many changes are shown. */
private const val MAX_NEWS = 6

/** A version newer than this one: what changed, and where its APK is. */
data class Update(val version: String, val news: List<String>, val apk: String)

@Serializable
private data class Release(
    @SerialName("tag_name") val tag: String,
    val body: String? = null,
    val assets: List<Asset> = emptyList(),
)

@Serializable private data class Asset(@SerialName("browser_download_url") val url: String)

private val GitHubJson = Json { ignoreUnknownKeys = true }

val Context.appVersion: String
    get() = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

/** The latest release if it is newer than this app, else null. Throws when GitHub can't be read. */
suspend fun findUpdate(context: Context): Update? =
    withContext(Dispatchers.IO) { readUpdate(askGitHub(), context.appVersion) }

private fun askGitHub(): String {
    val c = URL(LATEST).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        // Android's own would name the phone's model.
        c.setRequestProperty("User-Agent", APP_NAME)
        if (c.responseCode != 200) throw IOException("GitHub said no (${c.responseCode})")
        return c.inputStream.use { it.readAtMost(MAX_ANSWER).decodeToString() }
    } finally {
        c.disconnect()
    }
}

/** Reads GitHub's [answer]. A release without an APK of this app's own is no update. */
internal fun readUpdate(answer: String, current: String): Update? {
    val release = GitHubJson.decodeFromString<Release>(answer)
    val version = release.tag.removePrefix("v")
    val apk = release.assets.map { it.url }.find { it.startsWith(DOWNLOADS) && it.endsWith(".apk") }
    if (apk == null || !isNewer(version, current)) return null
    return Update(version, newsIn(release.body.orEmpty()), apk)
}

/** The list in the release's notes, as plain text. */
private fun newsIn(notes: String): List<String> =
    notes
        .lines()
        .filter { it.startsWith("- ") }
        .map { it.drop(2).replace(Regex("""\[(.+?)]\(.+?\)"""), "$1").replace(Regex("[*`]"), "") }
        .take(MAX_NEWS)

/** By number, part by part: 1.10 comes after 1.9. */
internal fun isNewer(version: String, than: String): Boolean {
    fun parts(v: String) = v.split('.').map { it.toIntOrNull() ?: 0 }
    val (a, b) = parts(version) to parts(than)
    val first =
        (0 until maxOf(a.size, b.size)).map { a.getOrElse(it) { 0 } - b.getOrElse(it) { 0 } }
    return (first.find { it != 0 } ?: 0) > 0
}
