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

    // cook-pick (Roy, 2026-11-20): every answer listed in order, one that leaves no dish greyed out, no question skipped for
    // narrowing nothing; skipped only when every answer but Anything leaves no dish.
    @Test fun everyChoiceIsListedAndOneThatLeadsNowhereIsGreyedOut() {
        // The bundled dishes are all dinners: the kind is still asked, every kind listed, only Dinner and Surprise me open.
        val first = Picker.next(bundled, emptyMap())!!
        assertEquals(Ask.KIND, first.ask)
        assertEquals(Recipes.CATEGORIES + Picker.ANY, first.choices.map { it.key })
        assertEquals(Recipes.CATEGORIES.toSet() - "dinner", first.empty)
        assertTrue("Dinner gives what Surprise me gives and still shows, open", first.open(first.choices.first { it.key == "dinner" }))
        assertEquals("cook-lunch: the day's meals first", listOf("Breakfast", "Lunch", "Dinner", "A side", "A snack", "Dessert", "A drink", "Surprise me"),
            first.choices.map { it.label })
        assertTrue(first.open(first.choices.last()))
        // Nothing takes 20 minutes or less: About 15 minutes shows, greyed out.
        val time = Picker.next(bundled, mapOf(Ask.KIND to "dinner"))!!
        assertEquals(Ask.TIME, time.ask)
        assertEquals(listOf("15", "30", "60", Picker.ANY), time.choices.map { it.key })
        assertEquals(setOf("15"), time.empty)
        // Up to 30 leaves two poultry dishes: the main thing is asked anyway, all five answers listed, open only where a dish is.
        val a = mapOf(Ask.KIND to "dinner", Ask.TIME to "30")
        val main = Picker.next(bundled, a)!!
        assertEquals(Ask.PROTEIN, main.ask)
        assertEquals(listOf("chicken", "meat", "fish", "veg", Picker.ANY), main.choices.map { it.key })
        for (c in main.choices) assertEquals(c.key, Picker.matches(bundled, a + (main.ask to c.key)).isNotEmpty(), main.open(c))
        // Two dishes left: the mood is still asked; after it there is nothing left: the picks.
        val one = a + (Ask.PROTEIN to "chicken") + (Ask.MOOD to "impress")
        assertEquals(1, Picker.matches(bundled, one).size)
        assertEquals(Ask.MOOD, Picker.next(bundled, a + (Ask.PROTEIN to "chicken"))!!.ask)
        assertNull(Picker.next(bundled, one))
    }

    @Test fun aQuestionIsSkippedOnlyWhenNothingButAnythingLeadsAnywhere() {
        // Two desserts of 10 and 50 minutes, no calories, no shelves: the time is asked; the main thing never is for a dessert;
        // the mood is skipped (every mood but Anything leaves none).
        val sweet = bundled[0].copy(id = "a", category = "dessert", minutes = 10, calories = 0, shelves = emptyList(), ingredients = listOf("200 g flour"))
        val sweet2 = sweet.copy(id = "b", minutes = 50, ingredients = listOf("200 g salmon"))
        val two = listOf(sweet, sweet2)
        assertEquals(Ask.TIME, Picker.next(two, mapOf(Ask.KIND to "dessert"))!!.ask)
        assertNull(Picker.next(two, mapOf(Ask.KIND to "dessert", Ask.TIME to Picker.ANY)))
        // The same two dinners: the main thing is asked (vegetarian and fish open, chicken and meat greyed out).
        val dinners = two.map { it.copy(category = "dinner") }
        val main = Picker.next(dinners, mapOf(Ask.KIND to "dinner", Ask.TIME to Picker.ANY))!!
        assertEquals(Ask.PROTEIN, main.ask)
        assertEquals(setOf("chicken", "meat"), main.empty)
        // One dish left (About 15 minutes keeps the 10-minute one): straight to it, though the main thing would still have a choice.
        assertEquals(1, Picker.matches(dinners, mapOf(Ask.KIND to "dinner", Ask.TIME to "15")).size)
        assertNull("one dish left: the picks", Picker.next(dinners, mapOf(Ask.KIND to "dinner", Ask.TIME to "15")))
        // A question where only one answer leads anywhere, and it gives what Anything gives, is still asked.
        val both = dinners.map { it.copy(minutes = 50) }
        val t = Picker.next(both, mapOf(Ask.KIND to "dinner"))!!
        assertEquals(Ask.TIME, t.ask)
        assertEquals(setOf("15", "30"), t.empty)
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

    // cook-pick (Roy, 2026-11-20: "All available options should be shown"): the picks are every match, no cap of three, no paging.
    @Test fun picksAreEveryMatchOnceInASteadyOrder() {
        val all = Picker.picks(bundled, 7)
        assertTrue("more than the old three", all.size > 3)
        assertEquals("every dish, each once", bundled.map { it.id }.sorted(), all.map { it.id }.sorted())
        assertEquals("the same seed, the same order (the list holds still while open)", all, Picker.picks(bundled, 7))
        assertTrue("another opening, another order", Picker.picks(bundled, 8) != all)
        // Anything at all: the whole kitchen, however many.
        val many = (1..150).map { bundled[0].copy(id = "dish-$it") }
        assertEquals(150, Picker.picks(Picker.matches(many, Ask.entries.associateWith { Picker.ANY }), 7).size)
        assertEquals(bundled.take(2).toSet(), Picker.picks(bundled.take(2), 7).toSet())
        assertTrue(Picker.picks(emptyList(), 7).isEmpty())
    }

    @Test fun aQuestionShowsEveryChoiceThatLeadsSomewhere() {
        // One dish of each kind: every kind and Surprise me on the first screen, nothing kept back behind a "more".
        val kinds = Recipes.CATEGORIES.mapIndexed { i, c -> bundled[0].copy(id = "k$i", category = c) }
        val first = Picker.next(kinds, emptyMap())!!
        assertEquals(Ask.KIND, first.ask)
        assertEquals(Recipes.CATEGORIES + Picker.ANY, first.choices.map { it.key })
        assertTrue("every kind open", first.empty.isEmpty())
    }

    /**
     * Every path through the questions ends on at least one dish, all of them picked: each question lists every answer, at
     * least one besides Anything is open, an open one leads to a dish and a greyed-out one to none (and cannot be taken).
     */
    private fun walk(dishes: List<Recipe>, answers: Map<Ask, String> = emptyMap()): Int {
        val q = Picker.next(dishes, answers) ?: return 1.also {
            val m = Picker.matches(dishes, answers)
            assertTrue("$answers: no dish", m.isNotEmpty())
            assertEquals("$answers: every match is shown", m.size, Picker.picks(m, 7).size)
        }
        val every = mapOf(Ask.KIND to Recipes.CATEGORIES.size + 1, Ask.TIME to 4, Ask.PROTEIN to 5, Ask.MOOD to 5)
        assertEquals("${q.ask}: every answer listed", every.getValue(q.ask), q.choices.size)
        assertEquals("${q.ask}: Anything last and open", Picker.ANY, q.choices.last().key)
        assertTrue(q.open(q.choices.last()))
        assertTrue("${q.ask}: an open choice besides Anything", q.choices.any { it.key != Picker.ANY && q.open(it) })
        for (c in q.choices) assertEquals("$answers ${q.ask}=${c.key}", q.open(c), Picker.matches(dishes, answers + (q.ask to c.key)).isNotEmpty())
        return q.choices.filter(q::open).sumOf { walk(dishes, answers + (q.ask to it.key)) }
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

    // cook-motion: the flow's prefill (time of day, "Same as last time") and the results' bands, sorts and lead dish.
    @Test fun theKindFollowsTheTimeOfDay() {
        val all = Recipes.CATEGORIES.mapIndexed { i, c -> bundled[0].copy(id = "d$i", category = c) }
        val q = Picker.next(all, emptyMap())!!
        assertEquals("breakfast" to "breakfast", Picker.ordered(q, 8).let { it.first.first().key to it.second })
        assertEquals("dinner" to "dinner", Picker.ordered(q, 19).let { it.first.first().key to it.second })
        // cook-lunch: lunch from 11:00 to 15:59 (2.27 suggested none at midday).
        assertEquals("lunch" to "lunch", Picker.ordered(q, 13).let { it.first.first().key to it.second })
        assertEquals(listOf("breakfast", "lunch", "lunch", "dinner"), listOf(10, 11, 15, 16).map(Picker::suggestedKind))
        assertEquals("lunch moves ahead of breakfast, the rest as they were", listOf("lunch", "breakfast") + q.choices.map { it.key }.drop(2),
            Picker.ordered(q, 12).first.map { it.key })
        assertEquals("Surprise me stays last", Picker.ANY, Picker.ordered(q, 8).first.last().key)
        // A suggested kind with no dish is not moved (it would be greyed out at the top).
        val q2 = Picker.next(bundled, emptyMap())!!
        assertEquals(q2.choices to null, Picker.ordered(q2, 8))
        assertEquals("time is never reordered", Picker.next(bundled, mapOf(Ask.KIND to "dinner"))!!.choices.map { it.key },
            Picker.ordered(Picker.next(bundled, mapOf(Ask.KIND to "dinner"))!!, 8).first.map { it.key })
    }

    /** cook-lunch: a lunch is asked the main thing, as a dinner is (only a dessert or a drink never is). */
    @Test fun aLunchIsAskedTheMainThing() {
        val lunches = bundled.map { it.copy(category = "lunch") }
        assertEquals(Ask.TIME, Picker.next(lunches, mapOf(Ask.KIND to "lunch"))!!.ask)
        assertEquals(Ask.PROTEIN, Picker.next(lunches, mapOf(Ask.KIND to "lunch", Ask.TIME to Picker.ANY))!!.ask)
        assertEquals("Lunch, up to 30 minutes", Picker.summary(mapOf(Ask.KIND to "lunch", Ask.TIME to "30")))
        assertEquals("Lunch", Picker.trailLabel(Ask.KIND, "lunch"))
        // Breakfast, lunch, dinner among the dishes: each meal's own, Surprise me all of them.
        val day = listOf(bundled[0].copy(id = "b", category = "breakfast"), bundled[1].copy(id = "l", category = "lunch"), bundled[2].copy(id = "d"))
        assertEquals(listOf("l"), Picker.matches(day, mapOf(Ask.KIND to "lunch")).map { it.id })
        assertEquals(3, Picker.matches(day, mapOf(Ask.KIND to Picker.ANY)).size)
    }

    @Test fun sameAsLastTimeReplaysWhatStillLeadsSomewhere() {
        val last = listOf(Ask.KIND to "dinner", Ask.TIME to "30", Ask.PROTEIN to "chicken")
        assertEquals(last, Picker.decode(Picker.encode(last)))
        assertEquals(listOf("Dinner", "Up to 30 minutes", "Any main thing", "Any mood", "No rush"),
            listOf(Picker.trailLabel(Ask.KIND, "dinner"), Picker.trailLabel(Ask.TIME, "30"), Picker.trailLabel(Ask.PROTEIN, Picker.ANY),
                Picker.trailLabel(Ask.MOOD, Picker.ANY), Picker.trailLabel(Ask.TIME, Picker.ANY)))
        assertEquals(emptyList<Pair<Ask, String>>(), Picker.decode(null))
        assertEquals(listOf(Ask.KIND to "dinner"), Picker.decode("KIND=dinner;NOPE=x;TIME=30"))
        assertEquals(last, Picker.replay(bundled, last))
        // About 15 minutes leaves no bundled dinner now: the replay stops before it.
        assertEquals(listOf(Ask.KIND to "dinner"), Picker.replay(bundled, listOf(Ask.KIND to "dinner", Ask.TIME to "15", Ask.PROTEIN to "chicken")))
    }

    @Test fun theResultsAreBandedSortedAndLed() {
        val r = bundled[0]
        assertEquals(Picker.Band.QUICK, Picker.band(r.copy(minutes = 20)))
        assertEquals(Picker.Band.MID, Picker.band(r.copy(minutes = 21)))
        assertEquals(Picker.Band.MID, Picker.band(r.copy(minutes = 40)))
        assertEquals(Picker.Band.LONG, Picker.band(r.copy(minutes = 41)))
        val a = r.copy(id = "a", minutes = 45, calories = 300); val b = r.copy(id = "b", minutes = 15, calories = 0); val c = r.copy(id = "c", minutes = 30, calories = 500)
        assertEquals(listOf("b", "c", "a"), Picker.sorted(listOf(a, b, c), Picker.Sort.QUICKEST).map { it.id })
        assertEquals("no calories goes last", listOf("a", "c", "b"), Picker.sorted(listOf(a, b, c), Picker.Sort.LIGHTEST).map { it.id })
        assertEquals(Picker.Sort.entries, Picker.sorts(listOf(a, b, c)))
        assertEquals("Lightest only when most say their calories", listOf(Picker.Sort.PICKS, Picker.Sort.QUICKEST), Picker.sorts(listOf(a, b, b.copy(id = "d"))))
        assertEquals("a rated favourite not cooked this week leads", "c", Picker.best(listOf(a, b, c), mapOf("c" to 5, "b" to 4), recent = setOf("b"))?.id)
        assertEquals("else one not cooked lately", "b", Picker.best(listOf(a, b, c), emptyMap(), recent = setOf("a"))?.id)
        assertEquals(null, Picker.best(emptyList(), emptyMap(), emptySet()))
    }
}
