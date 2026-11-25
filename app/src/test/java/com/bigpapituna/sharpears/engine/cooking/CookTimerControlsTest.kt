package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** cook-step 2: pause, resume, start again and "+1 min" on a step's timer, and where its system alarm goes with each (CookTimers). */
class CookTimerControlsTest {
    private val five = 300                      // the step's seconds
    private fun started(at: Long = 0L) = CookTimers.start(emptyList(), 2, five, "onion", at)
    private fun one(ts: List<KitchenTimer>) = ts.single { it.step == 2 }
    private fun alarm(ts: List<KitchenTimer>, now: Long) = CookTimers.alarmAt(one(ts), now)

    @Test fun aRunningTimersAlarmIsItsEnd() {
        val t = started()
        assertEquals(300_000L, alarm(t, 0))
        assertEquals(300_000L, CookTimers.leftMs(one(t), 0))
        assertEquals(listOf(one(t)), CookTimers.running(t, 100_000))
        assertNull("ended: no alarm", alarm(t, 300_000))
    }

    @Test fun pausingStandsTheClockAndTakesTheAlarmDown() {
        val p = CookTimers.act(started(), 2, TimerAction.PAUSE, five, 100_000)
        assertTrue(one(p).paused)
        assertNull("paused: the alarm is cancelled", alarm(p, 100_000))
        // The clock stands: 200 s left now and an hour later; it never ends, chimes, is said, put away or set an alarm again.
        for (now in listOf(100_000L, 150_000L, 3_700_000L)) assertEquals(200_000L, CookTimers.leftMs(one(p), now))
        val later = 10_000_000L
        assertTrue(CookTimers.due(p, later).isEmpty() && CookTimers.toRing(p, later).isEmpty())
        assertFalse(one(CookTimers.ack(p, later)).cleared || one(CookTimers.clear(p, 2, later)).cleared)
        assertTrue("no alarm set again after a recreate", CookTimers.running(p, later).isEmpty())
        assertEquals("still on the bar", 1, CookTimers.shown(p).size)
        // Pausing twice, or pausing an ended timer, changes nothing.
        assertEquals(p, CookTimers.act(p, 2, TimerAction.PAUSE, five, 200_000))
        val ended = started()
        assertEquals(ended, CookTimers.act(ended, 2, TimerAction.PAUSE, five, 400_000))
    }

    @Test fun resumingCountsOnFromNowAndSetsTheAlarmThere() {
        val p = CookTimers.act(started(), 2, TimerAction.PAUSE, five, 100_000)
        val r = CookTimers.act(p, 2, TimerAction.RESUME, five, 500_000)
        assertFalse(one(r).paused)
        assertEquals("200 s from the resume", 700_000L, one(r).endsAt)
        assertEquals("the alarm moves with it", 700_000L, alarm(r, 500_000))
        assertEquals(listOf(one(r)), CookTimers.running(r, 600_000))
        assertEquals(listOf(one(r)), CookTimers.toRing(r, 700_000))
        // Resuming one that counts already changes nothing.
        assertEquals(r, CookTimers.act(r, 2, TimerAction.RESUME, five, 600_000))
    }

    @Test fun aMinuteMoreAddsToTheTimeLeft() {
        val t = CookTimers.act(started(), 2, TimerAction.EXTEND, five, 100_000)
        assertEquals(360_000L, one(t).endsAt)
        assertEquals("the alarm a minute later", 360_000L, alarm(t, 100_000))
        // Paused, the minute goes on the time left; the alarm stays down until it counts again.
        val p = CookTimers.act(CookTimers.act(started(), 2, TimerAction.PAUSE, five, 100_000), 2, TimerAction.EXTEND, five, 120_000)
        assertEquals(260_000L, CookTimers.leftMs(one(p), 120_000))
        assertNull(alarm(p, 120_000))
        assertEquals(400_000L + 260_000L, alarm(CookTimers.act(p, 2, TimerAction.RESUME, five, 400_000), 400_000))
    }

    @Test fun aMinuteMoreBringsAnEndedTimerBackAsNew() {
        // Up at 300 s: chimed, said and put away (the cook tapped the screen).
        var t = started()
        t = CookTimers.rung(t, CookTimers.toRing(t, 300_000))
        t = CookTimers.said(t, CookTimers.due(t, 300_000))
        t = CookTimers.ack(t, 310_000)
        assertTrue(one(t).rung && one(t).said && one(t).cleared)
        assertNull(alarm(t, 320_000))
        val more = CookTimers.act(t, 2, TimerAction.EXTEND, five, 320_000)
        assertEquals("a minute from now, not from its old end", 380_000L, one(more).endsAt)
        assertEquals(380_000L, alarm(more, 320_000))
        assertFalse(one(more).rung || one(more).said || one(more).cleared)
        assertEquals("back on the bar", 1, CookTimers.shown(more).size)
        // It chimes, is said and alarms again at its new end.
        assertTrue(CookTimers.toRing(more, 379_999).isEmpty())
        assertEquals(1, CookTimers.toRing(more, 380_000).size)
        assertEquals(1, CookTimers.due(more, 380_000).size)
    }

    @Test fun startAgainIsTheStepsFullTimeFromNow() {
        val p = CookTimers.act(started(), 2, TimerAction.PAUSE, five, 100_000)
        for (from in listOf(started(), p, CookTimers.ack(CookTimers.rung(started(), CookTimers.toRing(started(), 300_000)), 301_000))) {
            val again = CookTimers.act(from, 2, TimerAction.RESTART, five, 900_000)
            assertEquals(1_200_000L, one(again).endsAt)
            assertEquals(1_200_000L, alarm(again, 900_000))
            assertFalse(one(again).paused || one(again).rung || one(again).said || one(again).cleared)
        }
        // A step with no seconds has nothing to start again.
        assertEquals(started(), CookTimers.act(started(), 2, TimerAction.RESTART, 0, 100_000))
    }

    @Test fun onlyThatStepsTimerChanges() {
        val two = CookTimers.start(started(), 5, 120, "rice", 50_000)
        for (a in TimerAction.entries) {
            val after = CookTimers.act(two, 2, a, five, 100_000)
            assertEquals(a.name, two.single { it.step == 5 }, after.single { it.step == 5 })
        }
        // And "how long" reads a paused timer's time left.
        val p = CookTimers.act(two, 2, TimerAction.PAUSE, five, 100_000)
        assertEquals("About 3 minutes left on the timer.", CookPace.howLong(CookStep("Soften the onion.", five, timer = true), 2, p, 1_000_000))
        assertEquals("a paused timer is not the next one up", "Another timer is up in about 1 minute.",
            CookPace.howLong(CookStep("Stir."), 3, p, 110_000))
    }
}
