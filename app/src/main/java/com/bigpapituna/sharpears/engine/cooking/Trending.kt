package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import java.io.File

/**
 * 2.21: the week's Trending recipes, from the media host (Roy's R2 bucket, BuildConfig.MEDIA_BASE_URL):
 *
 *     trending/trending.json            {"week":"2026-W45","recipes":[{"id","title","photo","json","shelves","category"}]}
 *     trending/<id>/recipe.json         a recipe in assets/cooking's strict shape, plus "photos" and "clips"
 *     trending/<id>/hero.webp           the card's photo ("photo"), step-<i>.webp and clip-<i>.mp4 as the recipe names them
 *
 * [TrendingCache] keeps a mirror of what it fetched under one folder (the same paths), so the last good copy is there on the
 * next start and offline.
 *
 * 2.26: the recipe library is a second manifest of the same shape, read by the same code ([TrendingManifest.LIBRARY]):
 *
 *     recipes/library.json              {"version":"2026-11-11-<hash>","recipes":[{"id","title","photo","json","shelves","category"}]}
 *     recipes/<id>/recipe.json          as above; cover.webp the card's photo, step-<n>.webp and clip-<i>.mp4 as it names them
 *     recipes/<id>/talk.json            cook-talk: more tips and questions for its steps (engine/cooking/Talk.kt), named by the
 *                                       entry's "talk"; older versions read no "talk" and never ask for the file
 *
 * Its recipes sit on Tonight's shelves by their category and tags like a bundled one, not on "Trending this week".
 */
data class TrendingEntry(val id: String, val title: String, val photo: String, val json: String, val shelves: List<String>, val category: String,
                         /** cook-talk: the recipe's talk file on the host, or null for none (a bad path drops the talk, not the entry). */
                         val talk: String? = null)
data class TrendingManifest(val week: String, val entries: List<TrendingEntry>) {
    companion object {
        const val PATH = "trending/trending.json"
        /** 2.26: the recipe library's manifest; "version" in place of "week" (scripts/stage_library.py changes it with any recipe). */
        const val LIBRARY = "recipes/library.json"

        /**
         * The manifest, or null when it is not one (the last good copy stays). An entry with a bad field, an unknown category, a
         * path that is not a plain relative one, or the id of a bundled recipe is left out; the others stand.
         */
        fun parse(json: String, bundled: Collection<String> = Recipes.BUNDLED): TrendingManifest? = runCatching {
            val root = MiniJson.read(json) as Map<*, *>
            val week = ((root["week"] ?: root["version"]) as String).trim().ifEmpty { return null }
            val entries = (root["recipes"] as List<*>).mapNotNull { v ->
                runCatching {
                    val m = v as Map<*, *>
                    val id = (m["id"] as String).trim()
                    val photo = m["photo"] as String
                    val path = m["json"] as String
                    val category = (m["category"] as? String)?.trim() ?: "dinner"
                    require(Regex("[a-z0-9][a-z0-9-]*").matches(id) && id !in bundled && category in Recipes.CATEGORIES)
                    require(Recipes.safePath(photo) && Recipes.safePath(path))
                    TrendingEntry(id, (m["title"] as String).trim().ifEmpty { null }!!, photo, path,
                        (m["shelves"] as? List<*>).orEmpty().filterIsInstance<String>(), category,
                        (m["talk"] as? String)?.takeIf(Recipes::safePath))
                }.getOrNull()
            }.distinctBy { it.id }
            TrendingManifest(week, entries)
        }.getOrNull()
    }
}

/**
 * The mirror (TrendingTest): [dir] holds the media host's paths as files. [fetch] reads a path from the host (null on any
 * failure); it is asked for the manifest by [refresh] and for a recipe the first time [recipe] wants it.
 */
class TrendingCache(private val dir: File, private val manifest: String, private val fetch: (String) -> ByteArray?) {
    /** The Trending feed's mirror (2.26: [manifest] names the library's instead). */
    constructor(dir: File, fetch: (String) -> ByteArray?) : this(dir, TrendingManifest.PATH, fetch)

    /** The manifest kept from the last good fetch, or null. */
    fun load(): TrendingManifest? = file(manifest)?.let(::read)?.let { TrendingManifest.parse(it) }

    /** 2.22.1: the last [refresh] got a good manifest from the host (not the kept copy). */
    var fetched = false
        private set
    /** 2.26: the last [refresh]'s manifest differs from the kept one (or none was kept): the library asks its recipes again only then. */
    var changed = false
        private set

    /**
     * Fetches the manifest: a good one is kept (written whole, then put in place) and the folders of recipes no longer in it
     * are deleted; a failed or bad fetch leaves the last good copy, which is returned (null when there is none).
     */
    fun refresh(): TrendingManifest? {
        val bytes = fetch(manifest)
        val fresh = bytes?.let { TrendingManifest.parse(String(it, Charsets.UTF_8)) } ?: return load().also { fetched = false; changed = false }
        fetched = true
        changed = file(manifest)?.let { runCatching { it.readBytes() }.getOrNull() }?.contentEquals(bytes) != true
        // cook-audit: a changed manifest's recipes are all owed a fresh fetch, written down before the manifest itself, so a pass
        // cut off part way (the Wi-Fi gone, the app closed) is finished on a later start although the manifest then reads unchanged.
        if (changed) write(pendingPath, fresh.entries.joinToString("\n") { it.id }.toByteArray())
        write(manifest, bytes)
        val keep = fresh.entries.map { it.id }.toSet()
        // The recipes' folders sit beside their manifest (trending/<id>, recipes/<id>): only that folder is pruned.
        File(dir, manifest.substringBeforeLast('/')).listFiles { f -> f.isDirectory && f.name !in keep }?.forEach { it.deleteRecursively() }
        return fresh
    }

