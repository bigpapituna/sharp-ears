package com.bigpapituna.sharpears.engine.praise

import com.bigpapituna.sharpears.engine.cooking.CookCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The cooking pace bags: six grown-up lines each, none a spoken command, drawn through the shuffle bags. */
class PaceBagsTest {
    @Test fun sixPlainGrownUpLinesEach() {
        assertEquals(listOf("pace.on_time", "pace.early", "pace.late", "pace.check_in", "dinner.start", "dinner.done"), PaceBag.entries.map { it.key })
        for (b in PaceBag.entries) {
            assertEquals("${b.name}: six lines", 6, b.lines.toSet().size)
            b.lines.forEach { l ->
                assertTrue("$l: no exclamation marks", '!' !in l)
                assertTrue("$l: ends a sentence", l.last() in ".?")
                assertNull("$l: the recogniser would take it for a command", CookCommand.of(l))
            }
        }
        assertEquals("no line in two bags", 36, PaceBag.entries.flatMap { it.lines }.toSet().size)
    }

    @Test fun everyLineBeforeAnyRepeatsAndNeverTwiceInARow() {
        val bags = PraiseBags(java.util.Random(7))
        for (b in PaceBag.entries) {
            val picks = List(60) { b.next(bags) }
            assertEquals(b.lines.toSet(), picks.take(6).toSet())
            picks.zipWithNext().forEach { (x, y) -> assertNotEquals(x, y) }
        }
    }
}
