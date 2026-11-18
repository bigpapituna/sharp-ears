package com.bigpapituna.sharpears.engine.voice

import com.bigpapituna.sharpears.engine.MiniJson
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/*
 * 2.33.0 (hosted narration): the recorded narration is on the media host, not in the APK, and comes to the phone a lesson, a
 * recipe or a pack at a time (audio/Narration.kt). A small starter set stays bundled so a fresh install speaks offline.
 * Android-free, JVM-tested (HostedAudioTest). One shape for every folder the host serves (scripts/stage_voice_audio.py,
 * scripts/stage_coach_audio.py):
 *     <folder>audio.json   {"version", "path": "<folder>", "files": {"<stem>": [bytes, "<h>"]}, "packs": {"<name>": ["<key>"]}}
 *     <folder><stem>.<h>.ogg   <stem> = <key>[_s|_h|_w|_m], <h> = 8 hex of the file's sha1
 * "packs" names the shared lines (no lesson or recipe of their own: the games, the kid skin's words, the feedback, the kitchen's
 * fixed lines); a lesson's or a recipe's own lines the app works out from it (SpokenGroups, CookLines.of).
 * On the phone: filesDir/media/<folder><stem>.<h>.ogg, written whole (a temporary file, checked, then renamed).
 */

/** A folder's manifest: every hosted take, by stem, with its size and content hash, and the shared packs' keys. */
data class AudioManifest(val version: String, val path: String, val files: Map<String, Take>, val packs: Map<String, List<String>> = emptyMap()) {
    data class Take(val bytes: Long, val hash: String)

    /** The takes as the folder names them ("<stem>.ogg"). */
    val names: Set<String> by lazy { files.keys.mapTo(HashSet()) { "$it.ogg" } }

    /** [stem]'s path on the host (its content hash in the name, so a re-recorded take is a new path). */
    fun remote(stem: String): String = "$path$stem.${files.getValue(stem).hash}.ogg"

    companion object {
        /** The biggest take accepted (the longest recorded is under 300 KB); anything bigger is a mistake on the host. */
        const val MAX_BYTES = 2L * 1024 * 1024
        val STEM = Regex("[0-9a-f]{16}(_[shwm])?")
        val HASH = Regex("[0-9a-f]{8}")
        private val KEY = Regex("[0-9a-f]{16}")

        /**
         * [json] as the manifest of [folder] ("voice/", "<extra>/<voice>/course/"), or null when it is not one (not JSON, no
         * version, "files" not an object, another "path"): the kept copy stands. A bad entry (a stem that is not a line's name,
         * a size that is not 1 to [MAX_BYTES], a hash that is not 8 hex, a pack key that is not one) drops that entry only.
         */
        fun parse(json: String, folder: String): AudioManifest? = runCatching {
            val root = MiniJson.read(json) as Map<*, *>
            val version = (root["version"] as String).trim().ifEmpty { return null }
            val path = (root["path"] as String).takeIf { it == folder } ?: return null
            val files = (root["files"] as Map<*, *>).entries.mapNotNull { (k, v) ->
                val stem = (k as? String)?.takeIf { STEM.matches(it) } ?: return@mapNotNull null
                val e = v as? List<*> ?: return@mapNotNull null
                val bytes = (e.getOrNull(0) as? Long)?.takeIf { it in 1..MAX_BYTES } ?: return@mapNotNull null
                val hash = (e.getOrNull(1) as? String)?.takeIf { HASH.matches(it) } ?: return@mapNotNull null
                stem to Take(bytes, hash)
            }.toMap()
            val packs = (root["packs"] as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) ->
                val name = k as? String ?: return@mapNotNull null
                name to (v as? List<*>).orEmpty().mapNotNull { (it as? String)?.takeIf(KEY::matches) }
            }.toMap()
            AudioManifest(version, path, files, packs)
        }.getOrNull()
    }
}

object HostedAudio {
    /**
     * The takes to fetch for [keys] (their stems, in order): for each line, the take [pick] says it would play among the bundled
     * and the hosted names (null: none), when that take is the host's, not bundled ([bundled]) and not here with this content
     * yet ([has]).
     */
    fun wanted(keys: List<String>, m: AudioManifest, bundled: Set<String>, has: (String, AudioManifest.Take) -> Boolean,
               pick: (key: String, names: Set<String>) -> String?): List<String> {
        val all = Union(bundled, m.names)
        return keys.mapNotNull { k ->
            val name = pick(k, all) ?: return@mapNotNull null
            if (name in bundled || name !in m.names) return@mapNotNull null
            val stem = name.removeSuffix(".ogg")
            stem.takeUnless { has(it, m.files.getValue(it)) }
        }.distinct()
    }

