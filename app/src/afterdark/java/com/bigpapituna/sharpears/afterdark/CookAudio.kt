package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.SKILL_GROUPS
import com.bigpapituna.sharpears.engine.family.Profile
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/*
 * cook-audio (2.33.0): Liam's takes of the recipes' own lines (each step, its tips and questions, what you need, a long recipe's
 * timer lines) are not in the APK; they are on the media host and come to the phone a recipe at a time, as a grown-up with the
 * coach on opens it or starts cooking (CookAudioHost). Everything else he says stays bundled in assets/coach/<voice>/course:
 * the other subjects, the session's fixed lines (CookLines.fixed: pace bags, play and wait moments, timers, how long), the
 * cooking road's lesson lines and the voice notes. Android-free, JVM-tested (CookAudioTest).
 *
 * The host (scripts/stage_coach_audio.py, which stages hosted/coach/<voice>/ of the repo):
 *     coach/<voice>/audio.json            {"version", "path": "coach/<voice>/course/", "files": {"<stem>": [bytes, "<h>"]}}
 *     coach/<voice>/course/<stem>.<h>.ogg  <stem> = <key>[_s|_h|_w|_m], <h> = 8 hex of the file's sha1
 * On the phone: filesDir/media/coach/<voice>/course/<stem>.<h>.ogg, written whole (a temporary file, checked, then renamed).
 */

/** The manifest: every hosted take, by stem, with its size and content hash. */
data class AudioManifest(val version: String, val path: String, val files: Map<String, Take>) {
    data class Take(val bytes: Long, val hash: String)

    /** The takes as the course folder names them ("<stem>.ogg"), for CoachGate.narrationOf. */
    val names: Set<String> by lazy { files.keys.mapTo(HashSet()) { "$it.ogg" } }

    /** [stem]'s path on the host (its content hash in the name, so a re-recorded take is a new path). */
    fun remote(stem: String): String = "$path$stem.${files.getValue(stem).hash}.ogg"

    companion object {
        fun path(voice: String) = "coach/$voice/audio.json"
        /** The biggest take accepted (the longest recorded is under 200 KB); anything bigger is a mistake on the host. */
        const val MAX_BYTES = 2L * 1024 * 1024
        internal val STEM = Regex("[0-9a-f]{16}(_[shwm])?")
        internal val HASH = Regex("[0-9a-f]{8}")

        /**
         * [json] as [voice]'s manifest, or null when it is not one (not JSON, no version, "files" not an object, a path that
         * is not "coach/<voice>/course/"): the kept copy stands. A bad entry (a stem that is not a course name, a size that is
         * not 1 to [MAX_BYTES], a hash that is not 8 hex) drops that take only.
         */
        fun parse(json: String, voice: String): AudioManifest? = runCatching {
            val root = MiniJson.read(json) as Map<*, *>
            val version = (root["version"] as String).trim().ifEmpty { return null }
            val path = (root["path"] as String).takeIf { it == "coach/$voice/course/" } ?: return null
            val files = (root["files"] as Map<*, *>).entries.mapNotNull { (k, v) ->
                val stem = (k as? String)?.takeIf { STEM.matches(it) } ?: return@mapNotNull null
                val e = v as? List<*> ?: return@mapNotNull null
                val bytes = (e.getOrNull(0) as? Long)?.takeIf { it in 1..MAX_BYTES } ?: return@mapNotNull null
                val hash = (e.getOrNull(1) as? String)?.takeIf { HASH.matches(it) } ?: return@mapNotNull null
                stem to Take(bytes, hash)
            }.toMap()
            AudioManifest(version, path, files)
        }.getOrNull()
    }
}

/** Who the kitchen's takes are for: the voice, how it talks to the player ("w", "m" or null), the Heat (1 to 3). */
data class AudioFor(val voice: String, val forWho: String?, val heat: Int)

object CookAudio {
    /**
     * The wall: takes are fetched only for a grown-up with the coach on (CoachGate.narrates: an ADULT profile that is not a kid
     * or a big kid, a voice chosen, the Plain look off). A kid's profile never asks, whatever is stored.
     */
    fun mayFetch(p: Profile, voice: String?, plain: Boolean): Boolean = CoachGate.narrates(p, voice, plain)

    /** The keys of the lines a recipe says itself ([lines]: CookLines.of), in the order the cook hears them. */
    fun keys(lines: List<String>): List<String> = lines.map(SpokenCatalog::key).distinct()

