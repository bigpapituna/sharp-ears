package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** cook-find: Tonight's search (DishSearch): by name and main ingredient, ranked, over built-in and library dishes alike. */
class DishSearchTest {
    private fun dish(id: String, title: String, vararg ingredients: String, skill: Boolean = false) =
        Recipe(id, title, 2, 30, ingredients.toList(), listOf(CookStep("Cook it.")), skill = skill)

    private val dishes = listOf(
        dish("curry", "Chickpea and spinach curry", "2 tins of chickpeas", "1 bag of spinach", "1 onion"),
        dish("thighs", "Crispy thighs with garlic", "6 chicken thighs", "4 cloves of garlic"),
        dish("chicken", "Chicken", "1 whole chicken", "1 lemon"),
        dish("lemon-chicken", "Lemon chicken and potatoes", "4 chicken legs", "1 kg potatoes"),
        dish("salmon", "Salmon with lemon rice", "2 salmon fillets", "1 cup of rice"),
        dish("brulee", "Crème brûlée", "4 egg yolks", "300 ml cream"),
        dish("frittata", "Potato and onion frittata", "6 eggs", "2 potatoes", "1 onion", "chicken stock"),
        dish("knife", "Knife skills: chicken", "1 chicken", skill = true),
    )

    private fun ids(q: String) = DishSearch.search(dishes, q).map { it.id }

    @Test fun findsByNameRankedTitleFirst() {
        // The whole search as the title wins, a title that starts with it next, then a title word, then the main ingredient.
        assertEquals(listOf("chicken", "lemon-chicken", "thighs"), ids("chicken"))
        assertEquals(listOf("salmon"), ids("salmon"))
        assertEquals(listOf("lemon-chicken", "salmon", "chicken"), ids("lemon"))
    }

    @Test fun findsByMainIngredientNotByEveryLine() {
        // "onion" is the frittata's title word; the curry's onion is its third line, not its main thing.
        assertEquals(listOf("frittata"), ids("onion"))
        assertEquals(listOf("curry"), ids("chickpeas"))
        // The frittata's chicken stock is a flavour, far down its list: never a chicken dish.
        assertFalse("frittata" in ids("chicken"))
    }

    @Test fun halfTypedPluralAndAccentsFind() {
        assertEquals(listOf("chicken", "lemon-chicken", "thighs"), ids("chick").filter { it != "curry" })
        assertTrue("curry" in ids("chick"))   // chickpeas start with it too
        assertEquals(listOf("brulee", "frittata"), ids("eggs"))
        assertEquals(listOf("brulee"), ids("creme brulee"))
        assertEquals(listOf("brulee"), ids("CRÈME"))
        assertEquals(listOf("frittata", "lemon-chicken"), ids("potato"))
    }

    @Test fun everyWordMustBeFound() {
        assertEquals(listOf("lemon-chicken", "chicken"), ids("lemon chicken"))
        assertEquals(emptyList<String>(), ids("lemon beef"))
        assertEquals(listOf("salmon"), ids("salmon with rice"))   // "with" says nothing
    }

    @Test fun aKindOfFoodFindsWhatTheDishIsAbout() {
        assertEquals(listOf("salmon"), ids("fish"))
        assertTrue(ids("vegetarian").containsAll(listOf("curry", "brulee")))
        assertFalse("thighs" in ids("veg"))
    }

    @Test fun blankShortAndSkillsFindNothing() {
        assertEquals(emptyList<String>(), ids(""))
        assertEquals(emptyList<String>(), ids("  "))
        assertEquals(emptyList<String>(), ids("c"))
        assertEquals(emptyList<String>(), ids("!!"))
        assertFalse("knife" in ids("knife"))
    }

    @Test fun theBundledDishesAreFound() {
        val all = Recipes.all.filter { !it.skill }
        assertEquals("salmon-lemon-rice", DishSearch.search(all, "salmon").first().id)
        assertEquals("garlic-tomato-spaghetti", DishSearch.search(all, "spaghetti").first().id)
        assertEquals("shakshuka", DishSearch.search(all, "shak").first().id)
        assertTrue(DishSearch.search(all, "chicken").map { it.id }.containsAll(listOf("lemon-chicken-potatoes", "lemon-garlic-chicken-beans")))
        // Every bundled dish is found by its own title.
        for (r in all) assertEquals(r.id, DishSearch.search(all, r.title).first().id)
    }
}
