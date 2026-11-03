package com.bigpapituna.sharpears.engine.strings

import com.bigpapituna.sharpears.engine.theory.FretFrame
import com.bigpapituna.sharpears.engine.theory.FretboardVisual
import com.bigpapituna.sharpears.engine.theory.Strum

/**
 * packs-visuals: the strings courses' scene pictures, written the way the captions count strings: the first string is the one
 * nearest the floor (the ukulele's A, the guitar's thin e), so "1:3" is the first string at the third fret and "4:0" the
 * fourth string open.
 */
internal class Neck(private val inst: Instrument) {
    /** Frets on numbered strings ("1:3 2:0"); "" lights nothing and is silent (a beat to move the hand). */
    fun at(spec: String, label: String? = null, strum: Strum = Strum.NONE): FretFrame {
        val dots = spec.split(' ').filter { it.isNotBlank() }.map { d ->
            val (n, f) = d.split(':').map(String::toInt)
            require(n in 1..inst.strings && f in 0..inst.frets) { "${inst.title}: no string $n fret $f" }
            inst.strings - n to f
        }
        return FretFrame(dots, label = label, strum = strum, play = dots.isNotEmpty())
    }

    /** A chord [name] from [Shapes], its diagram drawn, strummed down unless told otherwise. */
    fun chord(name: String, label: String? = null, strum: Strum = Strum.DOWN) = FretFrame(chord = name, label = label, strum = strum)

    /** Chords strummed one after another, each labelled with its own name (a progression read aloud). */
    fun chords(vararg names: String) = names.map { chord(it) }.toTypedArray()

    fun board(vararg frames: FretFrame, ms: Int = 1100) = FretboardVisual(inst, frames.toList(), ms)
}
