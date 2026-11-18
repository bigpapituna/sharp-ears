package com.bigpapituna.sharpears.afterdark

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.Talks
import com.bigpapituna.sharpears.engine.cooking.TrendingCache
import com.bigpapituna.sharpears.ui.cooking.MediaHost
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * cook-audio (2.33.0) on the phone: a recipe's takes (CookAudio.kt) from the media host into filesDir/media/coach/<voice>/course,
 * when a grown-up with the coach on opens the recipe page or starts cooking ([want]), at the Heat and for the player set now;
 * again when the Heat or how the coach talks to them changes ([again]); the next skill on the Skills road after a recipe that
 * came in whole, on an unmetered network only. The narration finds a take in the bundled course first, then here
 * (VoicePacks.narration, CookAudio.pick); a line not here yet is shown, not said (the 2.27.2 rule), so cooking never waits on
 * the network. One recipe at a time (a new one cancels the one before; what came in is kept), four takes at once.
 */
internal object CookAudioHost {
    /** The recipe coming in ([prefetch]: the next lesson, not shown), [done] of [total] takes; [failed]: some did not come. */
    data class Progress(val recipe: String, val done: Int, val total: Int, val prefetch: Boolean, val failed: Boolean = false)

    val progress = mutableStateOf<Progress?>(null)
    /** The bytes kept (Settings), read in the background at open and after each recipe. */
    val bytes = mutableLongStateOf(0L)

