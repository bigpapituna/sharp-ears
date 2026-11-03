package com.bigpapituna.sharpears.engine.theory

import com.bigpapituna.sharpears.engine.strings.Instrument
import com.bigpapituna.sharpears.engine.strings.Shapes
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move

/*
 * packs-visuals (2.20.x): the pictures of the new subjects' reading steps, drawn by the same explainer as the piano's
 * (ui/theory Scenes.kt SceneCanvas): a fretboard for the ukulele and the guitar, a mini board for chess, a photo for cooking.
 */

// ---- Fretboard ---------------------------------------------------------------------------------------------------

enum class Strum { NONE, DOWN, UP }

/**
 * One moment of a [FretboardVisual]: the (string, fret) [dots] lit (strings in [Instrument.open]'s order, fret 0 the open
 * string), or a [chord] by name (its [Shapes] shape's dots, with its diagram drawn), a [label] over the board and a [strum].
 * [play] false keeps it silent.
 */
data class FretFrame(
    val dots: List<Pair<Int, Int>> = emptyList(), val chord: String? = null, val label: String? = null,
    val strum: Strum = Strum.NONE, val play: Boolean = true,
)

/**
 * The ukulele's or guitar's neck as the lane draws it (ui/strings FretboardLane): each frame lights its dots in turn every
 * [stepMs], shows its chord's diagram and a strum arrow, and sounds its notes through the lesson's sampler (already the
 * instrument's: ui/strings rememberStringsLane). A strum sounds the strings one after another, low to high for down.
 */
data class FretboardVisual(val instrument: Instrument, val frames: List<FretFrame>, val stepMs: Int = 1100) : Visual {
    val leadMs get() = 400
    fun frameAt(i: Int) = leadMs + i * stepMs
    override val durationMs get() = frameAt(frames.size) + 300
    /** The dots of frame [i]: the chord's shape, else its own. */
    fun dots(i: Int): List<Pair<Int, Int>> = frames[i].chord?.let { shape(it).positions() } ?: frames[i].dots
    fun shape(name: String) = Shapes.named(instrument, name) ?: error("no ${instrument.title} shape \"$name\"")
    /** The frets shown: open to the highest used, at least four frets (the lane's first position). */
    val frets: IntRange get() = 0..maxOf(4, frames.indices.flatMap { dots(it) }.maxOfOrNull { it.second } ?: 0).coerceAtMost(instrument.frets)
    override val cues get() = frames.indices.flatMap { i ->
        val f = frames[i]
        if (!f.play) return@flatMap emptyList()
        val ordered = dots(i).sortedBy { it.first }.let { if (f.strum == Strum.UP) it.reversed() else it }
        val gap = if (f.strum == Strum.NONE) 0 else 35
        ordered.mapIndexed { k, (s, fr) -> Cue(frameAt(i) + k * gap, listOf(instrument.midi(s, fr)), (stepMs * 0.95f).toInt() - k * gap, velocity = 78) }
    }.sortedBy { it.atMs }
    /** The frame showing at [t], or -1 before the first. */
    fun current(t: Int) = if (t < leadMs) -1 else minOf(frames.lastIndex, (t - leadMs) / stepMs)
}

// ---- Chess board -------------------------------------------------------------------------------------------------

/** One step of a [BoardVisual]: a [move] played (UCI, "e1e8"), then [arrows] ("d5e7") and tinted [highlights] ("e7"). */
data class BoardStep(val move: String? = null, val arrows: List<String> = emptyList(), val highlights: List<String> = emptyList())

/**
 * A read-only mini board (ui/chess Board.kt, taps off) that plays an example out: from [fen], one [steps] entry every
 * [stepMs], each move sliding in, its arrows and tinted squares shown until the next step. [flip]: Black's side at the bottom.
 * Every FEN and move is checked with chesslib (SubjectVisualsTest).
 */
data class BoardVisual(val fen: String, val steps: List<BoardStep>, val stepMs: Int = 1500, val flip: Boolean = false) : Visual {
    val leadMs get() = 500
    fun stepAt(i: Int) = leadMs + i * stepMs
    override val durationMs get() = stepAt(steps.size) + 200
    override val cues: List<Cue> get() = emptyList()
    fun current(t: Int) = if (t < leadMs) -1 else minOf(steps.lastIndex, (t - leadMs) / stepMs)
    /** The position before any step, then after each step (a step with no move repeats the one before). */
    fun positions(): List<String> {
        val b = Board()
        b.loadFromFen(fen)   // not inside apply {}: there `fen` is the Board's own
        val out = mutableListOf(b.fen)
        for (s in steps) {
            s.move?.let { b.doMove(Move(it, b.sideToMove)) }
            out += b.fen
        }
        return out
    }
    companion object {
        fun square(name: String): Square = Square.valueOf(name.uppercase())
        fun arrow(uci: String): Pair<Square, Square> = square(uci.substring(0, 2)) to square(uci.substring(2, 4))
    }
}

// ---- Photo -------------------------------------------------------------------------------------------------------

/**
 * Photos (res/drawable-nodpi, by name: technique_claw_grip) shown one after another for [eachMs] each with a slow Ken Burns
 * pan, no words over them. A name the app does not ship falls back to the [recipe]'s own picture (ui/cooking recipeArt).
 */
data class PhotoVisual(val photos: List<String>, val recipe: String, val eachMs: Int = 4200) : Visual {
    override val durationMs get() = maxOf(1, photos.size) * eachMs
    override val cues: List<Cue> get() = emptyList()
}
