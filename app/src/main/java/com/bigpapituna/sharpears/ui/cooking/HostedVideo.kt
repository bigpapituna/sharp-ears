package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.ui.onScreen
import com.bigpapituna.sharpears.ui.reducedMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** cook-hello: how a hosted video ended: played to its end, left with Skip or Back, or it could not play (offline, not on the host). */
enum class VideoEnd { WATCHED, SKIPPED, FAILED }

/** cook-hello: a video on the media host (an intro), asked about before anything offers it. */
object HostedVideo {
    /**
     * Whether the host has [url]: true on a 200 to a HEAD, false on a 404 or any other answer, null when it could not be asked
     * (offline, a timeout), so the caller asks again another time. Reads nothing but the status line.
     */
    suspend fun there(url: String): Boolean? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.requestMethod = "HEAD"
            c.connectTimeout = 5_000
            c.readTimeout = 5_000
            try { c.responseCode == HttpURLConnection.HTTP_OK } finally { c.disconnect() }
        }.onFailure { Log.d(TAG, "video: $url not asked (${it.javaClass.simpleName})") }.getOrNull()
    }
}

/**
 * cook-hello: [url] played full screen with its sound (an intro: Liam's voice is mixed in, the captions burned in), over black,
 * with Skip at the top and a thin bar of how far it is. A tap anywhere else pauses and plays again; it pauses while the app is
 * in the background. ExoPlayer holds the audio focus while it plays (music pauses, a call stops it), and the screen stays on.
 * [onEnd] once: [VideoEnd.WATCHED] at its end, [VideoEnd.SKIPPED] for Skip or Back, [VideoEnd.FAILED] when it cannot play, so
 * the caller closes it quietly. [label] is what TalkBack reads for the picture.
 */
@OptIn(UnstableApi::class)
@Composable
fun HostedVideoDialog(url: String, label: String, onEnd: (VideoEnd) -> Unit) {
    val context = LocalContext.current
    val still = reducedMotion()
    val ended = remember { booleanArrayOf(false) }
    val report by rememberUpdatedState(onEnd)
    fun end(how: VideoEnd) {
        if (ended[0]) return
        ended[0] = true
        Log.d(TAG, "video: ${how.name.lowercase()} $url")
        report(how)
    }
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            setMediaItem(MediaItem.fromUri(url))
            prepare()
        }
    }
    var shown by remember { mutableStateOf(false) }        // the first frame is on screen
    var paused by remember { mutableStateOf(false) }
    var aspect by remember { mutableFloatStateOf(16f / 9f) }
    var progress by remember { mutableFloatStateOf(0f) }
    val visible = onScreen()
    LaunchedEffect(Unit) { com.bigpapituna.sharpears.extras.Extras.hush() }
    LaunchedEffect(player, visible, paused) { player.playWhenReady = visible && !paused }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { shown = true }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            }
            override fun onPlaybackStateChanged(playbackState: Int) { if (playbackState == Player.STATE_ENDED) end(VideoEnd.WATCHED) }
            override fun onPlayerError(error: PlaybackException) { Log.d(TAG, "video: failed (${error.errorCodeName})"); end(VideoEnd.FAILED) }
        }
        player.addListener(listener)
        Log.d(TAG, "video: loading $url")
        onDispose { player.removeListener(listener); player.release() }
    }
    // The bar follows the clock (linear is right for progress that tracks time), four times a second.
    LaunchedEffect(player) {
        while (true) {
            val d = player.duration
            if (d > 0) progress = (player.currentPosition.toFloat() / d).coerceIn(0f, 1f)
            delay(250)
        }
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, if (still) snap() else tween(150, easing = FastOutSlowInEasing), label = "video")
    Dialog(onDismissRequest = { end(VideoEnd.SKIPPED) }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView({ TextureView(it).apply { keepScreenOn = true }.also(player::setVideoTextureView) },
                Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(aspect).graphicsLayer { this.alpha = alpha })
            // A tap on the picture pauses or plays (a layer over the TextureView, which would take the touch itself).
            Box(Modifier.fillMaxSize().semantics { contentDescription = label }
                .clickable(role = Role.Button, onClickLabel = if (paused) "Play" else "Pause") { paused = !paused })
            if (paused) Icon(painterResource(R.drawable.ic_play_arrow), contentDescription = null, tint = Color.White,
                modifier = Modifier.align(Alignment.Center).size(72.dp))
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                TextButton(onClick = { end(VideoEnd.SKIPPED) }, Modifier.align(Alignment.TopEnd).padding(8.dp).heightIn(min = 56.dp)) {
                    Text("Skip", style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                LinearProgressIndicator(progress = { progress }, color = Color.White, trackColor = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp))
            }
        }
    }
}
