package com.bigpapituna.sharpears.ui.cooking

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.bigpapituna.sharpears.BuildConfig
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.cooking.ClipManifest
import com.bigpapituna.sharpears.engine.cooking.FeedRetry
import com.bigpapituna.sharpears.engine.cooking.FeedState
import com.bigpapituna.sharpears.engine.cooking.HostedClips
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.Talks
import com.bigpapituna.sharpears.engine.cooking.TrendingCache
import com.bigpapituna.sharpears.engine.cooking.TrendingManifest
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * 2.21: what the kitchen reads from the media host ([BuildConfig.MEDIA_BASE_URL], Roy's R2 bucket): the step photos
 * (cooking/steps/<file>.webp, out of the APK since 2.21) and the week's Trending recipes. Everything fetched is kept under
 * filesDir/media at the same path ([TrendingCache]'s mirror), so it is fetched once and is there offline. No media host
 * (an empty base): nothing is fetched, every step shows its recipe's photo and Tonight has no Trending shelf.
 */
object MediaHost {
    /** filesDir/media (MainActivity binds it at launch). */
    @Volatile var root: File? = null

    fun bind(context: Context) {
        root = File(context.filesDir, "media")
        Recipes.remoteRead = { id -> root?.let { TrendingCache(it, ::fetch).cached(id) ?: TrendingCache(it, TrendingManifest.LIBRARY, ::fetch).cached(id) } }
        // cook-talk: a restored lesson's talk file, from the mirror only (the feed fetches it with the recipe).
        Talks.remoteRead = { r -> root?.let { TrendingCache(it, ::fetch).cachedTalk(r) ?: TrendingCache(it, TrendingManifest.LIBRARY, ::fetch).cachedTalk(r) } }
    }

    /** Paths the host said it does not have (404): not asked again until the next start. */
    private val missing = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** 2.22.1 (review R-12): the most one fetch reads; a photo or a recipe is far under it, anything bigger is a mistake on the host. */
    const val MAX_BYTES = 8 * 1024 * 1024

    /** [path] read from the media host, or null (no host, no network, not there, over [MAX_BYTES]): the caller shows what it has. */
    fun fetch(path: String): ByteArray? {
        val base = BuildConfig.MEDIA_BASE_URL
        if (base.isEmpty() || !Recipes.safePath(path) || path in missing) return null
        return runCatching {
            val c = URL(base + path).openConnection() as HttpURLConnection
            c.connectTimeout = 5_000
            c.readTimeout = 10_000
            try {
                if (c.responseCode == HttpURLConnection.HTTP_NOT_FOUND) missing += path
                if (c.responseCode != HttpURLConnection.HTTP_OK) error("HTTP ${c.responseCode}")
                if (c.contentLengthLong > MAX_BYTES) error("${c.contentLengthLong} bytes, over $MAX_BYTES")
                c.inputStream.use { capped(it) }
            } finally { c.disconnect() }
        }.onSuccess { Log.d(TAG, "media: fetched $path, ${it.size} bytes") }
            .onFailure { Log.d(TAG, "media: $path not fetched (${it.message})") }.getOrNull()
    }

    /** [input] read whole, or an error past [MAX_BYTES] (a body with no length said). */
    private fun capped(input: java.io.InputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) return out.toByteArray()
            out.write(buf, 0, n)
            if (out.size() > MAX_BYTES) error("over $MAX_BYTES bytes")
        }
    }

    /** [path] as a file in the mirror: kept from before, else fetched now (off the main thread); null when neither. */
    suspend fun file(path: String): File? = withContext(Dispatchers.IO) {
        val dir = root ?: return@withContext null
        val cache = TrendingCache(dir, ::fetch)
        val f = cache.file(path) ?: return@withContext null
        // ponytail: two callers of one path (the prefetch and the step's own picture) may both download it, each into its own
        // temporary file (review R-11); a per-path Mutex here if that waste ever shows.
        if (!f.isFile) fetch(path)?.let { cache.write(path, it) }
        f.takeIf { it.isFile }
    }
}

/**
 * Pictures already decoded, by path: a shelf scrolled back and forth decodes each once. 2.22.1 (review R-12): sized by the
 * bitmaps' bytes (an eighth of the app's memory), not 48 of them whatever their size (a plate decodes to about 12 MB).
 */
private val decoded = object : LruCache<String, ImageBitmap>((Runtime.getRuntime().maxMemory() / 8).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

/** [f] decoded at most about [maxPx] on its long side, turned upright when a camera wrote its turn in the EXIF. */
// The platform's ExifInterface reads a file's orientation correctly from Android 9, the app's minimum: no androidx library for it.
@android.annotation.SuppressLint("ExifInterface")
internal fun decodeFile(f: File, maxPx: Int): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
    var bmp: Bitmap = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val turn = if (f.extension.equals("jpg", true)) when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f; ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f
    } else 0f
    if (turn != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(turn) }, true)
    bmp.asImageBitmap()
}.getOrNull()

