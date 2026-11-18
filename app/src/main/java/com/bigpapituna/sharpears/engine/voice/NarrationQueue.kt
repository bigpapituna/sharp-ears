package com.bigpapituna.sharpears.engine.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 2.33.0 (hosted narration): what is fetched together. [id] "lesson:<id>", "theory:<id>", "recipe:<id>" or "pack:<name>";
 * [keys] the lines' keys (a pack's come from the manifest); [packs] the shared packs it needs, fetched after it; [next] what
 * to prefetch once it is in, on an unmetered network only.
 */
data class NarrationUnit(val id: String, val keys: List<String>, val packs: List<String> = emptyList(), val next: (() -> NarrationUnit?)? = null) {
    override fun equals(other: Any?) = other is NarrationUnit && other.id == id
    override fun hashCode() = id.hashCode()
    val pack: String? get() = id.takeIf { it.startsWith(PACK) }?.removePrefix(PACK)
    companion object { const val PACK = "pack:" }
}

/** One folder of hosted recordings as the queue sees it (audio/Narration.kt's AudioHost; fakes in NarrationQueueTest). */
interface NarrationSource {
    val tag: String
    /** Who the takes are for now; null: nothing is fetched for the profile open (the wall). */
    fun token(): Any?
    /** [unit]'s takes not here yet for [token]: false when none is missing, null when that cannot be told yet (no manifest kept). */
    fun missing(unit: NarrationUnit, token: Any): Boolean?
    /**
     * Fetches [unit]'s takes for [token], [status] hearing done of total; [yieldTo] is awaited before each take (a background
     * fetch gives way to a lesson opening). True when every take wanted came in, or none was wanted. Never throws to the queue.
     */
    suspend fun fetch(unit: NarrationUnit, token: Any, status: ((Int, Int) -> Unit)?, yieldTo: suspend () -> Unit): Boolean
}

/**
 * The narration queue (NarrationQueueTest), Android-free: two lanes. The foreground lane is the lesson, Theory lesson or
 * recipe being opened, newest first; the background lane is the shared packs and the prefetches, which give way, take by take,
 * whenever the foreground has work. [status] is a StateFlow (written from any thread, collected by the screens), so no Compose
 * state is ever written off the main thread or during composition.
 */
class NarrationQueue(
    private val scope: CoroutineScope,
    private val sources: () -> List<NarrationSource>,
    private val unmetered: () -> Boolean,
    private val log: (String) -> Unit = {},
) {
    /** A unit coming in for a source, keyed "<tag>|<unit id>": done of total; [failed] some did not (tried again at the next open). */
    data class Status(val done: Int, val total: Int, val failed: Boolean = false, val checking: Boolean = false)

    private val _status = MutableStateFlow<Map<String, Status>>(emptyMap())
    val status: StateFlow<Map<String, Status>> = _status

    private class Job(val source: NarrationSource, val unit: NarrationUnit, val prefetch: Boolean)
    private val fg = ArrayDeque<Job>()
    private val bg = ArrayDeque<Job>()
    private var fgRunning = false
    private var bgRunning = false
    @Volatile private var fgActive = 0

    /** The foreground has work waiting or under way: background takes wait. */
    fun foregroundBusy(): Boolean = synchronized(this) { fg.isNotEmpty() } || fgActive > 0

    private suspend fun yieldToForeground() { while (foregroundBusy()) delay(50) }

    /**
     * [unit] from every source that answers for the profile open. Its own lines go to the foreground lane, ahead of everything;
     * its packs to the front of the background lane; a [prefetch] to the background lane's end.
     */
    fun want(unit: NarrationUnit, prefetch: Boolean = false) {
        var startFg = false
        var startBg = false
        synchronized(this) {
            for (s in sources()) {
                if (s.token() == null) continue
                val own = Job(s, unit, prefetch)
                val packs = unit.packs.map { Job(s, NarrationUnit(NarrationUnit.PACK + it, emptyList()), prefetch) }
                if (prefetch) {
                    for (j in listOf(own) + packs) if ((fg + bg).none { it.source == s && it.unit == j.unit }) bg.addLast(j)
                    continue
                }
                if (unit.pack == null) {
                    fg.removeAll { it.source == s && it.unit == unit }
                    bg.removeAll { it.source == s && it.unit == unit }
                    fg.addFirst(own)
                    _status.update { it + ("${s.tag}|${unit.id}" to Status(0, 0, checking = true)) }
                } else {
                    bg.removeAll { it.source == s && it.unit == unit }
                    bg.addFirst(own)
                }
                for (j in packs.reversed()) { bg.removeAll { it.source == s && it.unit == j.unit }; bg.addFirst(j) }
            }
            if (!fgRunning && fg.isNotEmpty()) { fgRunning = true; startFg = true }
            if (!bgRunning && bg.isNotEmpty()) { bgRunning = true; startBg = true }
        }
        if (startFg) scope.launch { drain(foreground = true) }
        if (startBg) scope.launch { drain(foreground = false) }
    }

    private suspend fun drain(foreground: Boolean) {
        while (true) {
            val job = synchronized(this) {
                val q = if (foreground) fg else bg
                q.removeFirstOrNull()?.also { if (foreground) fgActive++ } ?: run { if (foreground) fgRunning = false else bgRunning = false; null }
            } ?: break
            try { run(job, foreground) } finally { if (foreground) synchronized(this) { fgActive-- } }
        }
    }

    private suspend fun run(job: Job, foreground: Boolean) {
        val s = job.source
        val key = "${s.tag}|${job.unit.id}"
        val token = s.token()
        if (token == null || (job.prefetch && !unmetered())) { _status.update { it - key }; return }
        val shown = foreground && !job.prefetch
        val ok = runCatching {
            s.fetch(job.unit, token, if (shown) { d, t -> _status.update { it + (key to Status(d, t)) } } else null,
                if (foreground) ({}) else ::yieldToForeground)
        }.onFailure { log("narration: ${s.tag} ${job.unit.id} failed ($it)") }.getOrDefault(false)
        if (shown) _status.update { if (ok) it - key else it + (key to (it[key] ?: Status(0, 0)).copy(failed = true, checking = false)) }
        if (ok && !job.prefetch) job.unit.next?.invoke()?.let { want(it, prefetch = true) }
    }

    /** [unit] is still coming in for the profile open (a source checking or fetching it, not failed). */
    fun pending(unit: NarrationUnit, map: Map<String, Status> = status.value): Boolean =
        map.any { (k, s) -> k.substringAfter('|') == unit.id && !s.failed }

    /** Done of total over every source for [unit] in [map], or null when nothing of it is coming in. */
    fun progress(unit: NarrationUnit, map: Map<String, Status> = status.value): Status? =
        map.filterKeys { it.substringAfter('|') == unit.id }.values.takeIf { it.isNotEmpty() }
            ?.let { s -> Status(s.sumOf { it.done }, s.sumOf { it.total }, failed = s.any { it.failed }, checking = s.any { it.checking }) }

    /** Something of [unit] is missing for a source that answers now: false when all is here, null when it cannot be told yet. */
    fun missing(unit: NarrationUnit): Boolean? {
        var unknown = false
        for (s in sources()) {
            val t = s.token() ?: continue
            when (runCatching { s.missing(unit, t) }.getOrNull()) { true -> return true; null -> unknown = true; false -> {} }
        }
        return if (unknown) null else false
    }

    /** Settings' Clear: nothing waits any more. */
    fun clear() { synchronized(this) { fg.clear(); bg.clear() }; _status.value = emptyMap() }
}
