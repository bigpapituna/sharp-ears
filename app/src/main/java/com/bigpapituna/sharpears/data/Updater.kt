package com.bigpapituna.sharpears.data

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.edit
import com.bigpapituna.sharpears.BuildConfig
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.AppUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/*
 * 2.38.3, the in-app update (engine/AppUpdate.kt has the rules): GitHub's latest release read at most once a day, the APK
 * downloaded into cache/update/, checked to be this app and newer, then handed to Android's installer, which asks the person
 * to tap Install (and, the first time, to allow updates from Sharp Ears). Android itself refuses an APK not signed like this one.
 */
object Updater {
    private const val PREFS = "app-update"
    private const val CHECKED_DAY = "checkedDay"
    private const val LATEST = "latestJson"
    private const val LATER_VERSION = "laterVersion"
    private const val LATER_DAY = "laterDay"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun today() = System.currentTimeMillis() / 86_400_000L

    /** The release to ask about now, or null. Reads GitHub at most once a day; a failed read asks about nothing. */
    suspend fun check(c: Context): AppUpdate.Release? = withContext(Dispatchers.IO) {
        val p = prefs(c)
        if (p.getLong(CHECKED_DAY, -1) != today()) {
            runCatching { get(AppUpdate.LATEST_URL) }.onSuccess { body -> p.edit { putString(LATEST, body); putLong(CHECKED_DAY, today()) } }
                .onFailure { Log.d(TAG, "update: check failed (${it.javaClass.simpleName})") }
        }
        val latest = p.getString(LATEST, null)?.let(AppUpdate::parse)
        latest.takeIf { AppUpdate.ask(it, BuildConfig.VERSION_NAME, p.getString(LATER_VERSION, null), p.getLong(LATER_DAY, 0), today()) }
            ?.also { Log.d(TAG, "update: ${it.version} available (on ${BuildConfig.VERSION_NAME})") }
    }

    fun later(c: Context, version: String) {
        prefs(c).edit { putString(LATER_VERSION, version); putLong(LATER_DAY, today()) }
        Log.d(TAG, "update: $version later")
    }

    /** Downloads [r]'s APK, telling [progress] 0..1; returns the file once it is checked to be this app at [r]'s version or newer. */
    suspend fun download(c: Context, r: AppUpdate.Release, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(c.cacheDir, "update").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "sharp-ears-${r.version}.apk")
        var url = URL(r.apkUrl)
        var conn: HttpURLConnection
        var hops = 0
        while (true) {   // GitHub answers with a redirect to its file host; follow it only to GitHub's hosts
            conn = (url.openConnection() as HttpURLConnection).apply { instanceFollowRedirects = false; connectTimeout = 15_000; readTimeout = 30_000 }
            if (conn.responseCode in 300..399 && hops++ < 5) {
                val next = conn.getHeaderField("Location") ?: error("redirect without a location")
                require(AppUpdate.trusted(next)) { "redirect off GitHub" }
                conn.disconnect(); url = URL(next); continue
            }
            break
        }
        check(conn.responseCode == 200) { "HTTP ${conn.responseCode}" }
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: r.bytes
        conn.inputStream.use { input ->
            out.outputStream().use { o ->
                val buf = ByteArray(64 * 1024); var done = 0L; var n: Int
                while (input.read(buf).also { n = it } >= 0) {
                    o.write(buf, 0, n); done += n
                    if (total > 0) progress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        conn.disconnect()
        val info = c.packageManager.getPackageArchiveInfo(out.path, 0)
        check(info?.packageName == c.packageName) { "not Sharp Ears" }
        check(!AppUpdate.newer(BuildConfig.VERSION_NAME, info?.versionName ?: "")) { "not newer" }
        Log.d(TAG, "update: ${r.version} downloaded, ${out.length()} bytes")
        out
    }

    /** Opens Android's installer on [apk]. */
    fun install(c: Context, apk: File) {
        val uri = FileProvider.getUriForFile(c, "${c.packageName}.files", apk)
        c.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        Log.d(TAG, "update: installer opened")
    }

    private fun get(url: String): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json"); setRequestProperty("User-Agent", "SharpEars-app")
        }
        try {
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            return c.inputStream.bufferedReader().use { it.readText().take(512 * 1024) }
        } finally { c.disconnect() }
    }
}
