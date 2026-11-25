package com.bigpapituna.sharpears.engine.cooking

/*
 * cook-find (REPORT.md section 10 item 3, features.md 15): "Download for offline". What one recipe needs to cook without a
 * signal: its step photos and clips from the media host (kept in the mirror, filesDir/media, at their host paths) and, for a
 * grown-up only, the coach's recorded lines for the voice chosen (audio/Narration.kt fetches those through each voice's own
 * wall). Android-free (OfflineTest); ui/cooking/Offline.kt fetches and removes.
 */

/**
 * One recipe's download: [files] on the media host to keep (photos first, then clips), [keep] those of them that stay on
 * Remove (the dish's card photo, which Tonight shows anyway), and whether the coach's lines come too ([voice]).
 */
data class OfflineSet(val recipeId: String, val files: List<String>, val keep: Set<String> = emptySet(), val voice: Boolean) {
    /** What Remove deletes. */
    val removable: List<String> get() = files.filter { it !in keep }
}

/** Where a recipe's download stands on the page. */
enum class OfflineState { NONE, WAITING, RUNNING, FAILED, READY }

object Offline {
    /**
     * [r]'s download: its step photos ([photos], step index to host path; a bundled recipe's are in the APK's STEP_PHOTOS map,
     * so the caller passes them) and clips ([clips], the host's clip map for a built-in dish, the recipe's own for a library
     * one), [cover] kept on Remove, each path once and only safe ones (Recipes.safePath). [grownUp]: the coach's lines too;
     * a kid's or big kid's profile never fetches coach audio.
     */
    fun set(r: Recipe, photos: List<String?>, clips: Map<Int, String>, cover: String?, grownUp: Boolean): OfflineSet {
        val stills = (photos.filterNotNull() + listOfNotNull(cover)).filter(Recipes::safePath)
        val moving = clips.toSortedMap().values.filter(Recipes::safePath)
        return OfflineSet(r.id, (stills + moving).distinct(), setOfNotNull(cover?.takeIf(Recipes::safePath)), voice = grownUp)
    }

    /**
     * The state of [set]: [waiting] (asked for, waiting for Wi-Fi or any network: DataPolicy), [running] (a download going now), [failed] (the last one could not fetch everything), else READY
     * when every file is here ([has]) and the coach's lines are too ([voiceMissing] false; not asked when [OfflineSet.voice]
     * is off), else NONE. A null [voiceMissing] (the voice's list not read yet) is not ready.
     */
    fun state(set: OfflineSet, has: (String) -> Boolean, voiceMissing: Boolean?, running: Boolean, failed: Boolean, waiting: Boolean = false): OfflineState = when {
        waiting -> OfflineState.WAITING
        running -> OfflineState.RUNNING
        set.files.all(has) && (!set.voice || voiceMissing == false) -> OfflineState.READY
        failed -> OfflineState.FAILED
        else -> OfflineState.NONE
    }

    /** How far along it is, 0 to 100: the files and the voice's takes counted together. */
    fun percent(filesDone: Int, filesTotal: Int, voiceDone: Int, voiceTotal: Int): Int =
        (filesTotal + voiceTotal).let { t -> if (t <= 0) 0 else ((filesDone + voiceDone) * 100 / t).coerceIn(0, 100) }
}
