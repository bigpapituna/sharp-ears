package com.bigpapituna.sharpears.audio

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import com.bigpapituna.sharpears.BuildConfig
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.SKILL_GROUPS
import com.bigpapituna.sharpears.engine.cooking.Talks
import com.bigpapituna.sharpears.engine.cooking.TrendingCache
import com.bigpapituna.sharpears.engine.cooking.recipeIdOf
import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.subject.Subject
import com.bigpapituna.sharpears.engine.theory.TheoryLesson
import com.bigpapituna.sharpears.engine.voice.AudioManifest
import com.bigpapituna.sharpears.engine.voice.AudioStore
import com.bigpapituna.sharpears.engine.voice.HostedAudio
import com.bigpapituna.sharpears.engine.voice.SpokenGroups
import com.bigpapituna.sharpears.ui.cooking.MediaHost
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * 2.33.0 (hosted narration): what is fetched together. [id] "lesson:<id>", "theory:<id>", "recipe:<id>" or "pack:<name>";
 * [keys] the lines' keys (a pack's come from the manifest); [packs] the shared packs it needs, fetched after it; [next] what
 * to prefetch once it is in, on an unmetered network only.
 */
data class NarrationUnit(val id: String, val keys: List<String>, val packs: List<String> = emptyList(), val next: (() -> NarrationUnit?)? = null) {
    override fun equals(other: Any?) = other is NarrationUnit && other.id == id
    override fun hashCode() = id.hashCode()
}

/**
 * One hosted folder of recordings: the plain narrator's (PlainVoice, both builds) or one the build's extra registers. [token]:
 * who the takes are for now (null: nothing is fetched for the profile open, the wall); [folder]: the host folder for it; the
 * folder's bundled names; [pick]: the take a line plays among names.
 */
abstract class AudioHost(val tag: String) {
    abstract fun token(): Any?
    abstract fun folder(token: Any): String
    abstract fun bundled(token: Any): Set<String>
    abstract fun pick(key: String, token: Any, names: Set<String>): String?
    /** Every folder this host may have written (Settings' total and Clear). */
    abstract fun folders(): List<String>

    private val stores = ConcurrentHashMap<String, AudioStore>()
    private val manifests = ConcurrentHashMap<String, AudioManifest>()
    private val fetched = ConcurrentHashMap.newKeySet<String>()

    fun store(folder: String): AudioStore? = Narration.root?.let { r -> stores.getOrPut(folder) { AudioStore(File(r, folder)) } }

    /** [folder]'s downloaded takes by name (empty before the first); read on the voice's worker thread too. */
    fun local(folder: String): Map<String, File> = store(folder)?.index().orEmpty()

    /** [folder]'s manifest: the host's once a start (kept whole when it parses), else the copy kept from before, else null. */
    fun manifest(folder: String): AudioManifest? {
        val dir = Narration.root ?: return null
        val path = folder + "audio.json"
        val mirror = TrendingCache(dir, path, MediaHost::fetch)
        if (folder !in fetched && BuildConfig.MEDIA_BASE_URL.isNotEmpty()) MediaHost.fetch(path)?.let { b ->
            AudioManifest.parse(String(b, Charsets.UTF_8), folder)?.let { m ->
                fetched += folder
                if (manifests[folder] != m) mirror.write(path, b)
                manifests[folder] = m
            }
        }
        return manifests[folder] ?: mirror.file(path)?.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }
            ?.let { AudioManifest.parse(it, folder) }?.also { manifests[folder] = it }
    }

    /**
     * Fetches [keys] for [token] (four takes at once), counting into [status] (null: a prefetch, not shown). True when every
     * take wanted came in (or none was wanted). The wall is asked again before each take: a profile switched, the coach turned
     * off or the Heat changed stops what is left.
     */
    internal suspend fun fetch(keys: List<String>, token: Any, folder: String, status: ((Int, Int) -> Unit)?): Boolean {
        val m = manifest(folder) ?: return false
        val store = store(folder) ?: return false
        val bundled = bundled(token)
        val todo = HostedAudio.wanted(keys, m, bundled, store::has) { k, names -> pick(k, token, names) }
        if (todo.isEmpty()) return true
        Log.d(TAG, "narration: $tag fetching ${todo.size} takes, ${HostedAudio.bytes(todo, m) / 1000} kB")
        val done = AtomicInteger()
        val failed = AtomicInteger()
        status?.invoke(0, todo.size)
        val four = Semaphore(4)
        coroutineScope {
            for (stem in todo) launch {
                four.withPermit {
                    val ok = token() == token && store.fetch(stem, m.files.getValue(stem), m.remote(stem), MediaHost::fetch)
                    if (ok) done.incrementAndGet() else failed.incrementAndGet()
                    status?.invoke(done.get(), todo.size)
                }
            }
        }
        if (failed.get() > 0) Log.d(TAG, "narration: $tag ${done.get()} of ${todo.size} in, ${failed.get()} to try again")
        return failed.get() == 0
    }

    fun bytes(): Long = folders().sumOf { store(it)?.bytes() ?: 0L }
    fun clear() { for (f in folders()) store(f)?.clear() }
}

