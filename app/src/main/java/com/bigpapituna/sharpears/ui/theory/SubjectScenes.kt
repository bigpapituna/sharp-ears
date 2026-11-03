package com.bigpapituna.sharpears.ui.theory

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.engine.strings.FretGrid
import com.bigpapituna.sharpears.engine.theory.BoardVisual
import com.bigpapituna.sharpears.engine.theory.FretboardVisual
import com.bigpapituna.sharpears.engine.theory.PhotoVisual
import com.bigpapituna.sharpears.engine.theory.Strum
import com.bigpapituna.sharpears.engine.theory.progress
import com.bigpapituna.sharpears.ui.chess.BoardLook
import com.bigpapituna.sharpears.ui.chess.BoardSlide
import com.bigpapituna.sharpears.ui.chess.ChessBoard
import com.bigpapituna.sharpears.ui.strings.FretboardLane
import com.bigpapituna.sharpears.ui.strings.drawChordDiagram
import com.bigpapituna.sharpears.ui.strings.drawDot
import com.bigpapituna.sharpears.ui.strings.drawFretboard
import com.github.bhlangonijr.chesslib.Board

/*
 * packs-visuals: the new subjects' scenes, drawn inside SceneCanvas like every other visual (engine/theory SubjectVisuals.kt).
 * The fretboard and the chord diagram are ui/strings FretboardLane's own drawing; the board is ui/chess ChessBoard with taps off.
 */

// ---- Fretboard ---------------------------------------------------------------------------------------------------

/**
 * 2.22.1 (QA S-04): the columns beside the neck, in px, wide enough for their words at any font size: the string names' [gutter]
 * left of the nut ([nameW] the widest name), the strum arrow's column ([wordW] its "Down"/"Up"), and how far that word's
 * centre sits past the arrow's end ([wordGap], [wordH] its height). At font scale 2.0 the names sat on the wood and "Down" on
 * the board's corner and the arrow; at 1.0 they are the old 22, 40 and 12 dp.
 */
internal class SceneColumns(dp: Float, nameW: Float, strum: Boolean, wordW: Float, wordH: Float) {
    val gutter = maxOf(22 * dp, nameW + 8 * dp)
    val strumW = if (strum) maxOf(40 * dp, wordW + 6 * dp) else 0f
    val wordGap = maxOf(12 * dp, wordH / 2 + 4 * dp)
}

