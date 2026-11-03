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
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.TrendingCache
import com.bigpapituna.sharpears.engine.cooking.TrendingManifest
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
        Recipes.remoteRead = { id -> root?.let { TrendingCache(it, ::fetch).cached(id) } }
    }

    /** Paths the host said it does not have (404): not asked again until the next start. */
    private val missing = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** [path] read from the media host, or null (no host, no network, not there): the caller shows what it has. */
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
                c.inputStream.use { it.readBytes() }
            } finally { c.disconnect() }
        }.onSuccess { Log.d(TAG, "media: fetched $path, ${it.size} bytes") }
            .onFailure { Log.d(TAG, "media: $path not fetched (${it.message})") }.getOrNull()
    }

    /** [path] as a file in the mirror: kept from before, else fetched now (off the main thread); null when neither. */
    suspend fun file(path: String): File? = withContext(Dispatchers.IO) {
        val dir = root ?: return@withContext null
        val cache = TrendingCache(dir, ::fetch)
        val f = cache.file(path) ?: return@withContext null
        if (!f.isFile) fetch(path)?.let { cache.write(path, it) }
        f.takeIf { it.isFile }
    }
}

/** Pictures already decoded, by path: a shelf scrolled back and forth decodes each once. */
private val decoded = LruCache<String, ImageBitmap>(48)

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

/** The picture at [path] on the media host, once it is here: null while it loads and when it cannot. */
@Composable
fun rememberMedia(path: String?, maxPx: Int = 1280): ImageBitmap? {
    val img by produceState(path?.let { decoded.get(it) }, path) {
        if (path == null || value != null) return@produceState
        value = MediaHost.file(path)?.let { f -> withContext(Dispatchers.IO) { decodeFile(f, maxPx) } }?.also { decoded.put(path, it) }
    }
    return img
}

/** A local photo (a plate in filesDir/cookbook): null while it decodes and when it is gone. */
@Composable
fun rememberPhoto(file: File?, maxPx: Int = 1280): ImageBitmap? {
    val img by produceState(file?.let { decoded.get(it.path) }, file?.path) {
        if (file == null || value != null) return@produceState
        value = withContext(Dispatchers.IO) { if (file.isFile) decodeFile(file, maxPx) else null }?.also { decoded.put(file.path, it) }
    }
    return img
}

/**
 * The week's Trending recipes for Tonight: the manifest kept from last time at once, then the host's (one fetch per app start,
 * the first time Tonight opens), then each recipe.json as it arrives. A failure shows what was kept, or nothing.
 */
object TrendingFeed {
    /** The manifest shown (null: no Trending shelf). */
    val manifest = mutableStateOf<TrendingManifest?>(null)
    /** Each entry's recipe once read, by id (a card without one yet is not shown). */
    val recipes = mutableStateMapOf<String, Recipe>()
    private var started = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start() {
        val dir = MediaHost.root ?: return
        if (started) return
        started = true
        val cache = TrendingCache(dir, MediaHost::fetch)
        scope.launch {
            fun show(m: TrendingManifest?, why: String) {
                manifest.value = m
                Log.d(TAG, "trending: $why ${m?.week ?: "none"}, ${m?.entries?.size ?: 0} recipes")
                m?.entries?.forEach { e -> cache.recipe(e)?.let { r -> Recipes.remote[r.id] = r; recipes[r.id] = r } ?: Log.d(TAG, "trending: ${e.id} has no recipe") }
            }
            cache.load()?.let { show(it, "kept") }
            if (BuildConfig.MEDIA_BASE_URL.isNotEmpty()) cache.refresh()?.let { if (it != manifest.value) show(it, "fetched") }
        }
    }
}
