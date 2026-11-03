package com.bigpapituna.sharpears.engine.chess

import com.bigpapituna.sharpears.engine.InputResult
import com.bigpapituna.sharpears.engine.playground.Game
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The bundled puzzles, the picker, the grading of a puzzle line through chesslib, reach steps, and the proving lessons. */
class PuzzlesTest {
    private val all = Puzzles.parse(File("src/main/assets/chess/puzzles.json").readText())
    private val themes = listOf("mateIn1", "mateIn2", "fork", "pin", "skewer", "discoveredAttack", "backRankMate", "hangingPiece", "opening", "endgame")

    @Test fun theAssetHasEveryThemeInRange() {
        assertTrue(all.size in 550..650)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.all { it.rating in 400..1400 && it.moves.size >= 2 })
        for (t in themes) assertTrue("$t: ${all.count { t in it.themes }}", all.count { t in it.themes } >= 40)
    }

    @Test fun aKnownMateInOneGrades() {
        // 0DSAy: black's rook steps back to b8 and white's rook takes it on b8, mate along the back rank.
        val line = PuzzleLine(all.first { it.id == "0DSAy" })
        assertEquals(Side.WHITE, line.player)
        assertEquals("b7b8", line.last.toString())
        val before = line.board.fen
        assertEquals(InputResult.IGNORED, line.play("c1c3"))          // not a legal move: nothing happens
        assertEquals(InputResult.WRONG, line.play("c1d2"))            // legal, not it: the board stays (the piece slides back)
        assertEquals(before, line.board.fen)
        assertEquals(1, line.wrong)
        assertEquals(InputResult.GROUP_DONE, line.play("a8b8"))
        assertTrue(line.solved && line.board.isMated)
        assertEquals(InputResult.IGNORED, line.play("a8b8"))
    }

    @Test fun everyBundledLinePlaysThroughChesslib() {
        for (p in all) {
            val line = PuzzleLine(p)
            var replies = 0
            while (!line.solved) {
                val want = line.expected!!
                val r = line.play(want)
                assertTrue("${p.id} $want: $r", r == InputResult.CORRECT || r == InputResult.GROUP_DONE)
                if (r == InputResult.CORRECT) { assertNotNull(p.id, line.reply()); replies++ }
                assertNull(line.reply())                                // the player's turn again (or the end)
            }
            assertEquals(p.id, (p.moves.size - 2) / 2, replies)
            if ("mate" in p.themes) assertTrue(p.id, line.board.isMated)
        }
    }

    @Test fun anyMateEndsTheLine() {
        // A mate in one where a second mating move exists is not in the bundle by design; the rule still holds on a made-up line.
        val p = Puzzle("t", "6k1/5ppp/8/8/8/8/5PPP/R3R1K1 b - - 0 1", listOf("g8h8", "a1a8"), 600, listOf("mateIn1"))
        assertEquals(InputResult.GROUP_DONE, PuzzleLine(p).play("e1e8"))           // the other rook mates too
        assertEquals(InputResult.WRONG, PuzzleLine(p).play("e1e7"))
    }

    @Test fun thePickerNeverRepeatsAndStartsInTheBand() {
        val pick = PuzzlePicker(all, "fork", 400..800, seed = 7)
        val firsts = List(5) { pick.next()!! }
        assertTrue(firsts.all { it.rating in 400..800 && "fork" in it.themes })
        val rest = generateSequence { pick.next() }.toList()
        val seen = firsts + rest
        assertEquals(seen.size, seen.map { it.id }.toSet().size)
        assertEquals(all.count { "fork" in it.themes }, seen.size)
        assertNull(pick.next())
        // The same seed gives the same step; another seed another order.
        assertEquals(firsts, List(5) { PuzzlePicker(all, "fork", 400..800, 7).let { p -> repeat(it) { p.next() }; p.next()!! } })
        assertFalse(firsts == List(5) { PuzzlePicker(all, "fork", 400..800, 8).let { p -> repeat(it) { p.next() }; p.next()!! } })
    }

    @Test fun aKnightReachesItsSquares() {
        assertEquals(setOf("B3", "B5", "C2", "C6", "E2", "E6", "F3", "F5"), Reach("N", "d4").targets.map { it.name }.toSet())
        assertEquals(setOf(Square.B3, Square.C2), Reach("N", "a1").targets)
        assertEquals(setOf(Square.E3, Square.E4), Reach("P", "e2").targets)
        assertEquals(14, Reach("R", "a1").targets.size)
        val r = Reach("N", "a1")
        assertEquals(InputResult.WRONG, r.visit(Square.A2))
        assertEquals(InputResult.CORRECT, r.visit(Square.B3))
        assertEquals(InputResult.IGNORED, r.visit(Square.B3))
        assertEquals(InputResult.GROUP_DONE, r.visit(Square.C2))
        assertTrue(r.done); assertEquals(1, r.wrong)
    }

    @Test fun theProvingLessonsAreChessAndPlayable() {
        val lessons = COURSE_CHESS.flatMap { it.lessons }
        assertTrue(lessons.isNotEmpty() && lessons.all { it.id.startsWith("chess-") })
        for (l in lessons) for (s in l.steps) when (val g = s.game) {
            is Game.ChessPuzzle -> {
                val inBand = all.count { g.theme in it.themes && it.rating in g.rating }
                assertTrue("${l.id}: ${g.theme} ${g.rating} has $inBand", inBand >= g.count * 2)
                assertNull(s.exercise)                                  // 2.20 merge: a step with a game carries none (ui/Subjects.kt draws it)
            }
            is Game.ChessReach -> { assertTrue(Reach(g.piece, g.from).targets.isNotEmpty()); assertNull(s.exercise) }
            else -> {}
        }
    }

    @Test fun theWordsCount() {
        assertEquals("3 solved. No wrong moves. On to the next step.", ChessWords.puzzles(3, 0, next = true))
        assertEquals("Solved. One wrong move on the way.", ChessWords.puzzles(1, 1, next = false))
    }
}
