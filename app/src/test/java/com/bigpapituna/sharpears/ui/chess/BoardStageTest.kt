package com.bigpapituna.sharpears.ui.chess

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.22.1 (QA-2.21 C-02): a phone in landscape stacked the pup, the line and the note over a 38 dp board. */
class BoardStageTest {
    @Test fun aPhoneInLandscapePutsTheWordsBesideTheBoard() {
        // Pixel 7 turned (411 dp tall): the step area under the lesson's header is about 688 x 214, the stage beside the pup 430 x 214.
        assertTrue(wordsBeside(688.dp, 214.dp))
        assertTrue(wordsBeside(430.dp, 214.dp))
        // Upright phones and the Fold's inner screen keep the words over and under the board.
        assertFalse(wordsBeside(328.dp, 450.dp))
        assertFalse(wordsBeside(688.dp, 500.dp))
    }
}
