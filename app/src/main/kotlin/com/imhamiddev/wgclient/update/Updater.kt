package com.imhamiddev.wgclient.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class UpdateInfo(
    val version: String,
    val notes: String,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long,
    val sumsUrl: String?,
)

sealed interface UpdateUi {
    data object Idle : UpdateUi
    data object Checking : UpdateUi
    data object UpToDate : UpdateUi
    data class Available(val info: UpdateInfo) : UpdateUi
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateUi
    data class Ready(val info: UpdateInfo, val file: File) : UpdateUi
    data class Failed(val message: String) : UpdateUi
}

/** Checks GitHub Releases for a newer version, downloads the APK, verifies SHA-256 and hands it to the installer. */
object Updater {
    private const val REPO = "imhamiddev/wireguard-android-client"

    /** True when [candidate] is a higher dotted version than [current] ("1.10.0" > "1.9.2"). */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.removePrefix("v").split('.', '-', '+').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Finds the SHA-256 for [fileName] in a `sha256sum` style listing. */
    fun parseChecksum(listing: String, fileName: String): String? =
        listing.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && it.substringAfterLast('/').trim() == fileName }
            ?.substringBefore(' ')?.lowercase()

    suspend fun check(currentVersion: String): UpdateInfo? = withContext(Dispatchers.IO) {
        val json = JSONObject(httpGet("https://api.github.com/repos/$REPO/releases/latest"))
        val tag = json.getString("tag_name").removePrefix("v")
        if (!isNewer(tag, currentVersion)) return@withContext null
        val assets = json.getJSONArray("assets")
        var apk: JSONObject? = null
        var sums: String? = null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val n = a.getString("name")
            if (n.endsWith(".apk")) apk = a
            if (n.equals("SHA256SUMS.txt", ignoreCase = true)) sums = a.getString("browser_download_url")
        }
        val a = apk ?: return@withContext null
        UpdateInfo(tag, json.optString("body"), a.getString("name"), a.getString("browser_download_url"), a.optLong("size"), sums)
    }

    /** Downloads the APK into the cache and verifies its SHA-256 against the release's SHA256SUMS.txt. */
    suspend fun download(ctx: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val sumsUrl = info.sumsUrl ?: error("Release has no SHA256SUMS.txt; refusing to install an unverified update")
        val expected = parseChecksum(httpGet(sumsUrl), info.apkName) ?: error("No checksum listed for ${info.apkName}")

        val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, info.apkName)
        val conn = open(info.apkUrl)
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.apkSize
        val md = MessageDigest.getInstance("SHA-256")
        conn.inputStream.use { input ->
            out.outputStream().use { os ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    os.write(buf, 0, n)
                    md.update(buf, 0, n)
                    done += n
                    if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        val actual = md.digest().joinToString("") { "%02x".format(it) }
        if (actual != expected) {
            out.delete()
            error("Checksum mismatch; the download was discarded")
        }
        out
    }

    /** Opens the system installer; sends the user to the "install unknown apps" setting first if needed. */
    fun install(ctx: Context, file: File) {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("User-Agent", "wireguard-android-client")
        setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream, */*")
        if (responseCode !in 200..299) error("HTTP $responseCode")
    }

    private fun httpGet(url: String): String = open(url).inputStream.bufferedReader().use { it.readText() }
}
