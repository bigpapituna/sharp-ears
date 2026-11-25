package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.32.0 walk fix: the cook step's column (ui/cooking/CookLayout.kt) gives the words their whole height before the card and the
 * picture. The numbers are the Pixel 7's in dp: a 600 dp column, a 16:9 picture across 328 dp is 184 dp, a 26 sp line 34 dp.
 */
class StepRoomTest {
    private val gap = 12
    private fun room(words: Int, extras: Int = 0, clock: Int = 48, height: Int = 600, picture: Int = 184) =
        StepRoom.of(height, picture, words, clock, extras, buttons = 56, gap = gap, pictureMin = 96)

    private fun StepRoom.total(clock: Int = 48) =
        (if (picture > 0) picture + gap else 0) + words + gap + (if (clock > 0) clock + gap else 0) + (if (extras > 0) extras + gap else 0) + 56

    @Test fun aloneTheStepKeepsItsWholePicture() {
        val r = room(words = 3 * 34)
        assertEquals(184, r.picture)
        assertEquals(0, r.extras)
        assertTrue("the words get the rest", r.words >= 3 * 34)
        assertEquals(600, r.total())
    }

    /** p7-31 / p7-58: the timer bar, the turn chip and a dare's card; the words were cut mid-sentence. */
    @Test fun theCardAndTheChipNeverCutTheWords() {
        val r = room(words = 5 * 34, extras = 44 + 120)
        assertTrue("the whole instruction", r.words >= 5 * 34)
        assertEquals("the card and the chip whole too", 164, r.extras)
        assertEquals("the picture gave up its height", 600 - 48 - 12 - 164 - 12 - 56 - 12 - 5 * 34 - 12, r.picture)
        assertEquals(600, r.total())
    }

    @Test fun aPictureTooSmallToSeeGoes() {
        val r = room(words = 6 * 34, extras = 44 + 190)
        assertEquals(0, r.picture)
        // cook-audit (walk 130): the words keep what they need, no blank band under them; the room left sits over the buttons.
        assertEquals(6 * 34, r.words)
        assertTrue(r.total() <= 600)
    }

    /** cook-audit, walk 130: font scale 1.3, three timer chips in two rows, the turn chip: about 90 dp left for the clip. */
    @Test fun aSmallClipRatherThanABlankBand() {
        // The 2.32 minimum (96) dropped it and the words' box kept its 90 dp as a band; at the new minimum (64) a small clip shows.
        val words = 3 * 44
        val r = StepRoom.of(500, 184, words, 48, 52, 56 + 64 + 12, gap, pictureMin = 64)
        assertTrue("a small clip: ${r.picture}", r.picture in 64 until 184)
        assertEquals("the words exactly", words, r.words)
        assertEquals(500, r.total() + 64 + 12)   // (the buttons here are two rows: 56 + 12 + 64)
        val gone = StepRoom.of(500, 184, words, 48, 52, 56 + 64 + 12, gap, pictureMin = 96)
        assertEquals(0, gone.picture)
        assertEquals("no band where the clip was", words, gone.words)
    }

    /** Words longer than the share they keep against a card: the card stays whole when it can, the words scroll. */
    @Test fun longWordsScrollAndTheCardGivesWayOnlyToTheirShare() {
        val r = room(words = 12 * 34, extras = 44 + 190, height = 520)
        assertEquals(0, r.picture)
        assertTrue("the words keep at least their share", r.words >= (520 * StepRoom.WORDS_SHARE).toInt())
        assertTrue("and scroll", r.words < 12 * 34)
        assertTrue("the card gave way", r.extras < 44 + 190)
        assertEquals(520, r.total())
    }

    @Test fun twoPanesHaveNoPictureAndNoClockIsNoGap() {
        val r = StepRoom.of(700, 0, 120, 0, 150, 56, gap, 96)
        assertEquals(0, r.picture)
        assertEquals(150, r.extras)
        assertEquals(700 - 56 - 12 - 150 - 12, r.words)
        assertEquals(700, r.total(clock = 0))
    }

    /** walk-238: the question card left, the picture came back, and the timer's controls dropped 440 px under the finger. */
    @Test fun theClockStaysPutWhileACardComesAndGoes() {
        val clock = 96
        val asking = room(words = 3 * 34, extras = 120, clock = clock)
        val quiet = room(words = 3 * 34, clock = clock)
        assertTrue("the card took the picture's room", asking.picture < quiet.picture)
        val a = StepRoom.places(600, asking.picture, clock, asking.extras, 56, gap)
        val q = StepRoom.places(600, quiet.picture, clock, quiet.extras, 56, gap)
        assertEquals("the clock is where it was", q.clock, a.clock)
        assertEquals("on the buttons", 600 - 56 - gap - clock, a.clock)
        assertEquals("the card sits on the clock", a.clock - gap - 120, a.extras)
        assertTrue("and under the words", a.words + asking.words + gap <= a.extras)
        // The words follow the picture; the room they do not use stays above the card and the clock.
        assertEquals(quiet.picture + gap, q.words)
        assertTrue(q.words + quiet.words + gap <= q.clock)
        // No clock (a step without a timer): the card sits on the buttons.
        assertEquals(600 - 56 - gap - 120, StepRoom.places(600, 0, 0, 120, 56, gap).extras)
    }

    @Test fun aShownLineStaysLongEnoughToRead() {
        assertEquals(CookPlay.SHOWN_MIN_MS, CookPlay.readMs("Your turn."))
        val handoff = "Hand the spoon over. It's your date's turn."
        assertTrue(CookPlay.readMs(handoff) >= CookPlay.SHOWN_MIN_MS)
        val tip = "Chill leftovers within two hours. A braise tastes even better the day after, reheated gently until it bubbles."
        assertEquals(1_500L + 18 * CookPlay.READ_MS_PER_WORD, CookPlay.readMs(tip))
        assertEquals(CookPlay.SHOWN_MAX_MS, CookPlay.readMs("word ".repeat(80)))
        // An answered card's reply stays its reading time when that is longer than REPLY_MS.
        val c = PlayCard(CardKind.QUIZ, "q", 0, since = 0).copy(picked = 0, reply = tip)
        assertTrue(!CookPlay.cardOver(c, CookPlay.REPLY_MS, voiceAt = 0) && CookPlay.cardOver(c, CookPlay.readMs(tip), voiceAt = 0))
    }
}
