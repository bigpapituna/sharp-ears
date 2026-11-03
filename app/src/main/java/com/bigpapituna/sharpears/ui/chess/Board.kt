package com.bigpapituna.sharpears.ui.chess

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.ui.Geist
import com.bigpapituna.sharpears.ui.PupGold
import com.bigpapituna.sharpears.ui.reducedMotion
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square

/*
 * The chess board (packs 2.20.0, restyled 2.20.2): tap a piece, then a square. Legal targets are dotted, the last move washed
 * with amber, the king in check glowing red, the board turned round when the player is black. Each square is its own node
 * ("e4, white knight"), so TalkBack and uiautomator find it. The pieces are vector drawables (res/drawable/chess_w_k ... chess_b_p,
 * Colin M.L. Burnett's set, 3-clause BSD, see the Licences screen); the board is cream and walnut in a dark wood frame, the
 * colours of the chess photo. A piece slides to its square in 180 ms unless the system's animations are off.
 * ponytail: tap-tap moves; drag later.
 */

/** The board's colours, in one place so a test can hold the contrast between them. */
internal object BoardColors {
    val LIGHT = Color(0xFFEDDFC4)           // cream
    val DARK = Color(0xFF8B5D4F)            // walnut with a little plum
    val INK_ON_LIGHT = Color(0xFF6E4539)    // coordinates
    val INK_ON_DARK = Color(0xFFF3E6CC)
    val BLACK_FILL = Color(0xFF1E1614)      // the black pieces' body (chess_b_*.xml)
    val FRAME_HI = Color(0xFF6A4636)
    val FRAME_LO = Color(0xFF38221B)
    val GROOVE = Color(0xCC1F120D)
    val LAST = PupGold.copy(alpha = 0.42f)
    val PICKED = PupGold.copy(alpha = 0.72f)
    val CHECK = Color(0xFFE5484D)
    val WRONG = Color(0x99D9453B)
    val VISITED = Color(0xFF58A36A)
    val TINT = Color(0xFF3FA7A0)
    val ARROW = Color(0xFFEFA02E)
    val DOT_ON_LIGHT = Color(0x522A1510)
    val DOT_ON_DARK = Color(0x70F6E7C8)
}

private val EASE_OUT = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** A piece's slide to its square. */
const val SLIDE_MS = 180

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
    /** The square of a king in check (see [checkedKing]), glowing red. */
    val check: Square? = null,
)

/** The square in [row] (0 at the top) and [col] (0 at the left) as the player sees the board. */
fun squareAt(row: Int, col: Int, flipped: Boolean): Square =
    Square.squareAt(if (flipped) row * 8 + (7 - col) else (7 - row) * 8 + col)

private fun rowCol(sq: Square, flipped: Boolean): Pair<Int, Int> {
    val rank = sq.rank.ordinal
    val file = sq.file.ordinal
    return if (flipped) rank to 7 - file else 7 - rank to file
}

/** The king of the side to move when it is attacked, else null (also null with no king: a lesson's lone-piece picture,
 *  where chesslib's isKingAttacked would index Square.NONE and throw). */
fun checkedKing(board: Board): Square? =
    board.getKingSquare(board.sideToMove).takeIf { it != Square.NONE && board.isKingAttacked }

/** A piece's vector drawing (res/drawable/chess_w_k.xml and its eleven siblings). */
@DrawableRes
fun pieceRes(p: Piece): Int {
    val white = p.pieceSide == Side.WHITE
    return when (p.pieceType) {
        PieceType.KING -> if (white) R.drawable.chess_w_k else R.drawable.chess_b_k
        PieceType.QUEEN -> if (white) R.drawable.chess_w_q else R.drawable.chess_b_q
        PieceType.ROOK -> if (white) R.drawable.chess_w_r else R.drawable.chess_b_r
        PieceType.BISHOP -> if (white) R.drawable.chess_w_b else R.drawable.chess_b_b
        PieceType.KNIGHT -> if (white) R.drawable.chess_w_n else R.drawable.chess_b_n
        PieceType.PAWN -> if (white) R.drawable.chess_w_p else R.drawable.chess_b_p
        else -> throw IllegalArgumentException("no drawing for $p")
    }
}

