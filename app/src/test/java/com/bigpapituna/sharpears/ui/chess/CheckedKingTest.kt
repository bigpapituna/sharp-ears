package com.bigpapituna.sharpears.ui.chess

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** QA-2.21 C-01: the chess lessons' first pictures (an empty board, a lone queen) have no king and crashed the reading scene. */
class CheckedKingTest {
    private fun board(fen: String) = Board().apply { loadFromFen(fen) }

    @Test fun aPictureWithNoKingIsNotCheck() {
        assertNull(checkedKing(board("8/8/8/8/8/8/8/8 w - - 0 1")))
        assertNull(checkedKing(board("8/8/8/3Q4/8/8/8/8 w - - 0 1")))
    }

    @Test fun aKingInCheckGlows() {
        assertEquals(Square.E1, checkedKing(board("4r3/8/8/8/8/8/8/4K3 w - - 0 1")))
        assertNull(checkedKing(board("3r4/8/8/8/8/8/8/4K3 w - - 0 1")))
    }
}
