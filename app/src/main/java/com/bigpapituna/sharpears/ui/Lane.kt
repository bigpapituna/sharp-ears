package com.bigpapituna.sharpears.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.bigpapituna.sharpears.engine.Note
import com.bigpapituna.sharpears.engine.Song
import com.bigpapituna.sharpears.ui.skin.WrongFlash

/**
 * 2.20 (docs/PACKS-PLAN.md): what the player draws under its bar and where touch comes from. [Notes] is the falling notes
 * over their hit line (the upper part, with the player's overlays on top of it); [Target] is what they land on, which is also
 * the touch input (the lower part). PlayerScreen without a lane draws its own: NoteLane over the Keyboard, unchanged. A
 * fretboard (ui/strings/FretboardLane) is the other one. Transport, the mic, grading, hints and the recap stay the player's.
 */
interface Lane {
    @Composable fun Notes(frame: LaneFrame, modifier: Modifier)
    @Composable fun Target(frame: LaneFrame, modifier: Modifier)
}

/** One moment of the run, as a lane draws it. Made by the player every composition (cheap: references only). */
class LaneFrame(
    val song: Song,
    val positionMs: Double,
    val playing: Boolean,
    /** The notes the run waits for now (wait mode) or comes to next: they pulse on the target. */
    val expected: List<Note>,
    /** Keys sounding or pressed now (the app's notes, touch, a MIDI keyboard, a short right-key flash), with their colour. */
    val lit: Map<Int, Color>,
    /** Note names and guides shown; false is playing from memory. */
    val labels: Boolean,
    /** A note the player is not asked for (the other hand of a hands-apart run): drawn dim. */
    val dimmed: (Note) -> Boolean,
    /** Notes starting before this are not drawn (behind a seek point, during the lead-in). */
    val hideBefore: Double?,
    /** The hit-line lights (a right key's flash): [HitLights.items] while they live. */
    val lights: HitLights?,
    /** Wrong keys shown: each glows yellow or red for a moment. */
    val wrong: WrongFlash?,
    /** A press on the target: [midi] at [velocity], graded as a touched key. */
    val onNoteOn: (midi: Int, velocity: Int) -> Unit,
    val onNoteOff: (midi: Int) -> Unit,
)
