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
        assertTrue(r.words >= 6 * 34)
        assertEquals(600, r.total())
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
