package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import java.io.File

/**
 * cook-hosted: the built-in recipes' step clips, from the media host (none ship in the APK, nor their map):
 *
 *     cooking/clips.json      {"version": "<hash>", "clips": {"<recipe id>": {"<step index>": "cooking/clips/<id>/clip-<i>-<h>.mp4"}}}
 *
 * written by scripts/stage_builtin_clips.py (run by stage_library.py). A Trending or library recipe names its own clips in
 * its recipe.json; this is only for the recipes in assets/cooking.
 */
data class ClipManifest(val version: String, val clips: Map<String, Map<Int, String>>) {
    companion object {
        const val PATH = "cooking/clips.json"

        /**
         * The manifest, or null when it is not one (the kept copy stays). [steps] is a built-in recipe's step count, null for an
         * id this app does not have: that recipe is ignored, as is a step it does not have, so a newer manifest never breaks an
         * older app. A path that is not a plain relative one drops that clip only; a recipe left with none is not listed.
         */
        fun parse(json: String, steps: (String) -> Int? = ::bundledSteps): ClipManifest? = runCatching {
            val root = MiniJson.read(json) as Map<*, *>
            val version = (root["version"] as String).trim().ifEmpty { return null }
            val clips = (root["clips"] as Map<*, *>).entries.mapNotNull { (id, v) ->
                val n = (id as? String)?.let(steps) ?: return@mapNotNull null
                val byStep = (v as? Map<*, *>)?.entries?.mapNotNull { (i, p) ->
                    val at = (i as? String)?.toIntOrNull()?.takeIf { it in 0 until n }
                    val path = (p as? String)?.takeIf(Recipes::safePath)
                    if (at == null || path == null) null else at to path
                }?.toMap().orEmpty()
                if (byStep.isEmpty()) null else id to byStep
            }.toMap()
            ClipManifest(version, clips)
        }.getOrNull()

        /** A built-in recipe's step count, null for an id that is not one. */
        fun bundledSteps(id: String): Int? = Recipes.all.firstOrNull { it.id == id }?.steps?.size
    }
}

/**
 * The manifest's mirror (HostedClipsTest): [dir] is filesDir/media, the manifest kept at its host path. [refresh] asks the host
 * once (RemoteFeed's way: once per app start); the kept copy stands when the host fails or sends a bad one. The clips themselves
 * stream into the step player's cache like a library recipe's (ui/cooking/StepClip.kt).
 */
class HostedClips(dir: File, private val fetch: (String) -> ByteArray?, private val steps: (String) -> Int? = { ClipManifest.bundledSteps(it) }) {
    private val mirror = TrendingCache(dir, ClipManifest.PATH, fetch)   // for its file() and whole write(); never its refresh()

    /** The last [refresh] got a good manifest from the host. */
    var fetched = false
        private set
    /** The last [refresh]'s manifest differs from the kept one (or none was kept). */
    var changed = false
        private set

    /** The manifest kept from the last good fetch, or null. */
    fun load(): ClipManifest? = mirror.file(ClipManifest.PATH)?.takeIf { it.isFile }
        ?.let { runCatching { it.readText() }.getOrNull() }?.let { ClipManifest.parse(it, steps) }

    /** The host's manifest, kept whole when good; else the kept one (null when there is none). Nothing beside it is pruned. */
    fun refresh(): ClipManifest? {
        val bytes = fetch(ClipManifest.PATH)
        val fresh = bytes?.let { ClipManifest.parse(String(it, Charsets.UTF_8), steps) } ?: return load().also { fetched = false; changed = false }
        fetched = true
        changed = mirror.file(ClipManifest.PATH)?.let { runCatching { it.readBytes() }.getOrNull() }?.contentEquals(bytes) != true
        if (changed) mirror.write(ClipManifest.PATH, bytes)
        return fresh
    }
}