/**
 * 2.33.0: the narration on the media host. A lesson, a Theory lesson or a recipe asks for its own lines as it opens
 * ([want]: LessonScreen through NarrationGate, TheoryScreen, the recipe page and the cook session), then the packs it needs;
 * the profile's own pack comes at its open ([open]: the kid skin's words for a kid, the shared feedback for a grown-up), the
 * games' when a game opens or on an unmetered network. Every registered [AudioHost] answers for its folder: the plain
 * narrator's always, the build's extra's only through its own wall. One queue, newest first; a prefetch waits at its end.
 * Before a take is in, the line falls back as it always has (the phone's voice, a kid reads, the kitchen shows it).
 */
object Narration {
    /** filesDir/media (MediaHost's mirror). */
    @Volatile var root: File? = null
        private set
    @Volatile private var context: Context? = null
    val hosts = CopyOnWriteArrayList<AudioHost>()

    /** A unit coming in, by "<host>|<unit id>": done of total; [failed] some did not (it tries again at the next open). */
    data class Status(val done: Int, val total: Int, val failed: Boolean = false, val checking: Boolean = false)
    val status = mutableStateMapOf<String, Status>()
    /** The bytes kept by every host (Settings), read in the background at open and after each unit. */
    val bytes = mutableLongStateOf(0L)

