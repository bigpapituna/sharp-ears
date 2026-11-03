package com.bigpapituna.sharpears.engine.strings

import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.noteName
import com.bigpapituna.sharpears.engine.noteNumber
import com.bigpapituna.sharpears.engine.parseTokens
import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.subject.Subject
import com.bigpapituna.sharpears.engine.theory.FretboardVisual
import com.bigpapituna.sharpears.engine.toSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * packs-riffs: the "Riffs" level of the ukulele (6 lessons) and guitar (8) courses. Each lesson is built the way the piano course
 * builds a song: read, hear the whole, play each half, play the whole, perform it. The riffs must also be playable by the
 * microphone (no low note struck again within 400 ms, no G2), sit in the first position, and have their pictures show every
 * place the lane lights.
 */
class RiffsTest {
    private class Spec(val subject: Subject, val inst: Instrument, val ids: List<String>)

    private val specs = listOf(
        Spec(Subject.UKULELE, Instrument.UKULELE, listOf("uke-riff-chop", "uke-riff-island", "uke-riff-roll", "uke-riff-saints", "uke-riff-hook", "uke-riff-blues")),
        Spec(Subject.GUITAR, Instrument.GUITAR, listOf("gtr-riff-power", "gtr-riff-boogie", "gtr-riff-lick", "gtr-riff-hook", "gtr-riff-travis", "gtr-riff-walk", "gtr-riff-greensleeves", "gtr-riff-roll")),
    )

    private fun level(s: Spec): CourseLevel = Courses.of(s.subject).last()

    @Test fun theRiffsAreTheLastLevel() {
        for (s in specs) {
            val l = level(s)
            assertEquals("${s.subject} level", "Riffs", l.title)
            assertEquals(s.ids, l.lessons.map { it.id })
            assertEquals(5, Courses.of(s.subject).size - 1)
        }
    }

    @Test fun everyRiffIsBuiltReadListenTwoHalvesWholePerform() {
        for (s in specs) for (lesson in level(s).lessons) {
            val kinds = lesson.steps.map { it.kind }
            assertEquals(lesson.id, listOf(StepKind.READ, StepKind.LISTEN, StepKind.PLAY, StepKind.PLAY, StepKind.PLAY, StepKind.PERFORM), kinds)
            val (listen, a, b, whole, perform) = lesson.steps.drop(1).map { it.exercise!! }
            assertEquals("${lesson.id}: the halves make the whole", listen.right, "${a.right} ${b.right}")
            assertEquals("${lesson.id}: the last play is the whole", listen.right, whole.right)
            assertTrue("${lesson.id}: the performance starts with the whole riff's opening", perform.right.startsWith(a.right))
            assertTrue("${lesson.id}: the performance is at least the whole riff, and goes round again",
                parseTokens(perform.right).sumOf { it.beats } >= 1.8 * parseTokens(listen.right).sumOf { it.beats })
            listOf(a, b, whole, perform).forEach {
                assertEquals("${lesson.id}: one tempo", listen.bpm, it.bpm, 0.0)
                assertEquals("${lesson.id}: one metre", listen.beats, it.beats)
                assertEquals("${lesson.id}: one spelling", listen.flats, it.flats)
            }
            assertTrue("${lesson.id}: bpm ${listen.bpm}", listen.bpm in 60.0..100.0)
            assertTrue("${lesson.id}: the performance shows the beat lines", perform.beatLines && listen.beatLines)
            // Each half is whole bars, so it starts and stops on a bar line.
            listOf(a, b).forEach { assertEquals("${lesson.id}: whole bars", 0.0, parseTokens(it.right).sumOf { t -> t.beats } % it.beats, 1e-9) }
        }
    }

    /** Every pitch under 500 Hz (B4 and below) struck again within 400 ms is a note the microphone may miss. */
    @Test fun noLowNoteIsStruckAgainTooSoon() {
        for (s in specs) for (lesson in level(s).lessons) for (step in lesson.steps.filter { it.exercise != null }) {
            val ex = step.exercise!!
            val msPerBeat = 60000.0 / ex.bpm
            val last = HashMap<Int, Double>()
            for (t in parseTokens(ex.right)) for (k in t.keys) {
                val at = t.startBeat * msPerBeat
                last[k]?.let { assertTrue("${lesson.id} ${step.kind}: ${noteName(k)} again after ${(at - it).toInt()} ms", k > noteNumber("B4") || at - it >= 400.0) }
                last[k] = at
            }
        }
    }

    @Test fun noRiffLeansOnG2() {
        for (s in specs) for (lesson in level(s).lessons) for (step in lesson.steps.mapNotNull { it.exercise }) {
            assertTrue("${lesson.id}: G2 can be heard as G3", parseTokens(step.right).none { noteNumber("G2") in it.keys })
        }
    }

    @Test fun theRiffsSitInTheFirstPositionAndThePicturesShowEveryDot() {
        for (s in specs) for (lesson in level(s).lessons) {
            val shown = lesson.steps.first().scenes.flatMap { sc ->
                val v = sc.visual as FretboardVisual
                assertTrue("${lesson.id}: a picture with frames", v.frames.isNotEmpty())
                assertEquals(s.inst, v.instrument)
                v.frames.indices.flatMap { v.dots(it) }
            }.toSet()
            val song = lesson.steps[1].exercise!!.toSong(lesson.id, lesson.title)
            val place = Placement(s.inst, song)
            assertTrue("${lesson.id}: highest fret ${place.highestFret}", place.highestFret <= 4)
            val lit = place.dots.values.flatten().toSet()
            assertTrue("${lesson.id}: the lane lights $lit, the pictures show $shown", shown.containsAll(lit))
        }
    }
}
