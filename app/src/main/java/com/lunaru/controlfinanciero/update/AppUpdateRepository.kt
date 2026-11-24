package com.lunaru.controlfinanciero.update

import android.util.Log
import com.lunaru.controlfinanciero.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Metadata of the latest published release. */
data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String,
)

/**
 * Reads the latest release from GitHub Releases.
 *
 * The repository is configured through the `UPDATE_REPO` entry in `.env` (exposed
 * as [BuildConfig.UPDATE_REPO], format `owner/name`). Each release must upload the
 * APK as an asset and use a numeric tag equal to the app's `versionCode` (e.g. `5`).
 *
 * Returns `null` on any problem (missing config, offline, malformed response) so the
 * caller never blocks the app because of a failed check.
 */
class AppUpdateRepository {

    private val tag = "AppUpdateRepository"

    suspend fun fetchLatestRelease(): UpdateInfo? = withContext(Dispatchers.IO) {
        val repo = BuildConfig.UPDATE_REPO.trim()
        if (repo.isBlank() || !repo.contains("/")) {
            Log.w(tag, "UPDATE_REPO no está configurado o es inválido: '$repo'")
            return@withContext null
        }

        var connection: HttpURLConnection? = null
        try {
            val url = URL("https://api.github.com/repos/$repo/releases/latest")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ControlFinanciero-Updater")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                Log.w(tag, "GitHub respondió HTTP ${connection.responseCode}")
                return@withContext null
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)

            val versionCode = parseVersionCode(json.optString("tag_name"))
                ?: return@withContext null
            val versionName = json.optString("name").ifBlank { json.optString("tag_name") }
            val notes = json.optString("body")
            val apkUrl = findApkUrl(json) ?: return@withContext null

            UpdateInfo(
                versionCode = versionCode,
                versionName = versionName,
                apkUrl = apkUrl,
                notes = notes,
            )
        } catch (e: Exception) {
            Log.e(tag, "Error consultando la última versión", e)
            null
        } finally {
            connection?.disconnect()
        }
    }

    /** First asset whose name ends with `.apk`. */
    private fun findApkUrl(json: JSONObject): String? {
        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            if (name.endsWith(".apk", ignoreCase = true)) {
                val url = asset.optString("browser_download_url")
                if (url.isNotBlank()) return url
            }
        }
        return null
    }
}

/** Numeric `versionCode` from a tag such as `3` or `v3`. Null if not numeric. */
internal fun parseVersionCode(rawTag: String?): Int? {
    val cleaned = rawTag?.trim()?.removePrefix("v")?.removePrefix("V") ?: return null
    return cleaned.toIntOrNull()
}
