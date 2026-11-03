package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 2.22.1: the mirror's failures from the 2.21 code review (REVIEW-2.21-code.md R-04, R-06, R-11) and the kitchen QA (U-1). The
 * tests run in app/, like TrendingTest, so the W45 fixture is at src/test/resources/trending.
 */
class TrendingCacheReviewTest {
    @get:Rule val tmp = TemporaryFolder()
    private val drop = File("src/test/resources/trending")
    private val id = "frozen-yogurt-berry-clusters"
    private val entry = TrendingEntry(id, "Frozen yogurt berry clusters", "trending/$id/hero.webp", "trending/$id/recipe.json", emptyList(), "dessert")
    private val good = File(drop, "$id/recipe.json").readBytes()

    /**
     * R-04: a write the mirror cannot make (here ENOTDIR: an earlier manifest's photo path "trending/<id>" is a file where this
     * week's recipe folder goes; on a phone, a full disk is the same) threw out of TrendingCache.recipe, in TrendingFeed's scope
     * with no handler: the process died, and since the kept manifest is shown before refresh() runs, on every Tonight open.
     */
    @Test fun aMirrorThatCannotBeWrittenIsNoneNotAThrow() {
        val dir = tmp.newFolder("media")
        File(dir, "trending").mkdirs()
        File(dir, "trending/$id").writeText("an earlier photo kept at this path")
        val cache = TrendingCache(dir) { path -> if (path == entry.json) good else null }
        val r = runCatching { cache.recipe(entry) }
        assertTrue("TrendingCache.recipe threw ${r.exceptionOrNull()}", r.isSuccess)
        assertNotNull("the recipe still shows, it is only not kept", r.getOrNull())
        assertFalse(cache.write("trending/$id/hero.webp", byteArrayOf(1)))
    }

    /**
     * R-06: a recipe.json that does not parse was written into the mirror before it was parsed, and recipe() then read the
     * mirror and never asked the host again: a fixed upload under the same id never reached a phone that got the broken one.
     */
    @Test fun aBrokenRecipeIsNotKeptOverTheFixedOne() {
        val dir = tmp.newFolder("media")
        var served = "{\"id\": \"$id\"".toByteArray()       // cut off: not JSON
        val cache = TrendingCache(dir) { path -> if (path == entry.json) served else null }
        assertNull(cache.recipe(entry))
        assertFalse("not kept", File(dir, entry.json).exists())
        served = good                                         // Roy re-uploads the fixed file
        assertNotNull("the broken copy in the mirror hides the fixed one", cache.recipe(entry))
        // A broken copy already on the phone (from 2.21) is dropped once read, so the next ask fetches.
        File(dir, entry.json).writeText("<html>proxy error</html>")
        assertNotNull(cache.recipe(entry))
        assertTrue(File(dir, entry.json).readText().startsWith("{"))
    }

    /** U-1: a recipe corrected under the same id reaches a phone that kept the old one, at the next start that fetches the manifest. */
    @Test fun aCorrectedRecipeReplacesTheKeptOneWhenTheManifestIsFresh() {
        val dir = tmp.newFolder("media")
        var served: ByteArray? = good
        val cache = TrendingCache(dir) { path -> if (path == entry.json) served else null }
        val old = cache.recipe(entry)!!
        val fixed = String(good, Charsets.UTF_8).replace(old.title, "Fixed clusters")
        served = fixed.toByteArray()
        assertEquals("a kept recipe is read from the mirror", old.title, cache.recipe(entry)!!.title)
        assertEquals("Fixed clusters", cache.recipe(entry, fresh = true)!!.title)
        assertEquals("and kept", "Fixed clusters", cache.recipe(entry)!!.title)
        // The host fails, or sends a broken one: the kept copy stands.
        served = null
        assertEquals("Fixed clusters", cache.recipe(entry, fresh = true)!!.title)
        served = "{oops".toByteArray()
        assertEquals("Fixed clusters", cache.recipe(entry, fresh = true)!!.title)
    }

    /**
     * R-11: each write has its own temporary file (two downloads of one path shared "<name>.part": one could move the other's
     * half-written file in place), and none is left beside the kept one.
     */
    @Test fun eachWriteHasItsOwnTemporaryFile() {
        val dir = tmp.newFolder("media")
        val cache = TrendingCache(dir) { null }
        File(dir, "cooking/steps/a.webp.part").mkdirs()           // the shared name, held by another writer
        assertTrue(cache.write("cooking/steps/a.webp", byteArrayOf(9)))
        File(dir, "cooking/steps/a.webp.part").delete()
        assertTrue(cache.write("cooking/steps/a.webp", byteArrayOf(1, 2)))
        assertTrue(cache.write("cooking/steps/a.webp", byteArrayOf(3)))
        assertEquals(listOf("a.webp"), File(dir, "cooking/steps").list()!!.toList())
        assertEquals(3.toByte(), File(dir, "cooking/steps/a.webp").readBytes().single())
    }
}