/**
 * The picture at [path] on the media host, once it is here: null while it loads and when it cannot. 2.22.1 (review R-05): a new
 * [path] starts from its own picture (produceState keeps one value across keys, so the old one stayed: "Take it again" showed
 * and shared the first plate). cook-audit: [failed], when given, turns true once it cannot (not there, not fetched, will not
 * decode), so a caller can stop waiting for it (RecipeImage's shimmer ran for ever).
 */
@Composable
fun rememberMedia(path: String?, maxPx: Int = 1280, failed: androidx.compose.runtime.MutableState<Boolean>? = null): ImageBitmap? {
    val img by produceState(path?.let { decoded.get(it) }, path) {
        value = path?.let { decoded.get(it) }
        if (path == null || value != null) return@produceState
        failed?.value = false
        value = MediaHost.file(path)?.let { f -> withContext(Dispatchers.IO) { decodeFile(f, maxPx) } }?.also { decoded.put(path, it) }
        if (value == null) { failed?.value = true; Log.d(TAG, "media: $path could not be shown") }
    }
    return img
}

/**
 * cook-motion: a bundled drawable ([res], the dishes' and skills' art) decoded off the main thread at about [maxPx] on its long
 * side, into the same cache as the host's pictures (keyed by resource and size); null while it decodes. painterResource decoded
 * the full-size art on the frame each time a card came into view.
 */
@Composable
fun rememberArt(res: Int, maxPx: Int = 480): ImageBitmap? {
    val context = androidx.compose.ui.platform.LocalContext.current
    val key = "res:$res@$maxPx"
    val img by produceState(decoded.get(key), key) {
        value = decoded.get(key)
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) { decodeRes(context.resources, res, maxPx) }?.also { decoded.put(key, it) }
    }
    return img
}

/** [res] decoded at most about [maxPx] on its long side (a power-of-two sample, as [decodeFile]). */
internal fun decodeRes(resources: android.content.res.Resources, res: Int, maxPx: Int): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true; inScaled = false }
    BitmapFactory.decodeResource(resources, res, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
    BitmapFactory.decodeResource(resources, res, BitmapFactory.Options().apply { inSampleSize = sample; inScaled = false })?.asImageBitmap()
}.getOrNull()

/** A local photo (a plate in filesDir/cookbook): null while it decodes and when it is gone. */
@Composable
fun rememberPhoto(file: File?, maxPx: Int = 1280): ImageBitmap? {
    val img by produceState(file?.let { decoded.get(it.path) }, file?.path) {
        value = file?.let { decoded.get(it.path) }      // review R-05, as rememberMedia
        if (file == null || value != null) return@produceState
        value = withContext(Dispatchers.IO) { if (file.isFile) decodeFile(file, maxPx) else null }?.also { decoded.put(file.path, it) }
    }
    return img
}

/**
 * A feed of remote recipes for Tonight: the manifest kept from last time at once, then the host's (one fetch per app start,
 * the first time Tonight opens), then each recipe.json as it arrives. A failure shows what was kept, or nothing.
 * [everyStart]: each recipe is asked again whenever the host's manifest comes (Trending, a handful); else only when the
 * manifest changed (2.26, the library, a hundred: its "version" changes with any recipe).
 */
open class RemoteFeed(private val path: String, private val name: String, private val everyStart: Boolean) {
    /** The manifest shown (null: none; for Trending, no shelf). */
    val manifest = mutableStateOf<TrendingManifest?>(null)
    /** Each entry's recipe once read, by id (a card without one yet is not shown). */
    val recipes = mutableStateMapOf<String, Recipe>()
    /** cook-audit: the host's manifest this process (FeedRetry): FAILED with no [manifest] is Tonight's "could not be reached" line. */
    val state = mutableStateOf(FeedState.IDLE)
    private val tries = FeedTries(name, state)
    private var keptShown = false
    // 2.22.1 (review R-04): an IO error in the feed is logged, never the app's crash (it repeated on every Tonight open).
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> Log.d(TAG, "$name: failed ($e)") })

    /** The recipes read so far, in the manifest's order. */
    fun shown(): List<Recipe> = manifest.value?.entries.orEmpty().mapNotNull { recipes[it.id] }

    /** [asked]: Tonight's Try again (no wait after a failed start). */
    fun start(asked: Boolean = false) {
        val dir = MediaHost.root ?: return
        if (!tries.begin(asked)) return
        val cache = TrendingCache(dir, path, MediaHost::fetch)
        scope.launch {
            /** [again]: ids asked again although the pass is not fresh (owed from a pass that was cut off or failed, TrendingCache.pending). */
            fun show(m: TrendingManifest?, why: String, fresh: Boolean = false, again: Set<String> = emptySet()) {
                manifest.value = m
                Log.d(TAG, "$name: $why ${m?.week ?: "none"}, ${m?.entries?.size ?: 0} recipes${if (again.isNotEmpty() && !fresh) ", ${again.size} asked again" else ""}")
                m?.entries?.forEach { e ->
                    val ask = fresh || e.id in again
                    cache.recipe(e, ask)?.let { r ->
                        // cook-talk: its talk file before the recipe shows, so a session opened from the card has it.
                        val talk = cache.talk(e, r, ask) { Log.d(TAG, "$name: $it") }
                        if (talk != null) Talks.remote[r.id] = talk else Talks.remote.remove(r.id)
                        Recipes.remote[r.id] = r; recipes[r.id] = r
                    } ?: Log.d(TAG, "$name: ${e.id} has no recipe")
                }
                // cook-audit: what failed in a pass that asked the host is owed again next start.
                if (m != null && (fresh || again.isNotEmpty())) cache.settle(m.entries.map { it.id })
            }
            tries.go {
                if (!keptShown) { keptShown = true; cache.load()?.let { show(it, "kept") } }
                if (BuildConfig.MEDIA_BASE_URL.isEmpty()) return@go true
                // 2.22.1 (QA U-1): once the host's manifest is here, each recipe is asked again, so one corrected under its id arrives.
                // cook-audit: a fetch that fails is tried again (FeedRetry.WAITS_MS), not given up on until the app is killed.
                var host: TrendingManifest? = null
                withRetries(name) { host = cache.refresh(); cache.fetched }.also { got ->
                    if (got) host?.let {
                        val again = cache.pending()
                        if (everyStart || cache.changed) show(it, "fetched", fresh = true) else if (again.isNotEmpty() || it != manifest.value) show(it, "kept", again = again)
                    } else Log.d(TAG, "$name: the host could not be reached, ${if (manifest.value == null) "nothing kept" else "the kept copy stands"}")
                }
            }
        }
    }
}

