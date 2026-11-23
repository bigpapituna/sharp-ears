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
        // "Under 30 minutes" is the dish's whole time, never a tag.
        assertEquals(listOf("lemon-garlic-chicken-beans", "turkey-lettuce-cups"), Kitchen.shelf(Recipes.all, Shelf.QUICK).map { it.id })
        val quick = dinners[0].copy(id = "q", minutes = 25)
        assertEquals(listOf("q"), Kitchen.shelf(listOf(quick), Shelf.QUICK).map { it.id })
        // 2.23: "Under 500 calories" is a serving's calories, never a tag; every bundled dinner says how many, and a dish that doesn't is never on it.
        for (r in dinners) assertTrue("${r.id}: its calories", r.calories in 100..1500)
        assertEquals(4, Kitchen.shelf(Recipes.all, Shelf.LIGHT).size)
        assertEquals(emptyList<Recipe>(), Kitchen.shelf(listOf(quick.copy(calories = 0)), Shelf.LIGHT))
        assertEquals(listOf("q"), Kitchen.shelf(listOf(quick.copy(calories = 500)), Shelf.LIGHT).map { it.id })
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
        // 2.22.1 (QA K-06): the risotto pours in a bought stock; the Stock skill is making one.
        assertTrue("stock" !in skills("parmesan-risotto"))
        assertEquals(listOf("stock"), Kitchen.skillsOf(Recipes.of("searing").copy(id = "x", skill = false,
            steps = listOf(CookStep("Put the bones in a large pot.", 60)))).map { it.recipeId })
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
        // 2.22.1 (QA K-05): the second amount scales with the first.
        assertEquals("600 g ripe tomatoes, or 1 1/2 tins of tomatoes", Servings.scale("400 g ripe tomatoes, or one tin of tomatoes", 2, 3))
        assertEquals("4 1/2 cloves garlic", Servings.scale("3 cloves garlic", 2, 3))
        assertEquals("2 onions", Servings.scale("1 onion", 2, 4))
        assertEquals("1/2 cup white rice", Servings.scale("1 cup white rice", 2, 1))
        assertEquals("1 1/2 cups risotto rice", Servings.scale("1 cup risotto rice", 2, 3))
        // 2.22.1: the water the steps now leave to the ingredients.
        assertEquals("4 1/2 cups water", Servings.scale("1 1/2 cups water", 2, 6))
        assertEquals("1 1/2 cups of water", Servings.scale("half a cup of water", 2, 6))
        assertEquals("1 tablespoon olive oil", Servings.scale("2 tablespoons olive oil", 2, 1))
        assertEquals("3 beef steaks, about 250 g each and 3 cm thick", Servings.scale("2 beef steaks, about 250 g each and 3 cm thick", 2, 3))
        assertEquals("3/4 teaspoon salt", Servings.scale("1/2 teaspoon salt", 2, 3))
        assertEquals("3 eggs", Servings.scale("1 1/2 eggs", 1, 2))
        // No leading number, no change; the same servings, no change; never 0.
        assertEquals("a handful of basil", Servings.scale("a handful of basil", 2, 6))
        assertEquals("salt", Servings.scale("salt", 2, 1))
        assertEquals("200g pasta", Servings.scale("200g pasta", 2, 4))
        assertEquals("1 lemon", Servings.scale("1 lemon", 2, 2))
        assertEquals("1/8 teaspoon cumin", Servings.scale("1 teaspoon cumin", 12, 1))
        assertEquals("15 g Parmesan cheese", Servings.scale("30 g Parmesan cheese", 2, 1))
    }

    @Test fun groceriesMergeTheSameThingsAndKeepTheRest() {
        val list = Servings.groceries(listOf(
            listOf("1 onion", "2 cloves garlic", "salt", "1 tablespoon olive oil", "a handful of basil"),
            listOf("1 onion", "3 cloves garlic", "salt and pepper", "2 tablespoons olive oil", "400 g tin of tomatoes"),
            listOf("2 onions", "Salt", "400 g tin of tomatoes", "a handful of parsley"),
        ))
        assertEquals(listOf("4 onions", "5 cloves garlic", "salt", "3 tablespoons olive oil", "a handful of basil", "salt and pepper",
            "2 tins (400 g) of tomatoes", "a handful of parsley"), list)
        // One dish's list stays as it is.
        val one = Recipes.of("shakshuka").ingredients
        assertEquals(one, Servings.groceries(listOf(one)))
        // The week's five dinners: every line accounted for, nothing named twice.
        val five = Recipes.all.filter { !it.skill }.take(5).map { it.ingredients }
        val week = Servings.groceries(five)
        assertTrue(week.size < five.sumOf { it.size })
        assertEquals(week.size, week.map { it.lowercase() }.toSet().size)
    }

    /** 2.22.1 (QA K-05): the Trending and bundled lines the QA port found wrong at 1, 3 and 8 servings. */
    @Test fun servingsScaleWrittenAmountsSecondAmountsAndTheNoun() {
        // A written amount leads: the risotto's wine scaled with its rice and stock.
        assertEquals("1 cup of dry white wine", Servings.scale("half a cup of dry white wine", 2, 4))
        assertEquals("2 tins of tomatoes", Servings.scale("one tin of tomatoes", 2, 4))
        // The second amount, unless it is per piece or a size.
        assertEquals("12 large yellow onions, about 2800 g", Servings.scale("3 large yellow onions, about 700 g", 2, 8))
        assertEquals("800 g cucumbers, about 8 mini cucumbers or 2 large ones", Servings.scale("400 g cucumbers, about 4 mini cucumbers or 1 large one", 2, 4))
        assertEquals("50 g vanilla protein powder, about 2 scoops", Servings.scale("25 g vanilla protein powder, about one scoop", 2, 4))
        assertEquals("1/2 teaspoon chili flakes, or 1/4 teaspoon for milder", Servings.scale("1 teaspoon chili flakes, or half a teaspoon for milder", 2, 1))
        assertEquals("1 skin-on salmon fillet, about 150 g each", Servings.scale("2 skin-on salmon fillets, about 150 g each", 2, 1))
        // The counted word is the noun, after its adjectives.
        assertEquals("1 skin-on fish fillet, salmon or trout", Servings.scale("2 skin-on fish fillets, salmon or trout", 2, 1))
        assertEquals("2 small red onions", Servings.scale("1 small red onion", 4, 8))
        assertEquals("1 medium sweet potato, about 250 g each", Servings.scale("2 medium sweet potatoes, about 250 g each", 2, 1))
        assertEquals("4 small cloves garlic", Servings.scale("1 small clove garlic", 2, 8))
        assertEquals("1 spring onion", Servings.scale("2 spring onions", 2, 1))
        assertEquals("a weight leaves its noun alone", "1/2 kg potatoes", Servings.scale("1 kg potatoes", 2, 1))
        assertEquals("1/8 teaspoon salt", Servings.scale("1/4 teaspoon salt", 2, 1))
        // A dish's own list, merged with itself, is the dish's list doubled, its second amounts too.
        assertEquals(listOf("800 g ripe tomatoes, or 2 tins of tomatoes"),
            Servings.groceries(listOf(listOf("400 g ripe tomatoes, or one tin of tomatoes"), listOf("400 g ripe tomatoes, or one tin of tomatoes"))))
    }

    /**
     * 2.22.1 (QA K-09, review R-13): Plan my week offers dinners (cook-lunch: and lunches, after them), no snack or skill, and
     * keeps a Trending dinner the feed has not read yet.
     */
    /** 2.26 + cook-lunch: Tonight's kind shelves, the day's meals first (Breakfast, Lunch, Dinners), then the rest. */
    @Test fun theKindShelvesGoBreakfastLunchDinners() {
        val base = Recipes.of("shakshuka")
        val dishes = listOf("drink", "dinner", "side", "lunch", "breakfast", "dessert", "snack").map { base.copy(id = it, category = it) } + Recipes.of("searing")
        assertEquals(listOf("breakfast", "lunch", "dinner", "side", "snack", "dessert", "drink"), Kitchen.byCategory(dishes).map { it.first })
        assertEquals(listOf("Breakfast", "Lunch", "Dinners", "Sides", "Snacks", "Desserts", "Drinks"), Kitchen.byCategory(dishes).map { Kitchen.shelfTitle(it.first) })
        assertEquals("Lunch", Kitchen.categoryLabel("lunch"))
    }

    @Test fun planMyWeekIsDinnersAndLunchesAndKeepsWhatIsStillLoading() {
        val snack = Recipes.of("shakshuka").copy(id = "dip", category = "snack")
        val lunch = Recipes.of("shakshuka").copy(id = "wrap", category = "lunch")
        assertEquals(listOf("shakshuka", "wrap"), Kitchen.plannable(listOf(lunch, Recipes.of("shakshuka"), snack, Recipes.of("searing"))).map { it.id })
        val all = listOf(Recipes.of("shakshuka"), lunch)
        assertEquals("dinner", Kitchen.planWord(listOf("shakshuka"), all))
        assertEquals("dinner", Kitchen.planWord(listOf("shakshuka", "still-loading"), all))
        assertEquals("meal", Kitchen.planWord(listOf("shakshuka", "wrap"), all))
        val saved = listOf("shakshuka", "ginger-broth-salmon-rice", "gone")
        assertEquals("the feed not in yet: all kept", saved, Kitchen.planKept(saved, setOf("shakshuka"), null))
        assertEquals("the feed in, its recipe still loading", listOf("shakshuka", "ginger-broth-salmon-rice"),
            Kitchen.planKept(saved, setOf("shakshuka"), setOf("ginger-broth-salmon-rice")))
        assertEquals(listOf("shakshuka", "ginger-broth-salmon-rice"), Kitchen.planKept(saved, setOf("shakshuka", "ginger-broth-salmon-rice"), emptySet()))
    }
}
