package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * cook-step 3 (audit ux 9): a phone held sideways keeps the step's words readable: the clip beside them, the slim clock, and the
 * headers' rows given back. A JVM layout check: StepFit picks the shape, StepRoom shares the column's height (both in dp here).
 * The numbers are a Pixel 7 on its side, 915 x 412 dp, as the audit worked them out; what a real phone does needs a device.
 */
class StepFitTest {
    private val clip = 16f / 9f
    /** A line of the step's words at 22 sp (the narrow pane's size), 29 sp apart. */
    private val line = 29

    @Test fun aPhoneOnItsSideIsCompactAndAPortraitPhoneIsNot() {
        assertTrue(StepFit.compact(915, 412))          // Pixel 7 landscape
        assertTrue(StepFit.compact(800, 360))          // a small phone on its side
        assertFalse(StepFit.compact(412, 915))         // Pixel 7 upright
        assertFalse("a tablet on its side has the room", StepFit.compact(1280, 800))
        assertFalse(StepFit.compact(600, 600))
    }

    @Test fun beforeATimedStepOnItsSideKeptNoWords() {
        // The audit's arithmetic: a 168 dp step area, two panes, the tall clock (about 96 dp) and the buttons: no words at all.
        val room = StepRoom.of(168, 0, wordsNeed = 4 * line, clock = 96, extrasNeed = 0, buttons = 56, gap = 12, pictureMin = 64)
        assertEquals(0, room.words)
    }

    @Test fun sidewaysTheClipIsBesideTheWordsAndTheClockIsSlim() {
        // The step area once the headers give back their rows: 412 less the bars (48), the lesson's one-line header (48), the
        // session's padding (12), its one header row with the step bar in it (56) and the gap (8): 240 dp; 915 less 32 of padding wide.
        val h = 412 - 48 - 48 - 12 - 56 - 8
        val fit = StepFit.of(883f, h.toFloat(), clip)
        assertTrue("two panes", fit.twoPane)
        assertTrue("the slim clock", fit.slimClock)
        assertTrue("the clip at most 45% of the width", fit.pictureW <= 0.45f * (883f - StepFit.GAP) + 0.01f)
        val pane = 883f - StepFit.GAP - fit.pictureW
        assertTrue("the words' pane is wide ($pane dp: about 40 letters a line)", pane >= StepFit.TEXT_PANE_SMALL)
        assertTrue("and set at 22 sp", fit.smallWords)
        // A timed step: the slim clock row with its controls (56 dp) and the buttons (56 dp) leave the words three lines and more
        // (the rest scroll, faded at the bottom); a step with only its "About 5 minutes" keeps four.
        val timed = StepRoom.of(h, 0, wordsNeed = 6 * line, clock = 56, extrasNeed = 0, buttons = 56, gap = 12, pictureMin = 64)
        assertTrue("words ${timed.words} dp", timed.words >= 3 * line)
        val untimed = StepRoom.of(h, 0, wordsNeed = 6 * line, clock = 20, extrasNeed = 0, buttons = 56, gap = 12, pictureMin = 64)
        assertTrue("words ${untimed.words} dp", untimed.words >= 4 * line)
        // A card under a timed step (a wait moment, 120 dp) does not take the words below three lines.
        val card = StepRoom.of(h, 0, wordsNeed = 6 * line, clock = 56, extrasNeed = 120, buttons = 56, gap = 12, pictureMin = 64)
        assertTrue("words ${card.words} dp with a card", card.words >= 3 * line)
    }

    @Test fun uprightNothingChanges() {
        // A Pixel 7 upright: a stack (the clip over the words) and the slim clock, as before.
        val fit = StepFit.of(380f, 600f, clip)
        assertFalse(fit.twoPane)
        assertTrue(fit.slimClock)
        // A tablet on its side: two panes at the old 60% and the tall clock, as 2.26.1 chose.
        val fold = StepFit.of(1200f, 560f, clip)
        assertTrue(fold.twoPane && !fold.slimClock)
        assertEquals(minOf((1200f - StepFit.GAP) * 0.6f, 560f * clip), fold.pictureW, 0.01f)
    }

    @Test fun aNarrowShortWindowStaysAStack() {
        // Split screen, a short narrow half: the words' pane would be under its minimum, so the stack (the picture goes first).
        assertFalse(StepFit.of(360f, 250f, clip).twoPane)
        assertFalse(StepFit.of(360f, 250f, 4f / 3f).twoPane)
    }
}
