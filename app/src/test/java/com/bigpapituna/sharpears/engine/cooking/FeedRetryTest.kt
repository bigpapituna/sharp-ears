package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * cook-audit item 7 (media audit): a manifest that could not be fetched is asked for again, and a library refresh cut off part
 * way is finished on a later start. Runs in app/, like TrendingTest (the W45 fixture is at src/test/resources/trending).
 */
class FeedRetryTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun aFailedStartIsTriedAgainLaterAndAGoodOneIsTheProcesss() {
        assertTrue("the first start", FeedRetry.mayStart(FeedState.IDLE, 0, 0))
        assertFalse("one already running", FeedRetry.mayStart(FeedState.RUNNING, 0, 99_999_999))
        assertFalse("the manifest came: one a process, as before", FeedRetry.mayStart(FeedState.DONE, 0, 99_999_999, asked = true))
        // Every try failed at 100 s: Tonight opened again 5 s later waits, 20 s later asks again; Try again asks at once.
        assertFalse(FeedRetry.mayStart(FeedState.FAILED, 100_000, 105_000))
        assertTrue(FeedRetry.mayStart(FeedState.FAILED, 100_000, 100_000 + FeedRetry.AGAIN_AFTER_MS))
        assertTrue("Try again", FeedRetry.mayStart(FeedState.FAILED, 100_000, 100_500, asked = true))
        assertEquals("a few tries, backing off", listOf(2_000L, 8_000L, 30_000L), FeedRetry.WAITS_MS)
        assertTrue(FeedRetry.WAITS_MS.zipWithNext().all { (a, b) -> b > a })
    }

    private val drop = File("src/test/resources/trending")
    private val id = "frozen-yogurt-berry-clusters"
    private val recipe = File(drop, "$id/recipe.json").readText()

    private fun manifest(week: String) =
        """{"week":"$week","recipes":[{"id":"$id","title":"Clusters","category":"dessert","photo":"trending/$id/hero.webp","json":"trending/$id/recipe.json"}]}"""

    @Test fun aRefreshCutOffPartWayIsFinishedOnTheNextStart() {
        val dir = tmp.newFolder("media")
        val files = mutableMapOf(TrendingManifest.PATH to manifest("W1"), "trending/$id/recipe.json" to recipe)
        var down = false
        val fetch = { p: String -> if (down && p != TrendingManifest.PATH) null else files[p]?.toByteArray() }
        // Week 1, fetched whole: nothing owed.
        TrendingCache(dir, fetch).let { c ->
            val m = c.refresh()!!
            assertEquals("a changed manifest owes every recipe", setOf(id), c.pending())
            assertTrue(c.recipe(m.entries.single(), fresh = true) != null)
            c.settle(m.entries.map { it.id })
            assertEquals(emptySet<String>(), c.pending())
        }
        // Week 2 comes, then the app is closed before its recipes were asked: the manifest is saved, the recipe still owed.
        files[TrendingManifest.PATH] = manifest("W2")
        TrendingCache(dir, fetch).refresh()
        // The next start: the manifest reads unchanged (it was saved), but the recipe is still owed and is asked again.
        TrendingCache(dir, fetch).let { c ->
            c.refresh()
            assertFalse("unchanged", c.changed)
            assertEquals(setOf(id), c.pending())
        }
        // A pass where the host drops part way: what failed stays owed (the kept copy is shown meanwhile).
        down = true
        TrendingCache(dir, fetch).let { c ->
            val m = c.refresh()!!
            assertTrue("the kept copy", c.recipe(m.entries.single(), fresh = c.pending().contains(id)) != null)
            c.settle(m.entries.map { it.id })
            assertEquals("still owed", setOf(id), c.pending())
        }
        // Back up: the owed one is fetched and the list goes.
        down = false
        TrendingCache(dir, fetch).let { c ->
            val m = c.refresh()!!
            c.recipe(m.entries.single(), fresh = id in c.pending())
            c.settle(m.entries.map { it.id })
            assertEquals(emptySet<String>(), c.pending())
            assertFalse(File(dir, TrendingManifest.PATH + ".pending").exists())
        }
    }
}
