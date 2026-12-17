package com.unicornmath.app.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.unicornmath.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A newer build published on GitHub Releases. */
data class Release(val build: Int, val apkUrl: String, val notes: String, val sizeBytes: Long)

/**
 * In-app updater: asks the GitHub API for the latest release of this repo, compares its build
 * number with the installed versionCode, downloads the APK and hands it to the system installer.
 * The only network use of the app. Fails silently when offline.
 */
object Updater {
    private const val APK_NAME = "UnicornMath.apk"

    /** Parses the build number from a release name like "Unicorn Math build 42". */
    fun buildNumber(name: String?, tag: String?): Int? =
        Regex("build\\s*#?(\\d+)", RegexOption.IGNORE_CASE).find(name ?: "")?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("(\\d+)$").find(tag ?: "")?.groupValues?.get(1)?.toIntOrNull()

    suspend fun check(currentBuild: Int = BuildConfig.VERSION_CODE): Release? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest").openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "UnicornMath-Android")
            }
            try {
                if (conn.responseCode != 200) return@withContext null
                val obj = JSONObject(conn.inputStream.bufferedReader().readText())
                val build = buildNumber(obj.optString("name"), obj.optString("tag_name")) ?: return@withContext null
                val assets = obj.optJSONArray("assets") ?: return@withContext null
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name") == APK_NAME && build > currentBuild) {
                        return@withContext Release(build, a.getString("browser_download_url"), obj.optString("body"), a.optLong("size"))
                    }
                }
                null
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun dir(context: Context) = File(context.cacheDir, "updates").apply { mkdirs() }

    /** Removes downloaded APKs that are not newer than the installed app. */
    fun cleanup(context: Context, currentBuild: Int = BuildConfig.VERSION_CODE) {
        dir(context).listFiles()?.forEach { f ->
            val b = Regex("(\\d+)").find(f.name)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            if (b <= currentBuild || f.name.endsWith(".part")) f.delete()
        }
    }

    /** Downloads the APK, reporting progress 0..1. Returns the file, or null on failure. */
    suspend fun download(context: Context, rel: Release, onProgress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        val d = dir(context)
        d.listFiles()?.forEach { it.delete() } // only one download kept
        val part = File(d, "UnicornMath-${rel.build}.apk.part")
        val out = File(d, "UnicornMath-${rel.build}.apk")
        try {
            var url = URL(rel.apkUrl)
            var conn: HttpURLConnection
            var redirects = 0
            while (true) {
                conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000
                    readTimeout = 20000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "UnicornMath-Android")
                }
                val code = conn.responseCode
                if (code in 300..399 && redirects++ < 5) {
                    url = URL(url, conn.getHeaderField("Location"))
                    conn.disconnect()
                    continue
                }
                if (code != 200) { conn.disconnect(); return@withContext null }
                break
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: rel.sizeBytes
            conn.inputStream.use { input ->
                part.outputStream().use { o ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            conn.disconnect()
            if (!part.renameTo(out)) return@withContext null
            out
        } catch (_: Exception) {
            part.delete()
            null
        }
    }

    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /** Opens the "install unknown apps" switch for this app. */
    fun openInstallPermission(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { context.startActivity(intent) } catch (_: Exception) {
            context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
