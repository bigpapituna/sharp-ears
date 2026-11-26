package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * cook-find: Tonight's filters (DishFilters). The safety rule first: an allergen filter keeps a dish only when its label says
 * it is free of it; an unlabelled dish (no built-in dinner since cook-safety labelled them) is unknown and left out, and counted as left out for that reason.
 */
class DishFiltersTest {
    private fun dish(id: String, minutes: Int, vararg ingredients: String, allergens: List<String>? = null) =
        Recipe(id, id, 2, minutes, ingredients.toList(), listOf(CookStep("Cook it.")), allergens = allergens.orEmpty(), allergensLabelled = allergens != null)

    private val hummus = dish("hummus", 15, "1 tin of chickpeas", "2 tablespoons tahini", "1 lemon", allergens = listOf("sesame"))
    private val dal = dish("dal", 35, "200 g red lentils", "400 ml coconut milk", "1 onion", allergens = emptyList())
    private val carbonara = dish("carbonara", 25, "200 g spaghetti", "3 eggs", "50 g pecorino", "100 g pancetta", allergens = listOf("gluten", "wheat", "egg", "milk"))
    private val cookies = dish("cookies", 40, "200 g flour", "100 g butter", "100 g chocolate", allergens = listOf("milk", "gluten", "wheat", "may contain soy"))
    private val shakshuka = dish("shakshuka", 30, "6 eggs", "1 tin of tomatoes", "1 onion")           // unlabelled
    private val stew = dish("stew", 150, "1 kg beef", "500 ml stock", allergens = listOf("celery"))
    private val salad = dish("salad", 10, "1 cucumber", "2 tomatoes", "olive oil", allergens = emptyList())
    private val all = listOf(hummus, dal, carbonara, cookies, shakshuka, stew, salad)

    private fun ids(f: DishFilter) = DishFilters.apply(all, f).shown.map { it.id }

    @Test fun anUnlabelledDishIsUnknownNeverFree() {
        for (a in Allergen.entries) if (a != Allergen.EGG) assertEquals(a.name, Known.UNKNOWN, DishFilters.known(shakshuka, a))
        assertEquals(Known.CONTAINS, DishFilters.known(shakshuka, Allergen.EGG))    // its words still name the eggs
        val r = DishFilters.apply(all, DishFilter(avoid = setOf(Allergen.PEANUTS)))
        assertFalse("shakshuka" in r.shown.map { it.id })
        assertEquals(1, r.unknown)
        // Left out for its eggs, it is not counted as unknown.
        assertEquals(0, DishFilters.apply(all, DishFilter(avoid = setOf(Allergen.EGG))).unknown)
        // cook-238: cook-safety labelled the 12 bundled dinners (lemon-garlic-chicken-beans as [], none), so none is unknown now:
        // an allergen filter keeps exactly those whose label and words are free of it, and counts none as unknown.
        val bundled = Recipes.all.filter { !it.skill }
        assertEquals(12, bundled.size)
        assertTrue(bundled.filter { !it.allergensLabelled }.map { it.id }.toString(), bundled.all { it.allergensLabelled })
        val sesame = DishFilters.apply(bundled, DishFilter(avoid = setOf(Allergen.SESAME)))
        assertEquals(0, sesame.unknown)
        assertEquals(bundled.filter { DishFilters.known(it, Allergen.SESAME) == Known.FREE }.map { it.id }, sesame.shown.map { it.id })
        assertTrue("lemon-garlic-chicken-beans" in DishFilters.apply(bundled, DishFilter(avoid = setOf(Allergen.MILK))).shown.map { it.id })
        assertFalse("shakshuka" in DishFilters.apply(bundled, DishFilter(avoid = setOf(Allergen.MILK))).shown.map { it.id })
    }

    @Test fun theLabelLeavesOutWhatItNamesMayContainToo() {
        assertEquals(listOf("hummus", "dal", "salad"), ids(DishFilter(avoid = setOf(Allergen.MILK))).filter { it != "stew" })
        assertFalse("cookies" in ids(DishFilter(avoid = setOf(Allergen.SOY))))    // "may contain soy"
        assertFalse("hummus" in ids(DishFilter(avoid = setOf(Allergen.SESAME))))
        assertEquals(listOf("dal", "salad"), ids(DishFilter(avoid = setOf(Allergen.SESAME, Allergen.CELERY, Allergen.GLUTEN))))
        assertTrue(Allergen.SHELLFISH.labelled("crustaceans") && Allergen.SHELLFISH.labelled("may contain molluscs"))
        assertTrue(Allergen.GLUTEN.labelled("wheat") && Allergen.TREE_NUTS.labelled("Tree nuts"))
    }

