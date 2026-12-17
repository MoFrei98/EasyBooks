package com.example.easybooks.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

/**
 * Liest die Releases von Easy Books auf GitHub und lädt APKs herunter. Ohne Konto und ohne
 * Token: Das Repository ist öffentlich, GitHub erlaubt 60 Abfragen pro Stunde und Gerät.
 */
class GitHubReleases(private val repository: String = REPOSITORY) {

    /** Die letzten Releases, neueste zuerst. */
    suspend fun releases(): List<ReleaseInfo> = withContext(Dispatchers.IO) {
        val connection = open("https://api.github.com/repos/$repository/releases?per_page=30")
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("GitHub antwortet mit $code")
            parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    /** Lädt [url] nach [target]; [onProgress] bekommt den Anteil von 0 bis 1. */
    suspend fun download(url: String, target: File, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val connection = open(url)
        connection.setRequestProperty("Accept", "application/octet-stream")
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw IOException("Download antwortet mit $code")
            val total = connection.contentLengthLong
            target.parentFile?.mkdirs()
            val partial = File(target.path + ".part")
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
            if (total > 0 && partial.length() != total) throw IOException("Download unvollständig")
            if (!partial.renameTo(target)) throw IOException("Download konnte nicht gespeichert werden")
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            // Downloads leiten auf einen anderen Server um (ebenfalls https).
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "EasyBooks-Android")
        }

    companion object {
        const val REPOSITORY = "MoFrei98/EasyBooks"
        const val RELEASES_PAGE = "https://github.com/$REPOSITORY/releases"

        fun parse(json: String): List<ReleaseInfo> {
            val array = JSONArray(json)
            return (0 until array.length()).map { i ->
                val release = array.getJSONObject(i)
                val assets = release.optJSONArray("assets") ?: JSONArray()
                val apk = (0 until assets.length())
                    .map { assets.getJSONObject(it) }
                    .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                ReleaseInfo(
                    tag = release.optString("tag_name"),
                    title = release.optString("name").ifBlank { release.optString("tag_name") },
                    notes = release.optString("body"),
                    preRelease = release.optBoolean("prerelease"),
                    draft = release.optBoolean("draft"),
                    apkUrl = apk?.optString("browser_download_url")?.takeIf { it.isNotBlank() },
                    apkName = apk?.optString("name"),
                    apkSize = apk?.optLong("size") ?: 0L,
                    published = release.optString("published_at"),
                )
            }
        }
    }
}
