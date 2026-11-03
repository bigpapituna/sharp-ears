package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** 2.21 kitchen: Tonight's shelves, a dish's skills, difficulty and time, servings scaling and the week's grocery list. */
class KitchenTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    @Test fun everyDinnerIsOnAShelfWithAPairingAndNoSkillIs() {
        val dinners = Recipes.all.filter { !it.skill }
        for (r in dinners) {
            assertTrue("${r.id}: on a shelf", r.shelves.isNotEmpty())
            assertTrue("${r.id}: a pairing, a drink and a song mood", r.pairing!!.contains(","))
            assertEquals("dinner", r.category)
        }
        for (r in Recipes.all.filter { it.skill }) assertEquals("skill", r.category)
        for (s in listOf(Shelf.DATE_NIGHT, Shelf.COMFORT, Shelf.IMPRESS)) assertTrue(s.title, Kitchen.shelf(Recipes.all, s).size >= 3)
        assertTrue("skills are never on Tonight", Shelf.entries.none { s -> Kitchen.shelf(Recipes.all, s).any { it.skill } })
        // "Under 30 minutes" is the dish's whole time, never a tag: none of the bundled dinners is that quick.
        assertEquals(emptyList<Recipe>(), Kitchen.shelf(Recipes.all, Shelf.QUICK))
        val quick = dinners[0].copy(id = "q", minutes = 25)
        assertEquals(listOf("q"), Kitchen.shelf(listOf(quick), Shelf.QUICK).map { it.id })
    }

    @Test fun skillsComeFromTheStepsWords() {
        fun skills(id: String) = Kitchen.skillsOf(Recipes.of(id)).map { it.recipeId }
        assertTrue(skills("steak-pan-sauce-greens").containsAll(listOf("searing", "pan-sauce")))
        assertTrue("eggs" , "eggs-three-ways" in skills("shakshuka"))
        assertTrue("rice", "rice" in skills("salmon-lemon-rice"))
        for (r in Recipes.all.filter { !it.skill }) {
            val s = Kitchen.skillsOf(r)
            assertTrue("${r.id}: one to three skills, $s", s.size in 1..3)
            s.forEach { assertTrue(it.recipeId, Recipes.of(it.recipeId).skill) }
        }
        assertEquals(emptyList<SkillChip>(), Kitchen.skillsOf(Recipes.of("searing")))
    }

    @Test fun difficultyAndTime() {
        val levels = Recipes.all.filter { !it.skill }.map { Kitchen.difficulty(it) }.toSet()
        assertTrue("the dinners spread over the levels: $levels", levels.size >= 2)
        val snack = Recipe("s", "Snack", 1, 5, listOf("1 banana"), listOf(CookStep("Blend it.", 60), CookStep("Pour it.", 30), CookStep("Drink it.", 30)))
        assertEquals("Easy", Kitchen.difficulty(snack))
        assertEquals("5 min", Kitchen.time(snack))
        assertEquals("35 min", Kitchen.time(Recipes.of("shakshuka")))
        // A two-hour freeze is waiting, not cooking (the Trending clusters: 130 minutes in all).
        val freeze = snack.copy(minutes = 130, steps = snack.steps + CookStep("Freeze it.", 7200, timer = true))
        assertEquals("10 min + 2 h wait", Kitchen.time(freeze))
        assertEquals("50 min + 40 min wait", Kitchen.time(Recipes.of("beef-bolognese")))
    }

    @Test fun servingsScaleTheLeadingNumberOnly() {
        assertEquals("600 g ripe tomatoes, or one tin of tomatoes", Servings.scale("400 g ripe tomatoes, or one tin of tomatoes", 2, 3))
        assertEquals("4 1/2 cloves garlic", Servings.scale("3 cloves garlic", 2, 3))
        assertEquals("2 onions", Servings.scale("1 onion", 2, 4))
        assertEquals("1/2 cup white rice", Servings.scale("1 cup white rice", 2, 1))
        assertEquals("1 1/2 cups risotto rice", Servings.scale("1 cup risotto rice", 2, 3))
        assertEquals("1 tablespoon olive oil", Servings.scale("2 tablespoons olive oil", 2, 1))
        assertEquals("3 beef steaks, about 250 g each and 3 cm thick", Servings.scale("2 beef steaks, about 250 g each and 3 cm thick", 2, 3))
        assertEquals("3/4 teaspoon salt", Servings.scale("1/2 teaspoon salt", 2, 3))
        assertEquals("3 eggs", Servings.scale("1 1/2 eggs", 1, 2))
        // No leading number, no change; the same servings, no change; never 0.
        assertEquals("a handful of basil", Servings.scale("a handful of basil", 2, 6))
        assertEquals("salt", Servings.scale("salt", 2, 1))
        assertEquals("200g pasta", Servings.scale("200g pasta", 2, 4))
        assertEquals("1 lemon", Servings.scale("1 lemon", 2, 2))
        assertEquals("1/4 teaspoon cumin", Servings.scale("1 teaspoon cumin", 12, 1))
        assertEquals("15 g Parmesan cheese", Servings.scale("30 g Parmesan cheese", 2, 1))
    }

    @Test fun groceriesMergeTheSameThingsAndKeepTheRest() {
        val list = Servings.groceries(listOf(
            listOf("1 onion", "2 cloves garlic", "salt", "1 tablespoon olive oil", "a handful of basil"),
            listOf("1 onion", "3 cloves garlic", "salt and pepper", "2 tablespoons olive oil", "400 g tin of tomatoes"),
            listOf("2 onions", "Salt", "400 g tin of tomatoes", "a handful of parsley"),
        ))
        assertEquals(listOf("4 onions", "5 cloves garlic", "salt", "3 tablespoons olive oil", "a handful of basil", "salt and pepper",
            "800 g tin of tomatoes", "a handful of parsley"), list)
        // One dish's list stays as it is.
        val one = Recipes.of("shakshuka").ingredients
        assertEquals(one, Servings.groceries(listOf(one)))
        // The week's five dinners: every line accounted for, nothing named twice.
        val five = Recipes.all.filter { !it.skill }.take(5).map { it.ingredients }
        val week = Servings.groceries(five)
        assertTrue(week.size < five.sumOf { it.size })
        assertEquals(week.size, week.map { it.lowercase() }.toSet().size)
    }
}
