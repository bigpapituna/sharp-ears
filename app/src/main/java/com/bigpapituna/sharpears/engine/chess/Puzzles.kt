package com.bigpapituna.sharpears.engine.chess

import com.bigpapituna.sharpears.engine.InputResult
import com.bigpapituna.sharpears.engine.MiniJson
import com.github.bhlangonijr.chesslib.Bitboard
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move

/*
 * Chess (packs 2.20.0, docs/PACKS-PLAN.md "Chess"): no engine. A puzzle step is graded against the puzzle's known line, a
 * reach step by legal-move generation; legal moves, check and mate come from chesslib. Android-free (PuzzlesTest).
 */

// moves: UCI, the first is the opponent's move that sets the puzzle (Lichess convention), then player, opponent, player...
// assets/chess/puzzles.json: [{"id","fen","moves":["e2e4",...],"rating":600,"themes":["mateIn1","fork"]}], about 600
// puzzles, rating 400-1400, picked by scripts/pick_puzzles.py from the Lichess puzzle database (CC0).
data class Puzzle(val id: String, val fen: String, val moves: List<String>, val rating: Int, val themes: List<String>)

object Puzzles {
    const val ASSET = "chess/puzzles.json"

    @Volatile private var cache: List<Puzzle>? = null

    /** Every bundled puzzle; [read] gives the asset's text the first time (the stage passes the app's assets). */
    fun all(read: () -> String): List<Puzzle> = cache ?: parse(read()).also { cache = it }

    fun parse(json: String): List<Puzzle> = (MiniJson.read(json) as List<*>).map { o ->
        val m = o as Map<*, *>
        Puzzle(m["id"] as String, m["fen"] as String, (m["moves"] as List<*>).map { it as String },
            (m["rating"] as Number).toInt(), (m["themes"] as List<*>).map { it as String })
    }

    /**
     * 2.22.1 (QA-2.21 C-04): the course's themes, the most particular first. Lichess tags a puzzle with several (a fork that
     * mates, an opening trap that is a mate in one), and every step used to deal each puzzle with its tag, so the castling and
     * check steps dealt the mate-in-one lesson's puzzles again. A puzzle now belongs to the first of these it has and only that
     * theme's steps deal it; the mate lessons get the mates no tactic claims. Steps of one theme split it by rating
     * (CourseChess), so no two steps share a puzzle in their bands (PuzzlesTest).
     */
    val LESSONS = listOf("backRankMate", "endgame", "fork", "pin", "skewer", "discoveredAttack", "hangingPiece", "opening", "mateIn2", "mateIn1")

    /**
     * 2.22.1 (QA-2.21 C-03): an "endgame" puzzle has this many pieces or fewer. Lichess tags middlegame-sized mates "endgame"
     * too (75% of the old bands had 12 or more pieces); with ten or fewer they are rook endings, minor-piece endings and pawns
     * running to queen. The bundle has no king and queen against king at all.
     * `// ponytail: real endings, not K+Q v K; those need new puzzles (scripts/pick_puzzles.py), the owner's call.`
     */
    const val ENDING_PIECES = 10

    /** The pieces on [p]'s board (the FEN's placement letters). */
    fun pieces(p: Puzzle): Int = p.fen.substringBefore(' ').count { it.isLetter() }

    /** The theme of [LESSONS] whose steps deal [p], or null when none does. */
    fun lessonOf(p: Puzzle): String? = LESSONS.firstOrNull { it in p.themes && (it != "endgame" || pieces(p) <= ENDING_PIECES) }
}

/**
 * One step's puzzles: of [theme] (those that belong to it, [Puzzles.lessonOf]), rated in [band] first (shuffled by [seed]),
 * then the theme's others nearest the band, so a thin band never runs dry; a puzzle is never given twice in a step. Null when
 * the theme has none left.
 */
class PuzzlePicker(all: List<Puzzle>, theme: String, band: IntRange, seed: Long) {
    private val pool: ArrayDeque<Puzzle>

    init {
        val mine = all.filter { Puzzles.lessonOf(it) == theme }
        val inBand = mine.filter { it.rating in band }.shuffled(java.util.Random(seed))
        val near = (mine - inBand.toSet()).sortedBy { if (it.rating < band.first) band.first - it.rating else it.rating - band.last }
        pool = ArrayDeque(inBand + near)
    }

    val left get() = pool.size
    fun next(): Puzzle? = pool.removeFirstOrNull()
}

/**
 * A puzzle being played: the board after the opponent's setting move, the player's side, and the line so far. [play] grades
 * the player's move: the solution's move (or, as the line's last move, any move that mates, as Lichess accepts) is CORRECT,
 * or GROUP_DONE when it ends the line; another legal move is WRONG and leaves the board as it was (the piece slides back);
 * a move that is not legal is IGNORED. After a CORRECT the caller plays [reply] (the opponent's answer, 400 ms later).
 */
class PuzzleLine(val puzzle: Puzzle) {
    val board = Board().apply { loadFromFen(puzzle.fen) }
    /** The opponent's setting move, then each move as played: what the board tints as the last move. */
    var last: Move = Move(puzzle.moves[0], board.sideToMove).also { board.doMove(it) }
        private set
    private var ply = 1
    var wrong = 0
        private set

    /** The side the player plays (the side to move after the setting move). */
    val player: Side = board.sideToMove
    val solved get() = ply >= puzzle.moves.size
    /** The player's turn (not waiting on the opponent's reply, not solved). */
    val playerToMove get() = !solved && board.sideToMove == player
    /** The solution's move the player is asked for now, or null when it is not their turn. */
    val expected: String? get() = if (playerToMove) puzzle.moves[ply] else null

