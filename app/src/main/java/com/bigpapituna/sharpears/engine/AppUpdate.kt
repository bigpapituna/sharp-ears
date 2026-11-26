package com.bigpapituna.sharpears.engine

/*
 * 2.38.3 (Roy, 2026-11-26): the in-app update prompt. The app reads GitHub's latest release of bigpapituna/sharp-ears once a
 * day, and a grown-up is asked "Sharp Ears 2.39.0 is ready" with Update and Later. Android-free (AppUpdateTest); the fetch,
 * download and installer live in data/Updater.kt, the dialog in ui/UpdatePrompt.kt.
 */
object AppUpdate {
    /** The latest release, read from GitHub's API. */
    const val LATEST_URL = "https://api.github.com/repos/bigpapituna/sharp-ears/releases/latest"
    /** Downloads only from GitHub's own release hosts. */
    private val HOSTS = setOf("github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")
    /** "Later" holds a version off for this many days. */
    const val LATER_DAYS = 3L

    /** One release: its version ("2.39.0"), the APK's URL and size, and its notes as plain lines. */
    data class Release(val version: String, val apkUrl: String, val bytes: Long, val notes: String)

    /** The release in GitHub's JSON ([json]), or null when it is a draft, has no APK, or its tag is not a version. */
    fun parse(json: String): Release? {
        val root = runCatching { MiniJson.read(json) }.getOrNull() as? Map<*, *> ?: return null
        if (root["draft"] == true || root["prerelease"] == true) return null
        val version = (root["tag_name"] as? String)?.removePrefix("v")?.takeIf { parts(it) != null } ?: return null
        val apk = (root["assets"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()
            .firstOrNull { (it["name"] as? String)?.endsWith(".apk") == true } ?: return null
        val url = (apk["browser_download_url"] as? String)?.takeIf(::trusted) ?: return null
        return Release(version, url, (apk["size"] as? Long) ?: 0L, plainNotes(root["body"] as? String ?: ""))
    }

    /** [url] is https on GitHub's own hosts. */
    fun trusted(url: String): Boolean = Regex("^https://([^/]+)/").find(url)?.groupValues?.get(1) in HOSTS

    /** [latest] is newer than [current] ("2.38.2" < "2.39.0" < "2.39.10"); an unreadable one never is. */
    fun newer(latest: String, current: String): Boolean {
        val a = parts(latest) ?: return false
        val b = parts(current.substringBefore('-')) ?: return true
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun parts(v: String): List<Int>? = v.split('.').map { it.toIntOrNull() ?: return null }.takeIf { it.size in 2..4 }

    /**
     * Ask about [latest] now: it is newer than [current], and it was not put off with Later ([laterVersion] on [laterDay],
     * epoch days) within [LATER_DAYS] of [today].
     */
    fun ask(latest: Release?, current: String, laterVersion: String?, laterDay: Long, today: Long): Boolean =
        latest != null && newer(latest.version, current) && !(laterVersion == latest.version && today - laterDay < LATER_DAYS)

    /** The release notes as a few plain lines: markdown marks off, headings dropped, at most [max] lines. */
    fun plainNotes(md: String, max: Int = 6): String = md.lines().map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { it.removePrefix("- ").removePrefix("* ").replace("**", "") }
        .take(max).joinToString("\n")
}
