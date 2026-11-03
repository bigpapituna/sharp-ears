package com.bigpapituna.sharpears.ui.strings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigpapituna.sharpears.engine.LaneGeometry
import com.bigpapituna.sharpears.engine.Song
import com.bigpapituna.sharpears.engine.strings.FretGrid
import com.bigpapituna.sharpears.engine.strings.Instrument
import com.bigpapituna.sharpears.engine.strings.Placement
import com.bigpapituna.sharpears.engine.strings.Shape
import com.bigpapituna.sharpears.ui.Accent
import com.bigpapituna.sharpears.ui.Geist
import com.bigpapituna.sharpears.ui.HitLights
import com.bigpapituna.sharpears.ui.Ink
import com.bigpapituna.sharpears.ui.InkDim
import com.bigpapituna.sharpears.ui.Lane
import com.bigpapituna.sharpears.ui.LaneBackground
import com.bigpapituna.sharpears.ui.LaneNotes
import com.bigpapituna.sharpears.ui.LaneSurface
import com.bigpapituna.sharpears.ui.StageRaised
import com.bigpapituna.sharpears.ui.reducedMotion
import com.bigpapituna.sharpears.ui.skin.WrongFar
import com.bigpapituna.sharpears.ui.skin.WrongNear
import com.bigpapituna.sharpears.ui.skin.rememberFlashClock

/**
 * 2.20, the ukulele's and the guitar's lane (docs/PACKS-PLAN.md): the frets as columns, the strings as rows (tab order, the
 * last string on top), each note falling down its fret column onto its (string, fret) dot, a chord that is a shape falling
 * as one bar with its name, and the shape's diagram card in the top corner. A touch on a dot is that dot's note, graded as a
 * touched key. The player's Transport, mic and grading are as for the piano ([Lane]).
 * ponytail: flat colours and glyphs; Roy's fretboard art (docs/ART-REQUESTS.md) replaces the drawn wood when it comes.
 */
class FretboardLane(val inst: Instrument) : Lane {
    private var placed: Pair<Song, Placement>? = null
    private fun placement(song: Song): Placement = placed?.takeIf { it.first === song }?.second ?: Placement(inst, song).also { placed = song to it }

    /** The dots that sound [midi] around the playhead ([positionMs]): the nearest song note's placement, else its lowest fret. */
    private fun dotsFor(midi: Int, song: Song, positionMs: Double, place: Placement): List<Pair<Int, Int>> {
        val near = song.notes.filter { it.midi == midi && kotlin.math.abs(it.startMs - positionMs) < 1500 }
            .minByOrNull { kotlin.math.abs(it.startMs - positionMs) }
        return near?.let { place.dots[it] }?.takeIf { it.isNotEmpty() } ?: inst.positions(midi).take(1)
    }

