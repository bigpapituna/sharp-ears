package com.bigpapituna.sharpears.ui.chess

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

/*
 * The chess board (packs 2.20.0): tap a piece, then a square. Legal targets are dotted, the last move tinted, the board turned
 * round when the player is black. Each square is its own node ("e4, white knight"), so TalkBack and uiautomator find it.
 * ponytail: glyphs; a piece set when Roy picks one (docs/ART-REQUESTS.md). ponytail: tap-tap moves; drag later.
 */

private val LIGHT = Color(0xFFF0D9B5)
private val DARK = Color(0xFFB58863)
private val LAST = Color(0x66CDD26A)
private val PICKED = Color(0x8014551E)
private val DOT = Color(0x6614551E)
private val WRONG = Color(0x88D9453B)
private val VISITED = Color(0xFF3E8E41)
private val TINT = Color(0x7A2E86DE)
private val ARROW = Color(0xCCE8833A)

/** A piece moving on the board: forward ([back] false, the board already shows it on [to]) or there and back again (a wrong move). */
@Immutable
data class BoardSlide(val piece: Piece, val from: Square, val to: Square, val back: Boolean, val seq: Int)

/** What the board shows besides the pieces. [marks]: squares already found (a reach step), [wrongAt]: a square flashed red. */
@Immutable
data class BoardLook(
    /** Bumped by the caller after each change to the (mutable) chesslib board, so the board redraws. */
    val version: Int = 0,
    val flipped: Boolean = false,
    val picked: Square? = null,
    val dots: Set<Square> = emptySet(),
    val last: Pair<Square, Square>? = null,
    val marks: Set<Square> = emptySet(),
    val wrongAt: Square? = null,
    val slide: BoardSlide? = null,
    /** packs-visuals: squares tinted by a lesson's picture, and arrows (from, to) drawn over the board. */
    val tints: Set<Square> = emptySet(),
    val arrows: List<Pair<Square, Square>> = emptyList(),
)

/** The square in [row] (0 at the top) and [col] (0 at the left) as the player sees the board. */
fun squareAt(row: Int, col: Int, flipped: Boolean): Square =
    Square.squareAt(if (flipped) row * 8 + (7 - col) else (7 - row) * 8 + col)

private fun rowCol(sq: Square, flipped: Boolean): Pair<Int, Int> {
    val rank = sq.rank.ordinal
    val file = sq.file.ordinal
    return if (flipped) rank to 7 - file else 7 - rank to file
}

/** A piece as a text glyph: the solid shapes for both sides, tinted, with text presentation (never the emoji pawn). */
fun glyph(p: Piece): String = when (p.pieceType) {
    PieceType.KING -> "♚"; PieceType.QUEEN -> "♛"; PieceType.ROOK -> "♜"
    PieceType.BISHOP -> "♝"; PieceType.KNIGHT -> "♞"; PieceType.PAWN -> "♟"
    else -> ""
}.let { if (it.isEmpty()) it else it + "︎" }

fun pieceName(p: Piece): String = if (p == Piece.NONE) "" else
    (if (p.pieceSide == Side.WHITE) "white " else "black ") + p.pieceType.name.lowercase()

fun squareName(sq: Square): String = sq.value().lowercase()

@Composable
private fun PieceGlyph(p: Piece, cell: Dp, modifier: Modifier = Modifier) {
    val size = with(LocalDensity.current) { (cell * 0.82f).toSp() }
    val white = p.pieceSide == Side.WHITE
    Text(glyph(p), modifier.clearAndSetSemantics {}, style = TextStyle(fontSize = size, lineHeight = size,
        color = if (white) Color.White else Color(0xFF1B1B1B),
        shadow = Shadow(if (white) Color(0xFF222222) else Color(0x99FFFFFF), Offset(0f, 0f), blurRadius = 5f)))
}

/**
 * The board. [pieceAt] reads the position (a chesslib Board's getPiece); [onTap] gets every square tapped. The caller keeps the
 * selection and decides what a tap means. A null [onTap] is a picture (a lesson's scene): no square takes a tap.
 */
