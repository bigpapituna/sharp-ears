package com.bigpapituna.sharpears.engine.strings

import com.bigpapituna.sharpears.engine.COURSE
import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.Exercise
import com.bigpapituna.sharpears.engine.Practice
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.theory.PopVisual
import com.bigpapituna.sharpears.engine.theory.Scene

/**
 * 2.20: one proving lesson per string instrument (the strings branch's walk), played through the fretboard lane. The real
 * courses (engine/strings/CourseUkulele.kt and CourseGuitar.kt, 20 and 24 lessons) come from the content branch.
 */
val UKE_PROOF = CourseLesson("uke-proof", "Your first ukulele chord", "The four strings, then the C chord, strummed.", listOf(
    Step(StepKind.READ, "", scenes = listOf(
        Scene("A ukulele has four strings: G, C, E and A. On the screen the A string is on top, the way tab writes it.", PopVisual(listOf("G", "C", "E", "A"), 900, listOf(listOf(67), listOf(60), listOf(64), listOf(69)))),
        Scene("The G string is tuned high, above the C. That's what gives the ukulele its bright sound.", PopVisual(listOf("G", "C"), 1100, listOf(listOf(67), listOf(60)))),
        Scene("Put your third finger on the A string at the third fret and strum all four. That's C.", PopVisual(listOf("C"), 1200, listOf(listOf(60, 64, 67, 72)))),
    )).let { it.copy(text = it.scenes.joinToString(" ") { s -> s.caption }) },
    Step(StepKind.LISTEN, "Listen first: the four open strings, then the C chord twice.",
        Exercise(right = "G4:1 C4:1 E4:1 A4:1 C4+E4+G4+C5:2 C4+E4+G4+C5:2", bpm = 72.0, practice = Practice.RIGHT)),
    Step(StepKind.PLAY, "Your turn. Pluck each string where its dot lights up, then strum the C chord.",
        Exercise(right = "G4:1 C4:1 E4:1 A4:1 C4+E4+G4+C5:2 C4+E4+G4+C5:2", bpm = 72.0, practice = Practice.RIGHT)),
    Step(StepKind.PLAY, "Now four chords: C, A minor, F and G. The card in the corner shows each shape before it comes.",
        Exercise(right = "C4+E4+G4+C5:4 C4+E4+A4:4 C4+F4+A4:4 D4+G4+B4:4", bpm = 60.0, practice = Practice.RIGHT)),
))

val GTR_PROOF = CourseLesson("gtr-proof", "Your first guitar chord", "The six strings, then E minor, strummed.", listOf(
    Step(StepKind.READ, "", scenes = listOf(
        Scene("A guitar has six strings. From the thickest: E, A, D, G, B and E again, two octaves higher. The thin one is on top on the screen.",
            PopVisual(listOf("E", "A", "D", "G", "B", "E"), 800, listOf(listOf(40), listOf(45), listOf(50), listOf(55), listOf(59), listOf(64)))),
        Scene("E minor needs two fingers: the A and D strings at the second fret. Strum all six.", PopVisual(listOf("Em"), 1400, listOf(listOf(40, 47, 52, 55, 59, 64)))),
    )).let { it.copy(text = it.scenes.joinToString(" ") { s -> s.caption }) },
    Step(StepKind.LISTEN, "Listen first: the low E, the open strings up to the high E, then E minor.",
        Exercise(right = "E2:1 A2:1 D3:1 G3:1 B3:1 E4:1 E2+B2+E3+G3+B3+E4:2", bpm = 72.0, practice = Practice.RIGHT)),
    Step(StepKind.PLAY, "Your turn. Pluck each string as its dot lights up, then strum E minor.",
        Exercise(right = "E2:1 A2:1 D3:1 G3:1 B3:1 E4:1 E2+B2+E3+G3+B3+E4:2", bpm = 72.0, practice = Practice.RIGHT)),
    Step(StepKind.PLAY, "Now three chords: E minor, A minor and D. Watch the card for each shape.",
        Exercise(right = "E2+B2+E3+G3+B3+E4:4 A2+E3+A3+C4+E4:4 D3+A3+D4+F#4:4", bpm = 60.0, practice = Practice.RIGHT)),
))

// ponytail: placeholders the plan names (`COURSE_<SUBJECT>`); the content branch's CourseUkulele.kt and CourseGuitar.kt
// replace these two lines, and core's Courses.of(subject) replaces [Courses] (the integrator keeps theirs).
val COURSE_UKULELE: List<CourseLevel> by lazy { listOf(CourseLevel("uke-start", "Ukulele", "Your first chord.", listOf(UKE_PROOF))) }
val COURSE_GUITAR: List<CourseLevel> by lazy { listOf(CourseLevel("gtr-start", "Guitar", "Your first chord.", listOf(GTR_PROOF))) }

/** The course a lesson's instrument plays: the piano's [COURSE] without one. */
object Courses {
    fun of(inst: Instrument?): List<CourseLevel> = when (inst) {
        null -> COURSE
        Instrument.UKULELE -> COURSE_UKULELE
        Instrument.GUITAR -> COURSE_GUITAR
    }

    /** The level of [lesson]'s own course that holds it (an error for a lesson in none). */
    fun levelOf(lesson: CourseLesson): CourseLevel = of(Instrument.ofLesson(lesson.id)).first { lesson in it.lessons }

    /** A lesson of any course by its id (its prefix names the course), or null. */
    fun lesson(id: String): CourseLesson? = of(Instrument.ofLesson(id)).flatMap { it.lessons }.firstOrNull { it.id == id }
}
