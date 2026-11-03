package com.bigpapituna.sharpears.engine.theory

import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.cooking.TECHNIQUE_PHOTOS
import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.subject.Subject
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.move.Move
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** packs-visuals: every reading scene of the four new subjects has a picture, and every picture is true. */
class SubjectVisualsTest {
    private fun scenes(s: Subject) = Courses.of(s).flatMap { it.lessons }.flatMap { l -> l.steps.filter { it.kind == StepKind.READ }.flatMap { st -> st.scenes } }

    /** The only scenes left as words: how to sit and hold the instrument, and a pick (nothing on the neck to show). */
    private val words = listOf(
        "Sit up tall and rest the ukulele", "Your left hand cups the neck", "Nothing should hurt or strain",
        "Sit near the front of a chair", "Your left thumb sits behind the neck", "Pluck with the pad of your thumb or with a pick",
    )

    @Test fun everyReadSceneHasAPicture() {
        val counts = Subject.entries.filter { it != Subject.PIANO }.associateWith { s -> scenes(s).groupingBy { it.visual::class.simpleName }.eachCount() }
        println("packs-visuals scene pictures: $counts")
        for (s in Subject.entries.filter { it != Subject.PIANO }) for (sc in scenes(s)) {
            val v = sc.visual
            if (v is PopVisual) assertTrue("${s.name} still words: ${sc.caption}", words.any { sc.caption.startsWith(it) })
            else assertTrue("${s.name}: ${v::class.simpleName} for ${sc.caption}",
                v is FretboardVisual || v is BoardVisual || v is PhotoVisual || v is RhythmVisual)
        }
    }

    @Test fun fretboardsPlayRealShapesInRange() {
        for (s in listOf(Subject.UKULELE, Subject.GUITAR)) for (sc in scenes(s)) {
            val v = sc.visual as? FretboardVisual ?: continue
            assertTrue(v.frames.isNotEmpty())
            v.frames.indices.forEach { i ->
                for ((str, fret) in v.dots(i)) {
                    assertTrue("${sc.caption}: string $str", str in 0 until v.instrument.strings)
                    assertTrue("${sc.caption}: ${v.instrument.midi(str, fret)} out of range", v.instrument.midi(str, fret) in v.instrument.range)
                }
            }
            assertTrue(v.cues.all { it.atMs < v.durationMs })
        }
        // The captions' own words checked on two: the ukulele's C is the A string's third fret, the guitar's G the low E's third.
        val uc = scenes(Subject.UKULELE).first { it.caption.startsWith("C is the easiest chord") }.visual as FretboardVisual
        assertEquals(listOf(3 to 3), uc.dots(0))
        val gg = scenes(Subject.GUITAR).first { it.caption.startsWith("G takes three fingers, spread wide") }.visual as FretboardVisual
        assertEquals(listOf(0 to 3, 1 to 2, 5 to 3), gg.dots(2))
    }

    /** What the caption promises happens on the board: mate, stalemate, check or double check, after the last or first move. */
    private val promises = mapOf(
        "Checkmate is a check the player cannot answer." to "mate", "A common pattern: a queen next" to "mate", "Another: two rooks" to "mate",
        "Look for the smothered mate." to "mate", "Look for the queen with support." to "mate", "In a mate in two, you move" to "mate",
        "The black king can only shuffle" to "mate", "Sometimes the first move is quiet" to "mate", "Here is an example. Black has a king on g8" to "mate",
        "A rook or a queen that lands on the back rank" to "mate", "Here is the final picture." to "mate", "To see if it is mate" to "mated already",
        "If every answer is no" to "mated already", "Here is an example. The black king is on h8" to "stalemate", "Be careful about stalemate." to "stalemate already",
        "A king that is attacked is in check." to "check", "Here is an example. A white knight stands on d5." to "check", "It is especially strong" to "check",
        "The bishop jumps to d5." to "check", "Here is an example. A white bishop moves to b2" to "check", "Skewers often come with a check" to "check",
        "If two pieces give check at once" to "double check", "And watch for checks made by a piece uncovering" to "check",
        "Here is an example. A white rook stands on e1." to "pinned", "If the piece behind is the king" to "pinned",
    )

