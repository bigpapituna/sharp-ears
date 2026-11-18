package com.bigpapituna.sharpears.audio

import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import android.util.Log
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
import com.bigpapituna.sharpears.engine.voice.NarrationQueue
import com.bigpapituna.sharpears.engine.voice.NarrationSource
import com.bigpapituna.sharpears.engine.voice.NarrationUnit
import com.bigpapituna.sharpears.engine.voice.SpokenGroups
import com.bigpapituna.sharpears.ui.cooking.MediaHost
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * One hosted folder of recordings: the plain narrator's (PlainVoice, both builds) or one the build's extra registers. [token]:
 * who the takes are for now (null: nothing is fetched for the profile open, the wall); [folder]: the host folder for it; the
 * folder's bundled names; [pick]: the take a line plays among names.
 */
abstract class AudioHost(final override val tag: String) : NarrationSource {
    abstract override fun token(): Any?
    abstract fun folder(token: Any): String
    abstract fun bundled(token: Any): Set<String>
    abstract fun pick(key: String, token: Any, names: Set<String>): String?
    /** Every folder this host may have written (Settings' total and Clear). */
    abstract fun folders(): List<String>

    private val stores = ConcurrentHashMap<String, AudioStore>()
    private val manifests = ConcurrentHashMap<String, AudioManifest>()
    private val fetched = ConcurrentHashMap.newKeySet<String>()
    /** When the host was last asked for a folder's manifest and failed: asked again a minute later at most (offline). */
    private val failedAt = ConcurrentHashMap<String, Long>()

    fun store(folder: String): AudioStore? = Narration.root?.let { r -> stores.getOrPut(folder) { AudioStore(File(r, folder)) } }

    /** [folder]'s downloaded takes by name (empty before the first); read on the voice's worker thread too. */
    fun local(folder: String): Map<String, File> = store(folder)?.index().orEmpty()

    /** [folder]'s manifest: the host's once a start (kept whole when it parses), else the copy kept from before, else null. */
    fun manifest(folder: String): AudioManifest? {
        val dir = Narration.root ?: return null
        val path = folder + "audio.json"
        val mirror = TrendingCache(dir, path, MediaHost::fetch)
        val now = SystemClock.elapsedRealtime()
        if (folder !in fetched && BuildConfig.MEDIA_BASE_URL.isNotEmpty() && now - (failedAt[folder] ?: -RETRY_MS) >= RETRY_MS) {
            val m = MediaHost.fetch(path)?.let { b -> AudioManifest.parse(String(b, Charsets.UTF_8), folder)?.also { if (manifests[folder] != it) mirror.write(path, b) } }
            if (m != null) { fetched += folder; manifests[folder] = m } else failedAt[folder] = now
        }
        return kept(folder) ?: mirror.file(path)?.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }
            ?.let { AudioManifest.parse(it, folder) }?.also { manifests[folder] = it }
    }

    /** The manifest already read (no disk, no network): what a screen may ask while it composes. */
    fun kept(folder: String): AudioManifest? = manifests[folder]

    private fun keysOf(unit: NarrationUnit, m: AudioManifest?): List<String>? =
        unit.pack?.let { m?.packs?.get(it) } ?: unit.keys.takeIf { unit.pack == null }

    /**
     * Something of [unit] is not here for [token]: each line's take among the bundled, the downloaded and the manifest's names.
     * False: every line plays from the APK or the phone, or is recorded nowhere. Null: a line has no take here and no manifest
     * has been read yet to tell whether the host has one.
     */
    override fun missing(unit: NarrationUnit, token: Any): Boolean? {
        val folder = folder(token)
        val m = kept(folder)
        val keys = keysOf(unit, m) ?: return null
        val bundled = bundled(token)
        val local = local(folder).keys
        val names = HostedAudio.Union(HostedAudio.Union(bundled, local), m?.names.orEmpty())
        var unknown = false
        for (k in keys) {
            val name = pick(k, token, names)
            if (name == null) { if (m == null) unknown = true; continue }
            if (name !in bundled && name !in local) return true
        }
        return if (unknown) null else false
    }

    /**
     * Fetches [unit]'s takes for [token] (four at once), counting into [status]. True when every take wanted came in (or none
     * was wanted). The wall is asked again before each take: a profile switched, the coach turned off or the Heat changed stops
     * what is left. [yieldTo] before each take: a background fetch waits while a lesson's own lines come.
     */
    override suspend fun fetch(unit: NarrationUnit, token: Any, status: ((Int, Int) -> Unit)?, yieldTo: suspend () -> Unit): Boolean {
        val folder = folder(token)
        val m = manifest(folder) ?: return false
        val store = store(folder) ?: return false
        val keys = keysOf(unit, m) ?: return true
        val todo = HostedAudio.wanted(keys, m, bundled(token), store::has) { k, names -> pick(k, token, names) }
        if (todo.isEmpty()) return true
        Log.d(TAG, "narration: $tag ${unit.id} fetching ${todo.size} takes, ${HostedAudio.bytes(todo, m) / 1000} kB")
        val done = AtomicInteger()
        val failed = AtomicInteger()
        status?.invoke(0, todo.size)
        val four = Semaphore(4)
        coroutineScope {
            for (stem in todo) launch {
                four.withPermit {
                    yieldTo()
                    val ok = token() == token && store.fetch(stem, m.files.getValue(stem), m.remote(stem), MediaHost::fetch)
                    if (ok) done.incrementAndGet() else failed.incrementAndGet()
                    status?.invoke(done.get(), todo.size)
                }
            }
        }
        if (failed.get() > 0) Log.d(TAG, "narration: $tag ${unit.id} ${done.get()} of ${todo.size} in, ${failed.get()} to try again")
        return failed.get() == 0
    }

    fun bytes(): Long = folders().sumOf { store(it)?.bytes() ?: 0L }
    fun clear() { for (f in folders()) store(f)?.clear() }

    companion object { const val RETRY_MS = 60_000L }
}