    /**
     * [e]'s recipe: from the mirror, else fetched and kept; null when neither has a good one. 2.22.1 (review R-06, QA U-1): only a
     * recipe that parses is kept, and a kept one that no longer parses is deleted, so a fixed upload reaches the phone. [fresh]
     * (the manifest just came from the host, once per app start) asks the host again: a recipe corrected under the same id
     * replaces the kept one; the kept one stays when the host fails or sends a bad one.
     */
    // ponytail: photos are kept by path and never asked again; a changed photo goes up under a new file name (the manifest's
    // "photo", the recipe's "photos"). A Last-Modified check per photo is the upgrade if that is too strict.
    fun recipe(e: TrendingEntry, fresh: Boolean = false): Recipe? {
        val f = file(e.json) ?: return null
        fun fetched() = fetch(e.json)?.let { bytes -> parse(e, String(bytes, Charsets.UTF_8))?.also { write(e.json, bytes) } }
        if (fresh || !f.isFile) { fetched()?.let { failed -= e.id; return it }; if (fresh) failed += e.id }
        val kept = read(f) ?: return null
        return parse(e, kept) ?: run { f.delete(); if (fresh) null else fetched() }
    }

    private fun parse(e: TrendingEntry, text: String): Recipe? = runCatching { Recipes.parse(e.json, text, remote = true, id = e.id) }.getOrNull()
        ?.let { r -> r.copy(category = e.category, shelves = (r.shelves + e.shelves.filter { it in Recipes.SHELVES }).distinct()) }

    /**
     * cook-talk: [e]'s talk file for its recipe [r], kept as [recipe] keeps the recipe (from the mirror, else fetched; [fresh]
     * asks the host again; only a file that parses against [r] is kept, and a kept one that no longer does is deleted). Null
     * when the entry names none or neither copy is good: the steps then say their own lines. [log] hears why a file was not used.
     */
    fun talk(e: TrendingEntry, r: Recipe, fresh: Boolean = false, log: (String) -> Unit = {}): RecipeTalk? {
        val path = e.talk ?: return null
        val f = file(path) ?: return null
        fun parsed(text: String): RecipeTalk? = runCatching { Talks.parse(path, text, r) }.onFailure { log("talk: ${it.message}") }.getOrNull()
        fun fetched() = fetch(path)?.let { bytes -> parsed(String(bytes, Charsets.UTF_8))?.also { write(path, bytes) } }
        if (fresh || !f.isFile) { fetched()?.let { return it }; if (fresh) failed += e.id }
        val kept = read(f) ?: return null
        return parsed(kept) ?: run { f.delete(); if (fresh) null else fetched() }
    }

    /** cook-audit: the ids whose fresh fetch failed in this pass (the host gone part way, a file it lacks). */
    private val failed = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val pendingPath get() = "$manifest.pending"

    /** cook-audit: the recipes still owed a fresh fetch (a changed manifest's pass that was cut off, or a fetch in it that failed). */
    fun pending(): Set<String> = file(pendingPath)?.let(::read)?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()

    /** cook-audit: a fresh pass over [ids] ended: what failed in it is owed again next start; nothing, and the list goes. */
    fun settle(ids: Collection<String>) {
        val left = synchronized(failed) { failed.filter { it in ids }.also { failed.clear() } }
        if (left.isEmpty()) file(pendingPath)?.delete() else write(pendingPath, left.joinToString("\n").toByteArray())
    }

    /** cook-talk: [r]'s talk file kept from an earlier start
 (a lesson restored before the feed loaded); never fetched here. */
    fun cachedTalk(r: Recipe): RecipeTalk? = load()?.entries?.firstOrNull { it.id == r.id }?.talk?.let { path ->
        file(path)?.let(::read)?.let { runCatching { Talks.parse(path, it, r) }.getOrNull() }
    }

    /** A recipe kept from an earlier start by its id (a lesson restored before the feed loaded). */
    fun cached(id: String): Recipe? = load()?.entries?.firstOrNull { it.id == id }?.let { e -> file(e.json)?.takeIf { it.isFile }?.let { recipe(e) } }

    /** [path] in the mirror; null for a path that could leave it. */
    fun file(path: String): File? = path.takeIf(Recipes::safePath)?.let { File(dir, it) }

    /** [f]'s text, or null when it is not there or cannot be read. */
    private fun read(f: File): String? = runCatching { f.takeIf { it.isFile }?.readText() }.getOrNull()

    /**
     * Writes [bytes] at [path] whole: into a temporary file beside it, then moved in place. 2.22.1: false, never a throw, when the
     * mirror cannot take it (review R-04: a full disk, or a kept file where this path's folder goes, crashed the app); each write
     * has its own temporary file (review R-11: two downloads of one path shared a ".part" and one could read the other's half).
     */
    fun write(path: String, bytes: ByteArray): Boolean {
        val f = file(path) ?: return false
        var tmp: File? = null
        return runCatching {
            f.parentFile?.mkdirs()
            tmp = File.createTempFile(f.name + ".", ".part", f.parentFile).apply { writeBytes(bytes) }
            check(tmp!!.renameTo(f) || (f.delete() && tmp!!.renameTo(f))) { "not moved in place" }
        }.onFailure { tmp?.delete() }.isSuccess
    }
}