    @Test fun everyBoardIsALegalPositionAndEveryMoveLegal() {
        val kept = HashSet<String>()
        for (sc in scenes(Subject.CHESS)) {
            val v = sc.visual as? BoardVisual ?: continue
            val b = Board()
            b.loadFromFen(v.fen)
            assertEquals("${sc.caption}: FEN read back", v.fen.substringBefore(' '), b.fen.substringBefore(' '))
            val kings = listOf(Piece.WHITE_KING, Piece.BLACK_KING).map { k -> b.boardToArray().count { it == k } }
            assertTrue("${sc.caption}: kings $kings", kings.all { it <= 1 })
            val moves = v.steps.mapNotNull { it.move }
            if (moves.isNotEmpty() || sc.caption.let { c -> promises.keys.any { c.startsWith(it) } }) {
                assertEquals("${sc.caption}: a position that plays needs both kings", listOf(1, 1), kings)
                val other = b.sideToMove.flip()
                assertEquals("${sc.caption}: the side not to move is in check", 0L, b.squareAttackedBy(b.getKingSquare(other), b.sideToMove))
            }
            var firstCheck = -1
            for ((i, st) in v.steps.withIndex()) {
                st.move?.let { m ->
                    assertTrue("${sc.caption}: $m is not legal in ${b.fen}", Move(m, b.sideToMove) in b.legalMoves())
                    b.doMove(Move(m, b.sideToMove))
                    if (firstCheck < 0) firstCheck = java.lang.Long.bitCount(b.squareAttackedBy(b.getKingSquare(b.sideToMove), b.sideToMove.flip()))
                }
                (st.arrows.flatMap { listOf(it.substring(0, 2), it.substring(2)) } + st.highlights).forEach { BoardVisual.square(it) }
                assertTrue("${sc.caption}: step $i arrows", st.arrows.all { it.length == 4 })
            }
            // What the board scene draws: a position per step, the last one where the moves above ended.
            val shown = v.positions()
            assertEquals(v.steps.size + 1, shown.size)
            assertEquals("${sc.caption}: positions()", b.fen, shown.last())
            // 2.22.1 (QA-2.21 C-01): BoardScene asks every position it draws for a king in check; a kingless one used to crash it.
            for (fen in shown) runCatching { com.bigpapituna.sharpears.ui.chess.checkedKing(Board().apply { loadFromFen(fen) }) }
                .onFailure { throw AssertionError("${sc.caption}: checkedKing on $fen", it) }
            val promise = promises.entries.firstOrNull { sc.caption.startsWith(it.key) }?.value ?: continue
            kept += sc.caption
            val start = Board().apply { loadFromFen(v.fen) }
            when (promise) {
                "mate" -> assertTrue("${sc.caption}: not mate", b.isMated)
                "mated already" -> assertTrue("${sc.caption}: not mate", start.isMated)
                "stalemate" -> assertTrue("${sc.caption}: not stalemate", b.isStaleMate)
                "stalemate already" -> assertTrue("${sc.caption}: not stalemate", start.isStaleMate)
                "check" -> assertEquals("${sc.caption}: first move gives no check", 1, firstCheck)
                "double check" -> assertEquals("${sc.caption}: not a double check", 2, firstCheck)
                "pinned" -> {
                    // The tinted piece cannot move: no legal move starts on it.
                    val sq = BoardVisual.square(v.steps.last().highlights.single())
                    val side = start.getPiece(sq).pieceSide
                    val fen = v.fen.split(' ').toMutableList().also { it[1] = if (side == Side.WHITE) "w" else "b" }.joinToString(" ")
                    val b2 = Board().apply { loadFromFen(fen) }
                    assertTrue("${sc.caption}: the pinned piece can move", b2.legalMoves().none { it.from == sq })
                }
            }
        }
        assertEquals("every promise found its scene", promises.size, kept.size)
    }

    @Test fun cookingScenesShowPhotosThatShip() {
        val dir = File("src/main/res/drawable-nodpi")
        val used = HashSet<String>()
        for (sc in scenes(Subject.COOKING)) {
            val v = sc.visual as PhotoVisual
            assertNotNull("${v.recipe} has no picture to fall back on", com.bigpapituna.sharpears.ui.cooking.recipeArt(v.recipe))
            for (p in v.photos) { assertTrue("$p.webp", File(dir, "$p.webp").exists()); used += p }
        }
        val all = dir.list()!!.filter { it.startsWith("technique_") }.map { it.removeSuffix(".webp") }.toSet()
        assertEquals("every technique photo is shown somewhere", all, used)
        assertEquals(all, TECHNIQUE_PHOTOS.values.flatten().flatten().toSet())
    }
}
