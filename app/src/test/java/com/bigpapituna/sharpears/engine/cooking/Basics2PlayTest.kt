package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * 2.32.0 (cook-basics2): the cook-along's features in the 24 new lessons. The taste card comes only where a step asks for a
 * seasoning decision the card's answers fit (salt, something sharp, heat, nothing); wait moments come on their long timers; Help,
 * the heat dial and Cooking together need nothing per lesson (HostedClipsTest and CookTwoTest hold those for every built-in).
 */
class Basics2PlayTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    private fun at(id: String) = Recipes.of(id).steps.withIndex().filter { CookPlay.asksToTaste(it.value) }.map { it.index }

    @Test fun theTasteCardComesWhereASeasoningDecisionIsAsked() {
        for (id in BasicsTest.IDS2) println("taste: $id ${at(id)} ${at(id).map { Recipes.of(id).steps[it].text }}")
        assertEquals(TASTE, BasicsTest.IDS2.associateWith(::at).filterValues { it.isNotEmpty() })
    }

    /** A wait moment is due on every long timer (two and a half minutes or more) the lesson starts, in CHATTY, as it opens. */
    @Test fun waitMomentsComeOnTheLongTimers() {
        var lessons = 0
        for (id in BasicsTest.IDS2) {
            val r = Recipes.of(id)
            val due = r.steps.withIndex().filter { (i, s) ->
                val timers = if (s.timer) CookTimers.start(emptyList(), i, s.seconds, null, 0L) else emptyList()
                CookPlay.waitDue(CookTalk.CHATTY, s, i, true, timers, 1_000L, 10_000L, false, 0, emptyList())
            }.map { it.index }
            val long = r.steps.withIndex().filter { it.value.timer && it.value.seconds >= 150 }.map { it.index }
            println("waits: $id $due")
            assertEquals(id, long, due)
            if (due.isNotEmpty()) lessons++
        }
        assertEquals("lessons with a wait moment (the garlic, the omelette and brown butter have no long timer)", 21, lessons)
    }

    /** Cooking together: the steps go back and forth from the first, a handoff opens every step after it, the list splits in two. */
    @Test fun cookingTogetherTakesTurnsInEveryNewLesson() {
        for (id in BasicsTest.IDS2) {
            val r = Recipes.of(id)
            assertEquals(id, r.steps.indices.map { if (it % 2 == 0) Cook.YOU else Cook.DATE }, r.steps.indices.map { CookTwo.whose(it, emptyList()) })
            assertEquals(id, null, CookTwo.handoffAt(0, emptyList(), emptyList(), CookTalk.NORMAL))
            for (i in 1 until r.steps.size) assertEquals("$id step $i", CookTwo.whose(i, emptyList()), CookTwo.handoffAt(i, emptyList(), emptyList(), CookTalk.NORMAL))
            val (yours, theirs) = CookTwo.halves(r.ingredients.size)
            assertEquals(id, r.ingredients.indices.toList(), (yours + theirs).sorted())
        }
    }

    /**
     * The steps with the card, each a "taste, then add salt (or lemon, or cayenne) if it needs it". Left without it, by their own
     * "taste": false: tasting the two pans side by side (saute-sweat), the custard's sugar, the stir-fry's too salty or too sweet,
     * the curry's sugar for sharp tomatoes (the card would offer lemon). A bite to test doneness never has it.
     */
    private val TASTE = mapOf("garlic-ginger-herbs" to listOf(10), "blanch-steam" to listOf(10), "mashed-potatoes" to listOf(10),
        "poach" to listOf(8), "cheese-sauce" to listOf(6), "gravy" to listOf(8), "brown-butter" to listOf(5), "hollandaise" to listOf(8),
        "pesto" to listOf(7), "pureed-soup" to listOf(10), "braise" to listOf(11))
}
