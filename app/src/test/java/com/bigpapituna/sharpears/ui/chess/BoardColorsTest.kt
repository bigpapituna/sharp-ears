package com.bigpapituna.sharpears.ui.chess

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.github.bhlangonijr.chesslib.Piece
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The restyled board (2.20.2): the pieces read on both squares, the coordinates read on theirs, every piece has its own drawing. */
class BoardColorsTest {
    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test fun theBlackPiecesReadOnBothSquares() {
        assertTrue(contrast(BoardColors.BLACK_FILL, BoardColors.DARK) >= 3.0)
        assertTrue(contrast(BoardColors.BLACK_FILL, BoardColors.LIGHT) >= 10.0)
    }

    @Test fun theWhitePiecesKeepTheirOutlineOnBothSquares() {
        // A white piece is ivory with a black outline: the outline is what separates it, and it clears 3:1 on the dark square.
        assertTrue(contrast(Color.Black, BoardColors.DARK) >= 3.0)
        assertTrue(contrast(Color(0xFFF8F0DF), BoardColors.DARK) >= 3.0)
    }

    @Test fun theCoordinatesReadOnTheirSquares() {
        assertTrue(contrast(BoardColors.INK_ON_LIGHT, BoardColors.LIGHT) >= 4.5)
        assertTrue(contrast(BoardColors.INK_ON_DARK, BoardColors.DARK) >= 3.5)
    }

    @Test fun theLightAndDarkSquaresAreApart() {
        assertTrue(contrast(BoardColors.LIGHT, BoardColors.DARK) >= 3.0)
    }

    @Test fun theSelectedSquareIsLoudAndTheLastMoveIsSoft() {
        assertTrue(BoardColors.PICKED.alpha > BoardColors.LAST.alpha)
        // The piece on a washed dark square is still apart from it.
        val picked = BoardColors.PICKED.compositeOver(BoardColors.DARK)
        assertTrue(contrast(BoardColors.BLACK_FILL, picked) >= 4.5)
    }

    @Test fun everyPieceHasItsOwnDrawing() {
        val all = Piece.values().filter { it != Piece.NONE }
        assertEquals(12, all.size)
        assertEquals(12, all.map { pieceRes(it) }.toSet().size)
    }
}
