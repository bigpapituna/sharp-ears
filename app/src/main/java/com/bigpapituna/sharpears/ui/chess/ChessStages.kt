package com.bigpapituna.sharpears.ui.chess

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.InputResult
import com.bigpapituna.sharpears.engine.Report
import com.bigpapituna.sharpears.engine.chess.PuzzleLine
import com.bigpapituna.sharpears.engine.chess.PuzzlePicker
import com.bigpapituna.sharpears.engine.chess.Puzzles
import com.bigpapituna.sharpears.engine.chess.Reach
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.ui.pup.CheerSituation
import com.bigpapituna.sharpears.ui.pup.LocalCheers
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * The chess steps' stages (packs 2.20.0, docs/PACKS-PLAN.md "Chess"), drawn by ui/playground's PlaygroundStage where the embedded
 * player would be. A right move goes to the lesson's cheer pops as a right note does (the praise path), a wrong legal move as a
 * wrong key (the mistake path); [onEnded] gets the step's report once it is solved, and LessonScreen grades it, pops and moves on.
 */

/** The opponent's reply waits this long after a right move. */
const val REPLY_MS = 400L

/** A puzzle step: [Game.ChessPuzzle.count] puzzles solved with at most one wrong move each passes it. */
@Composable
fun ChessPuzzleStage(game: Game.ChessPuzzle, onEnded: (Report) -> Unit) {
    val context = LocalContext.current
    val cheers = LocalCheers.current
    val scope = rememberCoroutineScope()
    val all = remember { Puzzles.all { context.assets.open(Puzzles.ASSET).bufferedReader().use { it.readText() } } }
    // A new picker per step (each try is a new stage); one that runs dry (a long string of failed puzzles) starts over.
    val picker = remember(game) { arrayOf(PuzzlePicker(all, game.theme, game.rating, seed = System.nanoTime())) }
    fun start(): PuzzleLine? = (picker[0].next() ?: PuzzlePicker(all, game.theme, game.rating, System.nanoTime()).also { picker[0] = it }.next())
        ?.let { PuzzleLine(it) }?.also { l ->
        Log.d(TAG, "chess: puzzle ${l.puzzle.id} (${l.puzzle.rating}) ${game.theme}, you play ${l.player.name.lowercase()}, line ${l.puzzle.moves.joinToString(" ")}")
    }
    var line by remember { mutableStateOf(start()) }
    var version by remember { mutableIntStateOf(0) }       // the chesslib board is mutable: a bump redraws it
    var picked by remember { mutableStateOf<Square?>(null) }
    var slide by remember { mutableStateOf<BoardSlide?>(null) }
    var wrongAt by remember { mutableStateOf<Square?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var solved by remember { mutableIntStateOf(0) }
    var wrongTotal by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val l = line ?: return
    LaunchedEffect(wrongAt) { if (wrongAt != null) { delay(600); wrongAt = null } }

    fun slideOf(from: Square, to: Square, back: Boolean, piece: Piece) { slide = BoardSlide(piece, from, to, back, (slide?.seq ?: 0) + 1) }
    fun next() {
        if (solved >= game.count) {
            Log.d(TAG, "chess: step solved, $solved puzzles, $wrongTotal wrong moves")
            onEnded(Report(missed = emptyList(), retries = wrongTotal, wrongKeys = wrongTotal, recap = null, groups = solved, rounds = game.count))
            return
        }
        line = start(); picked = null; note = null; version++
    }
    fun tap(sq: Square) {
        // The line as it is now (read from the state, never a capture: the Compose compiler may keep an old copy of this function).
        val l = line ?: return
        if (busy || !l.playerToMove) return
        val piece = l.board.getPiece(sq)
        val from = picked
        if (piece != Piece.NONE && piece.pieceSide == l.player) { picked = if (from == sq) null else sq; return }
        if (from == null) return
        val legal = l.board.legalMoves().any { it.from == from && it.to == sq }
        if (!legal) { picked = null; return }
        val uci = l.uciFor(from, sq)
        val moving = l.board.getPiece(from)
        val round = solved
        when (l.play(uci)) {
            InputResult.CORRECT, InputResult.GROUP_DONE -> {
                picked = null; version++
                slideOf(from, sq, back = false, moving)
                cheers?.right(round, null, CheerSituation())
                if (l.solved) {
                    val clean = l.wrong <= 1
                    if (clean) solved++
                    Log.d(TAG, "chess: right $uci, puzzle ${l.puzzle.id} solved (${l.wrong} wrong), $solved of ${game.count}")
                    note = if (clean) "Solved." else "Solved, but that one does not count. Another."
                    busy = true
                    scope.launch { delay(1100); busy = false; next() }
                } else {
                    Log.d(TAG, "chess: right $uci, the reply in $REPLY_MS ms")
                    note = "Yes."
                    busy = true
                    scope.launch {
                        delay(REPLY_MS)
                        l.reply()?.let { m -> version++; slideOf(m.from, m.to, back = false, l.board.getPiece(m.to)) }
                        busy = false
                    }
                }
            }
            InputResult.WRONG -> {
                wrongTotal++
                picked = null; wrongAt = sq
                slideOf(from, sq, back = true, moving)
                cheers?.wrong(round)
                Log.d(TAG, "chess: wrong $uci (wants ${l.expected}), ${l.wrong} on puzzle ${l.puzzle.id}")
                if (l.wrong >= 2) {
                    // A second wrong move: the puzzle cannot count. Show the move and go on to another.
                    note = "It was ${l.expected?.let { said(l, it) }}. Here is another."
                    busy = true
                    scope.launch { delay(1600); busy = false; next() }
                } else note = "Not that one. Try again."
            }
            else -> picked = null
        }
    }

    // The board's taps always reach this composition's tap (its line and state), never one the board kept from an earlier puzzle.
    val tapNow by androidx.compose.runtime.rememberUpdatedState<(Square) -> Unit>(::tap)
    BoardStage("Puzzle ${minOf(solved + 1, game.count)} of ${game.count}. You play ${if (l.player == Side.WHITE) "white" else "black"}.", note) { side ->
        val dots = picked?.let { p -> l.board.legalMoves().filter { it.from == p }.map { it.to }.toSet() } ?: emptySet()
        ChessBoard({ l.board.getPiece(it) }, BoardLook(version, flipped = l.player == Side.BLACK, picked = picked, dots = dots,
            last = l.last.let { it.from to it.to }, wrongAt = wrongAt, slide = slide, check = checkedKing(l.board)), { tapNow(it) }, Modifier.width(side))
    }
}

/** A reach step: the piece alone on its square; every square it can move to found once passes it. */
@Composable
fun ChessReachStage(game: Game.ChessReach, onEnded: (Report) -> Unit) {
    val cheers = LocalCheers.current
    val scope = rememberCoroutineScope()
    val reach = remember(game) { Reach(game.piece, game.from) }
    var version by remember { mutableIntStateOf(0) }
    var slide by remember { mutableStateOf<BoardSlide?>(null) }
    var wrongAt by remember { mutableStateOf<Square?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var ended by remember { mutableStateOf(false) }
    LaunchedEffect(wrongAt) { if (wrongAt != null) { delay(600); wrongAt = null } }
    LaunchedEffect(reach) { Log.d(TAG, "chess: reach ${game.piece} from ${game.from}, ${reach.targets.size} squares: ${reach.targets.map(::squareName).sorted().joinToString(" ")}") }
    val piece = reach.board.getPiece(reach.square)

    fun tap(sq: Square) {
        if (ended || sq == reach.square) return
        val round = reach.visited.size
        when (reach.visit(sq)) {
            InputResult.CORRECT, InputResult.GROUP_DONE -> {
                version++
                slide = BoardSlide(piece, reach.square, sq, back = true, (slide?.seq ?: 0) + 1)
                cheers?.right(round, null, CheerSituation())
                Log.d(TAG, "chess: right ${squareName(sq)}, ${reach.visited.size} of ${reach.targets.size}")
                // 2.22.1 (QA-2.21 C-06): the count is the line over the board; the note under it only clears a "cannot go there".
                note = null
                if (reach.done) {
                    ended = true
                    scope.launch {
                        delay(800)
                        Log.d(TAG, "chess: step solved, reach ${reach.targets.size} squares, ${reach.wrong} wrong")
                        onEnded(Report(missed = emptyList(), retries = reach.wrong, wrongKeys = reach.wrong, recap = null,
                            groups = reach.targets.size, rounds = reach.targets.size))
                    }
                }
            }
            InputResult.WRONG -> {
                wrongAt = sq
                cheers?.wrong(round)
                Log.d(TAG, "chess: wrong ${squareName(sq)}, ${reach.wrong} wrong")
                note = "It cannot go there." + if (reach.wrong >= 2) " The dots show where it can." else ""
            }
            else -> note = "Found that one already."
        }
    }

    val tapNow by androidx.compose.runtime.rememberUpdatedState<(Square) -> Unit>(::tap)
    BoardStage("Found ${reach.visited.size} of ${reach.targets.size}.", note) { side ->
        // ponytail: no dots until the second wrong square; a hint ladder if lessons need one.
        val dots = if (reach.wrong >= 2) reach.targets - reach.visited else emptySet()
        ChessBoard({ reach.board.getPiece(it) }, BoardLook(version, picked = reach.square, dots = dots, marks = reach.visited.toSet(),
            wrongAt = wrongAt, slide = slide), { tapNow(it) }, Modifier.width(side))
    }
}

/** A move as words: "the knight to f7". */
private fun said(l: PuzzleLine, uci: String): String =
    "the " + l.board.getPiece(Square.valueOf(uci.take(2).uppercase())).pieceType.name.lowercase() + " to " + uci.substring(2, 4)

/** The board as large as the space allows, square. */
@Composable
private fun BoardBox(modifier: Modifier, content: @Composable (side: androidx.compose.ui.unit.Dp) -> Unit) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) { content(minOf(maxWidth, maxHeight)) }
}

/**
 * 2.22.1 (QA-2.21 C-02): a stage (or the lesson's step area) [width] wide and [height] tall puts the words beside the board, not
 * over and under it: a phone in landscape, where the lesson's header leaves about 210 dp and the stacked board got 38.
 */
fun wordsBeside(width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp): Boolean = width > height * 1.5f

/**
 * A chess step's stage: [title] over the board and [note] under it; on a wide, short stage ([wordsBeside]) both to the right
 * of a board as tall as the stage. The board keeps its place in the tree either way, so turning the phone does not replay it.
 */
@Composable
private fun BoardStage(title: String, note: String?, board: @Composable (side: androidx.compose.ui.unit.Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(10.dp)) {
        val beside = wordsBeside(maxWidth, maxHeight)
        val tall = maxHeight
        val over: @Composable (String) -> Unit = { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface) }
        val under: @Composable (String?) -> Unit = { Text(it ?: " ", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface) }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(if (beside) Modifier.width(tall).fillMaxHeight() else Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!beside) over(title)
                BoardBox(Modifier.weight(1f)) { board(it) }
                if (!beside) under(note)
            }
            if (beside) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { over(title); under(note) }
        }
    }
}