@Composable
fun ChessBoard(pieceAt: (Square) -> Piece, look: BoardLook, onTap: ((Square) -> Unit)?, modifier: Modifier = Modifier) {
    val slide = look.slide
    val t = remember { Animatable(1f) }
    LaunchedEffect(slide?.seq) {
        if (slide == null) return@LaunchedEffect
        t.snapTo(0f)
        t.animateTo(1f, tween(if (slide.back) 520 else 220))
    }
    val sliding = slide != null && t.value < 1f
    val hidden = if (!sliding) null else if (slide!!.back) slide.from else slide.to
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val cell = maxWidth / 8
        Column {
            for (row in 0..7) Row {
                for (col in 0..7) {
                    val sq = squareAt(row, col, look.flipped)
                    val piece = pieceAt(sq)
                    val light = (sq.rank.ordinal + sq.file.ordinal) % 2 == 1
                    val dot = sq in look.dots
                    val desc = squareName(sq) + (if (piece != Piece.NONE) ", " + pieceName(piece) else "") +
                        (if (dot) ", can move here" else "") + (if (sq in look.marks) ", found" else "")
                    val square = Modifier.size(cell).background(if (light) LIGHT else DARK)
                    Box(if (onTap == null) square else square.semantics { contentDescription = desc; role = Role.Button }.clickable { onTap(sq) },
                        contentAlignment = Alignment.Center) {
                        val last = look.last
                        if (last != null && (sq == last.first || sq == last.second)) Box(Modifier.fillMaxSize().background(LAST))
                        if (sq == look.picked) Box(Modifier.fillMaxSize().background(PICKED))
                        if (sq == look.wrongAt) Box(Modifier.fillMaxSize().background(WRONG))
                        if (sq in look.tints) Box(Modifier.fillMaxSize().background(TINT))
                        // The coordinates: ranks down the left edge, files along the bottom, in the other square colour.
                        val ink = if (light) DARK else LIGHT
                        if (col == 0) Text(sq.rank.notation, Modifier.align(Alignment.TopStart).padding(start = 2.dp).clearAndSetSemantics {},
                            style = TextStyle(fontSize = 10.sp, color = ink, fontWeight = FontWeight.Bold))
                        if (row == 7) Text(sq.file.notation.lowercase(), Modifier.align(Alignment.BottomEnd).padding(end = 3.dp).clearAndSetSemantics {},
                            style = TextStyle(fontSize = 10.sp, color = ink, fontWeight = FontWeight.Bold))
                        if (sq in look.marks) Canvas(Modifier.fillMaxSize(0.62f)) {
                            drawCircle(VISITED)
                            val w = size.width
                            drawLine(Color.White, Offset(w * 0.28f, w * 0.52f), Offset(w * 0.44f, w * 0.68f), strokeWidth = w * 0.1f)
                            drawLine(Color.White, Offset(w * 0.44f, w * 0.68f), Offset(w * 0.74f, w * 0.34f), strokeWidth = w * 0.1f)
                        }
                        if (piece != Piece.NONE && sq != hidden) PieceGlyph(piece, cell)
                        if (dot) Canvas(Modifier.fillMaxSize()) {
                            if (piece == Piece.NONE) drawCircle(DOT, radius = size.minDimension * 0.16f)
                            else drawCircle(DOT, radius = size.minDimension * 0.44f, style = Stroke(size.minDimension * 0.08f))
                        }
                    }
                }
            }
        }
        if (look.arrows.isNotEmpty()) {
            // Arrows grow from their square when they appear.
            val grow = remember { Animatable(0f) }
            LaunchedEffect(look.arrows) { grow.snapTo(0f); grow.animateTo(1f, tween(450)) }
            Canvas(Modifier.fillMaxSize()) {
                val c = size.width / 8
                fun centre(sq: Square) = rowCol(sq, look.flipped).let { (r, col) -> Offset((col + 0.5f) * c, (r + 0.5f) * c) }
                for ((from, to) in look.arrows) {
                    val a = centre(from)
                    val b0 = centre(to)
                    val b = a + (b0 - a) * grow.value
                    val d = b0 - a
                    val len = d.getDistance().takeIf { it > 0f } ?: continue
                    val u = d / len
                    val head = c * 0.34f
                    val shaft = b - u * head * 0.8f
                    drawLine(ARROW, a, shaft, strokeWidth = c * 0.16f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    val n = Offset(-u.y, u.x)
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(b.x, b.y)
                        lineTo(b.x - u.x * head + n.x * head * 0.6f, b.y - u.y * head + n.y * head * 0.6f)
                        lineTo(b.x - u.x * head - n.x * head * 0.6f, b.y - u.y * head - n.y * head * 0.6f)
                        close()
                    }
                    drawPath(path, ARROW)
                }
            }
        }
        if (sliding) {
            val (r0, c0) = rowCol(slide!!.from, look.flipped)
            val (r1, c1) = rowCol(slide.to, look.flipped)
            val p = t.value
            val k = if (slide.back) (if (p < 0.5f) p * 2 else 2 - p * 2) else p
            Box(Modifier.offset(cell * (c0 + (c1 - c0) * k), cell * (r0 + (r1 - r0) * k)).size(cell), contentAlignment = Alignment.Center) {
                PieceGlyph(slide.piece, cell)
            }
        }
    }
}