    /** The bytes [stems] take in [m]. */
    fun bytes(stems: List<String>, m: AudioManifest): Long = stems.sumOf { m.files[it]?.bytes ?: 0L }

    /**
     * The file to play for a line: [pick] among the bundled names ([bundled]) and the downloaded ones ([local], by name), as
     * (name, true) for a bundled one, which wins when both have it, or (name, false) for a downloaded one; null: neither.
     */
    fun find(bundled: Set<String>, local: Set<String>, pick: (Set<String>) -> String?): Pair<String, Boolean>? {
        val name = pick(if (local.isEmpty()) bundled else Union(bundled, local)) ?: return null
        return name to (name in bundled)
    }

    /** Two sets as one for lookups ([contains]; iteration is the first's then the second's), so no set of thousands is copied per line. */
    class Union(private val a: Set<String>, private val b: Set<String>) : AbstractSet<String>() {
        override fun contains(element: String) = element in a || element in b
        override val size get() = a.size + b.count { it !in a }
        override fun iterator() = (a.asSequence() + b.asSequence().filter { it !in a }).iterator()
    }
}

/**
 * One folder's downloaded takes ([dir]: filesDir/media/<folder>): "<stem>.<h>.ogg", only ever written whole. A take arrives
 * through [fetch] (the bytes, then its size and sha1 checked against the manifest, then a temporary file beside it renamed into
 * place), so a file with a take's name is always the whole take; a half-written ".part" is never listed and is swept by
 * [index]. Kept until cleared ([clear]): offline, a lesson opened before speaks with what it has.
 */
class AudioStore(val dir: File) {
    private val NAME = Regex("(${AudioManifest.STEM.pattern})\\.(${AudioManifest.HASH.pattern})\\.ogg")
    @Volatile private var listed: ConcurrentHashMap<String, File>? = null

    /** The downloaded takes by name ("<stem>.ogg"), listed once (a leftover ".part" deleted), then kept up to date. */
    fun index(): Map<String, File> = listed ?: synchronized(this) {
        listed ?: ConcurrentHashMap<String, File>().also { map ->
            for (f in dir.listFiles().orEmpty()) {
                val m = NAME.matchEntire(f.name)
                when {
                    m != null && f.isFile -> map.merge("${m.groupValues[1]}.ogg", f) { a, b -> if (a.lastModified() >= b.lastModified()) a else b }
                    f.name.endsWith(".part") -> f.delete()
                }
            }
            listed = map
        }
    }

    /** [stem] is here with the content [take] names. */
    fun has(stem: String, take: AudioManifest.Take): Boolean = index()["$stem.ogg"]?.name == "$stem.${take.hash}.ogg"

    /**
     * Fetches [stem] ([get] reads a host path, null on any failure) and keeps it when its bytes are [take]'s (size and hash);
     * an older take of the same line goes once the new one is in. False, nothing kept: the host failed, sent something else,
     * or the disk could not take it. The caller tries again later.
     */
    fun fetch(stem: String, take: AudioManifest.Take, path: String, get: (String) -> ByteArray?): Boolean {
        val bytes = get(path) ?: return false
        if (!matches(bytes, take)) return false
        val f = File(dir, "$stem.${take.hash}.ogg")
        var tmp: File? = null
        val ok = runCatching {
            dir.mkdirs()
            tmp = File.createTempFile("$stem.", ".part", dir).apply { writeBytes(bytes) }
            check(tmp!!.renameTo(f) || (f.delete() && tmp!!.renameTo(f))) { "not moved in place" }
        }.onFailure { tmp?.delete() }.isSuccess
        if (!ok) return false
        val name = "$stem.ogg"
        @Suppress("UNCHECKED_CAST") val kept = index() as MutableMap<String, File>
        kept[name]?.takeIf { it != f }?.delete()
        kept[name] = f
        return true
    }

    /** Every byte kept. */
    fun bytes(): Long = index().values.sumOf { it.length() }

    /** Deletes every downloaded take (Settings' Clear); they come again as lessons and recipes are opened. */
    fun clear() = synchronized(this) { dir.deleteRecursively(); listed = null }

    companion object {
        /** [bytes] are [take]'s: the same size and the same first 8 hex of their sha1. */
        fun matches(bytes: ByteArray, take: AudioManifest.Take): Boolean = bytes.size.toLong() == take.bytes && sha8(bytes) == take.hash

        fun sha8(bytes: ByteArray): String = MessageDigest.getInstance("SHA-1").digest(bytes).take(4).joinToString("") { "%02x".format(it) }
    }
}
