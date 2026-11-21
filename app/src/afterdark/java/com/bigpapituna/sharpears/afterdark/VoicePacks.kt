package com.bigpapituna.sharpears.afterdark

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import com.bigpapituna.sharpears.BuildConfig
import com.bigpapituna.sharpears.TAG
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * 2.20 voice packs (docs/PACKS-PLAN.md "Voice packs"): the APK carries only Liam's course narration (app/build.gradle.kts
 * leaves the other course folders out); Claire's, Sienna's and Rory's come as `<voice>.zip` (scripts/voice_packs.py: the
 * voice's course/ folder and its bank) from [BuildConfig.VOICE_PACK_URL], unzipped into `filesDir/coach/<voice>/` with a
 * [OK] marker written last. Every coach lookup asks the pack first ([file], [narration]), then the APK's assets.
 * The download is the app's, not a screen's: it goes on after Settings is left.
 */
internal object VoicePacks {
    /** The marker a complete pack has; a pack without it is ignored and downloaded again. */
    const val OK = ".ok"
    /** What the picker says for a voice with no pack and no course in the APK (the three packs are 53 to 63 MB). */
    const val SIZE = "60 MB"
    /** 2.36.0: the hosted pack versions, beside the zips. */
    const val MANIFEST = "packs.json"
    /** 2.36.0: the installed pack's version, written after its unzip ([install]). */
    const val VERSION = ".version"
    private val NAME = Regex("[a-z_]{1,32}")
    private val HEX = Regex("[0-9a-f]{8}")

    sealed interface State {
        /** Downloading: [fraction] 0..1, or null while the size is not known. */
        data class Loading(val fraction: Float?) : State
        data object Failed : State
    }

    /** The downloads under way or failed, by voice (the picker draws them); a voice absent here is idle. */
    val states = mutableStateMapOf<String, State>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val courses = java.util.concurrent.ConcurrentHashMap<String, Set<String>>()

    /** The app's files dir (CoachHost.open sets it). */
    @Volatile var root: File? = null

    fun ready(voice: String): Boolean = root?.let { ready(it, voice) } == true

    /** [path] ("coach/<voice>/...") as the downloaded file's absolute path when the voice's pack is complete and has it, else as it was (an asset). */
    fun path(path: String): String = root?.let { file(it, path) }?.path ?: path

    /**
     * The narration of [key] in [voice] (CoachGate.narrationOf): the pack's course first, then the APK's ([assets]), then
     * cook-audio's downloaded recipe takes ([local]), as a path ClipPlayer plays.
     */
    fun narration(key: String, forWho: String?, voice: String, assets: Set<String>, heat: Int = com.bigpapituna.sharpears.engine.praise.Heat.DEFAULT,
                  local: Map<String, File> = emptyMap()): String? =
        narration(root, key, forWho, voice, assets, courses, heat, local)

    /**
     * Downloads [voice]'s pack into the files dir, then [done] on the main thread. One at a time per voice; a failure leaves
     * [State.Failed] (the picker's retry) and the pack there before (if any) as it was.
     * 2.36.0: the host's [MANIFEST] names each pack's version; the zip of that version is `<voice>.<version>.zip` and the version
     * is kept beside the pack ([VERSION]), so [checkForUpdates] can tell an older pack. With no manifest (a host from before
     * 2.36.0) it is `<voice>.zip` as before, with no version kept.
     * `// ponytail: no range requests (a broken download starts again) and no WorkManager (the app's own coroutine): packs are ~60 MB.`
     */
    fun download(voice: String, done: () -> Unit) {
        val root = root ?: return
        if (states[voice] is State.Loading) return
        states[voice] = State.Loading(null)
        scope.launch {
            val ok = runCatching {
                fetch(root, voice, manifest()?.get(voice)) { states[voice] = State.Loading(it) }
            }.onFailure { Log.w(TAG, "coach: pack $voice did not download: $it") }.isSuccess
            courses.remove(voice)
            main.post {
                if (ok) { states.remove(voice); done() } else states[voice] = State.Failed
            }
        }
    }

    /** One pack's download and install ([install]); [progress] gets 0..1, or null while the size is not known. */
    private fun fetch(root: File, voice: String, version: String?, progress: (Float?) -> Unit) {
        val url = BuildConfig.VOICE_PACK_URL.trimEnd('/') + "/" + zipName(voice, version)
        Log.d(TAG, "coach: pack $voice downloading from $url")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        try {
            if (c.responseCode != HttpURLConnection.HTTP_OK) error("HTTP ${c.responseCode}")
            val total = c.contentLengthLong
            var last = -1
            val files = install(c.inputStream, root, voice, version) { read ->
                val pct = if (total > 0) (read * 100 / total).toInt() else -1
                if (pct != last) { last = pct; progress(if (pct >= 0) pct / 100f else null) }
            }
            Log.d(TAG, "coach: pack $voice${version?.let { " $it" } ?: ""} in, $files files")
        } finally { c.disconnect() }
    }

