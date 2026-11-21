package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.engine.praise.PraiseBags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

/**
 * cook-variety: the coach's openers (engine/cooking/CookOpeners.kt): which kinds apply when, how often each is drawn, the
 * page's kind not echoed at the first step, and the per-recipe asset (assets/cooking/openers/openers.json) covering every
 * bundled recipe and lesson and every library recipe (the ids of src/test/resources/library/library.json, the staged manifest).
 */
class CookOpenersTest {
    private val ANSWERS = setOf(CookCommand.YES, CookCommand.NOT_YET)
    private val TIME = setOf("tonight", "morning", "afternoon", "evening", "today")

    private fun r(minutes: Int) = Recipes.of("shakshuka").copy(minutes = minutes)
    // 2026-11-18 is a Wednesday, 2026-11-21 a Saturday.
    private val wednesday = LocalDateTime.of(2026, 11, 18, 18, 30)

    @Test fun theKindsThatApply() {
        assertEquals(listOf(Opener.FIRST, Opener.RECIPE, Opener.GENERIC), CookOpeners.kinds(r(40), cooked = false, wednesday, own = true))
        assertEquals(listOf(Opener.REPEAT, Opener.GENERIC), CookOpeners.kinds(r(40), cooked = true, wednesday, own = false))
        // Late: from 21:00 to 03:59.
        for (h in listOf(21, 23, 0, 3)) assertTrue("$h", Opener.LATE in CookOpeners.kinds(r(40), true, wednesday.withHour(h), false))
        for (h in listOf(4, 12, 20)) assertFalse("$h", Opener.LATE in CookOpeners.kinds(r(40), true, wednesday.withHour(h), false))
        // The weekend: Saturday and Sunday, not Friday or Monday.
        for (d in 20..23) assertEquals("$d", d in 21..22, Opener.WEEKEND in CookOpeners.kinds(r(40), true, wednesday.withDayOfMonth(d), false))
        // Quick at 25 minutes or less, slow at 75 or more, neither between.
        assertTrue(Opener.QUICK in CookOpeners.kinds(r(25), true, wednesday, false))
        assertFalse(Opener.QUICK in CookOpeners.kinds(r(26), true, wednesday, false))
        assertTrue(Opener.SLOW in CookOpeners.kinds(r(75), true, wednesday, false))
        assertEquals(listOf(Opener.REPEAT, Opener.GENERIC), CookOpeners.kinds(r(74), true, wednesday, false))
        // Everything at once: a first time, the dish's own, late on a Saturday, quick.
        assertEquals(listOf(Opener.FIRST, Opener.RECIPE, Opener.LATE, Opener.WEEKEND, Opener.QUICK, Opener.GENERIC),
            CookOpeners.kinds(r(15), false, LocalDateTime.of(2026, 11, 21, 22, 0), own = true))
    }

    @Test fun thePagesKindIsLeftOutButNeverTheGenericBag() {
        assertEquals(listOf(Opener.RECIPE, Opener.GENERIC), CookOpeners.kinds(r(40), false, wednesday, own = true, avoid = Opener.FIRST))
        assertEquals(listOf(Opener.FIRST, Opener.RECIPE, Opener.GENERIC), CookOpeners.kinds(r(40), false, wednesday, own = true, avoid = Opener.GENERIC))
        val echo = CookOpeners.Echo()
        assertNull(echo.avoid("shakshuka", 0))
        echo.shown("shakshuka", Opener.RECIPE, 1_000)
        assertEquals(Opener.RECIPE, echo.avoid("shakshuka", 1_000 + CookOpeners.ECHO_MS))
        assertNull("another dish", echo.avoid("omelette", 2_000))
        assertNull("long after", echo.avoid("shakshuka", 1_001 + CookOpeners.ECHO_MS))
    }

    /** Each kind about as often as its weight; the generic bag is always in the draw, a fifth of it at the least. */
    @Test fun theDrawFollowsTheWeights() {
        val random = java.util.Random(11)
        val all = listOf(Opener.FIRST, Opener.RECIPE, Opener.LATE, Opener.WEEKEND, Opener.QUICK, Opener.GENERIC)
        val n = 20_000
        val got = List(n) { CookOpeners.pick(all, random) }.groupingBy { it }.eachCount()
        val total = all.sumOf { it.weight }
        for (k in all) assertEquals("$k", k.weight.toDouble() / total, got.getValue(k).toDouble() / n, 0.02)
        assertTrue(Opener.GENERIC.weight * 5 >= Opener.entries.filter { it != Opener.REPEAT && it != Opener.SLOW }.sumOf { it.weight })
        // A repeat on a weekday: the dish's own, the repeat bag and the generic bag, nothing else.
        val plain = CookOpeners.kinds(r(40), true, wednesday, own = true)
        assertEquals(setOf(Opener.RECIPE, Opener.REPEAT, Opener.GENERIC), List(500) { CookOpeners.pick(plain, random) }.toSet())
    }