    @Composable
    override fun Notes(notes: LaneNotes, modifier: Modifier) {
        val frame = notes
        val place = placement(frame.song)
        val measurer = rememberTextMeasurer(cacheSize = 0)
        val texts = remember(measurer) { HashMap<String, TextLayoutResult>() }
        val longest = remember(frame.song) { frame.song.notes.maxOfOrNull { it.durationMs } ?: 0L }
        Box(modifier) {
            Canvas(Modifier.fillMaxSize().clipToBounds()) {
                fun text(s: String, px: Float, color: Color) = texts.getOrPut("$s|$px|${color.value}") {
                    measurer.measure(s, TextStyle(color = color, fontSize = (px / density / fontScale).sp, fontFamily = Geist, fontWeight = FontWeight.SemiBold))
                }
                drawRect(Brush.verticalGradient(listOf(LaneBackground, LaneBottom)))
                val grid = FretGrid(inst, place.frets, size.width, size.height)
                val lane = LaneGeometry(size.height)
                for (f in place.frets) drawLine(Guide, Offset(grid.lineX(f), 0f), Offset(grid.lineX(f), size.height), strokeWidth = if (f == 0) 4f else 2f)
                val radius = CornerRadius(6.dp.toPx())
                val chordsDrawn = HashSet<Long>()
                for (n in lane.visible(frame.song, frame.positionMs, longest)) {
                    if (frame.hideBefore != null && n.startMs < frame.hideBefore) continue
                    val alpha = if (frame.dimmed(n)) 0.3f else 1f
                    val bottom = lane.bottomY(n, frame.positionMs)
                    val shape = place.shapes[n.startMs]
                    // A pluck is a moment, not a held key: the block shows when, at most a short bar however long it rings
                    // (a four-beat strum drawn at its length filled the lane).
                    val top = (lane.topY(n, frame.positionMs) + 3f).coerceIn(bottom - (if (shape != null) 48 else 64).dp.toPx(), bottom - 22.dp.toPx())
                    if (shape != null) {
                        if (!chordsDrawn.add(n.startMs)) continue
                        // A strum: one bar over the columns the shape's fingers and open strings use, with its name.
                        val fs = shape.positions().map { it.second }
                        val left = grid.lineX(fs.min()) - grid.columnW + 4f
                        val right = grid.lineX(fs.max()) - 4f
                        drawRoundRect(Accent.copy(alpha = alpha), Offset(left, top), Size(right - left, bottom - top), radius)
                        drawRoundRect(Color.White.copy(alpha = 0.16f * alpha), Offset(left, top), Size(right - left, minOf((bottom - top) * 0.5f, 12.dp.toPx())), radius)
                        if (frame.showNames) text(shape.name, 16.dp.toPx(), LabelInk).let { drawText(it, topLeft = Offset((left + right - it.size.width) / 2f, bottom - it.size.height - 4f)) }
                        continue
                    }
                    for ((s, f) in place.dots[n].orEmpty()) {
                        if (f !in place.frets) continue
                        val w = grid.columnW * 0.62f
                        val x = grid.x(f) - w / 2f
                        val c = stringColour(s)
                        drawRoundRect(c.copy(alpha = alpha), Offset(x, top), Size(w, bottom - top), radius)
                        drawRoundRect(Color.White.copy(alpha = 0.16f * alpha), Offset(x, top), Size(w, minOf((bottom - top) * 0.5f, 12.dp.toPx())), radius)
                        if (frame.showNames) text(inst.stringName(s), 13.dp.toPx(), LabelInk).let { drawText(it, topLeft = Offset(x + (w - it.size.width) / 2f, bottom - it.size.height - 4f)) }
                    }
                }
                drawLine(HitLine, Offset(0f, lane.hitLineY - 2f), Offset(size.width, lane.hitLineY - 2f), strokeWidth = 4f)
            }
            // The chord coming (or being waited on) as its diagram, the way a song sheet shows it; hidden from memory.
            if (frame.showNames) nextShape(frame, place)?.let { ChordCard(inst, it, Modifier.align(Alignment.TopStart).padding(10.dp)) }
        }
    }

    /** The shape of the chord waited on, else the next one to land (or the one just landed, for a moment). */
    private fun nextShape(frame: LaneNotes, place: Placement): Shape? {
        frame.expected.firstOrNull()?.let { place.shapes[it.startMs] }?.let { return it }
        return frame.song.groups.firstOrNull { it.startMs + 400 >= frame.positionMs && it.notes.isNotEmpty() }?.let { place.shapes[it.startMs] }
    }

