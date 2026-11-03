package com.bigpapituna.sharpears.engine.strings

import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.Practice
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.noteNumber
import com.bigpapituna.sharpears.engine.parseTokens
import com.bigpapituna.sharpears.engine.theory.PopVisual
import com.bigpapituna.sharpears.engine.theory.RhythmVisual
import com.bigpapituna.sharpears.engine.toSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ukulele and guitar courses (2.20.0): every exercise parses with the course's own tokenizer and sits inside its
 * instrument's range (uke C4..A5, guitar E2..G5), ids are prefixed and unique, and the texts keep the course's register.
 */
class ExerciseRangeTest {
    private class Spec(val name: String, val prefix: String, val course: List<CourseLevel>, val range: IntRange, val lessons: Int,
                       val levelSizes: List<Int>, val chords: Set<Set<Int>>)

    private fun chord(vararg names: String) = names.map(::noteNumber).toSet()

    private val uke = Spec("ukulele", "uke-", COURSE_UKULELE, noteNumber("C4")..noteNumber("A5"), 26, listOf(3, 5, 4, 4, 4, 6), setOf(
        chord("G4", "C4", "E4", "C5"), chord("A4", "C4", "E4"), chord("A4", "C4", "F4"), chord("G4", "D4", "B4")))
    private val guitar = Spec("guitar", "gtr-", COURSE_GUITAR, noteNumber("E2")..noteNumber("G5"), 32, listOf(3, 6, 6, 5, 4, 8), setOf(
        chord("E2", "B2", "E3", "G3", "B3", "E4"), chord("A2", "E3", "A3", "C4", "E4"), chord("D3", "A3", "D4", "F#4"),
        chord("G2", "B2", "D3", "G3", "B3", "G4"), chord("C3", "E3", "G3", "C4", "E4"), chord("E2", "B2", "E3"), chord("A2", "E3", "A3")))
    private val specs = listOf(uke, guitar)

    private val forbidden = Regex("[—–#&/♯♭·]| - ")

    @Test fun lessonCountsAndIdsAreRight() {
        for (s in specs) {
            val lessons = s.course.flatMap { it.lessons }
            assertEquals("${s.name} lessons", s.lessons, lessons.size)
            assertEquals("${s.name} levels", s.levelSizes, s.course.map { it.lessons.size })
            assertEquals("${s.name} level titles", listOf("Holding it", "First notes", "First chords", "Strums", "First songs", "Riffs"), s.course.map { it.title })
            lessons.forEach { assertTrue("${it.id} starts with ${s.prefix}", it.id.startsWith(s.prefix)) }
            s.course.forEach { assertTrue("${it.id} starts with ${s.prefix}", it.id.startsWith(s.prefix)) }
        }
        val ids = specs.flatMap { s -> s.course.flatMap { it.lessons }.map { it.id } }
        assertEquals("lesson ids are unique across both courses", ids.size, ids.toSet().size)
        val levelIds = specs.flatMap { s -> s.course.map { it.id } }
        assertEquals("level ids are unique", levelIds.size, levelIds.toSet().size)
        assertTrue("a level id is never a lesson id", ids.intersect(levelIds.toSet()).isEmpty())
    }

    @Test fun everyExerciseParsesAndSitsInTheInstrumentsRange() {
        for (s in specs) for (lesson in s.course.flatMap { it.lessons }) for (step in lesson.steps) {
            val ex = step.exercise ?: continue
            val where = "${lesson.id} ${step.kind}"
            assertTrue("$where: the strings are strummed and plucked by one hand", ex.left.isBlank() && ex.practice == Practice.RIGHT)
            val tokens = parseTokens(ex.right)
            assertTrue("$where: has tokens", tokens.isNotEmpty())
            assertFalse("$where: ends on a note, not a rest", tokens.last().rest)
            assertTrue("$where: some note to play", tokens.any { !it.rest })
            for (t in tokens) {
                assertFalse("$where: ${t.text} is a chord, not alternatives", t.anyOf)
                assertTrue("$where: ${t.text} has a length", t.beats > 0)
                assertEquals("$where: ${t.text} repeats a key", t.keys.size, t.keys.toSet().size)
                t.keys.forEach { assertTrue("$where: ${t.text} has $it, outside ${s.range} for ${s.name}", it in s.range) }
                if (t.keys.size > 1) assertTrue("$where: ${t.text} is not one of the course's chord voicings", t.keys.toSet() in s.chords)
            }
            assertTrue("$where: bpm ${ex.bpm}", ex.bpm in 60.0..100.0)
            assertEquals("$where: pass mark", 80, ex.pass)
            assertTrue("$where: beats per bar", ex.beats in 3..4)
            val song = ex.toSong(lesson.id, lesson.title)
            assertTrue("$where: has notes", song.notes.isNotEmpty())
            assertTrue("$where: every note in range", song.notes.all { it.midi in s.range })
        }
    }

