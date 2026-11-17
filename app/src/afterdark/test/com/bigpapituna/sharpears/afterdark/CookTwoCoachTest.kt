package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.CookPlay
import com.bigpapituna.sharpears.engine.cooking.Cooked
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * cook-two, behind the wall: the coach's takes of the lines for two (coach_play.json: one take for anyone each, never a word
 * that gives your date a gender), and the voice note for the first dinner cooked together (cook_notes.json's
 * "first-dinner-together", given once, ahead of the sequence).
 */
class CookTwoCoachTest {
    private val gendered = Regex("\\b(he|she|him|her|his|hers|himself|herself|man|men|woman|women|guy|guys|lady|ladies|husband|wife|boyfriend|girlfriend|girl|boy|babe|baby|sweetheart|darling|gorgeous|handsome|pretty|sir|madam)\\b", RegexOption.IGNORE_CASE)
    private val commands = Regex("\\b(next|done|finished|repeat|again|help|swap)\\b|how long|yes,? chef|what's next", RegexOption.IGNORE_CASE)

    @Test fun theTakesForTwoAreForAnyoneAndGiveNoGender() {
        val rows = (MiniJson.read(File("src/afterdark/coach/coach_play.json").readText()) as List<*>).map { it as Map<*, *> }
        val two = CookPlay.content.two.lines().map(SpokenCatalog::normalize).toSet()
        val takes = rows.filter { SpokenCatalog.normalize(it["orig"] as String) in two }
        assertEquals("one take for each line for two", two, takes.map { SpokenCatalog.normalize(it["orig"] as String) }.toSet())
        for (t in takes) {
            val coach = t["coach"] as String
            assertEquals(coach, "any", t["for"])
            assertFalse("\"$coach\": your date has no gender, nor the cook", gendered.containsMatchIn(coach))
            assertFalse("\"$coach\": no command word in a spoken line", commands.containsMatchIn(coach))
            assertFalse("\"$coach\": numbers as words", coach.any(Char::isDigit))
        }
    }

    private val day = LocalDate.of(2026, 11, 17)
    private fun cooked(at: Long, category: String = "dinner", together: Boolean = false) = Cooked(at, "r$at", day, category, together = together)

    @Test fun theFirstDinnerTogetherIsAMilestoneAheadOfTheRest() {
        assertEquals("first in the order, so it goes ahead of any met with it", "first-dinner-together", CookNotes.MILESTONES.first())
        assertEquals(listOf("first-dinner-together", "first-cook"), CookNotes.met(listOf(cooked(1, together = true))))
        assertFalse("a dessert together is not a dinner", "first-dinner-together" in CookNotes.met(listOf(cooked(2, "dessert", together = true), cooked(1))))
        assertTrue("the first dinner together, after a dessert together", "first-dinner-together" in CookNotes.met(listOf(cooked(3, together = true), cooked(2, "dessert", together = true), cooked(1))))
        assertFalse("the second dinner together is not", "first-dinner-together" in CookNotes.met(listOf(cooked(4, together = true), cooked(3, together = true), cooked(1))))
        assertFalse("alone, never", "first-dinner-together" in CookNotes.met(listOf(cooked(2), cooked(1))))
        // The file has its note, for anyone, with its recording row; given once and ahead of the sequence (CookNotes.pick).
        val notes = CookNotes.parse(File("src/afterdark/assets/coach/cook_notes.json").readText())
        val note = notes.single { it.trigger == "first-dinner-together" }
        assertEquals(setOf("any"), note.captions.keys)
        assertFalse(gendered.containsMatchIn(note.captions.getValue("any")))
        val liam = (MiniJson.read(File("../scripts/liam_cook_notes.json").readText()) as List<*>).map { it as Map<*, *> }
        assertTrue(liam.any { it["key"] == note.key && it["orig"] == note.captions["any"] })
        assertEquals(note, CookNotes.pick(notes, emptySet(), listOf("first-dinner-together", "first-cook"), { true }))
        assertEquals("given once", notes.first { it.trigger == "first-cook" },
            CookNotes.pick(notes, setOf(note.key), listOf("first-dinner-together", "first-cook"), { true }))
    }
}