/** The neck with the frame's dots lighting in turn, the string names by the nut, the fret numbers under it, the chord diagram above. */
internal fun DrawScope.fretboardScene(v: FretboardVisual, t: Int, ink: StageInk) {
    val inst = v.instrument
    val pad = 12.dp.toPx()
    val word = ink.layout("Down", TextKind.LABEL, 12.sp).size
    val cols = SceneColumns(1.dp.toPx(), (0 until inst.strings).maxOf { textWidth(ink, inst.stringName(it), TextKind.LABEL, 13.sp) },
        v.frames.any { it.strum != Strum.NONE }, word.width.toFloat(), word.height.toFloat())
    val gutter = cols.gutter
    val strumW = cols.strumW
    val hasChord = v.frames.any { it.chord != null }
    val boardW = size.width - 2 * pad - gutter - strumW
    val boardH = minOf(inst.strings * 28.dp.toPx(), size.height * if (hasChord) 0.48f else 0.6f)
    val numbersH = 18.dp.toPx()
    val boardTop = if (hasChord) size.height - pad - numbersH - boardH else (size.height - boardH - numbersH + 36.dp.toPx()) / 2
    val boardLeft = pad + gutter
    val grid = FretGrid(inst, v.frets, boardW, boardH)
    val cur = v.current(t)
    val frame = v.frames.getOrNull(cur)
    val at = if (cur >= 0) v.frameAt(cur) else 0
    val on = if (cur < 0) 0f else smooth(progress(t, at, 160))

    // The label of the frame showing.
    if (frame?.label != null) {
        // A long label ("Middle: 4th string, 2nd fret") shrinks to fit a narrow phone.
        val room = size.width - 2 * pad
        val wide = textWidth(ink, frame.label, TextKind.TITLE, 22.sp)
        text(ink, frame.label, Offset(size.width / 2, pad + 14.dp.toPx()), TextKind.TITLE, if (wide > room) (22f * room / wide).sp else 22.sp, ink.ink,
            alpha = on, scale = 0.85f + 0.15f * backOut(progress(t, at, 380)))
    }

    // The chord: its name and its diagram, between the label and the neck.
    val shape = frame?.chord?.let(v::shape)
    if (shape != null) {
        // A song sheet's proportions: about as tall as wide and a half, centred in the room above the neck.
        val room = boardTop - pad - 34.dp.toPx() - 10.dp.toPx()
        val w = minOf(room / 1.5f, (22 * (inst.strings - 1) + 18).dp.toPx())
        val h = minOf(room, w * 1.5f)
        val top = pad + 34.dp.toPx() + (room - h) / 2
        val nameW = textWidth(ink, shape.name, TextKind.TITLE, 30.sp)
        val left = (size.width - w - nameW - 16.dp.toPx()) / 2
        text(ink, shape.name, Offset(left + nameW / 2, top + h / 2), TextKind.TITLE, 30.sp, ink.accent, alpha = on)
        val dx = left + nameW + 16.dp.toPx()
        drawRoundRect(ink.paper, Offset(dx - 4.dp.toPx(), top - 4.dp.toPx()), Size(w + 8.dp.toPx(), h + 8.dp.toPx()), CornerRadius(10.dp.toPx()), alpha = on)
        inset(dx, top, size.width - dx - w, size.height - top - h) {
            val mark = 11.dp.toPx()
            drawChordDiagram(inst, shape, mark, ink.ink.copy(alpha = on), ink.dim.copy(alpha = on)) { m, o -> text(ink, m, o, TextKind.LABEL, pxSp(mark), ink.dim, alpha = on, centred = false) }
        }
    }

    // The strings' names by the nut, lit with their string when it sounds.
    val lit = if (cur >= 0) v.dots(cur) else emptyList()
    for (s in 0 until inst.strings) {
        val sounding = lit.any { it.first == s }
        text(ink, inst.stringName(s), Offset(pad + gutter / 2, boardTop + grid.y(s)), TextKind.LABEL, 13.sp,
            if (sounding) FretboardLane.stringColour(s) else ink.dim, alpha = if (sounding) 0.5f + 0.5f * on else 0.8f)
    }
    // Fret numbers under their columns ("0" is the open strings).
    for (f in v.frets) text(ink, if (f == 0) "open" else "$f", Offset(boardLeft + grid.x(f), boardTop + boardH + numbersH / 2 + 2.dp.toPx()),
        TextKind.NUMBER, if (f == 0) 10.sp else 12.sp, ink.dim)

    translate(boardLeft, boardTop) {
        val r = drawFretboard(grid)
        // A strum sweeps the strings in the order they sound; a plucked string shivers as it sounds.
        if (frame != null) {
            val order = lit.sortedBy { it.first }.let { if (frame.strum == Strum.UP) it.reversed() else it }
            val gap = if (frame.strum == Strum.NONE) 0 else 35
            order.forEachIndexed { k, (s, _) ->
                val f = flash(t, at + k * gap, 600)
                if (f > 0f) drawLine(FretboardLane.stringColour(s).copy(alpha = 0.7f * f), Offset(0f, grid.y(s)), Offset(grid.width, grid.y(s)), strokeWidth = (2f + 4f * f).dp.toPx())
            }
        }
        // The previous frame's dots fade as the new ones come in.
        if (cur > 0) {
            val fade = 1f - smooth(progress(t, at, 260))
            if (fade > 0f) for ((s, f) in v.dots(cur - 1)) drawDot(grid, s, f, r, FretboardLane.stringColour(s).copy(alpha = 0.9f * fade), ring = false)
        }
        for ((s, f) in lit) {
            val c = FretboardLane.stringColour(s)
            if (f == 0) {
                // An open string: a ring in the open column, nothing pressed.
                drawCircle(c.copy(alpha = on), r * (0.7f + 0.3f * on), Offset(grid.x(0), grid.y(s)), style = Stroke(3.dp.toPx()))
            } else drawDot(grid, s, f, r * (0.6f + 0.4f * backOut(progress(t, at, 300))), c.copy(alpha = on), ring = true)
            val p = flash(t, at, 500)
            if (p > 0f) drawCircle(Color.White.copy(alpha = 0.7f * p), r * (1.2f + 1.3f * (1 - p)), Offset(grid.x(f), grid.y(s)), style = Stroke(2.dp.toPx()))
        }
    }

    // The strum arrow beside the neck: down toward the floor, up back again (the hand's motion), drawn as it moves.
    if (frame != null && frame.strum != Strum.NONE) {
        val x = size.width - pad - strumW / 2
        val down = frame.strum == Strum.DOWN
        val y0 = boardTop + 6.dp.toPx()
        val y1 = boardTop + boardH - 6.dp.toPx()
        val from = if (down) y0 else y1
        val to = if (down) y1 else y0
        val g = outCubic(progress(t, at, 320))
        val tip = from + (to - from) * g
        val col = ink.accent
        drawLine(col, Offset(x, from), Offset(x, tip), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
        val dir = if (down) 1f else -1f
        val head = 11.dp.toPx()
        drawPath(Path().apply {
            moveTo(x, tip + dir * head * 0.6f); lineTo(x - head * 0.8f, tip - dir * head * 0.6f); lineTo(x + head * 0.8f, tip - dir * head * 0.6f); close()
        }, col)
        text(ink, if (down) "Down" else "Up", Offset(x, if (down) y0 - cols.wordGap else y1 + cols.wordGap), TextKind.LABEL, 12.sp, col)
    }
}

// ---- Chess board -------------------------------------------------------------------------------------------------

/** The example played out on ChessBoard (taps off): each step's move slides, its arrows grow, its squares tint. */
@Composable
internal fun BoardScene(v: BoardVisual, time: () -> Int, modifier: Modifier, description: String) {
    val boards = remember(v) { v.positions().map { f -> Board().apply { loadFromFen(f) } } }
    val step by remember(v) { derivedStateOf { v.current(time()) } }
    val board = boards[step + 1]
    val st = v.steps.getOrNull(step)
    val slide = st?.move?.let { m ->
        val (a, b) = BoardVisual.arrow(m)
        BoardSlide(board.getPiece(b), a, b, back = false, seq = step)
    }
    val look = BoardLook(version = step + 1, flipped = v.flip, last = slide?.let { it.from to it.to }, slide = slide,
        tints = st?.highlights.orEmpty().map(BoardVisual::square).toSet(), arrows = st?.arrows.orEmpty().map(BoardVisual::arrow),
        check = com.bigpapituna.sharpears.ui.chess.checkedKing(board))
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.semantics { if (description.isNotEmpty()) contentDescription = description },
        contentAlignment = Alignment.Center) {
        // Square, as big as the stage's shorter side allows (a wide stage cut off ranks 1 and 8).
        ChessBoard({ board.getPiece(it) }, look, onTap = null, modifier = Modifier.size(minOf(maxWidth, maxHeight)))
    }
}

