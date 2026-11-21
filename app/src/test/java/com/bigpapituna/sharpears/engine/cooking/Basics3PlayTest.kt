package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * cook-basics3: the cook-along's features in the 30 new lessons, as Basics2PlayTest holds them for cook-basics2's 24. The taste
 * card comes where a step asks for a seasoning decision; wait moments come on the long timers; Cooking together takes turns in
 * every lesson. Help and the heat dial need nothing per lesson.
 */
class Basics3PlayTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    private fun at(id: String) = Recipes.of(id).steps.withIndex().filter { CookPlay.asksToTaste(it.value) }.map { it.index }

    @Test fun theTasteCardComesWhereASeasoningDecisionIsAsked() {
        for (id in BasicsTest.IDS3) println("taste: $id ${at(id)} ${at(id).map { Recipes.of(id).steps[it].text }}")
        assertEquals(TASTE, BasicsTest.IDS3.associateWith(::at).filterValues { it.isNotEmpty() })
    }

    /** A wait moment is due on every long timer (two and a half minutes or more) the lesson starts, in CHATTY, as it opens. */
    @Test fun waitMomentsComeOnTheLongTimers() {
        var lessons = 0
        for (id in BasicsTest.IDS3) {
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
        assertEquals("lessons with a wait moment (the tadka and melting chocolate have no long timer)", 28, lessons)
    }

    /** Cooking together: the steps go back and forth from the first, a handoff opens every step after it, the list splits in two. */
    @Test fun cookingTogetherTakesTurnsInEveryNewLesson() {
        for (id in BasicsTest.IDS3) {
            val r = Recipes.of(id)
            assertEquals(id, r.steps.indices.map { if (it % 2 == 0) Cook.YOU else Cook.DATE }, r.steps.indices.map { CookTwo.whose(it, emptyList()) })
            assertEquals(id, null, CookTwo.handoffAt(0, emptyList(), emptyList(), CookTalk.NORMAL))
            for (i in 1 until r.steps.size) assertEquals("$id step $i", CookTwo.whose(i, emptyList()), CookTwo.handoffAt(i, emptyList(), emptyList(), CookTalk.NORMAL))
            val (yours, theirs) = CookTwo.halves(r.ingredients.size)
            assertEquals(id, r.ingredients.indices.toList(), (yours + theirs).sorted())
        }
    }

    /**
     * The steps with the card, as the content has them (CookPlay.asksToTaste on the words; no lesson sets "taste": false).
     * Some ask a decision the card's answers (salt, something sharp, heat, nothing) do not fit: the vegetable stock's "if it is
     * weak, simmer it" and "season only when you use it", the dashi's smell test, the sushi rice's "sprinkle the seasoning", the
     * teriyaki's water or sugar and the pickles' vinegar or sugar. Pinned as they are; turning one off is the content's call.
     */
    private val TASTE = mapOf("veloute" to listOf(7), "brown-sauce" to listOf(9), "red-wine-reduction" to listOf(4),
        "mushroom-cream-sauce" to listOf(6), "peppercorn-sauce" to listOf(8), "beurre-blanc" to listOf(6), "bearnaise" to listOf(7),
        "vegetable-stock" to listOf(6, 8), "dashi" to listOf(7), "fresh-salsa" to listOf(6), "chimichurri" to listOf(6),
        "yogurt-sauce" to listOf(6), "tahini-sauce" to listOf(5), "peanut-satay-sauce" to listOf(7), "teriyaki-glaze" to listOf(6),
        "nuoc-cham" to listOf(4), "tadka" to listOf(7), "sushi-rice" to listOf(6), "quick-pickles" to listOf(7),
        "compound-butter" to listOf(4), "ground-meat-shaping" to listOf(5))
}