    @Test fun everyLessonHasTheCoursesShape() {
        for (s in specs) for (lesson in s.course.flatMap { it.lessons }) {
            assertTrue("${lesson.id}: ${lesson.steps.size} steps", lesson.steps.size in 3..6)
            assertEquals("${lesson.id} starts by reading", StepKind.READ, lesson.steps.first().kind)
            assertTrue("${lesson.id} has something to play", lesson.steps.any { it.exercise != null })
            assertTrue("${lesson.id} ends with something to do", lesson.steps.last().kind != StepKind.READ)
            assertTrue("${lesson.id} has a title", lesson.title.isNotBlank())
            assertTrue("${lesson.id}: a one sentence summary: \"${lesson.summary}\"",
                lesson.summary.first().isUpperCase() && lesson.summary.last() == '.' && lesson.summary.dropLast(1).none { it == '.' } && !lesson.summary.contains('!'))
            for (step in lesson.steps) {
                assertEquals("${lesson.id}: only reading steps have no exercise", step.kind == StepKind.READ, step.exercise == null)
                assertEquals("${lesson.id}: only reading steps carry scenes", step.kind == StepKind.READ, step.scenes.isNotEmpty())
                assertTrue("${lesson.id} step text", step.text.isNotBlank() && !forbidden.containsMatchIn(step.text))
                assertFalse("${lesson.id}: no exclamation marks: ${step.text}", '!' in step.text)
                if (step.kind == StepKind.PERFORM) assertTrue("${lesson.id}: a perform step says its pass mark", "80 percent" in step.text)
            }
            // The practice hand is the strumming hand, so the pass mark only matters on Perform steps, and no step needs a MIDI keyboard.
            assertTrue("${lesson.id}: needs only a microphone", lesson.steps.none { it.kind.needsMidi })
        }
    }

    @Test fun readingStepsAreShortSpeakableScenesAboutTheInstrument() {
        for (s in specs) for (lesson in s.course.flatMap { it.lessons }) {
            val read = lesson.steps.first()
            assertTrue("${lesson.id}: ${read.scenes.size} scenes", read.scenes.size in 2..4)
            assertEquals("${lesson.id}: the text is the captions in order", read.scenes.joinToString(" ") { it.caption }, read.text)
            for (sc in read.scenes) {
                listOf(sc.caption, sc.say).forEach {
                    assertFalse("${lesson.id}: \"$it\"", forbidden.containsMatchIn(it) || '!' in it)
                    assertTrue("${lesson.id}: a sentence: \"$it\"", it.first().isUpperCase() && it.last() in ".?")
                }
                assertTrue("${lesson.id}: short enough for the bubble: \"${sc.caption}\"", sc.caption.length <= 200)
                val v = sc.visual
                assertTrue("${lesson.id}: ${v::class.simpleName} is a picture that makes sense without a keyboard", v is PopVisual || v is RhythmVisual || v is com.bigpapituna.sharpears.engine.theory.FretboardVisual)
                assertTrue("${lesson.id}: ${v::class.simpleName} has time", v.durationMs > 0)
                v.cues.forEach { c ->
                    assertTrue("${lesson.id}: cue at ${c.atMs} past ${v.durationMs}", c.atMs in 0..v.durationMs)
                    c.notes.forEach { assertTrue("${lesson.id}: scene note $it outside ${s.range} for ${s.name}", it in s.range) }
                }
                if (v is PopVisual) assertTrue("${lesson.id}: more notes than words", v.notes.size <= v.items.size)
            }
        }
    }

    @Test fun theSongsAreTheFourPublicDomainOnes() {
        for (s in specs) {
            val songs = s.course.first { it.title == "First songs" }.lessons
            assertEquals(listOf("twinkle", "birthday", "susanna", "grace"), songs.map { it.id.removePrefix(s.prefix + "song-") })
            // Whole bars: three beats to a bar for the two waltzes, four for the others.
            for (l in songs) for (step in l.steps.mapNotNull { it.exercise }) {
                val total = parseTokens(step.right).sumOf { it.beats }
                assertEquals("${l.id}: whole bars of ${step.beats}", 0.0, total % step.beats, 1e-9)
            }
        }
    }
}
