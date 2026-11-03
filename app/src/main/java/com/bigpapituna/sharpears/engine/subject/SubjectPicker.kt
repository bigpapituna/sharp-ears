package com.bigpapituna.sharpears.engine.subject

import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CoursePath
import com.bigpapituna.sharpears.engine.family.Audience

/**
 * 2.20 picker ("Badge + photo gallery", ui/Subjects.kt SubjectBadge and SubjectGallery): who gets the gallery, and each subject's
 * card in it (lessons done of its road, the next one), read the way Learn's road reads them.
 */
object SubjectPicker {
    /** The gallery's subjects: the profile's (Subject.forProfile), none with only one (a little kid: no badge, no gallery). */
    fun shown(audience: Audience): List<Subject> = Subject.forProfile(audience).takeIf { it.size > 1 }.orEmpty()

    /** A subject's road: piano's is the person's own [piano] path (placement, the kid pages), the others' their course as written. */
    fun path(subject: Subject, piano: CoursePath): CoursePath = if (subject == Subject.PIANO) piano else Courses.path(subject)

    /** The lesson Learn's road would start next for [subject] (CoursePath.next, as the road's Start); null once all are done. */
    fun next(subject: Subject, piano: CoursePath, done: (String) -> Boolean): CourseLesson? = path(subject, piano).next(done)

    /** One gallery card's numbers: [done] of [total] lessons on the road, and the [next] one. */
    data class Card(val subject: Subject, val done: Int, val total: Int, val next: CourseLesson?) {
        val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
        val line: String get() = "$done of $total lessons"
    }

    fun card(subject: Subject, piano: CoursePath, done: (String) -> Boolean, skipped: (String) -> Boolean = { false }): Card {
        val p = path(subject, piano)
        val counted = p.counted.filter { !skipped(it.id) }
        return Card(subject, counted.count { done(it.id) }, counted.size, p.next(done))
    }
}
