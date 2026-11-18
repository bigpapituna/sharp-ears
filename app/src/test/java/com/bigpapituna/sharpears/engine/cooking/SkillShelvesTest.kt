package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** cook-shelves: the Skills tab's Start here shelf and its one "try this next" pick (engine/cooking/CourseCooking.kt). */
class SkillShelvesTest {
    private fun doneOf(vararg ids: String): (String) -> Boolean = { it.removePrefix(COOK_PREFIX) in ids }
    private val all = SKILL_GROUPS.flatMap { it.ids }

    @Test fun startHereIsFiveFundamentalsAndShrinksAwayAsTheyAreDone() {
        assertEquals(5, SkillShelves.START_HERE.size)
        assertTrue("each is a skill on a shelf", SkillShelves.START_HERE.all { it in all })
        assertEquals(SkillShelves.START_HERE, SkillShelves.startHere({ false }))
        assertEquals(listOf("knife-cuts", "season-to-taste", "eggs-three-ways"), SkillShelves.startHere(doneOf("pan-heat", "saute-sweat", "rice")))
        assertEquals(emptyList<String>(), SkillShelves.startHere(doneOf(*SkillShelves.START_HERE.toTypedArray())))
    }

    @Test fun startHereLeavesOutThePickShownRightAboveIt() {
        // Nothing done: the pick is knife-cuts, the big card, so Start here shows the other four (its own shelf still has it).
        val pick = SkillShelves.tryNext(emptyList()) { false }
        assertEquals(listOf("pan-heat", "season-to-taste", "saute-sweat", "eggs-three-ways"), SkillShelves.startHere({ false }, pick))
        assertTrue(SKILL_GROUPS.any { pick in it.ids })
        // A pick from another shelf leaves Start here whole.
        assertEquals(SkillShelves.START_HERE, SkillShelves.startHere({ false }, "mayonnaise"))
        // The last one left is the pick: Start here is empty (the screen hides it).
        val four = doneOf(*SkillShelves.START_HERE.drop(1).toTypedArray())
        assertEquals("knife-cuts", SkillShelves.tryNext(emptyList(), four))
        assertEquals(emptyList<String>(), SkillShelves.startHere(four, "knife-cuts"))
    }

    @Test fun thePickIsTheLastCookedShelfsFirstOpenSkillThenStartHere() {
        // Nothing cooked: the first of Start here.
        assertEquals("knife-cuts", SkillShelves.tryNext(emptyList()) { false })
        // Last cooked the hollandaise (dinners in between do not count): the first not done on its shelf.
        assertEquals("mayonnaise", SkillShelves.tryNext(listOf("shakshuka", "hollandaise", "rice"), doneOf("vinaigrette", "hollandaise")))
        // That shelf done: Start here's first not done.
        val whisked = SKILL_GROUPS.first { "hollandaise" in it.ids }.ids
        assertEquals("pan-heat", SkillShelves.tryNext(listOf("hollandaise"), doneOf(*(whisked + "knife-cuts").toTypedArray())))
        // Start here done too: the first not done anywhere; all done: none.
        assertEquals("garlic-ginger-herbs", SkillShelves.tryNext(listOf("pesto"), doneOf(*(whisked + SkillShelves.START_HERE).toTypedArray())))
        assertNull(SkillShelves.tryNext(listOf("pesto"), doneOf(*all.toTypedArray())))
    }
}
