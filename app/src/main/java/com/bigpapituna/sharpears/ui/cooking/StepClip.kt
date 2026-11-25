package com.bigpapituna.sharpears.ui.cooking

import android.content.Context
import android.net.Uri
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.bigpapituna.sharpears.ui.onScreen
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.bigpapituna.sharpears.BuildConfig
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.ui.theory.kenBurns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.io.File

/**
 * 2.20.2: the cook session's picture of step [index]: its photo (STEP_PHOTOS) with a slow Ken Burns, cross-fading between
 * steps; on a step with a clip (Recipes.clipUrl: the host's clip map for a built-in recipe, a remote recipe's own) and a media
 * host (BuildConfig.MEDIA_BASE_URL), the clip streams muted and looping in its place. The photo stays on top until the clip's
 * first frame renders and comes back on any error, so a slow or missing network never blocks the step. The next step's clip is
 * cached while this one shows. The player is the session's and goes with it; it takes no audio focus (no sound), so the recogniser keeps the mic.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun StepPicture(recipeId: String, index: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val base = BuildConfig.MEDIA_BASE_URL
    // cook-hosted: a built-in recipe's clips come with the host's clip map (ClipFeed), which may arrive while the step is open.
    LaunchedEffect(Unit) { ClipFeed.start() }
    val hosted = ClipFeed.manifest.value?.clips?.get(recipeId)
    val url = Recipes.clipUrl(base, recipeId, index)
    // cook-find: a clip downloaded for offline (RecipeDownloads) plays from the mirror, not over the network.
    val kept = remember(url, RecipeDownloads.version.intValue) {
        url?.let { Recipes.clipPath(recipeId, index) }?.let { p -> MediaHost.root?.let { File(it, p) } }?.takeIf { it.isFile }
    }
    val src = kept?.let { Uri.fromFile(it).toString() } ?: url
    val player = remember(recipeId, hosted) {
        if (base.isEmpty() || hosted.isNullOrEmpty() && Recipes.remote[recipeId]?.clips.isNullOrEmpty()) null
        else ExoPlayer.Builder(context).setMediaSourceFactory(DefaultMediaSourceFactory(ClipCache.source(context))).build()
            .apply { volume = 0f; repeatMode = Player.REPEAT_MODE_ONE }
    }
    var showing by remember { mutableStateOf<String?>(null) }   // the clip whose first frame is on screen
    // 2.20.3: the clip pauses while the app is in the background (it kept playing, muted, behind other apps).
    val visible = onScreen()
    LaunchedEffect(player, visible) { player?.playWhenReady = visible }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                val now = player?.currentMediaItem?.localConfiguration?.uri?.toString()
                if (now != showing) Log.d(TAG, "cook: clip playing $now")   // once, not on every loop
                showing = now
            }
            override fun onPlayerError(error: PlaybackException) {
                Log.d(TAG, "cook: clip failed (${error.errorCodeName}), the photo stays")
                showing = null
            }
        }
        player?.addListener(listener)
        onDispose { player?.run { release(); Log.d(TAG, "cook: clip player released") } }
    }
    LaunchedEffect(player, index, src) {
        player ?: return@LaunchedEffect
        showing = null
        if (src == null) player.clearMediaItems()
        else {
            if (kept != null) player.setMediaSource(ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context)).createMediaSource(MediaItem.fromUri(src)))
            else player.setMediaItem(MediaItem.fromUri(src))
            player.prepare(); player.playWhenReady = visible; Log.d(TAG, "cook: clip loading $src")
        }
        Recipes.clipUrl(base, recipeId, index + 1)?.takeIf { it != url }?.let { ClipCache.prefetch(context, it) }
    }

    // 2.20.3 (Roy: the clip was cut off): the picture keeps its own shape, 16:9 for a clip and 4:3 for a photo, fitted whole
    // into the space and centred, instead of covering a wide, short box and losing its top and bottom.
    Box(modifier, contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.aspectRatio(stepAspect(recipeId, index)).clip(RoundedCornerShape(14.dp))) {
            if (player != null) {
                val w = maxOf(maxWidth, maxHeight * 16 / 9)
                AndroidView({ TextureView(it).also(player::setVideoTextureView) }, Modifier.requiredSize(w, w * 9 / 16))
            }
            // cook-motion: 250 ms at most (the photo's 600 and the clip's 400 outlasted the step's words); a cut with reduced motion.
            val still = com.bigpapituna.sharpears.ui.reducedMotion()
            val photo by animateFloatAsState(if (src != null && showing == src) 0f else 1f, if (still) androidx.compose.animation.core.snap() else tween(250), label = "photo")
            Crossfade(index, Modifier.fillMaxSize().graphicsLayer { alpha = photo }, if (still) androidx.compose.animation.core.snap() else tween(250), label = "step photo") { i ->
                // 2.21: a photo on the media host shows the dish's own picture until it is here (and offline, if it never comes).
                val p = stepPhoto(recipeId, i)
                val hero = heroBitmap(recipeId)
                val img = if (p != null && p.res != 0) ImageBitmap.imageResource(p.res) else p?.path?.let { rememberMedia(it) } ?: hero
                img?.let { KenBurns(it, i) }
            }
        }
    }
    // The next step's photo is fetched while this one shows, so Next never waits on it.
    LaunchedEffect(recipeId, index) { stepPhoto(recipeId, index + 1)?.path?.let { MediaHost.file(it) } }
}

/** The shape StepPicture draws step [index] in (width / height): 16:9 for a step with a clip, 4:3 for a photo. */
internal fun stepAspect(recipeId: String, index: Int): Float {
    ClipFeed.manifest.value   // cook-hosted: read in composition, so a clip map that arrives lays the step out again
    return if (Recipes.clipUrl(BuildConfig.MEDIA_BASE_URL, recipeId, index) != null) 16f / 9f else 4f / 3f
}