fun pieceName(p: Piece): String = if (p == Piece.NONE) "" else
    (if (p.pieceSide == Side.WHITE) "white " else "black ") + p.pieceType.name.lowercase()

fun squareName(sq: Square): String = sq.value().lowercase()

/** A piece with a soft shadow: a blurred silhouette a little below it (Android 12 and up blur; older phones get it hard) and a contact ellipse. */
@Composable
private fun PieceImage(p: Piece, cell: Dp, modifier: Modifier = Modifier) {
    val painter = painterResource(pieceRes(p))
    val art = cell * 0.94f
    Box(modifier.size(cell).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            drawOval(Brush.radialGradient(listOf(Color(0x66000000), Color.Transparent), center = Offset(w * 0.5f, w * 0.88f), radius = w * 0.34f),
                topLeft = Offset(w * 0.16f, w * 0.78f), size = Size(w * 0.68f, w * 0.20f))
        }
        Image(painter, null, Modifier.size(art).offset(y = cell * 0.03f).blur(cell * 0.025f, BlurredEdgeTreatment.Unbounded),
            colorFilter = ColorFilter.tint(Color(0x59000000)))
        Image(painter, null, Modifier.size(art))
    }
}

/**
 * The board. [pieceAt] reads the position (a chesslib Board's getPiece); [onTap] gets every square tapped. The caller keeps the
 * selection and decides what a tap means. A null [onTap] is a picture (a lesson's scene): no square takes a tap.
 */
