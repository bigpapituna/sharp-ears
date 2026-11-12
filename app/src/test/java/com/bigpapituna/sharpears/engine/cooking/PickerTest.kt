package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** 2.27 "What should I eat?": the answers combine, a choice that leads nowhere is never shown, the protein words, no dead end. */
class PickerTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    private val bundled get() = Recipes.all.filter { !it.skill }

    @Test fun answersCombine() {
        val a = mapOf(Ask.KIND to "dinner", Ask.TIME to "30", Ask.PROTEIN to "chicken")
        assertEquals(listOf("lemon-garlic-chicken-beans", "turkey-lettuce-cups"), Picker.matches(bundled, a).map { it.id })
        assertEquals(listOf("lemon-garlic-chicken-beans"), Picker.matches(bundled, a + (Ask.MOOD to "impress")).map { it.id })
        assertEquals("Dinner, up to 30 minutes, chicken", Picker.summary(a))
        assertEquals("Anything at all", Picker.summary(mapOf(Ask.KIND to Picker.ANY, Ask.MOOD to Picker.ANY)))
        assertEquals("every bundled dish for all Anything", bundled.size, Picker.matches(Recipes.all, mapOf(Ask.TIME to Picker.ANY)).size)
    }

    @Test fun aChoiceThatLeadsNowhereIsHiddenAndAQuestionThatNarrowsNothingIsSkipped() {
        // The bundled dishes are all dinners: the kind is not asked; nothing takes 15 minutes or less, so that choice is hidden.
        val first = Picker.next(bundled, emptyMap())!!
        assertEquals(Ask.TIME, first.ask)
        assertEquals(listOf("30", "60", Picker.ANY), first.choices.map { it.key })
        // Up to 30 leaves two poultry dishes: only Chicken would not narrow, so the main thing is skipped too.
        val q = Picker.next(bundled, mapOf(Ask.TIME to "30"))!!
        assertEquals(Ask.MOOD, q.ask)
        for (c in q.choices) assertTrue(c.key, Picker.matches(bundled, mapOf(Ask.TIME to "30", q.ask to c.key)).isNotEmpty())
        assertNull("one dish left: the picks", Picker.next(bundled, mapOf(Ask.TIME to "30", Ask.MOOD to "impress")))
        // A dessert is never asked for its main thing.
        val sweet = bundled[0].copy(id = "a", category = "dessert", minutes = 10)
        val sweet2 = sweet.copy(id = "b", minutes = 50, ingredients = listOf("200 g salmon"))
        assertEquals(Ask.TIME, Picker.next(listOf(sweet, sweet2), mapOf(Ask.KIND to "dessert"))!!.ask)
        assertNull(Picker.next(listOf(sweet, sweet2), mapOf(Ask.KIND to "dessert", Ask.TIME to Picker.ANY)))
    }

    @Test fun theMainThingComesFromTheIngredientLines() {
        assertEquals(Protein.CHICKEN, Picker.protein(Recipes.of("lemon-chicken-potatoes").ingredients))
        assertEquals(Protein.FISH, Picker.protein(Recipes.of("salmon-lemon-rice").ingredients))
        assertEquals(Protein.MEAT, Picker.protein(Recipes.of("beef-bolognese").ingredients))
        assertEquals(Protein.VEGETARIAN, Picker.protein(Recipes.of("chickpea-spinach-curry").ingredients))
        assertEquals("vegetable stock is still vegetarian", Protein.VEGETARIAN, Picker.protein(Recipes.of("parmesan-risotto").ingredients))
        // The library's lemon-shrimp-orzo: orzo first, the shrimp, then chicken stock (not what it is about, but not vegetarian).
        assertEquals(Protein.FISH, Picker.protein(listOf("150 g orzo", "250 g large raw peeled shrimp", "450 ml chicken stock", "1 lemon")))
        assertEquals(Protein.OTHER, Picker.protein(listOf("400 g mushrooms", "500 ml chicken stock", "1 onion")))
        assertEquals(Protein.FISH, Picker.protein(listOf("2 salmon steaks", "1 lemon")))
        assertEquals(Protein.CHICKEN, Picker.protein(listOf("2 chicken breasts", "2 anchovy fillets in oil")))
    }

    @Test fun picksAreThreeAtATimeAndShowMeOthersGoesRound() {
        val p0 = Picker.picks(bundled, 7)
        assertEquals(3, p0.size)
        assertEquals("the same seed, the same picks", p0, Picker.picks(bundled, 7))
        val seen = (0 until 4).flatMap { Picker.picks(bundled, 7, it) }
        assertEquals("every dish before a repeat", bundled.size, seen.distinctBy { it.id }.size)
        assertEquals(bundled.take(2), Picker.picks(bundled.take(2), 7, 5))
        assertEquals("four: the second page is three too, wrapping round", 3, Picker.picks(bundled.take(4), 7, 1).distinctBy { it.id }.size)
    }

    /** Every path through the questions ends on at least one dish (and every choice shown leads to one). */
    private fun walk(dishes: List<Recipe>, answers: Map<Ask, String> = emptyMap()): Int {
        val q = Picker.next(dishes, answers) ?: return 1.also { assertTrue("$answers: no dish", Picker.matches(dishes, answers).isNotEmpty()) }
        assertTrue("${q.ask}: a choice besides Anything", q.choices.size >= 2)
        return q.choices.sumOf { walk(dishes, answers + (q.ask to it.key)) }
    }

    @Test fun theBundledRecipesNeverDeadEnd() {
        assertTrue(walk(bundled) > 5)
        // With SHARP_EARS_MEDIA (the staged library, scripts/stage_library.py) the whole kitchen is walked too.
        System.getenv("SHARP_EARS_MEDIA")?.let { root ->
            val m = TrendingManifest.parse(File(root, TrendingManifest.LIBRARY).readText())!!
            val all = bundled + m.entries.map { e -> Recipes.parse(e.json, File(root, e.json).readText(), remote = true, id = e.id).copy(category = e.category) }
            println("picker: ${walk(all)} paths through ${all.size} dishes, none empty")
            for (kind in listOf("dinner", null)) println("picker: protein ${kind ?: "all"}: " +
                all.filter { kind == null || it.category == kind }.groupingBy { Picker.protein(it.ingredients) }.eachCount())
        }
    }
}
