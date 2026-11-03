package com.bigpapituna.sharpears.engine

import com.bigpapituna.sharpears.engine.tester.Retention
import com.bigpapituna.sharpears.engine.tester.TesterEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 2.9: a grown-up's finish screen names tomorrow's next thing (no gift), and the retention events carry the kind only. */
class TomorrowTest {
    @Test fun theLineNamesTheNextThingFromThePlan() {
        assertEquals("Tomorrow: the left hand of Twinkle", Tomorrow.line("Twinkle", "left", "Finger numbers"))
        assertEquals("Tomorrow: the right hand of Ode to Joy", Tomorrow.line("Ode to Joy", "right", null))
        assertEquals("Tomorrow: Minuet in G with both hands", Tomorrow.line("Minuet in G", "together", null))
        assertEquals("Tomorrow: Finger numbers", Tomorrow.line("Twinkle", null, "Finger numbers"))
        assertEquals("Tomorrow: Twinkle again", Tomorrow.line("Twinkle", null, null))
        assertNull(Tomorrow.line(null, "left", null))
        assertNull(Tomorrow.line(null, null, null))
    }

    /** 2.22.1, QA S-03: a ukulele or guitar finish names its own next lesson, never piano's plan; nothing at its road's end. */
    @Test fun anotherSubjectsFinishNamesItsOwnNextLesson() {
        val plan = { "Tomorrow: the right hand of Twinkle, Twinkle, Little Star" }
        assertEquals(plan(), Tomorrow.after("five-g", "Finger numbers", plan))
        val road = com.bigpapituna.sharpears.engine.subject.Courses.path(com.bigpapituna.sharpears.engine.subject.Subject.UKULELE)
        val first = road.lessons.first().second
        assertEquals("Tomorrow: ${road.after(first)!!.title}", Tomorrow.after(first.id, road.after(first)?.title, plan))
        assertEquals("Tomorrow: Strum the C chord", Tomorrow.after("gtr-chord-em", "Strum the C chord", plan))
        assertNull(Tomorrow.after("gtr-riff-roll", null, plan))
    }

    @Test fun retentionEventsCarryTheProfileKindOnly() {
        assertEquals(TesterEvent("comeback_shown", mapOf("profile_kind" to "kid")), Retention.event(Retention.COMEBACK_SHOWN, kid = true))
        assertEquals(TesterEvent("surprise_opened", mapOf("profile_kind" to "kid")), Retention.event(Retention.SURPRISE_OPENED, kid = true))
        assertEquals(mapOf("profile_kind" to "adult"), Retention.event(Retention.REST_DAY_USED, kid = false).props)
        assertEquals(listOf("comeback_shown", "comeback_played", "rest_day_used", "surprise_wrapped", "surprise_opened"), Retention.ALL)
        Retention.ALL.forEach { assertEquals(setOf("profile_kind"), Retention.event(it, kid = false).props.keys) }
    }
}