    /** The session's fixed lines (bundled, whatever the recipe): never asked of the host. */
    val fixedKeys: Set<String> by lazy { CookLines.fixed().map(SpokenCatalog::key).toSet() }

    /**
     * The takes to fetch for [keys] (their stems, in order): for each line, the one take it would play for [f] (the heat's
     * take, the player's, else the one for anyone: CoachGate.narrationOf over the bundled and the hosted names) when that take
     * is the host's, not bundled ([bundled], a course folder's names) and not downloaded with this content yet ([has]).
     */
    fun wanted(keys: List<String>, f: AudioFor, m: AudioManifest, bundled: Set<String>, has: (String, AudioManifest.Take) -> Boolean): List<String> {
        val all = Union(bundled, m.names)
        return keys.mapNotNull { k ->
            val name = CoachGate.narrationOf(k, f.forWho, all, f.heat) ?: return@mapNotNull null
            if (name in bundled) return@mapNotNull null
            val stem = name.removeSuffix(".ogg")
            stem.takeUnless { has(it, m.files.getValue(it)) }
        }.distinct()
    }

    /** The bytes [stems] take in [m]. */
    fun bytes(stems: List<String>, m: AudioManifest): Long = stems.sumOf { m.files[it]?.bytes ?: 0L }

    /**
     * The narration of [key] for [forWho] at [heat]: the right take among the bundled course ([bundled]) and the downloaded
     * takes ([local], by course name), as (name, true) for the bundled one, which wins when both have it, or (name, false) for a
     * downloaded one; null: neither has it (the caller's fallback: the line is shown, not said, with the coach on).
     */
    fun pick(key: String, forWho: String?, heat: Int, bundled: Set<String>, local: Set<String>): Pair<String, Boolean>? {
        val name = CoachGate.narrationOf(key, forWho, if (local.isEmpty()) bundled else Union(bundled, local), heat) ?: return null
        return name to (name in bundled)
    }

    /** The skill lesson after [id] on the Skills road (SKILL_GROUPS' order, one level into the next), or null: the last, or not a skill. */
    fun nextSkill(id: String): String? = SKILL_GROUPS.flatMap { it.ids }.let { road -> road.indexOf(id).takeIf { it >= 0 }?.let { road.getOrNull(it + 1) } }

    /** Two sets as one for lookups ([contains]; iteration is the first's then the second's), so no set of thousands is copied per line. */
    private class Union(private val a: Set<String>, private val b: Set<String>) : AbstractSet<String>() {
        override fun contains(element: String) = element in a || element in b
        override val size get() = a.size + b.count { it !in a }
        override fun iterator() = (a.asSequence() + b.asSequence().filter { it !in a }).iterator()
    }
}

/**
 * The downloaded takes of one voice ([dir]: filesDir/media/coach/<voice>/course): "<stem>.<h>.ogg", only ever written whole.
 * A take arrives through [fetch] (the bytes, then its size and sha1 checked against the manifest, then a temporary file beside
 * it renamed into place), so a file with a take's name is always the whole take; a half-written ".part" is never listed and is
 * swept by [index]. Kept until cleared ([clear]): offline, a recipe opened before speaks with what it has.
 */
class AudioStore(val dir: File) {
    private val NAME = Regex("(${AudioManifest.STEM.pattern})\\.(${AudioManifest.HASH.pattern})\\.ogg")
    @Volatile private var listed: ConcurrentHashMap<String, File>? = null

    /** The downloaded takes by course name ("<stem>.ogg"), listed once (a leftover ".part" deleted), then kept up to date. */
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
        val kept = index() as MutableMap<String, File>
        kept[name]?.takeIf { it != f }?.delete()
        kept[name] = f
        return true
    }

    /** Every byte kept. */
    fun bytes(): Long = index().values.sumOf { it.length() }

    /** Deletes every downloaded take (Settings' Clear); they come again as recipes are opened. */
    fun clear() = synchronized(this) { dir.deleteRecursively(); listed = null }

    companion object {
        /** [bytes] are [take]'s: the same size and the same first 8 hex of their sha1. */
        fun matches(bytes: ByteArray, take: AudioManifest.Take): Boolean = bytes.size.toLong() == take.bytes && sha8(bytes) == take.hash

        fun sha8(bytes: ByteArray): String = MessageDigest.getInstance("SHA-1").digest(bytes).take(4).joinToString("") { "%02x".format(it) }
    }
}