@Composable
fun ChessBoard(pieceAt: (Square) -> Piece, look: BoardLook, onTap: ((Square) -> Unit)?, modifier: Modifier = Modifier) {
    val slide = look.slide
    val still = reducedMotion()
    val k = remember { Animatable(0f) }
    var started by remember { mutableIntStateOf(Int.MIN_VALUE) }
    var done by remember { mutableIntStateOf(Int.MIN_VALUE) }
    LaunchedEffect(slide?.seq, still) {
        if (slide == null) { started = Int.MIN_VALUE; done = Int.MIN_VALUE; return@LaunchedEffect }
        if (still) { done = slide.seq; return@LaunchedEffect }
        k.snapTo(0f); started = slide.seq
        if (slide.back) { k.animateTo(1f, tween(110, easing = EASE_OUT)); k.animateTo(0f, tween(SLIDE_MS, easing = EASE_OUT)) }
        else k.animateTo(1f, tween(SLIDE_MS, easing = EASE_OUT))
        done = slide.seq
    }
    val sliding = slide != null && !still && done != slide.seq
    val hidden = if (!sliding) null else if (slide!!.back) slide.from else slide.to
    val density = LocalDensity.current
    BoxWithConstraints(modifier.aspectRatio(1f)) {
        val side = constraints.maxWidth
        // Whole pixels everywhere, so the squares and the grid never drift apart.
        val cellPx = (side - 2 * maxOf(with(density) { 3.dp.roundToPx() }, (side * 0.022f).toInt())) / 8
        val frame = (side - 8 * cellPx) / 2
        val cell = with(density) { cellPx.toDp() }
        val fontSize = with(density) { (cellPx * 0.19f).coerceIn(8.dp.toPx(), 13.dp.toPx()).toSp() }
        Canvas(Modifier.fillMaxSize()) { drawBoard(frame.toFloat(), cellPx.toFloat()) }
        Column(Modifier.padding(with(density) { frame.toDp() })) {
            for (row in 0..7) Row {
                for (col in 0..7) {
                    val sq = squareAt(row, col, look.flipped)
                    val piece = pieceAt(sq)
                    val light = (sq.rank.ordinal + sq.file.ordinal) % 2 == 1
                    val dot = sq in look.dots
                    val desc = squareName(sq) + (if (piece != Piece.NONE) ", " + pieceName(piece) else "") +
                        (if (sq == look.check) ", in check" else "") +
                        (if (dot) ", can move here" else "") + (if (sq in look.marks) ", found" else "")
                    val square = Modifier.size(cell)
                    Box(if (onTap == null) square else square.semantics { contentDescription = desc; role = Role.Button }.clickable { onTap(sq) },
                        contentAlignment = Alignment.Center) {
                        val last = look.last
                        if (last != null && (sq == last.first || sq == last.second)) Box(Modifier.fillMaxSize().background(BoardColors.LAST))
                        if (sq == look.picked) Box(Modifier.fillMaxSize().background(BoardColors.PICKED))
                        if (sq == look.wrongAt) Box(Modifier.fillMaxSize().background(BoardColors.WRONG))
                        if (sq in look.tints) Canvas(Modifier.fillMaxSize()) {
                            drawRect(BoardColors.TINT.copy(alpha = 0.45f))
                            drawRect(BoardColors.TINT.copy(alpha = 0.9f), Offset(size.width * 0.04f, size.width * 0.04f),
                                Size(size.width * 0.92f, size.height * 0.92f), style = Stroke(size.width * 0.05f))
                        }
                        if (sq == look.check) Canvas(Modifier.fillMaxSize()) {
                            drawRect(Brush.radialGradient(listOf(BoardColors.CHECK.copy(alpha = 0.95f), BoardColors.CHECK.copy(alpha = 0.55f), Color.Transparent),
                                center = center, radius = size.width * 0.72f))
                        }
                        // The coordinates: ranks down the left edge, files along the bottom, in the other square's colour.
                        val ink = if (light) BoardColors.INK_ON_LIGHT else BoardColors.INK_ON_DARK
                        val label = TextStyle(fontFamily = Geist, fontSize = fontSize, lineHeight = fontSize, color = ink, fontWeight = FontWeight.SemiBold)
                        if (col == 0) Text(sq.rank.notation, Modifier.align(Alignment.TopStart).padding(start = cell * 0.06f, top = cell * 0.04f).clearAndSetSemantics {}, style = label)
                        if (row == 7) Text(sq.file.notation.lowercase(), Modifier.align(Alignment.BottomEnd).padding(end = cell * 0.07f, bottom = cell * 0.03f).clearAndSetSemantics {}, style = label)
                        if (sq in look.marks) Canvas(Modifier.fillMaxSize(0.62f)) {
                            drawCircle(BoardColors.VISITED)
                            val w = size.width
                            val ln = Stroke(w * 0.1f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            drawPath(Path().apply { moveTo(w * 0.28f, w * 0.52f); lineTo(w * 0.44f, w * 0.68f); lineTo(w * 0.74f, w * 0.34f) }, Color.White, style = ln)
                        }
                        if (piece != Piece.NONE && sq != hidden) PieceImage(piece, cell)
                        if (dot) Canvas(Modifier.fillMaxSize()) {
                            val c = if (light) BoardColors.DOT_ON_LIGHT else BoardColors.DOT_ON_DARK
                            if (piece == Piece.NONE) drawCircle(c, radius = size.minDimension * 0.17f)
                            else drawCircle(c, radius = size.minDimension * 0.44f, style = Stroke(size.minDimension * 0.085f))
                        }
                    }
                }
            }
        }
        if (look.arrows.isNotEmpty()) {
            // Arrows grow from their square when they appear (at once when animations are off).
            val grow = remember { Animatable(0f) }
            LaunchedEffect(look.arrows, still) { if (still) grow.snapTo(1f) else { grow.snapTo(0f); grow.animateTo(1f, tween(450, easing = EASE_OUT)) } }
            // One layer at 78%: an arrow's own parts do not show through each other.
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = 0.78f }) {
                val c = cellPx.toFloat()
                fun centre(sq: Square) = rowCol(sq, look.flipped).let { (r, col) -> Offset(frame + (col + 0.5f) * c, frame + (r + 0.5f) * c) }
                for ((from, to) in look.arrows) {
                    val a0 = centre(from)
                    val d0 = centre(to) - a0
                    val len = d0.getDistance().takeIf { it > 0f } ?: continue
                    val u = d0 / len
                    // From just outside the first piece to just short of the last, so neither is smothered.
                    val a = a0 + u * (c * 0.3f)
                    val end = centre(to) - u * (c * 0.16f)
                    val tip = a + (end - a) * grow.value
                    val head = c * 0.44f
                    if ((end - a).getDistance() < head || (tip - a).getDistance() < head) continue   // too short, or not grown enough to show a head yet
                    val half = c * 0.07f
                    val n = Offset(-u.y, u.x)
                    val base = tip - u * head
                    val path = Path().apply {
                        // From the tail, up one side of the shaft, out to the head's wing, to the tip, and back down the other side.
                        moveTo(a.x + n.x * half, a.y + n.y * half)
                        lineTo(base.x + n.x * half, base.y + n.y * half)
                        lineTo(base.x + n.x * head * 0.5f, base.y + n.y * head * 0.5f)
                        lineTo(tip.x, tip.y)
                        lineTo(base.x - n.x * head * 0.5f, base.y - n.y * head * 0.5f)
                        lineTo(base.x - n.x * half, base.y - n.y * half)
                        lineTo(a.x - n.x * half, a.y - n.y * half)
                        close()
                    }
                    drawPath(path, BoardColors.ARROW)
                    drawPath(path, BoardColors.ARROW, style = Stroke(c * 0.07f, join = StrokeJoin.Round))   // rounds the corners
                }
            }
        }
        if (sliding) {
            val (r0, c0) = rowCol(slide!!.from, look.flipped)
            val (r1, c1) = rowCol(slide.to, look.flipped)
            Box(Modifier.offset {
                val p = if (started == slide.seq) k.value else 0f
                IntOffset((frame + (c0 + (c1 - c0) * p) * cellPx).toInt(), (frame + (r0 + (r1 - r0) * p) * cellPx).toInt())
            }.size(cell), contentAlignment = Alignment.Center) {
                PieceImage(slide.piece, cell)
            }
        }
    }
}

