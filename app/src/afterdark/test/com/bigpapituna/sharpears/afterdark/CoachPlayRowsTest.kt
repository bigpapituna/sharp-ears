package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.CookPlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-play: the coach's takes of the play lines, src/afterdark/coach/coach_play.json ([{for, orig, coach}], the course's
 * index.json shape without the key, which the scripts work out: SpokenCatalog.key(orig)). Every play line (CookLines.play) has
 * one take for anyone, or a yes chef praise line a woman's and a man's (recorded <key>_w and <key>_m, CoachGate.narrationOf
 * picks the player's); every take starts with one delivery tag the voice knows and stays suggestive, never explicit.
 */
class CoachPlayRowsTest {
    private val rows = (MiniJson.read(File("src/afterdark/coach/coach_play.json").readText()) as List<*>).map { it as Map<*, *> }

    @Test fun everyPlayLineHasItsTakes() {
        val play = CookLines.play().toSet()
        val chef = CookPlay.content.yesChef.map(SpokenCatalog::normalize).toSet()
        rows.forEachIndexed { i, r -> assertEquals("row $i: fields for, orig, coach", setOf("for", "orig", "coach"), r.keys) }
        val byLine = rows.groupBy { SpokenCatalog.normalize(it["orig"] as String) }
        assertEquals("rows for lines that are not play lines (the plain text must match play.json exactly)", emptySet<String>(), byLine.keys - play)
        assertEquals("play lines with no coach row", emptySet<String>(), play - byLine.keys)
        for ((line, takes) in byLine) {
            val who = takes.map { it["for"] }.sortedBy { it.toString() }
            if (line in chef) assertTrue("\"$line\": one take for any, or one for w and one for m: $who", who == listOf("any") || who == listOf("m", "w"))
            else assertEquals("\"$line\": one take for any (a woman's and a man's are for yes chef lines)", listOf("any"), who)
        }
        val pairs = byLine.count { it.value.size == 2 }
        println("play: ${byLine.size} lines, ${rows.size} takes, $pairs yes chef lines with a woman's and a man's")
        assertTrue("at least 3 yes chef lines with a woman's and a man's take", pairs >= 3)
    }

    @Test fun everyTakeIsTaggedAndClean() {
        val tags = listOf("[warmly] ", "[low voice] ", "[seductive] ", "[chuckles softly] ")
        // ponytail: a word list catches the obvious, not the sly; Roy's read of the takes before the render is the real check.
        val never = Regex("\\b(sex|sexual|naked|nude|nipples?|cock|dick|penis|pussy|vagina|tits|boobs|ass|arse|fuck\\w*|shit\\w*|cum|orgasm\\w*|horny|moan\\w*|undress\\w*|bed|bedroom)\\b", RegexOption.IGNORE_CASE)
        for (r in rows) {
            val coach = r["coach"] as String
            val tag = tags.firstOrNull { coach.startsWith(it) }
            assertTrue("\"$coach\": starts with one of $tags", tag != null)
            assertFalse("\"$coach\": one tag, at the start", '[' in coach.removePrefix(tag!!) || ']' in coach.removePrefix(tag))
            assertTrue("\"$coach\": words after the tag", coach.removePrefix(tag).trim().length > 1)
            assertFalse("\"$coach\": never explicit", never.containsMatchIn(coach))
            assertFalse("\"$coach\": no exclamation marks", '!' in coach)
        }
    }

    /** A woman's or a man's take never reaches src/main (the wall): the plain line is the one in play.json. */
    @Test fun theTakesStayBehindTheWall() {
        val main = File("src/main/assets/cooking/play/play.json").readText()
        for (r in rows.filter { it["for"] != "any" }) assertFalse(r["coach"] as String, (r["coach"] as String).substringAfter("] ") in main)
    }
}
