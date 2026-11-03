package com.bigpapituna.sharpears.engine.strings

import com.bigpapituna.sharpears.engine.noteName
import com.bigpapituna.sharpears.engine.noteNumber
import com.bigpapituna.sharpears.engine.parseTokens
import com.bigpapituna.sharpears.engine.Exercise
import com.bigpapituna.sharpears.engine.Practice
import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.subject.Subject
import com.bigpapituna.sharpears.engine.toSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 2.20: the instruments' necks, the chord shapes, where a lesson's notes land, the fretboard's touch, the courses' notes and chords. */
class StringsTest {
    @Test fun theNecks() {
        val uke = Instrument.UKULELE
        assertEquals(listOf("G4", "C4", "E4", "A4"), uke.open.map(::noteName))
        assertEquals(noteNumber("C5"), uke.midi(3, 3))
        assertEquals(noteNumber("A5"), uke.midi(3, 12))
        // G4 on the re-entrant ukulele: the open G string first, then the C string's 7th fret and the E string's 3rd.
        assertEquals(listOf(0 to 0, 2 to 3, 1 to 7), uke.positions(67))
        assertEquals(listOf(1 to 0), uke.positions(60))                    // C4 only on the C string
        assertEquals(emptyList<Pair<Int, Int>>(), uke.positions(59))       // B3 is under the ukulele
        val gtr = Instrument.GUITAR
        assertEquals(listOf("E2", "A2", "D3", "G3", "B3", "E4"), gtr.open.map(::noteName))
        assertEquals(listOf(5 to 0, 4 to 5, 3 to 9, 2 to 14), gtr.positions(64))
        // Every note of each range has a place, and only those down to the open low string.
        for (inst in Instrument.entries) for (m in inst.range) assertTrue("${inst.title} ${noteName(m)}", inst.positions(m).isNotEmpty())
        assertEquals(Instrument.UKULELE, Instrument.ofLesson("uke-proof"))
        assertEquals(Instrument.GUITAR, Instrument.ofLesson("gtr-chords-1"))
        assertNull(Instrument.ofLesson("fingers-right"))
    }

    @Test fun theShapes() {
        val uke = Instrument.UKULELE
        assertEquals(listOf("C", "G", "Am", "F", "D7", "G7", "Em", "A", "Dm", "E7", "C7"), Shapes.UKULELE.map { it.name })
        assertEquals(listOf("Em", "Am", "E", "A", "D", "G", "C", "Dm", "F", "B7", "D7", "A7", "E7", "E5", "A5"), Shapes.GUITAR.map { it.name })
        // The plan's example: "C4+E4+G4+C5" on the ukulele is C, 0003; G sounds G4 twice and is matched by its three notes.
        assertEquals("C", Shapes.match(uke, setOf(60, 64, 67, 72))?.name)
        assertEquals("G", Shapes.match(uke, parseTokens("D4+G4+B4:2").single().keys.toSet())?.name)
        assertEquals(mapOf(62 to listOf(1 to 2), 67 to listOf(0 to 0, 2 to 3), 71 to listOf(3 to 2)), Shapes.place(uke, setOf(62, 67, 71)))
        assertNull(Shapes.match(uke, setOf(60, 64)))                       // not a shape: placed note by note
        assertEquals(mapOf(60 to listOf(1 to 0), 64 to listOf(2 to 0)), Shapes.place(uke, setOf(60, 64)))
        val gtr = Instrument.GUITAR
        assertEquals("Em", Shapes.match(gtr, setOf(40, 47, 52, 55, 59, 64))?.name)
        assertEquals(listOf(-1, -1, 3, 2, 1, 1), Shapes.named(gtr, "F")!!.frets)          // the easy F: no barre
        // Every shape: four or six strings, frets in the first position, each note on the neck, no two shapes alike.
        for (inst in Instrument.entries) {
            val shapes = Shapes.of(inst)
            for (s in shapes) {
                assertEquals(s.name, inst.strings, s.frets.size)
                assertTrue(s.name, s.frets.all { it in -1..4 })
            }
            assertEquals(shapes.size, shapes.map { it.midis(inst) }.toSet().size)
        }
    }

    @Test fun aLessonsNotesLandOnTheirDotsAndTouchPlaysThem() {
        val uke = Instrument.UKULELE
        // The strings branch's proving lesson's step (the open strings, then C twice).
        val song = Exercise(right = "G4:1 C4:1 E4:1 A4:1 C4+E4+G4+C5:2 C4+E4+G4+C5:2", bpm = 72.0, practice = Practice.RIGHT).toSong("t", "t")
        val place = Placement(uke, song)
        assertEquals(0..4, place.frets)                                    // first position: open strings and four frets
        val c = song.groups.last()
        assertEquals("C", place.shapes[c.startMs]?.name)
        assertEquals(listOf(3 to 3), place.dots[c.notes.single { it.midi == 72 }])
        assertEquals(listOf(0 to 0), place.dots[song.notes.first()])       // the open G string first
        // The board: 5 columns x 4 rows in 500 x 200 px, the A string (3) on top.
        val grid = FretGrid(uke, place.frets, 500f, 200f)
        assertEquals(3 to 0, grid.at(10f, 10f))
        assertEquals(0 to 4, grid.at(490f, 190f))
        assertEquals(3 to 3, grid.at(grid.x(3), grid.y(3)))
        assertEquals(72, grid.at(grid.x(3), grid.y(3))!!.let { (s, f) -> uke.midi(s, f) })
        assertNull(grid.at(-1f, 10f)); assertNull(grid.at(10f, 200f))
    }

    @Test fun theCoursesPlayOnTheirInstrument() {
        // 2.20 merge: the content branch's courses (the proving lessons are gone), each lesson found by its id and on its instrument.
        for ((subject, inst) in listOf(Subject.UKULELE to Instrument.UKULELE, Subject.GUITAR to Instrument.GUITAR)) for (lesson in Courses.of(subject).flatMap { it.lessons }) {
            assertEquals(lesson, Courses.lesson(lesson.id))
            assertEquals(inst, Instrument.ofLesson(lesson.id))
            for (step in lesson.steps) {
                val ex = step.exercise ?: continue
                val song = ex.toSong(lesson.id, lesson.title)
                for (n in song.notes) assertTrue("${lesson.id}: ${noteName(n.midi)}", n.midi in inst.range)
                // Every chord is a shape, so it falls as one and its card shows.
                for (g in song.groups) if (g.notes.size > 1) assertTrue("${lesson.id}: ${g.notes.map { noteName(it.midi) }}", Shapes.match(inst, g.notes.map { it.midi }.toSet()) != null)
            }
        }
        assertNull(Instrument.ofLesson("chess-board"))
    }

    /** scripts/gen_string_samples.py's output: one sample per note of each range, each set under the plan's 3 MB. */
    @Test fun theSampleSetsCoverTheRanges() {
        for (inst in Instrument.entries) {
            val dir = File("src/main/assets/${inst.sampleDir}")
            val files = dir.listFiles().orEmpty().map { it.name }.toSet()
            assertEquals(inst.range.map { "p$it.ogg" }.toSet(), files)
            val bytes = dir.listFiles().orEmpty().sumOf { it.length() }
            assertTrue("${inst.sampleDir}: $bytes bytes", bytes < 3L * 1024 * 1024)
        }
    }
}