    @Composable
    override fun Surface(surface: LaneSurface, modifier: Modifier) {
        val frame = surface
        val song = surface.song ?: return
        val place = placement(song)
        val still = reducedMotion()
        val pulse by rememberInfiniteTransition(label = "fret pulse").animateFloat(0.45f, 1f,
            infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse), label = "fret pulse")
        val pressed = remember { mutableStateMapOf<Long, Pair<Int, Int>>() }
        val noteOn by rememberUpdatedState(frame.onNoteOn)
        val noteOff by rememberUpdatedState(frame.onNoteOff)
        val lights = frame.lights
        // The right-key lights tick while one is alive (NoteLane does this for the piano; the fretboard has none above it).
        if (lights != null) LaunchedEffect(lights) {
            snapshotFlow { lights.added.intValue }.collect {
                while (withFrameNanos { now -> lights.prune(now).also { lights.clock.longValue = now } }) Unit
            }
        }
        val wrongClock = rememberFlashClock(frame.wrong)
        val frets = place.frets
        Canvas(modifier.clipToBounds()
            .semantics { contentDescription = "${inst.title} fretboard: ${inst.strings} strings, frets ${frets.first} to ${frets.last}. Tap a string at a fret to play it." }
            .pointerInput(inst, frets) {
                // Every finger is its own note: a dot down plays, its release lets go (chords by touch, like the keys).
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val grid = FretGrid(inst, frets, size.width.toFloat(), size.height.toFloat())
                        for (c in ev.changes) {
                            if (c.changedToDown()) grid.at(c.position.x, c.position.y)?.let { d ->
                                c.consume(); pressed[c.id.value] = d; noteOn(inst.midi(d.first, d.second), 90)
                            } else if (c.changedToUp()) pressed.remove(c.id.value)?.let { d -> c.consume(); noteOff(inst.midi(d.first, d.second)) }
                        }
                    }
                }
            }) {
            val grid = FretGrid(inst, frets, size.width, size.height)
            // The neck (wood, inlays, frets and nut, strings), then the dots on top.
            val r = drawFretboard(grid)
            val used = place.dots.values.flatten().toSet()
            for (s in 0 until inst.strings) for (f in frets) {
                val at = Offset(grid.x(f), grid.y(s))
                if ((s to f) in used) drawCircle(stringColour(s).copy(alpha = 0.55f), r, at, style = Stroke(1.5.dp.toPx()))
                else drawCircle(Ink.copy(alpha = 0.12f), r * 0.35f, at)
            }
            // Waited on: the dots pulse in their string's colour.
            for (n in frame.expected) for ((s, f) in place.dots[n].orEmpty()) if (f in frets)
                drawDot(grid, s, f, r, stringColour(s).copy(alpha = if (still) 0.85f else pulse), ring = true)
            // Sounding (the app's notes, a MIDI key) and pressed.
            val at = frame.position()
            for ((m, c) in frame.lit) for ((s, f) in dotsFor(m, song, at, place)) if (f in frets) drawDot(grid, s, f, r, c, ring = false)
            for ((s, f) in pressed.values) if (f in frets) drawDot(grid, s, f, r * 1.1f, Ink, ring = false)
            // A right key: a ring opening out from its dot.
            if (lights != null) {
                val now = lights.clock.longValue
                for (l in lights.items) if (l.kind == HitLights.Kind.HIT && now >= l.startNanos) {
                    val t = ((now - l.startNanos).toFloat() / lights.hitNanos).coerceIn(0f, 1f)
                    for ((s, f) in dotsFor(l.midi, song, at, place)) if (f in frets)
                        drawCircle(Color.White.copy(alpha = 0.8f * (1 - t)), r * (1.1f + 1.2f * t), Offset(grid.x(f), grid.y(s)), style = Stroke(3.dp.toPx()))
                }
            }
            // A wrong key: its dot glows yellow (a slip) or red.
            val wrong = frame.wrong
            val wrongNow = wrongClock.longValue
            if (wrong != null && wrongNow != 0L) wrong.forEachLit(wrongNow, still) { m, g, tone ->
                val c = if (tone == com.bigpapituna.sharpears.engine.skin.WrongTone.NEAR) WrongNear else WrongFar
                for ((s, f) in dotsFor(m, song, at, place)) if (f in frets) drawCircle(c.copy(alpha = 0.85f * g), r * 1.25f, Offset(grid.x(f), grid.y(s)))
            }
        }
    }

    companion object {
        internal val INLAYS = setOf(3, 5, 7, 9, 12, 15)
        /** One colour per string, low to high (blue, green, gold, orange, violet, teal): the ukulele uses the first four. */
        private val STRING_COLOURS = listOf(Color(0xFF7FA6CF), Color(0xFF6CC08B), Color(0xFFF2B84B), Color(0xFFE38E5A), Color(0xFFB39DDB), Color(0xFF5FC4C0))
        fun stringColour(s: Int) = STRING_COLOURS[s % STRING_COLOURS.size]
        private val LaneBottom = Color(0xFF1B1714)
        private val Guide = Color(0xFF221D19)
        private val HitLine = Color(0xFFE9E2DA)
        private val LabelInk = Color(0xFF15100C)
        internal val Wood = Color(0xFF2A211B)
        internal val Inlay = Color(0xFF4A3E35)
        internal val Fret = Color(0xFF8C8279)
        internal val Nut = Color(0xFFE9E2DA)
        internal val StringInk = Color(0xFFCFC6BC)
    }
}

/**
 * The neck in [grid]'s box: the wood, the inlays, the frets and the nut, the strings (the low ones thicker). Returns the dot
 * radius. Shared by the lane's surface and the lessons' fretboard scenes (ui/theory SubjectScenes.kt).
 */
