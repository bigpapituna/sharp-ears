package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** 2.21: several kitchen timers at once: started once per step, kept running past Next, each announced once, by name. */
class CookTimersTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    /**
     * cook-audit item 5: a timer chimes once as it ends, whatever the voice does: an interrupting tap that cleared the spoken
     * line's queue, or the voice switched off, does not stop it; its chip says "Time's up" until the cook has seen the screen.
     */
    @Test fun aTimerChimesAtOnceAndStaysUpUntilSeen() {
        var t = CookTimers.start(emptyList(), 2, 60, "rice", now = 0)
        t = CookTimers.start(t, 4, 300, "sauce", now = 10_000)
        assertEquals("nothing yet", emptyList<KitchenTimer>(), CookTimers.toRing(t, 59_999))
        // The rice ends while the voice is busy: the line waits (said stays false), the chime does not.
        val ring = CookTimers.toRing(t, 60_000)
        assertEquals(listOf(2), ring.map { it.step })
        t = CookTimers.rung(t, ring)
        assertEquals("chimes once", emptyList<KitchenTimer>(), CookTimers.toRing(t, 61_000))
        assertEquals("the spoken line still comes after", listOf(2), CookTimers.due(t, 61_000).map { it.step })
        // The chip stays up (an interrupting tap that drops the queued line changes nothing here) until the cook is seen to act.
        assertEquals(listOf(2, 4), CookTimers.shown(t).map { it.step })
        assertEquals("Time's up", CookTimers.UP)
        t = CookTimers.ack(t, 62_000)
        assertEquals("seen: off the bar, the running one stays", listOf(4), CookTimers.shown(t).map { it.step })
        assertTrue("ack never puts away a running timer", !t.single { it.step == 4 }.cleared)
        // The sauce, later: its own chime, once.
        assertEquals(listOf(4), CookTimers.toRing(t, 900_000).map { it.step })
        assertEquals(emptyList<KitchenTimer>(), CookTimers.toRing(CookTimers.rung(t, CookTimers.toRing(t, 900_000)), 900_250))
    }

    /** cook-audit item 6: the timers that hold an alarm, and the notification's words. */
    @Test fun runningTimersHoldAnAlarmAndItSaysWhichStep() {
        var t = CookTimers.start(emptyList(), 2, 60, "rice", now = 0)
        t = CookTimers.start(t, 4, 300, null, now = 10_000)
        assertEquals("both counting", listOf(2, 4), CookTimers.running(t, 59_999).map { it.step })
        assertEquals("the rice is up: no alarm left to set for it", listOf(4), CookTimers.running(t, 60_000).map { it.step })
        assertEquals(emptyList<KitchenTimer>(), CookTimers.running(t, 310_000))
        assertEquals("Rice, step 3", CookTimers.alarmText(2, CookTimers.label(t[0])))
        assertEquals("Step 5", CookTimers.alarmText(4, CookTimers.label(t[1])))
        assertEquals("a name already with its step", "Steaks, step 6", CookTimers.alarmText(5, "Steaks, step 6"))
        assertEquals("Step 1", CookTimers.alarmText(0, null))
    }

    @Test fun twoTimersRunAtOnceAndEachIsSaidOnce() {
        var t = CookTimers.start(emptyList(), 4, 360, "onion", now = 0)
        t = CookTimers.start(t, 4, 360, "onion", now = 50_000)          // back on step 5: not started again
        t = CookTimers.start(t, 6, 600, "tomatoes", now = 100_000)       // Next went on: the onion's keeps running
        t = CookTimers.start(t, 7, 0, null, now = 100_000)               // no time, no timer
        assertEquals(listOf(4, 6), CookTimers.shown(t).map { it.step })
        assertEquals(260_000L, CookTimers.leftMs(t[0], 100_000))
        assertEquals(emptyList<KitchenTimer>(), CookTimers.due(t, 359_999))
        val first = CookTimers.due(t, 360_000)
        assertEquals(listOf(4), first.map { it.step })
        t = CookTimers.said(t, first)
        assertEquals("said once", emptyList<KitchenTimer>(), CookTimers.due(t, 500_000))
        assertEquals(listOf(6), CookTimers.due(t, 700_000).map { it.step })
        assertEquals("2.27.2: by the step, a fixed set Liam records", "Time's up on step 5.", CookTimers.line(t[0]))
        assertEquals("Time's up on step 8.", CookTimers.line(KitchenTimer(7, null, 0)))
        assertEquals("Onion", CookTimers.label(t[0]))
        // Cleared from the bar only once it has ended; the running one stays.
        assertEquals(listOf(4, 6), CookTimers.shown(CookTimers.clear(t, 6, 400_000)).map { it.step })
        assertEquals(listOf(6), CookTimers.shown(CookTimers.clear(t, 4, 400_000)).map { it.step })
        assertEquals("ended ones first", listOf(4, 6), CookTimers.shown(t).map { it.step })
        assertEquals(0L, CookTimers.leftMs(t[0], 999_999))
    }

    @Test fun aTimedStepIsNamedByItsFood() {
        assertEquals("onion", CookTimers.shortName("Add the onion and carrot with a pinch of salt and cook until soft, about six minutes."))
        assertEquals("tomato paste", CookTimers.shortName("Stir in the tomato paste and cook for two minutes."))
        assertEquals("beef", CookTimers.shortName("Cook, stirring now and then, until the beef is browned with no pink left, about eight minutes."))
        assertEquals("risotto", CookTimers.shortName("Cover the pan and let the risotto rest for two minutes."))
        assertEquals("garlic", CookTimers.shortName("Stir in the garlic, paprika and cumin and cook for one minute."))
        assertEquals("steak", CookTimers.shortName("Take the steak out of the fridge and let it sit on the counter for twenty minutes."))
        assertNull(CookTimers.shortName("Turn the heat to low and simmer, partly covered, for forty minutes, stirring now and then."))
        assertNull(CookTimers.shortName("Simmer uncovered for ninety minutes."))
        // 2.22.1 (QA K-04): a heat's setting or a part of the food is not the food.
        assertNull(CookTimers.shortName("Cover the pot, turn the heat to the lowest setting, and cook for twelve minutes."))
        assertNull(CookTimers.shortName("Cook without moving for four minutes, until the skin is crisp and the flesh is opaque most of the way up."))
        assertEquals("mug", CookTimers.shortName("Let the mug stand for one minute."))
        // Every bundled timer gets a name or its step's number, never an empty or long one.
        for (r in Recipes.all) for (s in r.steps.filter { it.timer }) CookTimers.shortName(s.text)?.let { n ->
            assertTrue("${r.id}: \"$n\" from \"${s.text}\"", n.isNotBlank() && n.split(' ').size <= 3 && n.all { it.isLetter() || it == ' ' || it == '-' })
        }
    }

    /** 2.22.1 (review R-01): the running timers go into the session's saved state (a Bundle) and come back the same. */
    @Test fun theTimersSurviveTheSavedState() {
        var t = CookTimers.start(emptyList(), 4, 360, "onion", now = 1_000)
        t = CookTimers.said(CookTimers.start(t, 6, 60, null, now = 2_000), listOf(KitchenTimer(6, null, 0)))
        val bytes = java.io.ByteArrayOutputStream().also { java.io.ObjectOutputStream(it).use { o -> o.writeObject(ArrayList(t)) } }.toByteArray()
        @Suppress("UNCHECKED_CAST")
        val back = java.io.ObjectInputStream(bytes.inputStream()).use { it.readObject() } as List<KitchenTimer>
        assertEquals(t, back)
    }

    /** 2.22.1 (QA K-04): the steak's three timers read "Steaks" three times; a name already on the bar gets its step. */
    @Test fun twoTimersOnTheBarNeverShareAName() {
        var t = CookTimers.start(emptyList(), 4, 180, "steaks", now = 0)
        t = CookTimers.start(t, 5, 180, "steaks", now = 1_000)
        // 2.32.0 walk fix: "Chicken" beside "Chicken, step 6" read the same; both name their step now.
        assertEquals(listOf("Steaks, step 5", "Steaks, step 6"), t.map(CookTimers::label))
        assertEquals("a third joins them by its step", listOf("Steaks, step 5", "Steaks, step 6", "Steaks, step 7"),
            CookTimers.start(t, 6, 60, "steaks", now = 2_000).map(CookTimers::label))
        assertEquals("another food keeps its plain name", "Onion", CookTimers.label(CookTimers.start(t, 6, 60, "onion", now = 2_000).last()))
        assertEquals("Time's up on step 6.", CookTimers.line(t[1]))
        // Once the first is off the bar, the name is free again.
        t = CookTimers.start(CookTimers.clear(t, 4, 200_000).filter { it.step != 5 }, 6, 60, "steaks", now = 200_000)
        assertEquals("Steaks", CookTimers.label(t.last()))
    }
}
