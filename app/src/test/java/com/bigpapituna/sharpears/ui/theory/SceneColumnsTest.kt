package com.bigpapituna.sharpears.ui.theory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.22.1, QA S-04: at font scale 2.0 a Read scene's string letters sat on the fretboard's left edge and "Down" on its top-right
 * corner and the arrow. The columns beside the neck now grow with their words (sizes here in dp, density 1; the words measured
 * roughly as Geist SemiBold draws them: a string name about 0.75 of its size wide (a G), "Down" 2.7, a line 1.35 tall).
 */
class SceneColumnsTest {
    private fun at(scale: Float) = SceneColumns(1f, nameW = 0.75f * 13 * scale, strum = true, wordW = 2.7f * 12 * scale, wordH = 1.35f * 12 * scale)

    @Test fun atNormalSizeTheColumnsAreAsBefore() {
        val c = at(1f)
        assertEquals(22f, c.gutter, 0.01f)
        assertEquals(40f, c.strumW, 0.01f)
        assertEquals(12f, c.wordGap, 0.5f)
        assertEquals(0f, SceneColumns(1f, 8f, strum = false, wordW = 99f, wordH = 99f).strumW, 0f)
    }

    @Test fun atDoubleSizeTheWordsStayOffTheBoard() {
        for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
            val c = at(scale)
            val nameW = 0.75f * 13 * scale; val wordW = 2.7f * 12 * scale; val wordH = 1.35f * 12 * scale
            // A name is centred in the gutter; the board starts at its right edge.
            assertTrue("$scale: names clear of the nut", c.gutter / 2 + nameW / 2 <= c.gutter - 2f)
            // The word is centred over the arrow's column, which starts at the board's right edge.
            assertTrue("$scale: the word clear of the board's side", wordW / 2 <= c.strumW / 2)
            // The word's near edge stays off the arrow's end (and so the board's corner beside it).
            assertTrue("$scale: the word clear of the arrow", c.wordGap - wordH / 2 >= 2f)
        }
    }
}
