package com.bigpapituna.sharpears.engine.praise

import com.bigpapituna.sharpears.engine.cooking.CookCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cooking pace bags: fifteen grown-up lines each (six, then nine more on cook-talk), none a spoken command, drawn through the shuffle bags. */
class PaceBagsTest {
    private val ANSWERS = setOf(CookCommand.YES, CookCommand.NOT_YET)

    @Test fun fifteenPlainGrownUpLinesEach() {
        assertEquals(listOf("pace.on_time", "pace.early", "pace.late", "pace.check_in", "dinner.start", "dinner.done",
            "chat.start", "chat.ask", "chat.yes", "chat.not_yet"), PaceBag.entries.map { it.key })
        for (b in PaceBag.entries) {
            assertEquals("${b.name}: fifteen lines", 15, b.lines.toSet().size)
            b.lines.forEach { l ->
                assertTrue("$l: no exclamation marks", '!' !in l)
                assertTrue("$l: ends a sentence", l.last() in ".?")
                // The recogniser waits while the voice talks; an answer word ("ready", "wait") only counts while a question waits.
                assertTrue("$l: the recogniser would take it for a command", CookCommand.of(l).let { it == null || it in ANSWERS })
            }
        }
        assertEquals("no line in two bags", 150, PaceBag.entries.flatMap { it.lines }.toSet().size)
    }

    @Test fun everyLineBeforeAnyRepeatsAndNeverTwiceInARow() {
        val bags = PraiseBags(java.util.Random(7))
        for (b in PaceBag.entries) {
            val picks = List(60) { b.next(bags) }
            assertEquals(b.lines.toSet(), picks.take(b.lines.size).toSet())
            picks.zipWithNext().forEach { (x, y) -> assertNotEquals(x, y) }
        }
    }
}
