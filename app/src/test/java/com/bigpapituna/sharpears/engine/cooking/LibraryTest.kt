package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 2.26: the recipe library (recipes/library.json, staged by scripts/stage_library.py; a copy and one recipe in test resources)
 * reads with Trending's code: the entries (2.37.0: 198, a recipe with no cover yet on the stand-in card photo), and a recipe.json
 * with "clips" through the mirror. With SHARP_EARS_MEDIA set
 * to the staging folder, every staged recipe.json is read too, and every talk.json the manifest names (cook-talk).
 */
class LibraryTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun theLibraryManifestAndAStagedRecipeWithClipsRead() {
        val drop = File("src/test/resources/library")
        val manifest = File(drop, "library.json").readText()
        val m = TrendingManifest.parse(manifest)!!
        assertTrue("a version, not a week: ${m.week}", m.week.matches(Regex("\\d{4}-\\d\\d-\\d\\d-[0-9a-f]{8}")))
        assertEquals("every entry kept (no bad one, no bundled id)", 198, m.entries.size)
        assertEquals("2.37.0: lunch is a kind", 15, m.entries.count { it.category == "lunch" })
        assertTrue(m.entries.all { it.photo in setOf("recipes/${it.id}/cover.webp", "recipes/stand-in.webp") && it.json == "recipes/${it.id}/recipe.json" })

        val e = m.entries.first { it.id == "miso-salmon-greens" }
        val files = mapOf(TrendingManifest.LIBRARY to manifest, e.json to File(drop, "miso-salmon-greens/recipe.json").readText())
        val cache = TrendingCache(tmp.newFolder("media"), TrendingManifest.LIBRARY) { files[it]?.toByteArray() }
        assertEquals(m, cache.refresh())
        assertTrue("nothing kept before: changed", cache.changed)
        val r = cache.recipe(e)!!
        assertEquals(r.steps.indices.toSet(), r.photos.keys)
        assertEquals(mapOf(0 to "recipes/miso-salmon-greens/clip-0.mp4", 4 to "recipes/miso-salmon-greens/clip-4.mp4"), r.clips.filterKeys { it in setOf(0, 4) })
        assertEquals(e.category, r.category)
        cache.refresh()
        assertTrue("the same manifest again: unchanged", !cache.changed)
        assertEquals(r, cache.cached("miso-salmon-greens"))

        System.getenv("SHARP_EARS_MEDIA")?.let { root ->
            val staged = TrendingManifest.parse(File(root, TrendingManifest.LIBRARY).readText())!!
            for (s in staged.entries) Recipes.parse(s.json, File(root, s.json).readText(), remote = true, id = s.id).also { sr ->
                for (p in sr.photos.values + sr.clips.values + s.photo) assertTrue("${s.id}: $p is staged", File(root, p).isFile)
                // cook-talk: a talk file the manifest names is staged and reads against its recipe as the app reads it.
                s.talk?.let { p -> Talks.parse(p, File(root, p).readText(), sr) }
            }
            println("library: ${staged.entries.size} staged recipes read, every photo and clip there, ${staged.entries.count { it.talk != null }} talk files")
        }
    }
}
