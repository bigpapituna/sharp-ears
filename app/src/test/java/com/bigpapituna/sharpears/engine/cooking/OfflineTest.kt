package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** cook-find: what "Download for offline" fetches for a recipe (Offline.set), and where it stands (Offline.state). */
class OfflineTest {
    private val r = Recipe("akara", "Akara", 2, 40, listOf("peas"), List(4) { CookStep("Step $it.") })

    @Test fun theSetIsThePhotosTheCoverAndTheClipsOnceEach() {
        val photos = listOf("recipes/akara/step-0.webp", null, "recipes/akara/step-0.webp", "recipes/akara/cover.webp")
        val clips = mapOf(3 to "recipes/akara/clip-3.mp4", 0 to "recipes/akara/clip-0.mp4")
        val s = Offline.set(r, photos, clips, "recipes/akara/cover.webp", grownUp = true)
        assertEquals(listOf("recipes/akara/step-0.webp", "recipes/akara/cover.webp", "recipes/akara/clip-0.mp4", "recipes/akara/clip-3.mp4"), s.files)
        // Remove keeps the card's photo: Tonight shows it whether or not the dish is downloaded.
        assertEquals(listOf("recipes/akara/step-0.webp", "recipes/akara/clip-0.mp4", "recipes/akara/clip-3.mp4"), s.removable)
        assertTrue(s.voice)
    }

    @Test fun aKidsSetNeverHasTheCoach() {
        val s = Offline.set(r, listOf("cooking/steps/a.webp"), emptyMap(), null, grownUp = false)
        assertFalse(s.voice)
        assertEquals(listOf("cooking/steps/a.webp"), s.files)
        // Without the voice, the lines are never asked about: the pictures alone make it ready.
        assertEquals(OfflineState.READY, Offline.state(s, { true }, voiceMissing = true, running = false, failed = false))
    }

    @Test fun anUnsafePathIsNeverInTheSet() {
        val s = Offline.set(r, listOf("../secrets", "/abs/x.webp", "ok/a.webp"), mapOf(1 to "https://elsewhere/x.mp4"), "a//b.webp", grownUp = true)
        assertEquals(listOf("ok/a.webp"), s.files)
        assertEquals(emptySet<String>(), s.keep)
    }

    @Test fun theStateGoesFromNothingToReady() {
        val s = Offline.set(r, listOf("a.webp", "b.webp"), mapOf(0 to "c.mp4"), null, grownUp = true)
        val have = mutableSetOf("a.webp")
        assertEquals(OfflineState.NONE, Offline.state(s, have::contains, voiceMissing = true, running = false, failed = false))
        assertEquals(OfflineState.RUNNING, Offline.state(s, have::contains, voiceMissing = true, running = true, failed = false))
        have += listOf("b.webp", "c.mp4")
        // Every file here but the coach's lines not (or not known yet): not ready.
        assertEquals(OfflineState.NONE, Offline.state(s, have::contains, voiceMissing = true, running = false, failed = false))
        assertEquals(OfflineState.NONE, Offline.state(s, have::contains, voiceMissing = null, running = false, failed = false))
        assertEquals(OfflineState.FAILED, Offline.state(s, have::contains, voiceMissing = true, running = false, failed = true))
        assertEquals(OfflineState.READY, Offline.state(s, have::contains, voiceMissing = false, running = false, failed = false))
        // A file removed (Remove, or the host's prune) is no longer ready.
        have -= "c.mp4"
        assertEquals(OfflineState.NONE, Offline.state(s, have::contains, voiceMissing = false, running = false, failed = false))
    }

    @Test fun thePercentCountsFilesAndTakesTogether() {
        assertEquals(0, Offline.percent(0, 0, 0, 0))
        assertEquals(50, Offline.percent(2, 4, 0, 0))
        assertEquals(25, Offline.percent(2, 4, 3, 16))
        assertEquals(100, Offline.percent(4, 4, 16, 16))
        assertEquals(100, Offline.percent(9, 4, 0, 0))
    }

    @Test fun aRemoteRecipesClipPathIsItsOwnAndABuiltInsIsTheHostMap() {
        val remote = Recipes.parse("x.json", """{"id":"x-offline","title":"X","serves":2,"minutes":10,"ingredients":["1 cucumber"],"steps":[{"text":"Slice."},{"text":"Eat."}],"clips":{"1":"recipes/x-offline/clip-1.mp4"}}""", remote = true, id = "x-offline")
        Recipes.remote[remote.id] = remote
        try {
            assertEquals("recipes/x-offline/clip-1.mp4", Recipes.clipPath("x-offline", 1))
            assertEquals(null, Recipes.clipPath("x-offline", 0))
            assertEquals("https://h/recipes/x-offline/clip-1.mp4", Recipes.clipUrl("https://h/", "x-offline", 1))
            assertEquals(null, Recipes.clipUrl("", "x-offline", 1))
        } finally { Recipes.remote.remove(remote.id) }
    }
}