    @Volatile private var context: Context? = null
    /** filesDir/media, MediaHost's mirror: the manifest at its host path, the takes under coach/<voice>/course. */
    @Volatile private var root: File? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> Log.d(TAG, "cook-audio: failed ($e)") })
    private val stores = ConcurrentHashMap<String, AudioStore>()
    private val manifests = ConcurrentHashMap<String, AudioManifest>()
    /** Voices whose manifest came from the host this start (asked again at the next start; a failed ask is tried at the next [want]). */
    private val fetched = ConcurrentHashMap.newKeySet<String>()
    private var job: Job? = null
    private var running: String? = null
    /** The recipe last opened (not a prefetch), for [again]. */
    @Volatile private var last: Recipe? = null

    fun open(context: Context) {
        this.context = context.applicationContext
        root = File(context.filesDir, "media")
        scope.launch { refreshBytes() }
    }

    private fun store(voice: String): AudioStore? = root?.let { r -> stores.getOrPut(voice) { AudioStore(File(r, "coach/$voice/course")) } }

    /** [voice]'s downloaded takes by course name (empty before the first recipe); read on the voice's worker thread too. */
    fun local(voice: String): Map<String, File> = store(voice)?.index().orEmpty()

    /**
     * [r] was opened or started: its takes for whoever is open now, unless the wall says no (CoachHost.fetchFor: a grown-up with
     * the coach on). A take already here or bundled is not asked; a failed one is asked again at the next [want].
     */
    fun want(r: Recipe) {
        val f = CoachHost.fetchFor() ?: return
        last = r
        val id = "${r.id} $f"
        synchronized(this) {
            if (job?.isActive == true && running == id) return
            job?.cancel()
            running = id
            job = scope.launch { fetch(r, f, prefetch = false) }
        }
    }

    /** The Heat or the player's answer changed: the recipe last opened, for the new takes. */
    fun again() { last?.let { want(it) } }

    private suspend fun fetch(r: Recipe, f: AudioFor, prefetch: Boolean) {
        val m = manifest(f.voice) ?: run { Log.d(TAG, "cook-audio: no manifest for ${f.voice}, ${r.id} says what is bundled"); return }
        val store = store(f.voice) ?: return
        val todo = CookAudio.wanted(CookAudio.keys(CookLines.of(r, Talks.of(r))), f, m, CoachHost.bundled(f.voice), store::has)
        if (todo.isEmpty()) {
            if (!prefetch) { progress.value = null; prefetchAfter(r, f) }
            return
        }
        if (prefetch && !unmetered()) run { Log.d(TAG, "cook-audio: ${r.id} not prefetched (metered network)"); return }
        Log.d(TAG, "cook-audio: ${r.id} ${if (prefetch) "prefetching" else "fetching"} ${todo.size} takes, ${CookAudio.bytes(todo, m) / 1000} kB (heat ${f.heat}, for ${f.forWho ?: "anyone"})")
        val done = AtomicInteger()
        val failed = AtomicInteger()
        progress.value = Progress(r.id, 0, todo.size, prefetch)
        val four = Semaphore(4)
        coroutineScope {
            for (stem in todo) launch {
                four.withPermit {
                    ensureActive()
                    // The wall at every take: a profile switched to a kid's, or the coach turned off, stops what is left.
                    val ok = CoachHost.fetchFor() == f && store.fetch(stem, m.files.getValue(stem), m.remote(stem), MediaHost::fetch)
                    if (ok) done.incrementAndGet() else failed.incrementAndGet()
                    progress.value = Progress(r.id, done.get(), todo.size, prefetch)
                }
            }
        }
        refreshBytes()
        Log.d(TAG, "cook-audio: ${r.id} ${done.get()} of ${todo.size} takes in" + if (failed.get() > 0) ", ${failed.get()} to try again" else "")
        progress.value = if (failed.get() > 0 && !prefetch) Progress(r.id, done.get(), todo.size, prefetch = false, failed = true) else null
        if (failed.get() == 0 && !prefetch) prefetchAfter(r, f)
    }

    /**
     * The next skill on the road after [r], on an unmetered network only, in the same job (a recipe opened meanwhile cancels it;
     * a prefetch prefetches nothing more). Its progress is not shown.
     */
    private suspend fun prefetchAfter(r: Recipe, f: AudioFor) {
        if (!unmetered()) return
        val next = CookAudio.nextSkill(r.id)?.let(Recipes::find) ?: return
        fetch(next, f, prefetch = true)
    }

    /**
     * [voice]'s manifest: the host's once a start (kept whole when it parses, TrendingCache.write), else the copy kept from
     * before; null when neither (no media host, offline the first time): the recipes say what is bundled.
     */
    private fun manifest(voice: String): AudioManifest? {
        val dir = root ?: return null
        val path = AudioManifest.path(voice)
        val mirror = TrendingCache(dir, path, MediaHost::fetch)
        if (voice !in fetched) MediaHost.fetch(path)?.let { b ->
            AudioManifest.parse(String(b, Charsets.UTF_8), voice)?.let { m ->
                fetched += voice
                if (manifests[voice] != m) mirror.write(path, b)
                manifests[voice] = m
            }
        }
        return manifests[voice] ?: mirror.file(path)?.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }
            ?.let { AudioManifest.parse(it, voice) }?.also { manifests[voice] = it }
    }

    /** The active network does not charge by the byte (Wi-Fi, mostly); false when there is none or it cannot be told. */
    private fun unmetered(): Boolean = runCatching {
        val cm = context?.getSystemService(ConnectivityManager::class.java) ?: return false
        cm.activeNetwork != null && !cm.isActiveNetworkMetered
    }.getOrDefault(false)

    private fun refreshBytes() { bytes.longValue = stores.keys.plus(CoachHost.voices().map { it.id }).distinct().sumOf { store(it)?.bytes() ?: 0L } }

    /** Settings' Clear: every downloaded take goes (a download under way stops); recipes fetch theirs again as they open. */
    fun clear() {
        synchronized(this) { job?.cancel(); running = null }
        progress.value = null
        scope.launch {
            for (v in stores.keys.plus(CoachHost.voices().map { it.id }).distinct()) store(v)?.clear()
            refreshBytes()
            Log.d(TAG, "cook-audio: cleared")
        }
    }
}