/**
 * cook-audit: one feed's starts (FeedRetry): [begin] says whether one may run now and marks it running; [go] runs its body,
 * whose answer (the host's manifest came) leaves the feed DONE or FAILED, whatever happens in it.
 */
private class FeedTries(private val name: String, private val state: androidx.compose.runtime.MutableState<FeedState>) {
    @Volatile private var lastTry = 0L
    @Synchronized fun begin(asked: Boolean): Boolean {
        if (!FeedRetry.mayStart(state.value, lastTry, android.os.SystemClock.elapsedRealtime(), asked)) return false
        if (state.value == FeedState.FAILED) Log.d(TAG, "$name: asking the host again${if (asked) " (Try again)" else ""}")
        state.value = FeedState.RUNNING
        return true
    }
    suspend fun go(body: suspend () -> Boolean) {
        var got = false
        try { got = body() } finally { lastTry = android.os.SystemClock.elapsedRealtime(); state.value = if (got) FeedState.DONE else FeedState.FAILED }
    }
}

/** cook-audit: [attempt] (one fetch of a manifest: true when the host answered with one) now, then after each of FeedRetry.WAITS_MS. */
private suspend fun withRetries(name: String, attempt: () -> Boolean): Boolean {
    for ((i, wait) in (listOf(0L) + FeedRetry.WAITS_MS).withIndex()) {
        if (wait > 0) { Log.d(TAG, "$name: no answer from the host, try ${i + 1} of ${FeedRetry.WAITS_MS.size + 1} in ${wait / 1000} s"); kotlinx.coroutines.delay(wait) }
        if (attempt()) return true
    }
    return false
}

/** The week's Trending recipes ("Trending this week"). */
object TrendingFeed : RemoteFeed(TrendingManifest.PATH, "trending", everyStart = true)

/** 2.26: the recipe library (recipes/library.json): on Tonight's shelves by category and tags, like a bundled dish. */
object LibraryFeed : RemoteFeed(TrendingManifest.LIBRARY, "library", everyStart = false)

/**
 * cook-hosted: the built-in recipes' step clips (cooking/clips.json, engine/cooking/HostedClips.kt), in [Recipes.clips]: the kept
 * copy at once, then the host's (one fetch per app start, the first time the kitchen or a cook step opens). A failure keeps
 * what was kept, or none: every step shows its photo. [manifest] is the state a step's picture reads, so a clip map that arrives
 * while a step is open brings its clip in.
 */
object ClipFeed {
    val manifest = mutableStateOf<ClipManifest?>(null)
    /** cook-audit: as RemoteFeed's (FeedRetry). */
    val state = mutableStateOf(FeedState.IDLE)
    private val tries = FeedTries("clips", state)
    private var keptShown = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> Log.d(TAG, "clips: failed ($e)") })

    fun start(asked: Boolean = false) {
        val dir = MediaHost.root ?: return
        if (!tries.begin(asked)) return
        scope.launch {
            val cache = HostedClips(dir, MediaHost::fetch)
            fun show(m: ClipManifest?, why: String) {
                Recipes.clips = m?.clips.orEmpty()
                manifest.value = m
                Log.d(TAG, "clips: $why ${m?.version ?: "none"}, ${m?.clips?.values?.sumOf { it.size } ?: 0} steps in ${m?.clips?.size ?: 0} recipes")
            }
            tries.go {
                if (!keptShown) { keptShown = true; cache.load()?.let { show(it, "kept") } }
                if (BuildConfig.MEDIA_BASE_URL.isEmpty()) return@go true
                var host: ClipManifest? = null
                withRetries("clips") { host = cache.refresh(); cache.fetched }.also { got -> if (got && cache.changed) host?.let { show(it, "fetched") } }
            }
        }
    }
}
