package com.bigpapituna.sharpears.engine.praise

import com.bigpapituna.sharpears.engine.cooking.CookCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cooking pace bags: grown-up lines (fifteen each, six then nine more on cook-talk; cook-variety: the recipe's start and
 * finish bags sixty, and the moment's openers their own bags), none a spoken command, drawn through the shuffle bags.
 */
class PaceBagsTest {
    private val ANSWERS = setOf(CookCommand.YES, CookCommand.NOT_YET)

    /** cook-variety: what each bag holds. */
    private val SIZES = mapOf(
        "pace.on_time" to 15, "pace.early" to 15, "pace.late" to 15, "pace.check_in" to 15, "dinner.start" to 60, "dinner.done" to 60,
        "chat.start" to 60, "chat.ask" to 15, "chat.yes" to 15, "chat.not_yet" to 15,
        "open.first" to 30, "open.repeat" to 25, "open.late" to 25, "open.weekend" to 25, "open.quick" to 25, "open.slow" to 25)

    /** cook-variety: said for any cooking (a skill lesson, a dessert): no word that makes it a dinner. */
    private val NEUTRAL = setOf(PaceBag.OPEN_FIRST, PaceBag.OPEN_REPEAT, PaceBag.OPEN_LATE, PaceBag.OPEN_WEEKEND, PaceBag.OPEN_QUICK, PaceBag.OPEN_SLOW)
    private val FOOD = setOf("dinner", "dinners", "supper", "meal", "dish", "plate", "lunch", "breakfast", "dessert")
    private val TIME = setOf("tonight", "morning", "afternoon", "evening", "today")

    private fun words(l: String) = l.lowercase().split(Regex("[^a-z']+")).filter { it.isNotEmpty() }.toSet()

    @Test fun plainGrownUpLinesInEveryBag() {
        assertEquals(SIZES.keys.toList(), PaceBag.entries.map { it.key })
        for (b in PaceBag.entries) {
            assertEquals("${b.name}: ${SIZES[b.key]} lines", SIZES[b.key], b.lines.toSet().size)
            assertEquals("${b.name}: no line twice", b.lines.size, b.lines.toSet().size)
            b.lines.forEach { l ->
                assertTrue("$l: no exclamation marks", '!' !in l)
                assertTrue("$l: ends a sentence", l.last() in ".?")
                // The recogniser waits while the voice talks; an answer word ("ready", "wait") only counts while a question waits.
                assertTrue("$l: the recogniser would take it for a command", CookCommand.of(l).let { it == null || it in ANSWERS })
            }
        }
        assertEquals("no line in two bags", SIZES.values.sum(), PaceBag.entries.flatMap { it.lines }.toSet().size)
    }

    /**
     * cook-variety: the openers and the 45 new start lines are said for any cooking (a skill lesson, a dessert) and the new
     * lines at any hour; only the late bag names the hour, only the first-time bag a first time.
     */
    @Test fun theNewLinesFitWhenTheyAreSaid() {
        val chatNew = PaceBag.CHAT_START.lines.drop(15)
        for (l in NEUTRAL.flatMap { it.lines } + chatNew) assertTrue("$l names a dinner", (words(l) intersect FOOD).isEmpty())
        val new = PaceBag.entries.filter { it.key.startsWith("open.") }.associateWith { it.lines } +
            listOf(PaceBag.DINNER_START, PaceBag.DINNER_DONE, PaceBag.CHAT_START).associateWith { it.lines.drop(15) }
        for ((b, lines) in new) for (l in lines) {
            if (b != PaceBag.OPEN_LATE) assertTrue("${b.name}: $l names a time of day", (words(l) intersect TIME).isEmpty())
            if (b != PaceBag.OPEN_FIRST) assertTrue("${b.name}: $l is a first time's", "first time" !in l.lowercase())
        }
    }

    @Test fun everyLineBeforeAnyRepeatsAndNeverTwiceInARow() {
        val bags = PraiseBags(java.util.Random(7))
        for (b in PaceBag.entries) {
            val picks = List(b.lines.size * 3) { b.next(bags) }
            assertEquals(b.lines.toSet(), picks.take(b.lines.size).toSet())
            assertEquals(b.lines.toSet(), picks.drop(b.lines.size).take(b.lines.size).toSet())
            picks.zipWithNext().forEach { (x, y) -> assertNotEquals(x, y) }
        }
    }

    /** cook-variety: a bag's history is kept across sessions (the profile's store), so a restart never starts its round over. */
    @Test fun aSixtyLineRoundSurvivesARestart() {
        val kept = HashMap<String, String>()
        val store = object : PraiseStore { override fun read(key: String) = kept[key]; override fun write(key: String, value: String) { kept[key] = value } }
        val first = PraiseBags(java.util.Random(1), store).let { b -> List(40) { PaceBag.DINNER_START.next(b) } }
        val rest = PraiseBags(java.util.Random(2), store).let { b -> List(20) { PaceBag.DINNER_START.next(b) } }
        assertEquals(PaceBag.DINNER_START.lines.toSet(), (first + rest).toSet())
    }
}
