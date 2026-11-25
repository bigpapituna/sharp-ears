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

    /**
     * cook-audit (session audit, "Ordinary kitchen talk is heard as Next"): a phrase that says not never moves on or answers
     * yes, a question about the next step reads it out, and "back" is a command of its own. Every phrase the tests above and
     * CookPlayTest and CookTwoTest already pin is here too, unchanged.
     */
    @Test fun aPhraseThatSaysNotNeverMovesOnAndBackIsACommand() {
        val table = listOf(
            // said not: never NEXT or YES
            "it's not done" to CookCommand.NOT_YET, "its not done" to CookCommand.NOT_YET, "not done yet" to CookCommand.NOT_YET,
            "not finished" to CookCommand.NOT_YET, "I'm not finished" to CookCommand.NOT_YET, "not ready yet" to CookCommand.NOT_YET,
            "it's not ready" to CookCommand.NOT_YET, "I'm not ready" to CookCommand.NOT_YET, "isn't done" to CookCommand.NOT_YET,
            "it isnt done" to CookCommand.NOT_YET, "don't go next" to CookCommand.NOT_YET, "dont go next" to CookCommand.NOT_YET,
            "it hasn't finished" to CookCommand.NOT_YET, "that's not okay" to CookCommand.NOT_YET, "never ready on time" to CookCommand.NOT_YET,
            "not yet" to CookCommand.NOT_YET, "Not yet." to CookCommand.NOT_YET, "no, not yet" to CookCommand.NOT_YET,
            "I can't wait" to CookCommand.NOT_YET,
            "I don't know" to null, "that's not it" to null, "don't go back" to null, "do not go back" to null,
            // the next step asked about, not asked for
            "what's the next step" to CookCommand.WHATS_NEXT, "what is the next step" to CookCommand.WHATS_NEXT,
            "whats the next step" to CookCommand.WHATS_NEXT, "what do I do next" to CookCommand.WHATS_NEXT,
            "What's next?" to CookCommand.WHATS_NEXT, "what is next" to CookCommand.WHATS_NEXT, "what comes next" to CookCommand.WHATS_NEXT,
            // back: four words at most
            "back" to CookCommand.BACK, "Back." to CookCommand.BACK, "go back" to CookCommand.BACK, "previous" to CookCommand.BACK,
            "previous step" to CookCommand.BACK, "go back a step" to CookCommand.BACK, "no, go back" to CookCommand.BACK,
            "put it back in the pan" to null, "the back of the spoon is coated" to null,
            // as before
            "Next" to CookCommand.NEXT, "next step" to CookCommand.NEXT, "okay I'm done" to CookCommand.NEXT, "done" to CookCommand.NEXT,
            "finished" to CookCommand.NEXT, "repeat that" to CookCommand.REPEAT, "say it again" to CookCommand.REPEAT,
            "How long?" to CookCommand.HOW_LONG, "how long until it's done" to CookCommand.HOW_LONG,
            "how long until it's not pink" to CookCommand.HOW_LONG,
            "yes" to CookCommand.YES, "yeah it's ready" to CookCommand.YES, "okay" to CookCommand.YES, "sure" to CookCommand.YES,
            "no, give it a minute" to CookCommand.NOT_YET, "nope" to CookCommand.NOT_YET, "almost" to CookCommand.NOT_YET,
            "yes chef" to CookCommand.YES_CHEF, "Yes, chef!" to CookCommand.YES_CHEF,
            "help" to CookCommand.HELP, "I need help" to CookCommand.HELP, "the stalks help each half hold its shape" to null,
            "swap" to CookCommand.SWAP, "let's swap" to CookCommand.SWAP, "swap turns please" to CookCommand.SWAP,
            "the onions look nice" to null, "abandoned" to null, "I know" to null, "first" to null, "salt" to null,
        )
        for ((heard, want) in table) assertEquals("\"$heard\"", want, CookCommand.of(heard))
        // A card's answers still come first, and BACK is not one of them.
        assertEquals(CookCommand.PICK_2, CookCommand.of("no", listOf(setOf("yes"), setOf("no"))))
        assertEquals(-1, CookCommand.BACK.pick); assertEquals(0, CookCommand.PICK_1.pick); assertEquals(3, CookCommand.PICK_4.pick)
    }

    /** cook-audit: a double tap is one Next, a look-back returns first, and the last step takes a second Next to finish. */
    @Test fun aDoubleTapIsOneNextAndTheLastStepAsksOnce() {
        // Taps at these times on a 3-step dish: how far the session gets (the session's own bookkeeping, as in next()).
        fun run(taps: List<Long>, steps: Int = 3, lookBackAt: Set<Long> = emptySet()): Pair<Int, Boolean> {
            var at = 0; var view = 0; var last = 0L; var armed = 0L; var finished = false
            for (t in taps) {
                if (t in lookBackAt) view = CookPace.back(view)
                when (CookPace.nextMove(last, armed, t, lookingBack = view != at, last = at == steps - 1)) {
                    NextMove.DROP -> {}
                    NextMove.RETURN -> { last = t; view = at }
                    NextMove.ARM -> { last = t; armed = t }
                    NextMove.MOVE -> { last = t; if (at == steps - 1) finished = true else { at++; view = at } }
                }
            }
            return at to finished
        }
        assertEquals("a double tap 150 ms apart is one Next", 1 to false, run(listOf(1_000, 1_150)))
        assertEquals("599 ms is still the same press", 1 to false, run(listOf(1_000, 1_599)))
        assertEquals("600 ms is a second Next", 2 to false, run(listOf(1_000, 1_600)))
        assertEquals("the last step's Next only arms the finish", 2 to false, run(listOf(1_000, 5_000, 9_000)))
        assertEquals("a second Next within 4 s finishes", 2 to true, run(listOf(1_000, 5_000, 9_000, 10_000)))
        assertEquals("a double tap on the last step does not finish", 2 to false, run(listOf(1_000, 5_000, 9_000, 9_200)))
        assertEquals("the arm lapses after 4 s and asks again", 2 to false, run(listOf(1_000, 5_000, 9_000, 13_500)))
        assertEquals("...and that second ask confirms", 2 to true, run(listOf(1_000, 5_000, 9_000, 13_500, 14_500)))
        // Back on step 2 shows step 1; Next then returns to step 2 and does not move on, the next Next does.
        assertEquals(1 to false, run(listOf(1_000, 5_000), lookBackAt = setOf(5_000)))
        assertEquals(2 to false, run(listOf(1_000, 5_000, 7_000), lookBackAt = setOf(5_000)))
        assertEquals("never before step 1", 0, CookPace.back(0))
        assertEquals(3, CookPace.back(4))
        assertFalse(CookPace.nextTooSoon(0, 100))
        assertTrue(CookPace.finishArmed(1_000, 4_999) && !CookPace.finishArmed(1_000, 5_000) && !CookPace.finishArmed(0, 10))
    }

    @Test fun chattyAsksWhenAStepShouldBeReady() {
        assertEquals(120, CookPace.askAfter(CookStep("t", 120)))
        assertEquals(45, CookPace.askAfter(CookStep("t", 120, checkIn = 45)))
        assertEquals("a quick step is not asked", 0, CookPace.askAfter(CookStep("t", 30)))
        assertEquals("a timer's step is asked when it ends", 0, CookPace.askAfter(CookStep("t", 600, timer = true)))
        assertEquals(CookTalk.CHATTY, CookTalk.of(null))
        assertEquals(CookTalk.QUIET, CookTalk.of("quiet"))
    }

    /** cook-audit extra (session audit S2): "Is it ready?" did not expire, so "okay" minutes later moved the cook on. */
    @Test fun aQuestionExpiresTwentySecondsAfterTheVoiceStops() {
        // Asked at 100 s; the voice read the question (and a tip after it) until 108 s.
        assertFalse("not while it is being said", CookPace.askExpired(100_000, 108_000, 108_000))
        assertFalse(CookPace.askExpired(100_000, 108_000, 127_999))
        assertTrue("20 s after the voice stopped", CookPace.askExpired(100_000, 108_000, 128_000))
        assertTrue("a voice that stopped before the ask: from the ask", CookPace.askExpired(100_000, 90_000, 120_000))
        assertFalse("no question asked yet", CookPace.askExpired(0, 0, 999_999))
        // Answered "yes" within the window still counts; a stray "okay" after it is just a word (the session needs asking).
        assertEquals(CookCommand.YES, CookCommand.of("okay"))
    }

    /** cook-audit extra (session S3): the bolognese's step 11 is a 40-minute simmer; step 12 (the pasta pot) is done meanwhile. */
    @Test fun aStepLeftWhileItsTimerRunsIsNotRushing() {
        val simmer = KitchenTimer(10, "sauce", endsAt = 40 * 60_000L)
        assertNull("left 30 s in, its timer running: not graded", CookPace.graded(30_000, 2400, 10, listOf(simmer), 30_000))
        assertEquals("another step's timer does not count", Pace.EARLY, CookPace.graded(30_000, 2400, 9, listOf(simmer), 30_000))
        assertEquals("its timer ended: graded as before", Pace.ON_TIME, CookPace.graded(41 * 60_000L, 2400, 10, listOf(simmer), 41 * 60_000L))
        assertEquals(Pace.LATE, CookPace.graded(90 * 60_000L, 2400, 10, listOf(simmer), 90 * 60_000L))
        // So moving on through a dish's long timers as written never caps it at 2 stars for rushing.
        val paces = listOf(Pace.ON_TIME, CookPace.graded(30_000, 2400, 10, listOf(simmer), 30_000), Pace.ON_TIME)
        assertFalse(CookPace.rushed(paces)); assertEquals(3, CookPace.stars(paces))
    }

    @Test fun howLongAndTheClock() {
        // 2.22.1 (review R-10): from the timers themselves, the step shown's own, else the one ending soonest.
        val timed = CookStep("t", 180, timer = true)
        val onion = CookTimers.start(emptyList(), 2, 180, "onion", now = 0)
        assertEquals("About 3 minutes left on the timer.", CookPace.howLong(timed, 2, onion, 0))
        assertEquals("About 30 seconds left on the timer.", CookPace.howLong(timed, 2, onion, 150_000))
        assertEquals("The timer is up.", CookPace.howLong(timed, 2, onion, 181_000))
        assertEquals("This step takes about 50 seconds.", CookPace.howLong(CookStep("t", 45), 3, onion, 10_000))
        assertEquals("an untimed step while the onion's runs", "Another timer is up in about 2 minutes.", CookPace.howLong(CookStep("t"), 3, onion, 60_000))
        assertEquals("Take as long as you need.", CookPace.howLong(CookStep("t"), 3, onion, 181_000))
        assertEquals("Take as long as you need.", CookPace.howLong(CookStep("t"), 0, emptyList(), 10_000))
        assertEquals("4:05", CookPace.clock(245_000)); assertEquals("0:01", CookPace.clock(1))
    }

    /** 2.27.2: the times the voice says are a fixed set (Liam records each one), the nearest of them to the time. */
    @Test fun spokenTimesAreAFixedSet() {
        assertEquals("10 seconds", CookPace.words(1)); assertEquals("50 seconds", CookPace.words(45_000)); assertEquals("1 minute", CookPace.words(51_000))
        assertEquals("1 minute", CookPace.words(89_000)); assertEquals("2 minutes", CookPace.words(91_000)); assertEquals("20 minutes", CookPace.words(1_200_000))
        assertEquals("25 minutes", CookPace.words(1_500_000)); assertEquals("55 minutes", CookPace.words(3_400_000)); assertEquals("1 hour", CookPace.words(3_600_000))
        assertEquals("an hour and a half", CookPace.words(5_400_000)); assertEquals("4 hours", CookPace.words(14_400_000))
        assertEquals("2 and a half hours", CookPace.words(9_000_000)); assertEquals("6 hours", CookPace.words(86_400_000))
        assertEquals(43, (1..7 * 3600).map { CookPace.words(it * 1000L) }.distinct().size)
    }
}