/** The frame, the squares, the sheen of a lamp from the upper right and the shadow the frame casts inside the board. */
private fun DrawScope.drawBoard(frame: Float, cell: Float) {
    val s = size.width
    val grid = cell * 8
    drawRoundRect(Brush.linearGradient(listOf(BoardColors.FRAME_HI, BoardColors.FRAME_LO), Offset(0f, 0f), Offset(s, s)),
        cornerRadius = CornerRadius(frame * 1.3f))
    // The frame's top edge catches the light.
    drawRoundRect(Color(0x33FFE2B0), cornerRadius = CornerRadius(frame * 1.3f), style = Stroke(1f))
    drawRect(BoardColors.GROOVE, Offset(frame - 1f, frame - 1f), Size(grid + 2f, grid + 2f), style = Stroke(1.5f))
    for (r in 0..7) for (c in 0..7) {
        drawRect(if ((r + c) % 2 == 0) BoardColors.LIGHT else BoardColors.DARK, Offset(frame + c * cell, frame + r * cell), Size(cell, cell))
    }
    drawRect(Brush.linearGradient(listOf(Color(0x24FFF1D0), Color.Transparent, Color(0x30000000)), Offset(frame + grid, frame), Offset(frame, frame + grid)),
        Offset(frame, frame), Size(grid, grid))
    val t = cell * 0.2f
    val shade = Color(0x4D000000)
    drawRect(Brush.verticalGradient(listOf(shade, Color.Transparent), frame, frame + t), Offset(frame, frame), Size(grid, t))
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, shade), frame + grid - t, frame + grid), Offset(frame, frame + grid - t), Size(grid, t))
    drawRect(Brush.horizontalGradient(listOf(shade, Color.Transparent), frame, frame + t), Offset(frame, frame), Size(t, grid))
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, shade), frame + grid - t, frame + grid), Offset(frame + grid - t, frame), Size(t, grid))
}
