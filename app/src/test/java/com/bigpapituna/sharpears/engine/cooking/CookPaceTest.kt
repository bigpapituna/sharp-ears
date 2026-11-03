package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The session's grading: pace against the step's seconds, the stars, the check-in and the spoken commands. */
class CookPaceTest {
    @Test fun paceIsOnTimeFromHalfToTwiceTheStepsTime() {
        assertNull("untimed", CookPace.of(5_000, 0))
        assertEquals(Pace.EARLY, CookPace.of(29_999, 60))
        assertEquals(Pace.ON_TIME, CookPace.of(30_000, 60))
        assertEquals(Pace.ON_TIME, CookPace.of(60_000, 60))
        assertEquals(Pace.ON_TIME, CookPace.of(120_000, 60))
        assertEquals(Pace.LATE, CookPace.of(120_001, 60))
    }

    @Test fun starsCountTheStepsOverDouble() {
        assertEquals(3, CookPace.stars(listOf(Pace.EARLY, null, Pace.ON_TIME)))
        assertEquals(2, CookPace.stars(listOf(Pace.LATE, Pace.ON_TIME)))
        assertEquals(1, CookPace.stars(listOf(Pace.LATE, Pace.LATE)))
        // 2.22.1 (QA K-08): every step tapped through in seconds was 3 stars and "Every step on time."
        val rushed = listOf(Pace.EARLY, Pace.EARLY, null, Pace.ON_TIME, Pace.EARLY)
        assertTrue(CookPace.rushed(rushed))
        assertEquals(2, CookPace.stars(rushed))
        assertTrue(!CookPace.finish(2, rushed = true).contains("on time") && !CookPace.finish(2, rushed = true).contains("ran long"))
        assertEquals("That's it. Every step on time.", CookPace.finish(3))
        // The score LessonStars reads back as the same stars (90 and up three, 60 and up two).
        assertTrue(CookPace.score(3) >= 90); assertTrue(CookPace.score(2) in 60..89); assertTrue(CookPace.score(1) < 60)
    }

    @Test fun theCheckInComesOnceAfterItsQuietSeconds() {
        assertFalse(CookPace.checkInDue(29_999, 30, asked = false))
        assertTrue(CookPace.checkInDue(30_000, 30, asked = false))
        assertFalse(CookPace.checkInDue(90_000, 30, asked = true))
        assertFalse("never", CookPace.checkInDue(90_000, 0, asked = false))
    }

    @Test fun commands() {
        assertEquals(CookCommand.NEXT, CookCommand.of("Next"))
        assertEquals(CookCommand.NEXT, CookCommand.of("okay I'm done"))
        assertEquals(CookCommand.REPEAT, CookCommand.of("repeat that"))
        assertEquals(CookCommand.REPEAT, CookCommand.of("say it again"))
        assertEquals(CookCommand.HOW_LONG, CookCommand.of("How long?"))
        assertEquals(CookCommand.HOW_LONG, CookCommand.of("how long until it's done"))
        assertNull(CookCommand.of("the onions look nice"))
        assertNull("a word inside another is not it", CookCommand.of("abandoned"))
        // 2.22: the answers to the coach's question.
        assertEquals(CookCommand.YES, CookCommand.of("yeah it's ready"))
        assertEquals(CookCommand.NOT_YET, CookCommand.of("not yet"))
        assertEquals(CookCommand.NOT_YET, CookCommand.of("no, give it a minute"))
        assertNull("know is not no", CookCommand.of("I know"))
    }

    @Test fun chattyAsksWhenAStepShouldBeReady() {
        assertEquals(120, CookPace.askAfter(CookStep("t", 120)))
        assertEquals(45, CookPace.askAfter(CookStep("t", 120, checkIn = 45)))
        assertEquals("a quick step is not asked", 0, CookPace.askAfter(CookStep("t", 30)))
        assertEquals("a timer's step is asked when it ends", 0, CookPace.askAfter(CookStep("t", 600, timer = true)))
        assertEquals(CookTalk.CHATTY, CookTalk.of(null))
        assertEquals(CookTalk.QUIET, CookTalk.of("quiet"))
    }

    @Test fun howLongAndTheClock() {
        // 2.22.1 (review R-10): from the timers themselves, the step shown's own, else the one ending soonest.
        val timed = CookStep("t", 180, timer = true)
        val onion = CookTimers.start(emptyList(), 2, 180, "onion", now = 0)
        assertEquals("About 3 minutes left on the timer.", CookPace.howLong(timed, 2, onion, 0))
        assertEquals("About 30 seconds left on the timer.", CookPace.howLong(timed, 2, onion, 150_000))
        assertEquals("The timer is up.", CookPace.howLong(timed, 2, onion, 181_000))
        assertEquals("This step takes about 45 seconds.", CookPace.howLong(CookStep("t", 45), 3, onion, 10_000))
        assertEquals("an untimed step while the onion's runs", "The onion has about 2 minutes left.", CookPace.howLong(CookStep("t"), 3, onion, 60_000))
        assertEquals("Take as long as you need.", CookPace.howLong(CookStep("t"), 3, onion, 181_000))
        assertEquals("Take as long as you need.", CookPace.howLong(CookStep("t"), 0, emptyList(), 10_000))
        assertEquals("4:05", CookPace.clock(245_000)); assertEquals("0:01", CookPace.clock(1))
    }
}