/** 2.21: a step's photo, a drawable in the APK ([res]) or a file on the media host ([path]). */
internal class StepPhoto(val res: Int = 0, val path: String? = null)
internal fun local(res: Int) = StepPhoto(res = res)
/** One of the bundled steps' photos, at <MEDIA_BASE_URL>cooking/steps/[file] (scripts/step_photos.py lists them for upload). */
internal fun host(file: String) = StepPhoto(path = "cooking/steps/$file")

/** Step [i]'s photo: a bundled recipe's (STEP_PHOTOS), a Trending one's own ("photos" in its recipe.json), or null. */
internal fun stepPhoto(recipeId: String, i: Int): StepPhoto? =
    STEP_PHOTOS[recipeId]?.getOrNull(i) ?: Recipes.find(recipeId)?.photos?.get(i)?.let { StepPhoto(path = it) }

/** A dish's own picture: the bundled art, else its Trending card's photo once here, else null. */
@Composable
internal fun heroBitmap(recipeId: String): ImageBitmap? {
    val art = recipeArt(recipeId)
    return if (art != null) ImageBitmap.imageResource(art) else rememberMedia(trendingPhoto(recipeId))
}

/**
 * A Trending recipe's card photo on the media host, or null. 2.22.1 (QA K-01): it starts the feed (once per app start) wherever a
 * Trending dish is drawn: the Cookbook, "Cook again", a session or its finish could open before Tonight ever had, and showed
 * the cooking tile, since the manifest that names the photo was only read by Tonight. 2.26: a library recipe's cover too.
 */
@Composable
internal fun trendingPhoto(recipeId: String): String? {
    LaunchedEffect(Unit) { TrendingFeed.start() }
    LaunchedEffect(Unit) { LibraryFeed.start() }
    return listOf(TrendingFeed, LibraryFeed).firstNotNullOfOrNull { f -> f.manifest.value?.entries?.firstOrNull { it.id == recipeId }?.photo }
}

/** One photo, zooming and drifting slowly over 20 s (SubjectScenes' kenBurns, as the lesson's photo scenes do). */
@Composable
private fun KenBurns(img: ImageBitmap, index: Int) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(20_000, easing = LinearEasing)) }
    Canvas(Modifier.fillMaxSize()) { kenBurns(img, index, p.value, 1f) }
}

/** The clips' download cache, one for the process: 200 MB in cacheDir, least recently used out first. */
@OptIn(UnstableApi::class)
private object ClipCache {
    private var cache: SimpleCache? = null

    @Synchronized fun source(context: Context): CacheDataSource.Factory {
        val c = cache ?: SimpleCache(File(context.cacheDir, "clips"), LeastRecentlyUsedCacheEvictor(200L shl 20),
            StandaloneDatabaseProvider(context.applicationContext)).also { cache = it }
        return CacheDataSource.Factory().setCache(c)
            .setUpstreamDataSourceFactory(DefaultHttpDataSource.Factory().setConnectTimeoutMs(4000).setReadTimeoutMs(6000))
    }

    /** Downloads [url] into the cache (a no-op when it is there); quiet on failure, the step will just show its photo. */
    suspend fun prefetch(context: Context, url: String) = runCatching {
        val writer = CacheWriter(source(context).createDataSource(), DataSpec(Uri.parse(url)), null, null)
        runInterruptible(Dispatchers.IO) { writer.cache() }
        Log.d(TAG, "cook: clip prefetched $url")
    }.onFailure { Log.d(TAG, "cook: clip prefetch failed $url (${it.javaClass.simpleName})") }
}
