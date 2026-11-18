package com.bigpapituna.sharpears.engine.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections

/**
 * 2.33.0 walk fixes: the narration queue (engine/voice/NarrationQueue.kt) with fake sources. Offline, a lesson's fetch that fails
 * at once neither throws nor holds the gate; a unit already on the phone is not waited for; the unit being opened goes ahead of
 * the packs and the prefetches, which give way take by take; a source whose wall says no (a kid, the coach off) is never asked.
 */
class NarrationQueueTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @After fun stop() = scope.cancel()

    private class Fake(override val tag: String, var token: Any? = "t", val takes: Map<String, Int> = emptyMap(),
                       val fail: Boolean = false, val boom: Boolean = false, val have: Boolean? = true) : NarrationSource {
        val log: MutableList<String> = Collections.synchronizedList(ArrayList())
        val asked: MutableList<String> = Collections.synchronizedList(ArrayList())
        fun done(): List<String> = synchronized(log) { log.toList() }
        fun calls(): List<String> = synchronized(asked) { asked.toList() }
        override fun token() = token
        override fun missing(unit: NarrationUnit, token: Any) = have?.not()
        override suspend fun fetch(unit: NarrationUnit, token: Any, status: ((Int, Int) -> Unit)?, yieldTo: suspend () -> Unit): Boolean {
            asked += unit.id
            if (boom) error("no network")
            if (fail) return false
            val n = takes[unit.id] ?: 0
            status?.invoke(0, n)
            for (i in 0 until n) { yieldTo(); delay(5); log += "${unit.id}#$i"; status?.invoke(i + 1, n) }
            return true
        }
    }

    private suspend fun until(what: String, ok: () -> Boolean) = withTimeout(5_000) { while (!ok()) delay(10) }.also { assertTrue(what, ok()) }

    @Test fun aFetchThatFailsAtOnceReleasesTheGateAndThrowsNothing() = runBlocking {
        for (src in listOf(Fake("voice", fail = true), Fake("coach", boom = true))) {
            val q = NarrationQueue(scope, { listOf(src) }, { false })
            val lesson = NarrationUnit("lesson:sit", listOf("k1"), listOf("common"))
            q.want(lesson)
            assertTrue("checking at once, so the gate knows to wait", q.pending(lesson))
            until("released") { !q.pending(lesson) }
            assertTrue("marked failed, tried again at the next open", q.progress(lesson)!!.failed)
            q.want(lesson)
            until("asked again") { src.calls().count { it == "lesson:sit" } == 2 }
        }
    }

    @Test fun aUnitAlreadyHereIsNotWaitedFor() {
        val q = NarrationQueue(scope, { listOf(Fake("voice", have = true), Fake("coach", token = null, have = false)) }, { false })
        assertEquals(false, q.missing(NarrationUnit("lesson:sit", listOf("k"))))
        val unknown = NarrationQueue(scope, { listOf(Fake("voice", have = null)) }, { false })
        assertNull("no manifest read yet: not known", unknown.missing(NarrationUnit("lesson:sit", listOf("k"))))
        val some = NarrationQueue(scope, { listOf(Fake("voice", have = false)) }, { false })
        assertEquals(true, some.missing(NarrationUnit("lesson:sit", listOf("k"))))
    }

    @Test fun theUnitBeingOpenedGoesAheadOfThePacksAndThePrefetches() = runBlocking {
        val src = Fake("voice", takes = mapOf("pack:games" to 200, "lesson:sit" to 8, "lesson:next" to 3))
        val q = NarrationQueue(scope, { listOf(src) }, { true })
        q.want(NarrationUnit("pack:games", emptyList()))
        until("the pack under way") { src.done().size >= 3 }
        val lesson = NarrationUnit("lesson:sit", listOf("k"), next = { NarrationUnit("lesson:next", listOf("k")) })
        q.want(lesson)
        until("the lesson in") { !q.pending(lesson) }
        val games = src.done().count { it.startsWith("pack:games") }
        assertTrue("the pack gave way: $games of 200 before the lesson's 8 were in", games < 40)
        assertEquals((0 until 8).map { "lesson:sit#$it" }, src.done().filter { it.startsWith("lesson:sit") })
        assertNull("shown progress gone once in", q.progress(lesson))
        until("the next lesson prefetched on an unmetered network") { src.done().count { it.startsWith("lesson:next") } == 3 }
    }

    @Test fun aPrefetchWaitsForAnUnmeteredNetwork() = runBlocking {
        val src = Fake("voice", takes = mapOf("lesson:next" to 2))
        val q = NarrationQueue(scope, { listOf(src) }, { false })
        q.want(NarrationUnit("lesson:next", listOf("k")), prefetch = true)
        delay(300)
        assertTrue("not fetched on a metered network", src.done().isEmpty())
        assertFalse("a prefetch never shows", q.pending(NarrationUnit("lesson:next", listOf("k"))))
    }

    @Test fun aSourceWhoseWallSaysNoIsNeverAsked() = runBlocking {
        // A kid's profile (or the coach off): the coach's source has no token, whatever voice the grown-up chose.
        val coach = Fake("coach", token = null, takes = mapOf("lesson:sit" to 2, "pack:common" to 2))
        val voice = Fake("voice", takes = mapOf("lesson:sit" to 2))
        val q = NarrationQueue(scope, { listOf(coach, voice) }, { true })
        val lesson = NarrationUnit("lesson:sit", listOf("k"), listOf("common"))
        q.want(lesson)
        until("the plain narrator's in") { voice.done().size == 2 && !q.pending(lesson) }
        delay(200)
        assertTrue("the coach was never asked: ${coach.calls()}", coach.calls().isEmpty())
        // Its token is read at every unit and every take: a source turned off mid-way stops (here: before it starts).
        coach.token = "liam"
        q.want(lesson)
        until("asked once its wall says yes") { "lesson:sit" in coach.calls() }
    }
}
