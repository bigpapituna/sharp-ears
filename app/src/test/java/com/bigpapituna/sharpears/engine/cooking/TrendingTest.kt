package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 2.21: the Trending manifest and its recipes (the 2026-W45 drop's manifest and one recipe in test resources), and the mirror:
 * one fetch per refresh, the last good copy kept when the host fails, recipes fetched once, old ones pruned.
 */
class TrendingTest {
    @get:Rule val tmp = TemporaryFolder()
    private val drop = File("src/test/resources/trending")

    @Test fun theW45ManifestReadsWithItsFiveRecipes() {
        val m = TrendingManifest.parse(File(drop, "trending.json").readText())!!
        assertEquals("2026-W45", m.week)
        assertEquals(5, m.entries.size)
        assertEquals(listOf("dinner", "dinner", "dessert", "snack", "side"), m.entries.map { it.category })
        val e = m.entries.first { it.id == "frozen-yogurt-berry-clusters" }
        assertEquals("trending/frozen-yogurt-berry-clusters/hero.webp", e.photo)
        assertEquals("trending/frozen-yogurt-berry-clusters/recipe.json", e.json)
    }

    @Test fun aBadManifestIsNoneAndABadEntryIsLeftOut() {
        assertNull(TrendingManifest.parse("{oops"))
        assertNull(TrendingManifest.parse("""{"recipes":[]}"""))
        val ok = """{"id":"a","title":"A","category":"snack","photo":"trending/a/hero.webp","json":"trending/a/recipe.json","shelves":[]}"""
        fun one(entry: String) = TrendingManifest.parse("""{"week":"2026-W45","recipes":[$ok,$entry]}""")!!.entries.map { it.id }
        assertEquals(listOf("a"), one(ok.replace("\"a\"", "\"b\"").replace("snack", "brunch")))          // unknown category
        // cook-lunch: a lunch stands. An older version (no "lunch" in its CATEGORIES) drops that entry as it drops "brunch"
        // here: that one alone, the rest of the manifest (the library) still shown.
        assertEquals(listOf("a", "b"), one(ok.replace("\"a\"", "\"b\"").replace("snack", "lunch")))
        assertEquals("lunch", TrendingManifest.parse("""{"week":"w","recipes":[${ok.replace("snack", "lunch")}]}""")!!.entries.single().category)
        val many = (1..5).joinToString(",") { ok.replace("\"a\"", "\"x$it\"") }
        assertEquals("one unknown kind among many: only it goes", (1..5).map { "x$it" },
            TrendingManifest.parse("""{"version":"v","recipes":[$many,${ok.replace("\"a\"", "\"y\"").replace("snack", "brunch")}]}""")!!.entries.map { it.id })
        assertEquals(listOf("a"), one(ok.replace("\"a\"", "\"b\"").replace("trending/a/hero", "../a/hero")))   // a way out
        assertEquals(listOf("a"), one(ok.replace("\"a\"", "\"b\"").replace("trending/a/recipe", "https://x/recipe")))
        assertEquals(listOf("a"), one(ok.replace("\"a\"", "\"shakshuka\"")))                              // a bundled id
        assertEquals(listOf("a", "c"), one(ok.replace("\"a\"", "\"c\"")))
    }

    @Test fun theRemoteRecipeReadsStrictlyWithItsPhotosAllergensAndTrend() {
        val json = File(drop, "frozen-yogurt-berry-clusters/recipe.json").readText()
        val r = Recipes.parse("trending/frozen-yogurt-berry-clusters/recipe.json", json, remote = true, id = "frozen-yogurt-berry-clusters")
        assertEquals("snack", r.category)
        assertEquals(130, r.minutes)
        assertEquals("trending (and its category) is not a shelf here: dropped", emptyList<String>(), r.shelves)
        assertEquals(listOf("milk", "soy", "may contain nuts"), r.allergens)
        assertEquals("the frozen yogurt fruit clusters trend", r.inspiredBy)
        assertEquals("one photo shared by two steps", r.photos[0], r.photos[1])
        assertEquals(r.steps.indices.toSet(), r.photos.keys)
        assertTrue(r.pairing!!.isNotBlank())
        assertEquals("10 min + 2 h wait", Kitchen.time(r))
        assertTrue("not under 30 minutes", Kitchen.shelf(listOf(r), Shelf.QUICK).isEmpty())
        // Bundled files may not carry the remote fields; a remote one may not name a step that is not there.
        assertTrue(runCatching { Recipes.parse("frozen-yogurt-berry-clusters.json", json) }.exceptionOrNull()!!.message!!.contains("photos: unknown field"))
        val bad = json.replace("\"7\": \"trending", "\"9\": \"trending")
        assertTrue(runCatching { Recipes.parse("x", bad, remote = true, id = "frozen-yogurt-berry-clusters") }.exceptionOrNull()!!.message!!.contains("photos.9"))
        assertTrue(runCatching { Recipes.parse("x", json, remote = true, id = "other") }.exceptionOrNull()!!.message!!.contains("manifest's id"))
    }

    /** A host that serves [files] (path to text) and counts the asks; [down] makes every ask fail. */
    private class Host(val files: MutableMap<String, String>) {
        var asks = mutableListOf<String>()
        var down = false
        fun fetch(path: String): ByteArray? { asks += path; return if (down) null else files[path]?.toByteArray() }
    }

    @Test fun theMirrorKeepsTheLastGoodCopyAndFetchesARecipeOnce() {
        val recipe = File(drop, "frozen-yogurt-berry-clusters/recipe.json").readText()
        val manifest = File(drop, "trending.json").readText()
        val host = Host(mutableMapOf(TrendingManifest.PATH to manifest, "trending/frozen-yogurt-berry-clusters/recipe.json" to recipe))
        val dir = tmp.newFolder("media")
        val cache = TrendingCache(dir, host::fetch)
        assertNull("nothing kept yet", cache.load())
        val m = cache.refresh()!!
        assertEquals("2026-W45", m.week)
        assertTrue(File(dir, TrendingManifest.PATH).isFile)
        val e = m.entries.first { it.id == "frozen-yogurt-berry-clusters" }
        assertNotNull(cache.recipe(e))
        assertNotNull(cache.recipe(e))
        assertEquals("fetched once, then read from the mirror", 1, host.asks.count { it == e.json })
        assertEquals("the manifest's category wins", "snack", cache.recipe(e)!!.category)
        assertNull("a recipe the host does not have", cache.recipe(m.entries.first { it.id == "french-onion-pasta" }))
        assertNotNull("a lesson restored before the feed loads finds it on disk", cache.cached("frozen-yogurt-berry-clusters"))

        // The host fails, or sends something that is not a manifest: the last good copy stands.
        host.down = true
        assertEquals(m, cache.refresh())
        host.down = false
        host.files[TrendingManifest.PATH] = "<html>error</html>"
        assertEquals(m, cache.refresh())
        assertEquals(m, TrendingCache(dir, host::fetch).load())

        // Next week's drop: the old recipes' folders go.
        host.files[TrendingManifest.PATH] = """{"week":"2026-W46","recipes":[{"id":"new-one","title":"New","category":"drink","photo":"trending/new-one/hero.webp","json":"trending/new-one/recipe.json"}]}"""
        assertEquals("2026-W46", cache.refresh()!!.week)
        assertTrue(!File(dir, "trending/frozen-yogurt-berry-clusters").exists())
        assertTrue("the paths stay in the mirror", cache.file("../x") == null && cache.file("trending/../x") == null)
    }
}
