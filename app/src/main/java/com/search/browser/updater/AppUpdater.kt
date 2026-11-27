package com.search.browser.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.search.browser.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseUpdate(
    val tagName: String,
    val versionName: String,
    val releaseName: String,
    val changelog: String,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed class UpdateState {
    data object Idle : UpdateState()
    data object Checking : UpdateState()
    data object UpToDate : UpdateState()
    data class Available(val update: ReleaseUpdate) : UpdateState()
    data class Downloading(
        val update: ReleaseUpdate,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateState()
    data class ReadyToInstall(val update: ReleaseUpdate, val apkFile: File) : UpdateState()
    data class Error(val message: String) : UpdateState()
}

/**
 * Self-updater backed by GitHub Releases for Varuncreates27/Search-Fork.
 * Checks /releases/latest, compares semantic versions, streams the signed APK with progress,
 * and launches Android's package installer via FileProvider.
 */
object AppUpdater {
    const val REPO_OWNER = "Varuncreates27"
    const val REPO_NAME = "Search-Fork"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    suspend fun fetchLatestRelease(): Result<ReleaseUpdate?> = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Search-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@withContext Result.failure(IllegalStateException("GitHub returned HTTP $code"))
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "").trim()
            val cleanRemote = normalizeVersion(tagName)
            val cleanCurrent = normalizeVersion(BuildConfig.VERSION_NAME)
            if (cleanRemote.isBlank() || !isNewerVersion(cleanRemote, cleanCurrent)) {
                return@withContext Result.success(null)
            }

            val assets = json.optJSONArray("assets")
            var apkUrl = ""
            var apkName = "Search-$tagName.apk"
            var apkSize = 0L
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "")
                        apkName = name
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }
            if (apkUrl.isBlank()) {
                return@withContext Result.success(null)
            }

            Result.success(
                ReleaseUpdate(
                    tagName = tagName,
                    versionName = cleanRemote,
                    releaseName = json.optString("name", tagName).ifBlank { tagName },
                    changelog = json.optString("body", "").trim(),
                    apkUrl = apkUrl,
                    apkName = apkName,
                    apkSizeBytes = apkSize,
                    htmlUrl = json.optString(
                        "html_url",
                        "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest"
                    )
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadApk(
        context: Context,
        update: ReleaseUpdate,
        onProgress: (progress: Float, downloaded: Long, total: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Clean previous cached update APKs
            updatesDir.listFiles()?.forEach { it.delete() }
            val outFile = File(updatesDir, "Search-${update.versionName}.apk")

            // Follow GitHub -> objects.githubusercontent.com redirects explicitly
            var currentUrl = update.apkUrl
            var conn: HttpURLConnection? = null
            for (redirects in 0..6) {
                val next = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "Search-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = next.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = next.getHeaderField("Location")
                    next.disconnect()
                    if (loc.isNullOrBlank()) throw IllegalStateException("Empty redirect location")
                    currentUrl = URL(URL(currentUrl), loc).toString()
                } else {
                    conn = next
                    break
                }
            }
            val activeConn = conn ?: throw IllegalStateException("Too many redirects")
            if (activeConn.responseCode !in 200..299) {
                val errCode = activeConn.responseCode
                activeConn.disconnect()
                throw IllegalStateException("Download failed (HTTP $errCode)")
            }

            val total = activeConn.contentLengthLong.takeIf { it > 0 } ?: update.apkSizeBytes
            var downloaded = 0L
            var lastEmit = 0L

            BufferedInputStream(activeConn.inputStream).use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        downloaded += n
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 80L || (total > 0 && downloaded >= total)) {
                            lastEmit = now
                            val pct = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                            onProgress(pct, downloaded, total)
                        }
                    }
                    output.flush()
                }
            }
            activeConn.disconnect()

            if (!outFile.exists() || outFile.length() < 64_000L) {
                outFile.delete()
                throw IllegalStateException("Downloaded APK is incomplete")
            }
            onProgress(1f, outFile.length(), outFile.length())
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Launches Android's system package installer for the downloaded APK.
     * Returns true if the installer launched, or false if the user was sent to grant
     * "Install unknown apps" permission first.
     */
    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }

        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    fun normalizeVersion(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore("-").substringBefore("+")

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = normalizeVersion(remote).split(".").map { it.toIntOrNull() ?: 0 }
        val cParts = normalizeVersion(current).split(".").map { it.toIntOrNull() ?: 0 }
        val len = maxOf(rParts.size, cParts.size)
        for (i in 0 until len) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) String.format("%.2f MB", mb)
        else String.format("%.0f KB", bytes / 1024.0)
    }
}
