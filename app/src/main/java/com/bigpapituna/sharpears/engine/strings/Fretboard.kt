package com.bigpapituna.sharpears.engine.strings

import com.bigpapituna.sharpears.engine.Note
import com.bigpapituna.sharpears.engine.Song

/**
 * Where a song's notes are played on [inst] (2.20): each note's (string, fret) dots, and the shape of each chord that is one.
 * A group's notes are placed together ([Shapes.place]), so a chord's notes take different strings.
 */
class Placement(val inst: Instrument, song: Song) {
    /** Each note's dots (usually one; a unison in a shape has two; none when the instrument cannot play it). */
    val dots: Map<Note, List<Pair<Int, Int>>>
    /** The shape of the group starting at that time, for groups that are one. */
    val shapes: Map<Long, Shape>

    init {
        val d = HashMap<Note, List<Pair<Int, Int>>>()
        val s = HashMap<Long, Shape>()
        for (g in song.groups) {
            val midis = g.notes.map { it.midi }.toSet()
            val placed = Shapes.place(inst, midis)
            for (n in g.notes) d[n] = placed[n.midi].orEmpty()
            Shapes.match(inst, midis)?.let { s[g.startMs] = it }
        }
        // Notes in no group (none today; groups hold every note) fall back to their lowest fret.
        for (n in song.notes) if (n !in d) d[n] = inst.positions(n.midi).take(1)
        dots = d; shapes = s
    }

    /** The highest fret any note is placed at (0 for a song on open strings). */
    val highestFret: Int get() = dots.values.flatten().maxOfOrNull { it.second } ?: 0

    /** The frets the lane shows: the open strings up to the highest one used, at least [MIN_FRETS] of them, at most the neck. */
    val frets: IntRange get() = 0..maxOf(MIN_FRETS - 1, highestFret).coerceAtMost(inst.frets)

    companion object {
        /** Open strings and four frets: a first-position lesson's whole hand, columns wide enough for a thumb. */
        const val MIN_FRETS = 5
    }
}

/**
 * The fretboard's geometry in a box [width] x [height] (px): [frets] as equal columns (fret 0, the open strings, left of
 * the nut), the strings as rows, the instrument's last string on top as tab reads (the ukulele's A, the guitar's high e).
 * The falling notes use the same columns, so each lands over its dot.
 */
class FretGrid(val inst: Instrument, val frets: IntRange, val width: Float, val height: Float) {
    val columnW = width / (frets.last - frets.first + 1)
    val rowH = height / inst.strings

    fun x(fret: Int) = (fret - frets.first + 0.5f) * columnW
    fun y(string: Int) = (inst.strings - 1 - string + 0.5f) * rowH
    /** The fret line on the right of [fret]'s column (the nut for 0). */
    fun lineX(fret: Int) = (fret - frets.first + 1) * columnW

    /** The (string, fret) under a touch at ([px], [py]): the nearest dot, or null outside the board. */
    fun at(px: Float, py: Float): Pair<Int, Int>? {
        if (px < 0 || px >= width || py < 0 || py >= height) return null
        val fret = frets.first + (px / columnW).toInt().coerceIn(0, frets.last - frets.first)
        val string = inst.strings - 1 - (py / rowH).toInt().coerceIn(0, inst.strings - 1)
        return string to fret
    }
}