    /** 2.36.0: the host's pack versions ([parseManifest] of `<VOICE_PACK_URL>packs.json`), or null when it has none or is not reached. */
    private fun manifest(): Map<String, String>? = runCatching {
        val c = URL(BuildConfig.VOICE_PACK_URL.trimEnd('/') + "/" + MANIFEST).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        try {
            if (c.responseCode != HttpURLConnection.HTTP_OK) null
            else parseManifest(c.inputStream.use { it.readBytes().decodeToString() })
        } finally { c.disconnect() }
    }.getOrNull()

    @Volatile private var checked = false
    private val updating = java.util.Collections.synchronizedSet(HashSet<String>())

    /**
     * 2.36.0: once a start (CoachHost.open), on an unmetered network only: every complete pack on the phone whose version is not
     * the host's ([stale]: a pack from before 2.36.0 has none) is downloaded again, quietly, into a folder beside it and swapped
     * in whole ([install]), so the old pack keeps talking until the new one is in. A host with no manifest updates nothing.
     */
    fun checkForUpdates(unmetered: () -> Boolean) {
        val root = root ?: return
        if (checked) return
        checked = true
        scope.launch {
            val have = File(root, "coach").listFiles().orEmpty().filter { it.isDirectory }.map { it.name.removeSuffix(".old") }
                .filter { !it.contains('.') }.distinct().onEach { recover(root, it) }.filter { ready(root, it) }
            if (have.isEmpty() || !unmetered()) return@launch
            val hosted = manifest() ?: return@launch
            for (voice in have) {
                if (!stale(root, voice, hosted) || states[voice] is State.Loading || !updating.add(voice)) continue
                runCatching { fetch(root, voice, hosted[voice]) {} }
                    .onSuccess { courses.remove(voice); main.post { CoachHost.packIn(voice) } }
                    .onFailure { Log.w(TAG, "coach: pack $voice did not update: $it") }
                updating.remove(voice)
            }
        }
    }

    /** 2.36.0: the hosted pack versions, `{"packs": {"<voice>": "<8 hex>"}}` (scripts/voice_packs.py); null when unreadable. */
    fun parseManifest(json: String): Map<String, String>? = runCatching {
        val packs = (com.bigpapituna.sharpears.engine.MiniJson.read(json) as Map<*, *>)["packs"] as Map<*, *>
        packs.entries.mapNotNull { (k, v) ->
            val voice = (k as? String)?.takeIf { NAME.matches(it) } ?: return@mapNotNull null
            val version = (v as? String)?.takeIf { HEX.matches(it) } ?: return@mapNotNull null
            voice to version
        }.toMap()
    }.getOrNull()

    /** The zip to fetch: the version's own name when the host names one, else the name every app version knows. */
    fun zipName(voice: String, version: String?): String = if (version == null) "$voice.zip" else "$voice.$version.zip"

    /** The version of [voice]'s pack on the phone, or null (none, or one from before 2.36.0). */
    fun installed(root: File, voice: String): String? = File(root, "coach/$voice/$VERSION").takeIf { it.isFile }?.readText()?.trim()?.ifEmpty { null }

    /** A complete pack the host has another version of. */
    fun stale(root: File, voice: String, hosted: Map<String, String>): Boolean =
        ready(root, voice) && hosted[voice]?.let { it != installed(root, voice) } == true

    /**
     * Unzips [zip] beside [voice]'s pack (`coach/<voice>.part`, [extract]'s checks), keeps [version], then swaps it in: the old
     * pack to `coach/<voice>.old`, the new one into place, the old one deleted. A bad zip leaves the old pack as it was.
     */
    fun install(zip: InputStream, root: File, voice: String, version: String?, progress: (Long) -> Unit = {}): Int {
        val dest = File(root, "coach/$voice")
        val part = File(root, "coach/$voice.part")
        val old = File(root, "coach/$voice.old")
        val count = try { extract(zip, part, progress) } catch (e: Exception) { part.deleteRecursively(); throw e }
        if (version != null) File(part, VERSION).writeText(version)
        old.deleteRecursively()
        if (dest.exists()) check(dest.renameTo(old)) { "could not move the old pack aside" }
        check(part.renameTo(dest)) { "could not move the new pack in" }
        old.deleteRecursively()
        return count
    }

    /** A swap cut short between its two renames: the old pack is put back. */
    fun recover(root: File, voice: String) {
        val dest = File(root, "coach/$voice")
        val old = File(root, "coach/$voice.old")
        if (!ready(root, voice) && File(old, OK).isFile) { dest.deleteRecursively(); old.renameTo(dest) }
    }

