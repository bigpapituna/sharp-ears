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
 */
data class TrendingEntry(val id: String, val title: String, val photo: String, val json: String, val shelves: List<String>, val category: String)
data class TrendingManifest(val week: String, val entries: List<TrendingEntry>) {
    companion object {
        const val PATH = "trending/trending.json"

        /**
         * The manifest, or null when it is not one (the last good copy stays). An entry with a bad field, an unknown category, a
         * path that is not a plain relative one, or the id of a bundled recipe is left out; the others stand.
         */
        fun parse(json: String, bundled: Collection<String> = Recipes.BUNDLED): TrendingManifest? = runCatching {
            val root = MiniJson.read(json) as Map<*, *>
            val week = (root["week"] as String).trim().ifEmpty { return null }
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
                        (m["shelves"] as? List<*>).orEmpty().filterIsInstance<String>(), category)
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
class TrendingCache(private val dir: File, private val fetch: (String) -> ByteArray?) {
    /** The manifest kept from the last good fetch, or null. */
    fun load(): TrendingManifest? = file(TrendingManifest.PATH)?.takeIf { it.isFile }?.let { TrendingManifest.parse(it.readText()) }

    /**
     * Fetches the manifest: a good one is kept (written whole, then put in place) and the folders of recipes no longer in it
     * are deleted; a failed or bad fetch leaves the last good copy, which is returned (null when there is none).
     */
    fun refresh(): TrendingManifest? {
        val bytes = fetch(TrendingManifest.PATH)
        val fresh = bytes?.let { TrendingManifest.parse(String(it, Charsets.UTF_8)) } ?: return load()
        write(TrendingManifest.PATH, bytes)
        val keep = fresh.entries.map { it.id }.toSet()
        File(dir, "trending").listFiles { f -> f.isDirectory && f.name !in keep }?.forEach { it.deleteRecursively() }
        return fresh
    }

    /** [e]'s recipe: from the mirror, else fetched once and kept; null when neither has a good one. */
    fun recipe(e: TrendingEntry): Recipe? {
        val f = file(e.json) ?: return null
        val text = if (f.isFile) f.readText() else fetch(e.json)?.also { write(e.json, it) }?.let { String(it, Charsets.UTF_8) } ?: return null
        return runCatching { Recipes.parse(e.json, text, remote = true, id = e.id) }.getOrNull()
            ?.let { r -> r.copy(category = e.category, shelves = (r.shelves + e.shelves.filter { it in Recipes.SHELVES }).distinct()) }
    }

    /** A recipe kept from an earlier start by its id (a lesson restored before the feed loaded). */
    fun cached(id: String): Recipe? = load()?.entries?.firstOrNull { it.id == id }?.let { e -> file(e.json)?.takeIf { it.isFile }?.let { recipe(e) } }

    /** [path] in the mirror; null for a path that could leave it. */
    fun file(path: String): File? = path.takeIf(Recipes::safePath)?.let { File(dir, it) }

    /** Writes [bytes] at [path] whole: into a temporary file beside it, then moved in place. */
    fun write(path: String, bytes: ByteArray) {
        val f = file(path) ?: return
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".part")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }
}