    private class Job(val host: AudioHost, val unit: NarrationUnit, val prefetch: Boolean)
    private val queue = ArrayDeque<Job>()
    private var working = false
    private val recent = ArrayDeque<NarrationUnit>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> Log.d(TAG, "narration: failed ($e)") })

    fun bind(context: Context) {
        this.context = context.applicationContext
        root = File(context.filesDir, "media")
        if (PlainVoice !in hosts) hosts += PlainVoice
        scope.launch { refreshBytes() }
    }

    /** The build's extra adds its folder (once). */
    fun register(host: AudioHost) { if (host !in hosts) hosts += host }

    fun lesson(l: CourseLesson): NarrationUnit {
        val recipe = recipeIdOf(l.id)?.let(Recipes::find)
        if (recipe != null) return recipe(recipe)
        return NarrationUnit("lesson:${l.id}", SpokenGroups.keys(SpokenGroups.lesson(l)), listOf(COMMON), next = { nextLesson(l.id)?.let(::lesson) })
    }

    fun theory(l: TheoryLesson): NarrationUnit = NarrationUnit("theory:${l.id}", SpokenGroups.keys(SpokenGroups.theory(l)), listOf(COMMON))

    fun recipe(r: Recipe): NarrationUnit = NarrationUnit("recipe:${r.id}", SpokenGroups.keys(CookLines.of(r, Talks.of(r))), listOf(KITCHEN),
        next = { nextSkill(r.id)?.let(Recipes::find)?.let(::recipe) })

    fun pack(name: String): NarrationUnit = NarrationUnit("pack:$name", emptyList())

    /** The profile opened: its pack (the kid skin's words for a kid, the shared lines for a grown-up), the games' when unmetered. */
    fun open(kid: Boolean) {
        want(pack(if (kid) KID else COMMON))
        if (unmetered()) want(pack(GAMES), prefetch = true)
    }

    /** [unit]'s lines from every host that answers for the profile open, ahead of what waits; a prefetch goes last. */
    fun want(unit: NarrationUnit, prefetch: Boolean = false) {
        if (root == null || BuildConfig.MEDIA_BASE_URL.isEmpty()) return
        if (!prefetch) synchronized(recent) { recent.remove(unit); recent.addFirst(unit); while (recent.size > 3) recent.removeLast() }
        val start = synchronized(queue) {
            for (h in hosts) {
                if (h.token() == null) continue
                if (queue.any { it.host == h && it.unit == unit && (prefetch || !it.prefetch) }) continue
                val jobs = listOf(Job(h, unit, prefetch)) + unit.packs.map { Job(h, pack(it), prefetch) }
                if (prefetch) jobs.filter { j -> queue.none { it.host == h && it.unit == j.unit } }.forEach(queue::addLast)
                else {
                    for (j in jobs) queue.removeAll { it.host == h && it.unit == j.unit }
                    jobs.reversed().forEach(queue::addFirst)
                    if (unit.keys.isNotEmpty()) status["${h.tag}|${unit.id}"] = Status(0, 0, checking = true)
                }
            }
            (!working && queue.isNotEmpty()).also { if (it) working = true }
        }
        if (start) scope.launch { drain() }
    }

    /** The Heat or how the extra talks to the player changed: the last units opened, for the new takes. */
    fun again() { synchronized(recent) { recent.toList() }.reversed().forEach { want(it) } }

    /** [unit] is still coming in for the profile open (a host checking or fetching it). */
    fun pending(unit: NarrationUnit): Boolean = status.any { (k, s) -> k.substringAfter('|') == unit.id && !s.failed }

    /** Done of total over every host for [unit], or null when nothing of it is coming in; [Status.failed] when some did not. */
    fun progress(unit: NarrationUnit): Status? = status.filterKeys { it.substringAfter('|') == unit.id }.values.takeIf { it.isNotEmpty() }
        ?.let { s -> Status(s.sumOf { it.done }, s.sumOf { it.total }, failed = s.any { it.failed }, checking = s.any { it.checking }) }

    private suspend fun drain() {
        while (true) {
            val job = synchronized(queue) { queue.removeFirstOrNull() ?: run { working = false; null } } ?: break
            val h = job.host
            val key = "${h.tag}|${job.unit.id}"
            val token = h.token()
            if (token == null) { status.remove(key); continue }
            if (job.prefetch && !unmetered()) continue
            val folder = h.folder(token)
            val keys = job.unit.keys.ifEmpty { h.manifest(folder)?.packs?.get(job.unit.id.removePrefix("pack:")).orEmpty() }
            val show = !job.prefetch && job.unit.keys.isNotEmpty()
            val ok = runCatching { h.fetch(keys, token, folder, if (show) { d, t -> status[key] = Status(d, t) } else null) }.getOrDefault(false)
            if (show) { if (ok) status.remove(key) else status[key] = (status[key] ?: Status(0, 0)).copy(failed = true, checking = false) }
            refreshBytes()
            if (ok && !job.prefetch) job.unit.next?.invoke()?.let { want(it, prefetch = true) }
        }
    }

    /** The active network does not charge by the byte (Wi-Fi, mostly); false when there is none or it cannot be told. */
    fun unmetered(): Boolean = runCatching {
        val cm = context?.getSystemService(ConnectivityManager::class.java) ?: return false
        cm.activeNetwork != null && !cm.isActiveNetworkMetered
    }.getOrDefault(false)

    private fun refreshBytes() { bytes.longValue = hosts.sumOf { it.bytes() } }

    /** Settings' Clear: every downloaded recording goes; lessons and recipes fetch theirs again as they open. */
    fun clear() {
        synchronized(queue) { queue.clear() }
        status.clear()
        scope.launch { for (h in hosts) h.clear(); refreshBytes(); Log.d(TAG, "narration: cleared") }
    }

    /** The lesson after [id] on its subject's road (the course's order, one level into the next), or null: the last. */
    fun nextLesson(id: String): CourseLesson? = Courses.of(Subject.of(id)).flatMap { it.lessons }.let { all ->
        all.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { all.getOrNull(it + 1) }
    }

    /** The skill lesson after [id] on the Skills road (SKILL_GROUPS' order), or null: the last, or not a skill. */
    fun nextSkill(id: String): String? = SKILL_GROUPS.flatMap { it.ids }.let { road -> road.indexOf(id).takeIf { it >= 0 }?.let { road.getOrNull(it + 1) } }

    /** The packs the manifests name (scripts/stage_*_audio.py). */
    const val COMMON = "common"
    const val GAMES = "games"
    const val KID = "kid"
    const val KITCHEN = "kitchen"
}

/**
 * The plain narrator's recordings (assets/voice: the starter set; the rest on the host under voice/), in both builds and for
 * every profile, kids too: they are what a kid has always heard. A line plays its own recording, the bundled one first.
 */
object PlainVoice : AudioHost("voice") {
    const val FOLDER = "voice/"
    @Volatile var assets: Set<String> = emptySet()
    override fun token(): Any = FOLDER
    override fun folder(token: Any) = FOLDER
    override fun bundled(token: Any) = assets
    override fun pick(key: String, token: Any, names: Set<String>) = "$key.ogg".takeIf { it in names }
    override fun folders() = listOf(FOLDER)

    /** [key]'s recording as a path ClipPlayer plays: the APK's ("voice/<key>.ogg") or the downloaded file's; null: neither. */
    fun recording(key: String, bundled: Set<String>): String? =
        HostedAudio.find(bundled, local(FOLDER).keys) { "$key.ogg".takeIf { n -> n in it } }?.let { (name, inApk) ->
            if (inApk) "voice/$name" else local(FOLDER)[name]?.path
        }
}
