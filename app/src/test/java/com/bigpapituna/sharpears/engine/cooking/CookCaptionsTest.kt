package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** cook-step 1: which of the kitchen's lines are written under the step, and when (CookCaptions). */
class CookCaptionsTest {
    private val modes = CaptionMode.entries

    @Test fun aKidsProfileNeverHasCaptions() {
        for (spoken in listOf(true, false)) for (hushed in listOf(true, false)) for (always in listOf(true, false))
            assertEquals("kid, spoken $spoken, hushed $hushed, always $always", CaptionMode.NONE, CookCaptions.mode(kid = true, spoken, hushed, always))
        // And so no line is ever shown for one, the voice's silent lines included.
        assertFalse(CookCaptions.timed(CaptionMode.NONE, onScreen = false, silent = true))
        assertFalse(CookCaptions.whileSaid(CaptionMode.NONE, onScreen = false, silent = false))
    }

    @Test fun aGrownUpsModeFollowsTheVoiceAndTheSwitch() {
        assertEquals(CaptionMode.WHILE_SAID, CookCaptions.mode(false, spoken = true, hushed = false, always = false))
        assertEquals(CaptionMode.WHILE_SAID, CookCaptions.mode(false, spoken = true, hushed = false, always = true))
        // Guidance off: nothing as before, unless Always show is on.
        assertEquals(CaptionMode.NONE, CookCaptions.mode(false, spoken = false, hushed = false, always = false))
        assertEquals(CaptionMode.BY_READING, CookCaptions.mode(false, spoken = false, hushed = false, always = true))
        // The cook's mute: nothing is said, so every line is read, the switch or not.
        assertEquals(CaptionMode.BY_READING, CookCaptions.mode(false, spoken = true, hushed = true, always = false))
        assertEquals(CaptionMode.BY_READING, CookCaptions.mode(false, spoken = false, hushed = true, always = false))
    }

    @Test fun whatIsOnScreenAlreadyIsNeverCaptioned() {
        for (m in modes) for (silent in listOf(true, false)) {
            assertFalse("$m $silent", CookCaptions.timed(m, onScreen = true, silent = silent))
            assertFalse("$m $silent", CookCaptions.whileSaid(m, onScreen = true, silent = silent))
        }
    }

    @Test fun aLineIsEitherReadOrShownWhileSaid() {
        // The voice talks: a line it can say shows while it plays; one it cannot (no recording) for its reading time, as in 2.32.0.
        assertTrue(CookCaptions.whileSaid(CaptionMode.WHILE_SAID, onScreen = false, silent = false))
        assertFalse(CookCaptions.timed(CaptionMode.WHILE_SAID, onScreen = false, silent = false))
        assertTrue(CookCaptions.timed(CaptionMode.WHILE_SAID, onScreen = false, silent = true))
        assertFalse(CookCaptions.whileSaid(CaptionMode.WHILE_SAID, onScreen = false, silent = true))
        // Nothing said: every line for its reading time, none waits for the voice.
        assertTrue(CookCaptions.timed(CaptionMode.BY_READING, onScreen = false, silent = false))
        assertFalse(CookCaptions.whileSaid(CaptionMode.BY_READING, onScreen = false, silent = false))
        for (m in modes) for (silent in listOf(true, false))
            assertFalse("never both: $m $silent", CookCaptions.timed(m, false, silent) && CookCaptions.whileSaid(m, false, silent))
    }

    @Test fun theCaptionIsTheSessionsLineBeingSaid() {
        val captioned = setOf("Is the onion soft yet?", "Time's up on step 5.")
        assertEquals("Time's up on step 5.", CookCaptions.current("Time's up on step 5.", captioned))
        // A step's own words (on screen) and another screen's line are not captioned; nothing said, nothing shown.
        assertNull(CookCaptions.current("Slice the onion thinly.", captioned))
        assertNull(CookCaptions.current(null, captioned))
    }

    @Test fun theCardShowsTheReadLinesThenTheOneBeingSaid() {
        assertEquals(listOf("a", "b", "c"), CookCaptions.lines(listOf("a", "b"), "c"))
        assertEquals("not twice", listOf("a", "b"), CookCaptions.lines(listOf("a", "b"), "b"))
        assertEquals(listOf("a"), CookCaptions.lines(listOf("a"), null))
        assertEquals(listOf("c"), CookCaptions.lines(emptyList(), "c"))
    }
}