/**
 * 2.33.0: the narration on the media host. A lesson, a Theory lesson or a recipe asks for its own lines as it opens
 * ([want]: LessonScreen and TheoryScreen through NarrationGate, the recipe page and the cook session), then the packs it needs;
 * the profile's own pack comes at its open ([open]: the kid skin's words for a kid, the shared feedback for a grown-up), the
 * games' when a game opens or on an unmetered network. Every registered [AudioHost] answers for its folder: the plain
 * narrator's always, the build's extra's only through its own wall. The queue (engine/voice/NarrationQueue.kt) puts the unit
 * being opened ahead of every pack and prefetch. Before a take is in, the line falls back as it always has (the phone's voice,
 * a kid reads, the kitchen shows it). Compose reads [status] and [bytes] as StateFlows: nothing here writes Compose state.
 */
object Narration {
    /** filesDir/media (MediaHost's mirror). */
    @Volatile var root: File? = null
        private set
    @Volatile private var context: Context? = null
    val hosts = CopyOnWriteArrayList<AudioHost>()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> Log.d(TAG, "narration: failed ($e)") })
    private val queue = NarrationQueue(scope, { hosts.toList() }, ::unmetered) { Log.d(TAG, it) }
    private val recent = ArrayDeque<NarrationUnit>()

    /** Each unit coming in, by "<host>|<unit id>" (NarrationQueue.Status). */
    val status: StateFlow<Map<String, NarrationQueue.Status>> get() = queue.status
    private val _bytes = MutableStateFlow(0L)
    /** The bytes kept by every host (Settings), read in the background at open and after each unit. */
    val bytes: StateFlow<Long> = _bytes

    fun bind(context: Context) {
        this.context = context.applicationContext
        root = File(context.filesDir, "media")
        if (PlainVoice !in hosts) hosts += PlainVoice
        warm(PlainVoice)
    }

    /** The build's extra adds its folder (once). */
    fun register(host: AudioHost) { if (host !in hosts) hosts += host; warm(host) }

    /** Reads a host's kept manifest and its downloads' listing in the background, so a lesson opening knows at once what it has. */
    private fun warm(host: AudioHost) = scope.launch {
        host.token()?.let { t -> val f = host.folder(t); host.manifest(f); host.local(f) }
        refreshBytes()
    }

    fun lesson(l: CourseLesson): NarrationUnit {
        val recipe = recipeIdOf(l.id)?.let(Recipes::find)
        if (recipe != null) return recipe(recipe)
        return NarrationUnit("lesson:${l.id}", SpokenGroups.keys(SpokenGroups.lesson(l)), listOf(COMMON), next = { nextLesson(l.id)?.let(::lesson) })
    }

    fun theory(l: TheoryLesson): NarrationUnit = NarrationUnit("theory:${l.id}", SpokenGroups.keys(SpokenGroups.theory(l)), listOf(COMMON))

    fun recipe(r: Recipe): NarrationUnit = NarrationUnit("recipe:${r.id}", SpokenGroups.keys(CookLines.of(r, Talks.of(r))), listOf(KITCHEN),
        next = { nextSkill(r.id)?.let(Recipes::find)?.let(::recipe) })

    fun pack(name: String): NarrationUnit = NarrationUnit(NarrationUnit.PACK + name, emptyList())

    /** The profile opened: its pack (the kid skin's words for a kid, the shared lines for a grown-up), the games' when unmetered. */
    fun open(kid: Boolean) {
        hosts.forEach(::warm)
        want(pack(if (kid) KID else COMMON))
        if (unmetered()) want(pack(GAMES), prefetch = true)
    }

    private fun on() = root != null && BuildConfig.MEDIA_BASE_URL.isNotEmpty()

    /** [unit]'s lines from every host that answers for the profile open: its own first, then its packs; a prefetch goes last. */
    fun want(unit: NarrationUnit, prefetch: Boolean = false) {
        if (!on()) return
        if (!prefetch) synchronized(recent) { recent.remove(unit); recent.addFirst(unit); while (recent.size > 3) recent.removeLast() }
        queue.want(unit, prefetch)
        scope.launch { kotlinx.coroutines.delay(2_000); refreshBytes() }
    }

    /** The Heat or how the extra talks to the player changed: the last units opened, for the new takes. */
    fun again() { synchronized(recent) { recent.toList() }.reversed().forEach { want(it) } }

    /** Something of [unit] is not on the phone (false: all here, nothing to wait for; null: not known yet). Reads no disk or network. */
    fun missing(unit: NarrationUnit): Boolean? = if (!on()) false else queue.missing(unit)

    fun pending(unit: NarrationUnit, map: Map<String, NarrationQueue.Status> = status.value) = queue.pending(unit, map)
    fun progress(unit: NarrationUnit, map: Map<String, NarrationQueue.Status> = status.value) = queue.progress(unit, map)

    /** The active network does not charge by the byte (Wi-Fi, mostly); false when there is none or it cannot be told. */
    fun unmetered(): Boolean = runCatching {
        val cm = context?.getSystemService(ConnectivityManager::class.java) ?: return false
        cm.activeNetwork != null && !cm.isActiveNetworkMetered
    }.getOrDefault(false)

    private fun refreshBytes() { _bytes.value = hosts.sumOf { runCatching { it.bytes() }.getOrDefault(0L) } }

    /** Settings' Clear: every downloaded recording goes; lessons and recipes fetch theirs again as they open. */
    fun clear() {
        queue.clear()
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
