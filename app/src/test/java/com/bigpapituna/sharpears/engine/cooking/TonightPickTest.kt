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
        val seen = generateSequence(TonightPick.shown(a, null)) { TonightPick.next(a, it) }.take(a.size).map { it.id }.toList()
        assertEquals(a.map { it.id }, seen)
        assertEquals(a.first(), TonightPick.next(a, a.last()))   // round again
        assertNull(TonightPick.shown(emptyList(), "pasta"))
        assertNull(TonightPick.next(emptyList(), a.first()))
        // Some other day shuffles the dinners differently.
        assertTrue((20_001L..20_030L).any { d -> TonightPick.order(dishes, 19, emptySet(), TonightPick.seed(d, "owner")).first() != a.first() })
    }

    /** walk-238: the card swapped by itself once when a feed loaded: the day's shuffle of the longer list started elsewhere. */
    @Test fun aPickShownHoldsWhenAFeedAddsDishes() {
        val library = (1..40).map { dish("lib-$it", if (it % 4 == 0) "lunch" else "dinner") }
        val day = 20_000L
        var swappedBefore = 0
        for (profile in listOf("owner", "p2", "p3", "p4", "p5", "p6")) {
            val seed = TonightPick.seed(day, profile)
            val bundled = TonightPick.order(dishes, 19, emptySet(), seed)
            val first = TonightPick.shown(bundled, null)!!
            val loaded = TonightPick.order(dishes + library, 19, emptySet(), seed)
            if (loaded.first().id != first.id) swappedBefore++   // what the card did: it followed the order's first
            assertEquals(first, TonightPick.shown(loaded, first.id))
            // Kept for the day, read back the same day only.
            val kept = TonightPick.hold(day, first.id)
            assertEquals(first.id, TonightPick.heldOn(kept, day))
            assertNull(TonightPick.heldOn(kept, day + 1))
            // "Something else" walks on from the held dish in the longer order, and the next one holds in turn.
            val other = TonightPick.next(loaded, first)!!
            assertTrue(other.id != first.id)
            assertEquals(other, TonightPick.shown(loaded, other.id))
        }
        assertTrue("the old card would have swapped for some profile", swappedBefore > 0)
        // A held dish no longer in the order (a filter leaves it out) gives way to the first; a new day holds nothing.
        val o = TonightPick.order(dishes, 19, emptySet(), 7)
        assertEquals(o.first(), TonightPick.shown(o, "gone"))
        assertNull(TonightPick.heldOn(null, day))
        assertNull(TonightPick.heldOn("junk", day))
        assertNull(TonightPick.heldOn("$day:", day))
        assertEquals("cook:with-colon", TonightPick.heldOn(TonightPick.hold(day, "cook:with-colon"), day))
    }

    @Test fun whySaysTheTimeAndWhetherItIsNew() {
        val r = dish("pasta", "dinner")
        assertEquals("30 min, and new to you", TonightPick.why(r, emptySet()))
        assertEquals("30 min, one you have made before", TonightPick.why(r, setOf("pasta")))
    }
}