    /** A complete pack of [voice] under [root] (the files dir). */
    fun ready(root: File, voice: String): Boolean = File(root, "coach/$voice/$OK").isFile

    /** [path] ("coach/<voice>/...") under [root] when the voice's pack is complete and has that file, else null (the APK's asset). */
    fun file(root: File, path: String): File? {
        val voice = path.split('/').getOrNull(1) ?: return null
        if (!path.startsWith("coach/") || !ready(root, voice)) return null
        return File(root, path).takeIf { it.isFile }
    }

    /**
     * The lookup order, JVM-tested: the player's variant then the plain line in the complete pack's course folder (listed once
     * into [cache]), then the same in the APK's [assets] (the course files there, as CoachGate.narrationOf takes them).
     * cook-audio (2.33.0): the APK's course and the recipe takes downloaded from the media host ([local], by course name) as
     * one: the right take among both, the APK's when both have it (HostedAudio.find); null: neither (the line falls back).
     */
    fun narration(root: File?, key: String, forWho: String?, voice: String, assets: Set<String>,
                  cache: MutableMap<String, Set<String>> = HashMap(), heat: Int = com.bigpapituna.sharpears.engine.praise.Heat.DEFAULT,
                  local: Map<String, File> = emptyMap()): String? {
        if (root != null && ready(root, voice)) {
            val dir = File(root, "coach/$voice/course")
            val files = cache.getOrPut(voice) { dir.list().orEmpty().toSet() }
            CoachGate.narrationOf(key, forWho, files, heat)?.let { return File(dir, it).path }
        }
        val (name, bundled) = com.bigpapituna.sharpears.engine.voice.HostedAudio.find(assets, local.keys) { CoachGate.narrationOf(key, forWho, it, heat) } ?: return null
        return if (bundled) "coach/$voice/course/$name" else local[name]?.path
    }

    /**
     * Unzips [zip] into [into] (emptied first), the marker last: the number of files. Fails (no marker) on an entry outside
     * [into], a zip with no course/ file (an error page, a wrong file), or one that stops short of its end (below).
     * [progress]: the bytes read so far, as it goes.
     */
    fun extract(zip: InputStream, into: File, progress: (Long) -> Unit = {}): Int {
        into.deleteRecursively()
        into.mkdirs()
        val top = into.canonicalPath + File.separator
        val marker = File(into, OK).canonicalFile
        var count = 0
        var course = 0
        var entries = 0
        val counted = object : FilterInputStream(zip) {
            var n = 0L
            /** The last bytes read: a whole zip ends with its end-of-central-directory record, 22 bytes with no comment. */
            val tail = ByteArray(22)
            private fun keep(b: ByteArray, off: Int, len: Int) {
                if (len >= tail.size) System.arraycopy(b, off + len - tail.size, tail, 0, tail.size)
                else { System.arraycopy(tail, len, tail, 0, tail.size - len); System.arraycopy(b, off, tail, tail.size - len, len) }
            }
            override fun read(): Int = super.read().also { if (it >= 0) { keep(byteArrayOf(it.toByte()), 0, 1); progress(++n) } }
            override fun read(b: ByteArray, off: Int, len: Int): Int = super.read(b, off, len).also { if (it > 0) { keep(b, off, it); n += it; progress(n) } }
        }
        val input = counted.buffered()
        ZipInputStream(input).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                entries++
                val out = File(into, e.name)
                require(out.canonicalPath.startsWith(top)) { "entry ${e.name} is outside the pack" }
                // 2.22.1 (review R-07): a pack zipped from a folder that had a marker carries one; only this unzip writes it.
                if (out.canonicalFile == marker) continue
                if (e.isDirectory) { out.mkdirs(); continue }
                out.parentFile?.mkdirs()
                out.outputStream().use { z.copyTo(it) }
                count++
                if (e.name.startsWith("course/")) course++
            }
            // 2.22.1 (review R-07): ZipInputStream ends quietly at end of file between two entries, so a pack cut there (a short
            // upload, a proxy closing at a boundary) looked whole. Read to the end: a whole zip ends with the record that counts its
            // entries. `// ponytail: a zip comment fails this; scripts/voice_packs.py writes none.`
            val rest = ByteArray(8192)
            while (input.read(rest) >= 0) { /* to the end, through [counted] */ }
        }
        val t = counted.tail
        val ended = t[0] == 0x50.toByte() && t[1] == 0x4b.toByte() && t[2] == 5.toByte() && t[3] == 6.toByte()
        val listed = (t[10].toInt() and 0xff) or ((t[11].toInt() and 0xff) shl 8)
        require(ended && (listed == entries || listed == 0xffff)) { "the pack stops short ($entries entries read, the zip's end ${if (ended) "lists $listed" else "is missing"})" }
        require(course > 0) { "no course/ file in the pack" }
        File(into, OK).writeText("")
        return count
    }
}
