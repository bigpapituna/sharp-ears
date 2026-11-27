package com.bigpapituna.sharpears.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackTest {
    private fun recap(good: Int, miss: Int = 0, bias: Int = 0) = Recap(good, 0, miss, bias, good)

    @Test fun notesAreSpokenAsWords() {
        assertEquals("F sharp", spokenNote(66))
        assertEquals("B flat", spokenNote(70))
        assertEquals("C four", spokenNote(60))
        assertEquals("C five", spokenNote(72))
        assertEquals("E flat", spokenPitch(3))
        // TalkBack's key names: the sharp as a word, every octave said (it read "F#4" as "F number 4").
        assertEquals("F sharp 4", spokenKey(66))
        assertEquals("C4", spokenKey(60))
        assertEquals("A sharp 2", spokenKey(46))
    }

    /** Audit: Play at a song's end (after a seek) passed no group, yet counted as a clean run with a sticker and XP. */
    @Test fun aRunThatReachedNothingIsEmpty() {
        assertTrue(Report(emptyList(), 0, 0, null, groups = 0).empty)
        assertTrue("a Perform run with no note graded", Report(emptyList(), 0, 0, Recap(0, 0, 0, 0, 0)).empty)
        assertFalse(Report(emptyList(), 0, 0, null, groups = 1).empty)
        assertFalse("a Perform run that missed everything still played", Report(emptyList(), 0, 0, recap(0, miss = 3)).empty)
    }

    @Test fun cleanRun() {
        assertEquals("Clean. On to the next step.", feedbackLine(Report(emptyList(), 0, 0, null), perform = false).text)
        assertEquals("Clean.", feedbackLine(Report(emptyList(), 0, 0, null), perform = false, next = false).text)
    }

    @Test fun namesTheNoteMissedMost() {
        val r = Report(listOf(66 to 3, 60 to 1), retries = 3, wrongKeys = 4, recap = null)
        assertEquals("You missed F sharp three times. Try that bar slowly.", feedbackLine(r, perform = false).text)
    }

    /** 2.14 (persona walk, Dana): the line on screen writes a note as the falling notes do, the voice says it as words. */
    @Test fun theScreenWritesTheNoteAndTheVoiceSaysIt() {
        val r = Report(listOf(48 to 5, 60 to 1), retries = 5, wrongKeys = 6, recap = null)
        val f = feedbackLine(r, perform = false)
        assertEquals("You missed C3 five times. Try that bar slowly.", f.text)
        assertEquals("You keep missing the C below middle C. Try that bar slowly.", f.spoken)
        assertEquals("C3", writtenNote(48)); assertEquals("C4", writtenNote(60)); assertEquals("D", writtenNote(62))
        assertEquals("F sharp", writtenNote(66)); assertEquals("B flat", writtenNote(70, flats = true))
        // Nothing but a note's name differs between the two forms, and no line shows "three five".
        assertFalse(f.text.contains("three five"))
        val slip = feedbackLine(Report(listOf(48 to 1), 1, 1, null), perform = false)
        assertEquals("Nearly clean: one slip, on C3. On to the next step.", slip.text)
        assertEquals("Nearly clean: one slip, on the C below middle C. On to the next step.", slip.spoken)
    }

    @Test fun oneOffSlips() {
        assertEquals("Nearly clean: one slip, on B flat. On to the next step.",
            feedbackLine(Report(listOf(70 to 1), 1, 1, null), perform = false).text)
        assertEquals("Nearly clean: 2 notes needed a second try. On to the next step.",
            feedbackLine(Report(listOf(62 to 1, 64 to 1), 2, 2, null), perform = false).text)
    }

    /** 2.39.0: the screen keeps the ms, the voice says which side of the beat (a sentence the coach can record). */
    @Test fun performTimingIsShownInMsAndSaidInWords() {
        val f = feedbackLine(Report(emptyList(), 0, 0, recap(10, bias = -60)), perform = true)
        assertEquals("A little rushed: you were 60 ms early on average.", f.text)
        assertEquals("A little rushed: you were ahead of the beat.", f.spoken)
        val late = feedbackLine(Report(emptyList(), 0, 0, recap(10, bias = 151)), perform = true)
        assertEquals("A little late: you were 151 ms behind on average.", late.text)
        assertEquals("A little late: you were behind the beat.", late.spoken)
        assertEquals("A little late: you were 75 ms behind on average.",
            feedbackLine(Report(emptyList(), 0, 0, recap(10, bias = 75)), perform = true).text)
    }

    @Test fun performBelowThePassMark() {
        val f = feedbackLine(Report(listOf(60 to 2), 2, 2, recap(7, miss = 3)), perform = true, pass = 80)
        // 2.14 (Dana: "You missed C three five times" read like a typo): the screen writes the C with its octave, the voice says it.
        assertEquals("70 percent, and you need 80. You missed C4 twice. Play it again.", f.text)
        assertEquals("Not quite there yet. You keep missing middle C. Play it again.", f.spoken)
        assertEquals("0 percent, and you need 80. No notes were heard in time. Play it again.",
            feedbackLine(Report(emptyList(), 0, 0, recap(0, miss = 9)), perform = true).text)
    }

    @Test fun cleanPerformAndAPassWithMisses() {
        assertEquals("Clean. On to the next step.", feedbackLine(Report(emptyList(), 0, 0, recap(9)), perform = true).text)
        assertEquals("90 percent. Passed. On to the next step.", feedbackLine(Report(emptyList(), 0, 0, recap(9, miss = 1)), perform = true).text)
    }

    @Test fun transportChargesWrongKeysToTheNearestExpectedNote() {
        val notes = parseLine("C4:1 F#4:1 G4:1", Hand.RIGHT, 500.0)
        val t = Transport(Song("t", "t", 120.0, 4 to 4, notes, groupOnsets(notes), emptyList(), 2000)).apply { mode = Mode.WAIT }
        t.play()
        t.tick(10.0)
        assertEquals(InputResult.GROUP_DONE, t.noteInput(60))
        t.tick(600.0)
        assertEquals(InputResult.WRONG, t.noteInput(65))      // F for F#
        assertEquals(InputResult.WRONG, t.noteInput(65))
        assertEquals(InputResult.GROUP_DONE, t.noteInput(66))
        val r = t.report()
        assertEquals(listOf(66 to 2), r.missed)
        assertEquals(1, r.retries)
        assertEquals(2, r.wrongKeys)
    }

    // 2.19.0, QA B-04: "You missed C three three times": no octave number next to a count in the spoken line.
    @Test fun theSpokenLineNeverRunsAnOctaveIntoACount() {
        for (midi in 36..84) for (n in 2..6) {
            val r = Report(listOf(midi to n), retries = n, wrongKeys = n, recap = null)
            val spoken = feedbackLine(r, perform = false).spoken
            assertFalse(spoken, Regex("(one|two|three|four|five|six|seven) (twice|once|three|four|five|six) ?times?").containsMatchIn(spoken))
            assertFalse(spoken, Regex("\b(one|two|three|four|five|six|seven) twice").containsMatchIn(spoken))
        }
        assertEquals("You keep missing the C below middle C. Try that bar slowly.",
            feedbackLine(Report(listOf(48 to 3), 3, 3, null), perform = false).spoken)
        assertEquals("You missed C3 three times. Try that bar slowly.", feedbackLine(Report(listOf(48 to 3), 3, 3, null), perform = false).text)
        assertEquals("You keep missing C. Try that bar slowly.", feedbackLine(Report(listOf(36 to 2), 2, 2, null), perform = false).spoken)
    }

    /** 2.39.0: a pass with a percent, a fail and the slips are said in fixed words; the screen keeps the numbers. */
    @Test fun passesFailsAndSlipsAreSaidWithoutNumbers() {
        val pass = feedbackLine(Report(emptyList(), 0, 0, recap(9, miss = 1)), perform = true)
        assertEquals("90 percent. Passed. On to the next step.", pass.text)
        assertEquals("Passed. On to the next step.", pass.spoken)
        val fail = feedbackLine(Report(emptyList(), 0, 0, recap(10, miss = 4, bias = 151)), perform = true, pass = 80, next = false)
        assertEquals("71 percent, and you need 80. A little late: you were 151 ms behind on average. Play it again.", fail.text)
        assertEquals("Not quite there yet. A little late: you were behind the beat. Play it again.", fail.spoken)
        assertEquals("Not quite there yet. Some notes came late or not at all. Play it again.",
            feedbackLine(Report(emptyList(), 0, 0, recap(7, miss = 3)), perform = true).spoken)
        assertEquals("Not quite there yet. One note came late or not at all. Play it again.",
            feedbackLine(Report(emptyList(), 0, 0, recap(2, miss = 1)), perform = true).spoken)
        assertEquals("Not quite there yet. No notes were heard in time. Play it again.",
            feedbackLine(Report(emptyList(), 0, 0, recap(0, miss = 9)), perform = true).spoken)
        val retries = feedbackLine(Report(listOf(62 to 1, 64 to 1), 3, 3, null), perform = false)
        assertEquals("Nearly clean: 3 notes needed a second try. On to the next step.", retries.text)
        assertEquals("Nearly clean: a few notes needed a second try. On to the next step.", retries.spoken)
    }

    /**
     * 2.39.0 (Roy: "you hit the key too slowly within 151 ms" in a robot voice): whatever the run, the spoken line is one of
     * FeedbackWords.spokenLines, so a recording of the coach's can always match its SpokenCatalog key.
     */
    @Test fun everySpokenLineIsOneOfTheFixedSentences() {
        val lines = FeedbackWords.spokenLines().toSet()
        val catalog = SpokenCatalog.all().toSet()
        assertTrue(lines.all { it in catalog })
        val rnd = java.util.Random(7)
        repeat(20_000) {
            val notes = rnd.nextInt(20)
            val good = rnd.nextInt(notes + 1); val ok = rnd.nextInt(notes - good + 1); val miss = notes - good - ok
            val missed = List(rnd.nextInt(3)) { (21 + rnd.nextInt(88)) to (1 + rnd.nextInt(6)) }.sortedBy { -it.second }
            val wrong = missed.sumOf { it.second } + rnd.nextInt(2)
            val r = Report(missed, retries = if (wrong == 0) 0 else 1 + rnd.nextInt(wrong), wrongKeys = wrong,
                recap = if (rnd.nextBoolean()) Recap(good, ok, miss, rnd.nextInt(600) - 300, good) else null)
            val f = feedbackLine(r, perform = rnd.nextBoolean(), pass = 60 + rnd.nextInt(41), next = rnd.nextBoolean(), flats = rnd.nextBoolean())
            assertTrue("\"${f.spoken}\" for \"${f.text}\"", f.spoken in lines)
        }
        for (pedal in listOf(true, false)) for (score in listOf(0, 55, 100)) for (passed in listOf(true, false)) for (last in listOf(true, false)) {
            val f = FeedbackWords.midiStep(pedal, score, 80, passed, last)
            assertTrue(f.spoken, f.spoken in lines)
            assertTrue(f.text, f.text.contains("$score percent"))
        }
        assertEquals(17, FeedbackWords.spokenNoteNames().size)
    }
}