    @Test fun theWordsCatchWhatALabelMissed() {
        val missed = dish("toast", 5, "2 slices of bread", "1 tablespoon butter", allergens = emptyList())
        assertEquals(Known.CONTAINS, DishFilters.known(missed, Allergen.GLUTEN))
        assertEquals(Known.CONTAINS, DishFilters.known(missed, Allergen.MILK))
        // Look-alikes are not the allergen.
        val vegan = dish("v", 5, "400 ml coconut milk", "2 tablespoons peanut butter", "a pinch of nutmeg", "100 g butter beans", "50 g gram flour",
            "1 tablespoon cornflour", "2 tablespoons rice vinegar", allergens = listOf("peanuts"))
        assertEquals(Known.FREE, DishFilters.known(vegan, Allergen.MILK))
        assertEquals(Known.FREE, DishFilters.known(vegan, Allergen.TREE_NUTS))
        assertEquals(Known.FREE, DishFilters.known(vegan, Allergen.GLUTEN))
        assertEquals(Known.FREE, DishFilters.known(vegan, Allergen.SULPHITES))
        assertEquals(Known.CONTAINS, DishFilters.known(vegan, Allergen.PEANUTS))
        assertTrue(Allergen.MILK.named("2 tablespoons crème fraîche"))
        assertTrue(Allergen.FISH.named("1 teaspoon Worcestershire sauce") && !Allergen.FISH.named("1 teaspoon vegetarian Worcestershire sauce"))
        assertTrue(Allergen.TREE_NUTS.named("50 g almonds") && !Allergen.TREE_NUTS.named("100 ml coconut cream"))
    }

    @Test fun dietsComeFromTheWordsAndVeganNeedsALabel() {
        assertEquals(listOf("hummus", "dal", "cookies", "shakshuka", "salad"), ids(DishFilter(diet = Diet.VEGETARIAN)))
        // Vegan: labelled free of milk and egg; the unlabelled shakshuka cannot be told, the cookies have butter.
        assertEquals(listOf("hummus", "dal", "salad"), ids(DishFilter(diet = Diet.VEGAN)))
        // Pecorino (rennet), gelatine, a plain stock and a fish on the label are not vegetarian; a vegetable stock is.
        assertFalse(DishFilters.vegetarian(dish("risotto", 30, "300 g rice", "50 g parmesan")))
        assertFalse(DishFilters.vegetarian(dish("jelly", 30, "4 sheets of gelatine", "500 ml juice")))
        assertFalse(DishFilters.vegetarian(dish("soup", 30, "2 carrots", "1 litre stock")))
        assertTrue(DishFilters.vegetarian(dish("soup2", 30, "2 carrots", "1 litre vegetable stock")))
        assertFalse(DishFilters.vegetarian(dish("kimchi", 30, "200 g kimchi", "100 g flour", allergens = listOf("fish", "gluten"))))
        assertFalse(DishFilters.vegan(dish("toast", 5, "1 slice of rye", "1 teaspoon honey", allergens = listOf("gluten"))))
    }

    @Test fun timeBucketsUseTheTotalTime() {
        assertEquals(listOf("hummus", "salad"), ids(DishFilter(time = TimeBucket.QUICK)))
        assertEquals(listOf("hummus", "carbonara", "shakshuka", "salad"), ids(DishFilter(time = TimeBucket.HALF)))
        assertEquals(listOf("hummus", "dal", "carbonara", "cookies", "shakshuka", "salad"), ids(DishFilter(time = TimeBucket.HOUR)))
        assertEquals(listOf("stew"), ids(DishFilter(time = TimeBucket.LONG)))
        assertEquals(listOf("hummus", "salad"), ids(DishFilter(diet = Diet.VEGAN, time = TimeBucket.QUICK)))
    }

    @Test fun noFilterKeepsEveryDishAndAFilterIsKept() {
        assertEquals(all, DishFilters.apply(all, DishFilter()).shown)
        val f = DishFilter(Diet.VEGAN, setOf(Allergen.SESAME, Allergen.MILK), TimeBucket.HALF)
        assertEquals("diet=VEGAN;avoid=MILK,SESAME;time=HALF", f.encode())
        assertEquals(f, DishFilter.decode(f.encode()))
        assertEquals(4, f.count)
        assertEquals(DishFilter(), DishFilter.decode(null))
        assertEquals(DishFilter(avoid = setOf(Allergen.EGG)), DishFilter.decode("diet=KETO;avoid=EGG,LUPIN;time=NEVER;junk"))
        assertEquals("", DishFilter().encode())
    }

