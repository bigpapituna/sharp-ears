package com.bigpapituna.sharpears.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.bigpapituna.sharpears.engine.Hand
import com.bigpapituna.sharpears.engine.Note
import com.bigpapituna.sharpears.engine.Song
import com.bigpapituna.sharpears.engine.hints.HintStep
import com.bigpapituna.sharpears.engine.hints.OctaveHint
import com.bigpapituna.sharpears.engine.skin.KeyboardSize
import com.bigpapituna.sharpears.ui.hints.KeyGlow
import com.bigpapituna.sharpears.ui.hints.OctaveArrow
import com.bigpapituna.sharpears.ui.hints.PointingHand
import com.bigpapituna.sharpears.ui.motion.GhostHand
import com.bigpapituna.sharpears.ui.motion.GhostNote
import com.bigpapituna.sharpears.ui.skin.WrongFlash

/**
 * 2.20 (docs/PACKS-PLAN.md, strings): what the player draws the notes on and takes keys from. [PlayerScreen] keeps the run (the
 * Transport, Perform/Wait/Listen, grading, when hints escalate, the bar and every overlay over the notes) and hands a lane two
 * areas each frame: [Notes], the notes falling onto the hit line, and [Surface], what is played on (the piano's keys; a
 * fretboard's strings and frets) with what is lit and expected, and the touch input. [KeyboardLane] is the piano's, exactly as it
 * was drawn before; ui/strings/FretboardLane is the strings branch's. A lane reads only what it needs of the two holders.
 */
interface Lane {
    @Composable fun Notes(notes: LaneNotes, modifier: Modifier)
    @Composable fun Surface(surface: LaneSurface, modifier: Modifier)
}

/**
 * What the notes area shows: [song]'s notes at [positionMs] over [range] (midi), the other hand's [dimmed], the hit line's
 * [lights] (flashes, sparks, the combo, Perform's words), names and [fingers] when shown, nothing before [hideBefore], beat lines
 * every [beatMs] (null: none), a wrong key's flash; a vertical drag scrubs ([onScrub] in song ms). [expected] is what the run
 * waits for (the fretboard's chord card names its shape; the keyboard lane does not use it).
 */
class LaneNotes(
    val song: Song, val positionMs: Double, val range: IntRange, val dimmed: (Note) -> Boolean,
    val fingers: Map<Note, Int>, val showNames: Boolean, val showFingers: Boolean, val hideBefore: Double?,
    val lights: HitLights, val beatMs: Double?, val beatsPerBar: Int, val wrong: WrongFlash?,
    val onScrubStart: () -> Unit, val onScrub: (deltaMs: Double) -> Unit, val onScrubEnd: () -> Unit,
    val expected: List<Note> = emptyList(),
)

/**
 * What the playing surface shows over [range] (midi): the keys [lit] (sounding, touched, held, just right) by colour, the notes the
 * run waits for ([expected], [pulsing] in their hand's colour), [labels] (note names, the next finger), the idle [sheen] while
 * nothing plays, the key size, a wrong key's flash; while wait mode is stuck the [hint] step (the waiting keys glow, then the
 * painted hand points at [point] with its finger from [fingers]), the ghost hand playing ahead, the octave arrow. Touches come
 * back as [onNoteOn] and [onNoteOff] with the midi number; the player grades them. [song] and [lights] (the hit line's right-key
 * lights) are for a lane that places notes itself (the fretboard: which string and fret, a ring on a right one); the keyboard
 * lane does not use them.
 */
class LaneSurface(
    val range: IntRange, val lit: Map<Int, Color>, val expected: List<Note>, val pulsing: Map<Int, Color>,
    val labels: Map<Int, String>, val sheen: Boolean, val keySize: KeyboardSize, val wrong: WrongFlash?,
    val hint: HintStep, val point: Note?, val fingers: Map<Note, Int>,
    val ghost: List<GhostNote>, val ghostVisible: Boolean, val position: () -> Double, val octave: OctaveHint.Hint?,
    val onNoteOn: (midi: Int, velocity: Int) -> Unit, val onNoteOff: (midi: Int) -> Unit,
    val song: Song? = null, val lights: HitLights? = null,
)

/** The piano: falling notes over a keyboard of the same width and range (columns line up), as the player always drew them. */
object KeyboardLane : Lane {
    @Composable
    override fun Notes(notes: LaneNotes, modifier: Modifier) = with(notes) {
        NoteLane(
            song = song, positionMs = positionMs, lowMidi = range.first, highMidi = range.last, dimmed = dimmed,
            onScrubStart = onScrubStart, onScrub = onScrub, onScrubEnd = onScrubEnd, modifier = modifier,
            fingers = fingers, showNames = showNames, showFingers = showFingers, hideBefore = hideBefore, lights = lights,
            beatMs = beatMs, beatsPerBar = beatsPerBar, wrong = wrong,
        )
    }

    @Composable
    override fun Surface(surface: LaneSurface, modifier: Modifier) = with(surface) {
        Box(modifier) {
            // No `flash` here: the player's feedback lives on the hit line, never on green or red keys.
            Keyboard(
                lowMidi = range.first, highMidi = range.last, lit = lit, onNoteOn = onNoteOn, onNoteOff = onNoteOff,
                modifier = Modifier.fillMaxSize(), pulsing = pulsing, labels = labels, sheen = sheen, keySize = keySize, wrong = wrong,
            )
            GhostHand(ghost, position, range.first, range.last, Modifier.matchParentSize(), visible = ghostVisible)
            // Hints while stuck: the waiting keys glow, then the painted hand points at one (right hand first).
            if (hint >= HintStep.GLOW && expected.isNotEmpty()) KeyGlow(pulsing, range.first, range.last, Modifier.matchParentSize())
            // The hand presses with the note's own finger (the number on the falling note), not always the index.
            if (hint >= HintStep.POINT && point != null)
                PointingHand(point.midi, point.hand == Hand.RIGHT, range.first, range.last, Modifier.matchParentSize(), finger = fingers[point] ?: 2)
            octave?.let { OctaveArrow(it.expected, it.playedOctaveOffset, range.first, range.last, Modifier.matchParentSize()) }
        }
    }
}
