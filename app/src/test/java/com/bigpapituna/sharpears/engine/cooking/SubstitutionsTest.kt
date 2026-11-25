package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** cook-step 5: the kitchen's swap table (assets/cooking/swaps/substitutions.json) and how a step finds what it uses. */
class SubstitutionsTest {
    private val table = Substitutions.load { fail(it) }

    private val small = Substitutions.parse("""{"version":1,"items":[
        {"ingredient":"milk","aliases":["whole milk"],"swaps":[{"use":"Use oat milk.","ratio":"1:1","note":"a little sweeter"}],"no_swap":false},
        {"ingredient":"buttermilk","aliases":[],"swaps":[{"use":"Stir a tablespoon of lemon juice into a cup of milk and leave it 5 minutes.","ratio":"1:1","note":"thinner","allergen":["milk"]}],"no_swap":false},
        {"ingredient":"butter","aliases":["unsalted butter","melted butter"],"swaps":[{"use":"Use margarine.","ratio":"1:1","note":""}],"no_swap":false},
        {"ingredient":"onion","aliases":["brown onion"],"swaps":[{"use":"Use a shallot or two.","ratio":"2 shallots to 1 onion","note":"milder"}],"no_swap":false},
        {"ingredient":"egg yolk","aliases":["egg yolks"],"swaps":[],"no_swap":true,"note":"Nothing sets a custard the same way."}]}""")

    @Test fun theShippedTableReads() {
        assertTrue("${table.items.size} items", table.items.size >= 200)
        assertTrue(table.items.all { it.noSwap || it.swaps.isNotEmpty() })
        assertTrue("a no_swap item says why", table.items.filter { it.noSwap }.all { it.note.isNotBlank() && it.swaps.isEmpty() })
        assertTrue("every swap says what to use", table.items.flatMap { it.swaps }.all { it.use.isNotBlank() })
        // FORMAT.md's allergen labels only.
        val labels = setOf("milk", "egg", "gluten", "wheat", "soy", "sesame", "fish", "crustaceans", "peanuts", "tree nuts", "mustard", "celery", "molluscs", "lupin", "sulphites")
        val used = table.items.flatMap { it.swaps }.flatMap { it.allergens }.toSet()
        assertTrue("allergens $used", used.isNotEmpty() && labels.containsAll(used))
    }

    @Test fun anIngredientIsFoundByItsNameOrAnAlias() {
        assertEquals("butter", small.find("2 tbsp unsalted butter, softened")?.ingredient)
        assertEquals("butter", small.find("50 g melted butter")?.ingredient)
        assertEquals("butter", small.find("Butter")?.ingredient)
        assertEquals("the longest name wins", "buttermilk", small.find("250 ml buttermilk")?.ingredient)
        assertEquals("milk", small.find("1 cup whole milk")?.ingredient)
        assertEquals("a plural is the singular", "onion", small.find("2 onions, finely chopped")?.ingredient)
        assertEquals("onion", small.find("1 brown onion")?.ingredient)
        assertEquals("egg yolk", small.find("3 egg yolks")?.ingredient)
        assertNull("a whole word, not a part of one", small.find("2 tbsp butternut squash"))
        assertNull(small.find("a large frying pan"))
        assertEquals("butter", small.named("unsalted butter")?.ingredient)
        // The shipped table, by alias.
        assertEquals("butter", table.find("100 g cold unsalted butter, cubed")?.ingredient)
        assertEquals("buttermilk", table.find("300 ml buttermilk")?.ingredient)
        assertEquals("egg yolk", table.find("4 egg yolks")?.ingredient)
        assertTrue(table.find("4 egg yolks")!!.noSwap)
    }

    @Test fun mostOfTheBuiltInRecipesLinesAreInTheTable() {
        val lines = Recipes.all.flatMap { it.ingredients }
        val missed = lines.filter { table.find(it) == null }
        assertTrue("${missed.size} of ${lines.size} lines have no item: ${missed.take(20)}", missed.size * 10 <= lines.size)
    }

    @Test fun aStepListsTheIngredientsItUses() {
        val needs = listOf("2 tbsp unsalted butter", "2 onions, sliced", "250 ml buttermilk", "1 tsp smoked paprika", "Salt")
        assertEquals(listOf("2 tbsp unsalted butter", "2 onions, sliced"), Substitutions.forStep("Melt the butter and soften the onion for 8 minutes.", needs, small))
        assertEquals("by its own words when the table has none", listOf("1 tsp smoked paprika"), Substitutions.forStep("Stir in the paprika.", needs, small))
        assertEquals(listOf("250 ml buttermilk"), Substitutions.forStep("Whisk in the buttermilk.", needs, small))
        assertEquals("nothing named: every line", needs, Substitutions.forStep("Leave it to rest.", needs, small))
        assertEquals(emptyList<String>(), Substitutions.forStep("Rest.", emptyList(), small))
    }

    @Test fun aSwapReadsAsOneLineUnderWhatToUse() {
        val s = small.named("buttermilk")!!.swaps.single()
        assertEquals("How much: the same amount. Thinner. Contains milk.", Substitutions.detail(s))
        assertEquals("How much: 2 shallots to 1 onion. Milder.", Substitutions.detail(small.named("onion")!!.swaps.single()))
        assertEquals("an empty note is left out", "How much: the same amount.", Substitutions.detail(small.named("butter")!!.swaps.single()))
        assertEquals("", Substitutions.detail(Swap("Use it.", "", "")))
    }

    @Test fun aBadTableFailsLoudly() {
        for (bad in listOf("""{"version":2,"items":[]}""", """{"version":1}""", """{"version":1,"items":[{"aliases":[],"swaps":[],"no_swap":true}]}""",
                """{"version":1,"items":[{"ingredient":"x","aliases":[],"swaps":[],"no_swap":false}]}""",
                """{"version":1,"items":[{"ingredient":"x","aliases":[],"swaps":[{"ratio":"1:1","note":""}],"no_swap":false}]}"""))
            try { Substitutions.parse(bad); fail("read $bad") } catch (e: IllegalStateException) { } catch (e: IllegalArgumentException) { }
        // A missing file is an empty table, never a crash.
        val was = Recipes.read
        try { Recipes.read = { error("no such file") }; assertTrue(Substitutions.load().items.isEmpty()) } finally { Recipes.read = was }
    }
}