internal fun DrawScope.drawFretboard(grid: FretGrid): Float {
    val inst = grid.inst
    val frets = grid.frets
    val w = grid.width
    val h = grid.height
    drawRect(FretboardLane.Wood, size = Size(w, h))
    val r = minOf(grid.columnW, grid.rowH) * 0.3f
    for (f in frets) if (f in FretboardLane.INLAYS) {
        val cx = grid.x(f)
        if (f == 12) { drawCircle(FretboardLane.Inlay, r * 0.45f, Offset(cx, h * 0.3f)); drawCircle(FretboardLane.Inlay, r * 0.45f, Offset(cx, h * 0.7f)) }
        else drawCircle(FretboardLane.Inlay, r * 0.45f, Offset(cx, h / 2f))
    }
    for (f in frets) if (f < frets.last) drawLine(if (f == 0) FretboardLane.Nut else FretboardLane.Fret, Offset(grid.lineX(f), 0f), Offset(grid.lineX(f), h),
        strokeWidth = if (f == 0) 6.dp.toPx() else 2.dp.toPx())
    for (s in 0 until inst.strings) {
        val thick = if (inst == Instrument.GUITAR) (3.2f - s * 0.4f) else 2.2f
        drawLine(FretboardLane.StringInk, Offset(0f, grid.y(s)), Offset(w, grid.y(s)), strokeWidth = thick.dp.toPx())
    }
    return r
}

/** A lit dot on (string [s], fret [f]); [ring] adds the white ring of a note being waited on. */
internal fun DrawScope.drawDot(grid: FretGrid, s: Int, f: Int, r: Float, c: Color, ring: Boolean) {
    val at = Offset(grid.x(f), grid.y(s))
    drawCircle(c, r, at)
    if (ring) drawCircle(Color.White.copy(alpha = 0.6f * c.alpha), r * 1.3f, at, style = Stroke(2.dp.toPx()))
}

/**
 * [shape]'s diagram filling this DrawScope's box: the strings standing (the first in Instrument.open on the left), the frets
 * across from the nut, a dot where a finger goes; [mark] writes "o" over an open string and "x" over one not played, its
 * top-left given, [markPx] high. Drawn by [ChordCard] and the lessons' fretboard scenes.
 */
internal fun DrawScope.drawChordDiagram(inst: Instrument, shape: Shape, markPx: Float, ink: Color, dim: Color, mark: DrawScope.(String, Offset) -> Unit) {
    val rows = maxOf(4, shape.frets.max())
    val top = markPx * 1.4f
    val left = 8.dp.toPx()
    val dx = (size.width - 2 * left) / (inst.strings - 1)
    val dy = (size.height - top - 2.dp.toPx()) / rows
    drawLine(ink, Offset(left, top), Offset(size.width - left, top), strokeWidth = 4.dp.toPx())
    for (k in 1..rows) drawLine(dim, Offset(left, top + k * dy), Offset(size.width - left, top + k * dy), strokeWidth = 1.dp.toPx())
    for (s in 0 until inst.strings) drawLine(dim, Offset(left + s * dx, top), Offset(left + s * dx, top + rows * dy), strokeWidth = 1.dp.toPx())
    for ((s, f) in shape.frets.withIndex()) {
        val x = left + s * dx
        if (f > 0) drawCircle(FretboardLane.stringColour(s), minOf(dx, dy) * 0.34f, Offset(x, top + (f - 0.5f) * dy))
        else mark(if (f == 0) "o" else "x", Offset(x - markPx * 0.3f, 0f))
    }
}

/**
 * A chord's diagram as a song sheet draws it: the strings standing (the first on the left), the frets across from the nut,
 * a dot where a finger goes, o over an open string, x over one not played.
 */
@Composable
fun ChordCard(inst: Instrument, shape: Shape, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    Column(modifier.background(StageRaised, RoundedCornerShape(10.dp)).border(1.dp, InkDim.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
        .padding(horizontal = 10.dp, vertical = 6.dp)
        .semantics { contentDescription = "${shape.name} chord: " + shape.frets.withIndex().joinToString { (s, f) ->
            "${inst.stringName(s)} " + when (f) { -1 -> "not played"; 0 -> "open"; else -> "fret $f" } } },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(shape.name, style = MaterialTheme.typography.titleMedium, color = Ink)
        Canvas(Modifier.size(width = (14 * (inst.strings - 1) + 16).dp, height = 74.dp)) {
            val mark = 10.dp.toPx()
            drawChordDiagram(inst, shape, mark, Ink, InkDim) { m, at ->
                drawText(measurer.measure(m, TextStyle(color = InkDim, fontSize = (mark / density / fontScale).sp)), topLeft = at)
            }
        }
    }
}