    @Test fun everyMomentsBagIsAPaceBagAndTheRestHaveNone() {
        assertEquals(PaceBag.entries.filter { it.key.startsWith("open.") }.toSet(), Opener.entries.mapNotNull { it.bag }.toSet())
        assertNull(Opener.RECIPE.bag); assertNull(Opener.GENERIC.bag)
    }

    private fun libraryIds(): List<String> {
        val m = MiniJson.read(File("src/test/resources/library/library.json").readText()) as Map<*, *>
        return (m["recipes"] as List<*>).map { (it as Map<*, *>)["id"] as String }
    }

    /** Three or four lines for every bundled recipe and lesson and every library recipe; no other id. */
    @Test fun everyRecipeHasItsOwnOpeners() {
        val all = CookOpeners.lines()
        // 2.36.0: cook-basics3's 30 lessons came in the same merge with no openers of their own yet (none written or
        // recorded); they draw the moment's bags, as a library recipe staged later does.
        val ids = Recipes.BUNDLED + libraryIds() - BasicsTest.IDS3.toSet()
        assertEquals(152, ids.toSet().size)
        assertEquals(ids.toSet(), all.keys)
        assertTrue("a basics3 lesson with openers: count it above", BasicsTest.IDS3.none { it in all.keys })
        for ((id, lines) in all) {
            assertTrue("$id: ${lines.size}", lines.size in 3..4)
            assertEquals("$id: no line twice", lines.size, lines.toSet().size)
        }
        // With SHARP_EARS_MEDIA (the staged library), its manifest's ids too.
        System.getenv("SHARP_EARS_MEDIA")?.let { root ->
            val staged = TrendingManifest.parse(File(root, TrendingManifest.LIBRARY).readText())!!.entries.map { it.id }
            assertTrue("staged without openers: ${staged - all.keys}", (staged - all.keys).isEmpty())
        }
    }

    @Test fun theOpenersAreSaidLikeEveryOtherLine() {
        val bags = PaceBag.entries.flatMap { it.lines }.map(SpokenCatalog::normalize).toSet()
        val lines = CookOpeners.lines().values.flatten()
        assertEquals("no line in two recipes", lines.size, lines.toSet().size)
        for (l in lines) {
            assertTrue("$l: no exclamation marks", '!' !in l)
            assertTrue("$l: ends a sentence", l.last() in ".?")
            assertTrue("$l: spaced as said", l == SpokenCatalog.normalize(l))
            assertTrue("$l: the recogniser would take it for a command", CookCommand.of(l).let { it == null || it in ANSWERS })
            assertTrue("$l: said at any hour", (l.lowercase().split(Regex("[^a-z']+")).toSet() intersect TIME).isEmpty())
            assertFalse("$l: a first time is its bag's", "first time" in l.lowercase())
            assertFalse("$l: a bag's line", l in bags)
        }
    }

    /** The dish's lines are its own recorded lines (CookLines.of: the recipe's narration unit and the render list). */
    @Test fun aRecipesOpenersAreAmongItsLines() {
        for (r in Recipes.all) assertTrue(r.id, CookOpeners.of(r.id).all { it in CookLines.of(r) })
        assertTrue(CookOpeners.of("no-such-dish").isEmpty())
    }

    @Test fun theDishsBagPlaysEveryLineBeforeAnyRepeats() {
        val lines = CookOpeners.of("shakshuka")
        val bags = PraiseBags(java.util.Random(3))
        val picks = List(lines.size * 4) { bags.next(CookOpeners.bag("shakshuka"), lines) }
        for (round in picks.chunked(lines.size)) assertEquals(lines.toSet(), round.toSet())
        picks.zipWithNext().forEach { (a, b) -> assertTrue(a != b) }
    }

    @Test fun theAssetIsReadStrictly() {
        assertEquals(mapOf("a" to listOf("One.", "Two.")), CookOpeners.parse("""{"openers": {"a": ["One.", " Two. "]}}"""))
        for ((json, field) in listOf("""{"openers": {}, "more": 1}""" to "more", """{"openers": {"a": []}}""" to "openers.a",
                """{"openers": {"a": ["x", ""]}}""" to "openers.a[1]", """{"openers": {"a": "x"}}""" to "openers.a", """[1]""" to "(file)",
                """{"openers": []}""" to "openers")) {
            val e = runCatching { CookOpeners.parse(json) }.exceptionOrNull()
            assertTrue("$json: ${e?.message}", e is IllegalArgumentException && e.message!!.startsWith("cooking/openers/openers.json: $field:"))
        }
    }
}