    fun play(uci: String): InputResult {
        if (!playerToMove) return InputResult.IGNORED
        val move = Move(uci, player)
        if (move !in board.legalMoves()) return InputResult.IGNORED
        val want = puzzle.moves[ply]
        val lastOfLine = ply == puzzle.moves.lastIndex
        val right = uci == want || (lastOfLine && board.run { doMove(move); isMated.also { undoMove() } })
        if (!right) { wrong++; return InputResult.WRONG }
        board.doMove(move); last = move; ply++
        return if (solved) InputResult.GROUP_DONE else InputResult.CORRECT
    }

    /** The opponent's next move of the line, played; null when it is the player's turn or the line is over. */
    fun reply(): Move? {
        if (solved || board.sideToMove == player) return null
        val m = Move(puzzle.moves[ply], board.sideToMove)
        board.doMove(m); last = m; ply++
        return m
    }

    /** The promotion the line wants for a pawn going [from] to [to], else a queen. */
    // ponytail: tap-tap moves promote without asking: the line's piece when the squares match its move, otherwise a queen.
    fun uciFor(from: Square, to: Square): String {
        val base = from.value().lowercase() + to.value().lowercase()
        val p = board.getPiece(from)
        val promotes = p.pieceType == PieceType.PAWN && (to.rank == com.github.bhlangonijr.chesslib.Rank.RANK_8 || to.rank == com.github.bhlangonijr.chesslib.Rank.RANK_1)
        if (!promotes) return base
        val want = puzzle.moves.getOrNull(ply)
        return if (want != null && want.startsWith(base) && want.length == 5) want else base + "q"
    }
}

/**
 * Reach (a step's ChessReach): [piece] (K Q R B N P, white) alone on [from]; every square it can move to is a target, and the
 * player visits each once. Squares are lower-case names ("d4").
 */
class Reach(piece: String, from: String) {
    val square: Square = Square.valueOf(from.uppercase())
    val board = Board().apply { loadFromFen("8/8/8/8/8/8/8/8 w - - 0 1"); setPiece(Piece.fromFenSymbol(piece.uppercase()), square) }
    // chesslib's move generator needs both kings on the board, so the lone piece's moves come from its attack tables: on an empty
    // board every square a piece attacks (a pawn: pushes) is a move.
    val targets: Set<Square> = Bitboard.bbToSquareList(when (board.getPiece(square).pieceType) {
        PieceType.KNIGHT -> Bitboard.getKnightAttacks(square, -1L)
        PieceType.BISHOP -> Bitboard.getBishopAttacks(0L, square)
        PieceType.ROOK -> Bitboard.getRookAttacks(0L, square)
        PieceType.QUEEN -> Bitboard.getQueenAttacks(0L, square)
        PieceType.KING -> Bitboard.getKingAttacks(square, -1L)
        PieceType.PAWN -> Bitboard.getPawnMoves(Side.WHITE, square, 0L)
        else -> 0L
    }).toSet()
    val visited = LinkedHashSet<Square>()
    var wrong = 0
        private set
    val done get() = visited.containsAll(targets)

    /** A tap on [to] with the piece picked up: a new target CORRECT (GROUP_DONE for the last), a visited one IGNORED, else WRONG. */
    fun visit(to: Square): InputResult = when {
        to !in targets -> { wrong++; InputResult.WRONG }
        !visited.add(to) -> InputResult.IGNORED
        done -> InputResult.GROUP_DONE
        else -> InputResult.CORRECT
    }
}

/** A chess step's feedback line (the lesson runner's bar and voice), in place of the piano's note wording. */
object ChessWords {
    fun puzzles(solved: Int, wrong: Int, next: Boolean): String {
        val onward = if (next) " On to the next step." else ""
        val what = if (solved == 1) "Solved." else "$solved solved."
        return when (wrong) {
            0 -> "$what No wrong moves.$onward"
            1 -> "$what One wrong move on the way.$onward"
            else -> "$what $wrong wrong moves on the way.$onward"
        }
    }

    fun reach(squares: Int, wrong: Int, next: Boolean): String {
        val onward = if (next) " On to the next step." else ""
        return "Every square, all $squares." + (if (wrong == 0) " No wrong squares." else "") + onward
    }

    /** 2.39.0: [puzzles] on the screen, and said with no counts, so the coach can record every line it can be ([spokenLines]). */
    fun puzzlesLine(solved: Int, wrong: Int, next: Boolean) = com.bigpapituna.sharpears.engine.Feedback(puzzles(solved, wrong, next),
        puzzlesSaid(solved == 1, wrong.coerceAtMost(2), next))

    /** 2.39.0: [reach] on the screen, "Every square." aloud. */
    fun reachLine(squares: Int, wrong: Int, next: Boolean) = com.bigpapituna.sharpears.engine.Feedback(reach(squares, wrong, next), reachSaid(wrong == 0, next))

    private fun puzzlesSaid(one: Boolean, wrong: Int, next: Boolean) = (if (one) "Solved." else "All solved.") + when (wrong) {
        0 -> " No wrong moves."
        1 -> " One wrong move on the way."
        else -> " A few wrong moves on the way."
    } + if (next) " On to the next step." else ""

    private fun reachSaid(clean: Boolean, next: Boolean) = "Every square." + (if (clean) " No wrong squares." else "") + if (next) " On to the next step." else ""

    /** Every sentence [puzzlesLine] and [reachLine] say aloud. */
    fun spokenLines(): List<String> = buildList {
        for (next in listOf(false, true)) {
            for (one in listOf(true, false)) for (w in 0..2) add(puzzlesSaid(one, w, next))
            for (clean in listOf(true, false)) add(reachSaid(clean, next))
        }
    }
}
