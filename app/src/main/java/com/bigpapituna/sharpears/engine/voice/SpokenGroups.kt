package com.bigpapituna.sharpears.engine.voice

import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.theory.spokenNumerals
import com.bigpapituna.sharpears.engine.theory.spokenTheory
import com.bigpapituna.sharpears.engine.theory.TheoryLesson

/**
 * 2.33.0 (hosted narration): the lines one lesson says itself, worked out from the lesson as the screen says them, so a
 * lesson's recordings can come from the media host as it opens (HostedAudio.kt). The same parts SpokenCatalog.all lists per
 * lesson; everything the catalog has besides them (the feedback, the games, the cheers, the kid skin's words) is a shared pack
 * the manifest names. Android-free.
 */
object SpokenGroups {
    /** A course lesson's own lines (any subject, the Playground's too): each step whole, its scenes, and "Next: the lesson ...". */
    fun lesson(l: CourseLesson): List<String> = buildList {
        l.steps.forEach { step -> add(step.text.replace("\n\n", " ")); step.scenes.forEach { add(spokenTheory(it.say)) } }
        add("Next: the lesson ${spokenNumerals(l.title)}")
    }.map(SpokenCatalog::normalize).filter(String::isNotBlank).distinct()

    /** A Theory Academy lesson's own lines: its scenes, each quiz prompt and its explanation. */
    fun theory(l: TheoryLesson): List<String> = buildList {
        l.scenes.forEach { add(spokenTheory(it.say)) }
        l.quiz.forEach { add(spokenNumerals(it.prompt)); add(spokenNumerals(it.explain)) }
    }.map(SpokenCatalog::normalize).filter(String::isNotBlank).distinct()

    fun keys(lines: List<String>): List<String> = lines.map(SpokenCatalog::key).distinct()

    /**
     * 2.39.0: the lines that tell whether the coach narrates a lesson (audio/Voice.narrateOnly): its first [PROBES] own lines.
     * One of them recorded for the player means he narrates it, so a line of it he has not recorded is shown, not said; a
     * voice whose pack lacks the lesson (another subject's) leaves it to the normal voice, as before.
     */
    fun probes(l: CourseLesson): List<String> = lesson(l).take(PROBES)
    fun probes(l: TheoryLesson): List<String> = theory(l).take(PROBES)
    const val PROBES = 3
}