    @Test fun aRemoteRecipeWithAnEmptyListIsLabelledAndOneWithoutIsNot() {
        val with = Recipes.parse("x.json", """{"id":"x","title":"X","serves":2,"minutes":10,"ingredients":["1 cucumber"],"steps":[{"text":"Slice."}],"allergens":[]}""", remote = true, id = "x")
        val without = Recipes.parse("y.json", """{"id":"y","title":"Y","serves":2,"minutes":10,"ingredients":["1 cucumber"],"steps":[{"text":"Slice."}]}""", remote = true, id = "y")
        assertTrue(with.allergensLabelled && !without.allergensLabelled)
        assertEquals(Known.FREE, DishFilters.known(with, Allergen.SESAME))
        assertEquals(Known.UNKNOWN, DishFilters.known(without, Allergen.SESAME))
    }

    // cook-filters: meal, main ingredient and cuisine; any of a group, and every group on.
    @Test fun mealMainAndCuisineFilters() {
        val curry = Recipe("thai-curry", "Thai curry", 2, 30, listOf("400 g chicken thighs", "1 tin coconut milk"), listOf(CookStep("Cook.")), cuisine = "thai")
        val pancakes = Recipe("fluffy-pancakes", "Pancakes", 2, 20, listOf("200 g flour", "2 eggs"), listOf(CookStep("Cook.")), category = "breakfast")
        val tacos = Recipe("fish-tacos", "Fish tacos", 2, 25, listOf("400 g cod", "8 tortillas"), listOf(CookStep("Cook.")), category = "lunch", cuisine = "mexican")
        val dishes = listOf(curry, pancakes, tacos)
        fun ids(f: DishFilter) = DishFilters.apply(dishes, f).shown.map { it.id }
        assertEquals(listOf("fluffy-pancakes", "fish-tacos"), ids(DishFilter(kinds = setOf("breakfast", "lunch"))))
        assertEquals(listOf("thai-curry", "fish-tacos"), ids(DishFilter(mains = setOf(Main.CHICKEN, Main.FISH))))
        assertEquals(listOf("fish-tacos"), ids(DishFilter(kinds = setOf("lunch"), mains = setOf(Main.FISH), cuisines = setOf("mexican"))))
        assertEquals(listOf("fluffy-pancakes"), ids(DishFilter(cuisines = setOf("american"))))   // from the app's tags, not the file
        assertEquals(listOf("thai", "american", "mexican").sorted(), Cuisines.present(dishes).sorted())
        val f = DishFilter(kinds = setOf("lunch", "breakfast"), mains = setOf(Main.FISH), cuisines = setOf("thai", "korean"), time = TimeBucket.HALF)
        assertEquals("kind=breakfast,lunch;main=FISH;cuisine=korean,thai;time=HALF", f.encode())
        assertEquals(f, DishFilter.decode(f.encode()))
        assertEquals(6, f.count)
        assertEquals(DishFilter(kinds = setOf("lunch")), DishFilter.decode("kind=lunch,brunch;cuisine=martian"))
        assertEquals(listOf("thai-curry"), DishSearch.search(dishes, "thai").map { it.id })
        assertEquals(listOf("fish-tacos"), DishSearch.search(dishes, "mexican fish").map { it.id })
    }

    @Test fun everyCuisineTagIsKnownAndEveryBuiltInDinnerChecked() {
        assertTrue(CUISINE_TAGS.values.filter { it !in Cuisines.ALL }.toString(), CUISINE_TAGS.values.all { it in Cuisines.ALL })
        assertEquals("italian", Cuisines.of(Recipes.all.first { it.id == "beef-bolognese" }))
        val r = Recipes.parse("z.json", """{"id":"z","title":"Z","serves":2,"minutes":10,"ingredients":["1 egg"],"steps":[{"text":"Fry."}],"cuisine":"martian"}""", remote = true, id = "z")
        assertEquals(null, r.cuisine)
        assertEquals("korean", Recipes.parse("k.json", """{"id":"k","title":"K","serves":2,"minutes":10,"ingredients":["1 egg"],"steps":[{"text":"Fry."}],"cuisine":"korean"}""", remote = true, id = "k").cuisine)
    }
}