// ---- Photo -------------------------------------------------------------------------------------------------------

/** The technique photos (Roy's set, res/drawable-nodpi) by the names the course uses. */
private val TECHNIQUES = mapOf(
    "technique_claw_grip" to R.drawable.technique_claw_grip, "technique_dice" to R.drawable.technique_dice,
    "technique_julienne" to R.drawable.technique_julienne, "technique_mince" to R.drawable.technique_mince,
    "technique_chiffonade" to R.drawable.technique_chiffonade, "technique_pan_hot" to R.drawable.technique_pan_hot,
    "technique_fond" to R.drawable.technique_fond, "technique_sear_crust" to R.drawable.technique_sear_crust,
    "technique_simmer_boil" to R.drawable.technique_simmer_boil, "technique_emulsion" to R.drawable.technique_emulsion,
    "technique_rice_ratio" to R.drawable.technique_rice_ratio, "technique_resting" to R.drawable.technique_resting,
)

/** The drawable for each of [v]'s photos: the technique's, else the recipe's own picture; none when neither exists. */
internal fun photoIds(v: PhotoVisual): List<Int> {
    val fallback = com.bigpapituna.sharpears.ui.cooking.recipeArt(v.recipe)
    return v.photos.ifEmpty { listOf("") }.mapNotNull { TECHNIQUES[it] ?: fallback }
}

@Composable
internal fun rememberPhotos(v: PhotoVisual): List<ImageBitmap> = photoIds(v).map { ImageBitmap.imageResource(it) }

/** Each photo in turn, cropped to fill the stage, zooming slowly in (or out) and drifting across; a cross-fade between them. */
internal fun DrawScope.photoScene(v: PhotoVisual, photos: List<ImageBitmap>, t: Int) {
    if (photos.isEmpty()) return
    val round = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, CornerRadius(14.dp.toPx()))) }
    clipPath(round) {
        val i = (t / v.eachMs).coerceIn(0, photos.lastIndex)
        if (i > 0) kenBurns(photos[i - 1], i - 1, 1f, 1f)
        kenBurns(photos[i], i, ((t - i * v.eachMs).toFloat() / v.eachMs).coerceIn(0f, 1f), if (i == 0) 1f else smooth(progress(t, i * v.eachMs, 500)))
    }
}

internal fun DrawScope.kenBurns(img: ImageBitmap, index: Int, p: Float, alpha: Float) {
    val iw = img.width.toFloat(); val ih = img.height.toFloat()
    val cover = maxOf(size.width / iw, size.height / ih)
    val zoomIn = index % 2 == 0
    val zoom = 1f + 0.12f * if (zoomIn) p else 1 - p
    val cw = size.width / cover / zoom; val ch = size.height / cover / zoom
    // Drift from one side of the slack to the other (left to right, then back on the next photo).
    val drift = if (index % 2 == 0) p else 1 - p
    val sx = (iw - cw) * (0.2f + 0.6f * drift)
    val sy = (ih - ch) * 0.5f
    drawImage(img, IntOffset(sx.toInt(), sy.toInt()), IntSize(cw.toInt(), ch.toInt()), IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()), alpha = alpha)
}
