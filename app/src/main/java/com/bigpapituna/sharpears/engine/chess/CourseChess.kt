package com.bigpapituna.sharpears.engine.chess

import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.Exercise
import com.bigpapituna.sharpears.engine.Practice
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.playground.Game

/*
 * The chess course (packs 2.20.0, docs/PACKS-PLAN.md "Chess"): lesson ids start "chess-" (Subject.CHESS's prefix). A puzzle or
 * reach step is a PLAY step with a Game; ui/chess draws its board where the embedded player would be and ends the step when
 * it is solved, so the lesson runner (Next, the step pop, cheers, the finish) is the piano's.
 */

/**
 * A chess step's exercise: never played. The runner shows a game's stage only for a step with an exercise (as the workshop's
 * picks do); this one is a middle C so a screen that does not know the game still has something to run.
 */
private val BOARD = Exercise(right = "C4:2", bpm = 60.0, practice = Practice.RIGHT, fingers = "1")

/** A puzzle step: [count] puzzles of [theme] rated in [rating]. */
fun puzzles(text: String, theme: String, rating: IntRange, count: Int) =
    Step(StepKind.PLAY, text, BOARD, game = Game.ChessPuzzle(theme, rating, count))

/** A reach step: [piece] alone on [from], to every square it can reach. */
fun reach(text: String, piece: String, from: String) = Step(StepKind.PLAY, text, BOARD, game = Game.ChessReach(piece, from))

private fun read(text: String) = Step(StepKind.READ, text)

// ---- The chess agent's three proving lessons (pk-chess). The content agent writes the full 20 lessons in this file; ----
// ---- keep, rewrite or replace these three, but keep their ids or move the debug routes in the report with them.     ----

private val PROVING = listOf(
    CourseLesson("chess-knight", "The board and the knight", "Sixty-four squares, and the piece that jumps.",
        listOf(
            read("A chessboard is eight squares by eight. The columns are files, a to h, and the rows are ranks, 1 to 8, " +
                "so every square has a name, like e4.\n\nWhite starts on ranks 1 and 2, black on 7 and 8. White moves first."),
            read("The knight moves in an L: two squares one way, then one square to the side. It is the only piece that " +
                "jumps over others.\n\nFrom the middle of the board a knight has eight squares. From a corner it has two."),
            reach("Tap the knight, then a square it can reach. Find every one.", "N", "d4"),
            reach("Now from the corner. Find both squares.", "N", "a1"),
            read("A knight always lands on the other colour: from a light square to a dark one, and back."),
        )),
    CourseLesson("chess-mate-in-one", "Mate in one", "One move, and the king has nowhere to go.",
        listOf(
            read("Checkmate is a check the king cannot escape: it cannot move away, nothing can block, and the checking piece " +
                "cannot be taken. Then the game is over.\n\nIn each puzzle your opponent has just moved. Find the move that mates."),
            puzzles("Find the mate. Tap a piece, then its square.", "mateIn1", 400..800, 3),
            read("Look at checks first. A check that leaves the king no square is the one."),
        )),
    CourseLesson("chess-forks", "Forks", "One piece, two targets.",
        listOf(
            read("A fork is one piece attacking two at once. Your opponent can save only one of them.\n\n" +
                "Knights fork best, because nothing they attack can hit them back the same way."),
            puzzles("Find the fork, then win what it hits.", "fork", 400..900, 3),
            read("Before every move, ask: which of my pieces could attack two things at once?"),
        )),
)

/** The chess course: one level for now (the content agent's levels replace it). */
val COURSE_CHESS: List<CourseLevel> = listOf(
    CourseLevel("chess-first", "First moves", "The board, the knight, mate in one and forks.", PROVING),
)
