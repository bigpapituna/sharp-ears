package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** cook-find: the one-tap Tonight pick (TonightPick): the hour's kind first, not cooked lately first, a reroll walks the rest. */
class TonightPickTest {
    private fun dish(id: String, category: String, skill: Boolean = false) =
        Recipe(id, id, 2, 30, listOf("1 onion"), listOf(CookStep("Cook it.")), skill = skill, category = if (skill) "skill" else category)

    private val dishes = listOf(dish("pasta", "dinner"), dish("curry", "dinner"), dish("stew", "dinner"), dish("toast", "breakfast"),
        dish("salad", "lunch"), dish("cake", "dessert"), dish("tea", "drink"), dish("knife", "skill", skill = true))

    @Test fun theHoursKindComesFirstThenMealsThenTheRest() {
        val evening = TonightPick.order(dishes, 19, emptySet(), 7).map { it.id }
        assertEquals(setOf("pasta", "curry", "stew"), evening.take(3).toSet())
        assertEquals(setOf("toast", "salad"), evening.drop(3).take(2).toSet())
        assertEquals(setOf("cake", "tea"), evening.drop(5).toSet())
        assertTrue("knife" !in evening)
        assertEquals("toast", TonightPick.order(dishes, 8, emptySet(), 7).first().id)
        assertEquals("salad", TonightPick.order(dishes, 13, emptySet(), 7).first().id)
    }

    @Test fun aDishCookedLatelyComesAfterTheOthersOfItsKind() {
        for (seed in 0L..20L) {
            val o = TonightPick.order(dishes, 19, setOf("pasta", "curry"), seed).map { it.id }
            assertEquals("stew", o.first())
            assertEquals(setOf("pasta", "curry"), o.subList(1, 3).toSet())
        }
    }

    @Test fun theSameDayGivesTheSamePickAndTheRerollWalksEveryDish() {
        val a = TonightPick.order(dishes, 19, emptySet(), TonightPick.seed(20_000, "owner"))
        assertEquals(a, TonightPick.order(dishes, 19, emptySet(), TonightPick.seed(20_000, "owner")))
        val seen = (0 until a.size).map { TonightPick.pick(a, it)!!.id }
        assertEquals(a.map { it.id }, seen)
        assertEquals(a.first(), TonightPick.pick(a, a.size))   // round again
        assertNull(TonightPick.pick(emptyList(), 3))
        // Some other day shuffles the dinners differently.
        assertTrue((20_001L..20_030L).any { d -> TonightPick.order(dishes, 19, emptySet(), TonightPick.seed(d, "owner")).first() != a.first() })
    }

    @Test fun whySaysTheTimeAndWhetherItIsNew() {
        val r = dish("pasta", "dinner")
        assertEquals("30 min, and new to you", TonightPick.why(r, emptySet()))
        assertEquals("30 min, one you have made before", TonightPick.why(r, setOf("pasta")))
    }
}
