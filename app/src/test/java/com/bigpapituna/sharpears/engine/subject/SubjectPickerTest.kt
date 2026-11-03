package com.bigpapituna.sharpears.engine.subject

import com.bigpapituna.sharpears.engine.CoursePath
import com.bigpapituna.sharpears.engine.family.Audience
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.20 picker: the gallery's subjects per profile kind, and each subject's next lesson and count as Learn's road reads them. */
class SubjectPickerTest {
    private val grownUpPiano = CoursePath("basics")

    @Test fun theGalleryListsTheProfilesSubjects() {
        assertEquals(Subject.entries, SubjectPicker.shown(Audience.GROWN_UP))
        assertEquals(5, SubjectPicker.shown(Audience.GROWN_UP).size)
        assertEquals(listOf(Subject.PIANO, Subject.CHESS), SubjectPicker.shown(Audience.BIG_KID))
        assertTrue("a little kid has no gallery", SubjectPicker.shown(Audience.LITTLE_KID).isEmpty())
    }

    @Test fun eachSubjectsNextLessonIsItsRoadsFirstNotDone() {
        for (s in Subject.entries - Subject.PIANO) {
            val lessons = Courses.of(s).flatMap { it.lessons }
            assertEquals(s.id, lessons[0], SubjectPicker.next(s, grownUpPiano) { false })
            assertEquals(s.id, lessons[1], SubjectPicker.next(s, grownUpPiano) { it == lessons[0].id })
            // Another subject's progress never moves this one.
            assertEquals(s.id, lessons[0], SubjectPicker.next(s, grownUpPiano) { !it.startsWith(s.prefix) })
            assertNull(s.id, SubjectPicker.next(s, grownUpPiano) { true })
        }
    }

    @Test fun pianosNextIsThePersonsOwnRoad() {
        assertSame(grownUpPiano, SubjectPicker.path(Subject.PIANO, grownUpPiano))
        assertEquals(grownUpPiano.next { false }, SubjectPicker.next(Subject.PIANO, grownUpPiano) { false })
        val kid = CoursePath(com.bigpapituna.sharpears.engine.playground.PLAYGROUND_ID)
        assertEquals(kid.next { false }, SubjectPicker.next(Subject.PIANO, kid) { false })
    }

    @Test fun aCardCountsItsRoadAndNamesTheNextLesson() {
        val uke = Courses.of(Subject.UKULELE).flatMap { it.lessons }
        val c = SubjectPicker.card(Subject.UKULELE, grownUpPiano, { it == uke[0].id || it == "basics-1" })
        assertEquals(1, c.done)
        assertEquals(uke.size, c.total)
        assertEquals("1 of ${uke.size} lessons", c.line)
        assertEquals(uke[1], c.next)
        assertEquals(1f / uke.size, c.fraction, 1e-6f)
        val piano = SubjectPicker.card(Subject.PIANO, grownUpPiano, { false })
        assertEquals(grownUpPiano.counted.size, piano.total)
        assertEquals(0f, piano.fraction, 0f)
    }
}
