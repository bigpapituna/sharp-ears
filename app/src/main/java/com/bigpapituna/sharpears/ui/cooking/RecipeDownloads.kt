package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.BuildConfig
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.audio.Narration
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.data.Network
import com.bigpapituna.sharpears.engine.cooking.DataGo
import com.bigpapituna.sharpears.engine.cooking.DataPolicy
import com.bigpapituna.sharpears.engine.cooking.DataUse
import com.bigpapituna.sharpears.engine.cooking.Offline
import com.bigpapituna.sharpears.engine.cooking.OfflineSet
import com.bigpapituna.sharpears.engine.cooking.OfflineState
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.family.ProfileKind
import com.bigpapituna.sharpears.engine.voice.NarrationUnit
import com.bigpapituna.sharpears.ui.family.LocalProfile
import com.bigpapituna.sharpears.ui.reducedMotion
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * cook-find: "Download for offline" (engine/cooking/Offline.kt says what). The files go into the media mirror (MediaHost.file:
 * filesDir/media at the host's paths, where the step's photo and StepPicture's clip look first), three at once; the coach's
 * lines through Narration.want, which asks each voice's own wall (a kid's profile is never given a set with the voice, and the
 * coach's host fetches nothing for one either). One download per recipe at a time; it runs on after the page closes, until the
 * app is gone. Compose reads [running], [failed] and [version].
 */
object RecipeDownloads {
    /** Each download going now, by recipe id: the files done and the total. */
    val running = mutableStateMapOf<String, Pair<Int, Int>>()
    /** The recipes whose last download could not fetch everything. */
    val failed = mutableStateMapOf<String, Boolean>()
    /** cook-find: the downloads asked for that wait for Wi-Fi (DataUse.WIFI_ONLY on mobile data) or for any network. */
    val waiting = mutableStateMapOf<String, Boolean>()
    /** How often a waiting download looks at the network again. */
    private const val WAIT_POLL_MS = 5_000L
    /** Bumps when files are written or removed, so a page reads what is here again. */
    val version = mutableIntStateOf(0)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> Log.d(TAG, "offline: failed ($e)") })

    /** How long the coach's lines may take after the files before the download says it did not get them all. */
    private const val VOICE_WAIT_MS = 120_000L

    /** [path] is in the mirror. */
    fun has(path: String): Boolean = MediaHost.root?.let { File(it, path).isFile } == true

    /**
     * Fetches [set] ([voice]: the coach's units too; none for a kid, or when no coach speaks the kitchen) once [go] says NOW
     * (DataPolicy over the cook's answer and the network, asked again every few seconds while it says WAIT; the page asks the
     * question itself before calling this).
     */
    fun start(set: OfflineSet, voice: List<NarrationUnit>, go: () -> DataGo) {
        val id = set.recipeId
        if (jobs[id]?.isActive == true) return
        failed.remove(id)
        jobs[id] = scope.launch {
            if (go() != DataGo.NOW) {
                waiting[id] = true
                Log.d(TAG, "offline: $id waits for Wi-Fi")
                try { while (go() != DataGo.NOW) delay(WAIT_POLL_MS) } finally { waiting.remove(id) }
            }
            voice.forEach { Narration.want(it) }
            val todo = set.files.filterNot(::has)
            val done = AtomicInteger(set.files.size - todo.size)
            val ok = AtomicBoolean(true)
            running[id] = done.get() to set.files.size
            Log.d(TAG, "offline: $id, ${todo.size} of ${set.files.size} files to fetch${if (voice.isEmpty()) ", no voice" else ", and the voice"}")
            val three = Semaphore(3)
            coroutineScope {
                for (p in todo) launch {
                    three.withPermit {
                        if (MediaHost.file(p) == null) ok.set(false)
                        running[id] = done.incrementAndGet() to set.files.size
                    }
                }
            }
            // The coach's lines: wait while they are still coming in, then ask whether any is missing.
            for (u in voice) {
                withTimeoutOrNull(VOICE_WAIT_MS) { Narration.status.first { !Narration.pending(u, it) } }
                if (Narration.missing(u) != false) ok.set(false)
            }
            running.remove(id)
            if (!ok.get()) failed[id] = true
            version.intValue++
            Log.d(TAG, "offline: $id ${if (ok.get()) "ready" else "not all fetched"}")
        }
    }

    /** Stops [set]'s download and deletes what it kept (the card photo stays; the coach's lines stay with the voice's others). */
    fun remove(set: OfflineSet) {
        jobs.remove(set.recipeId)?.cancel()
        running.remove(set.recipeId)
        waiting.remove(set.recipeId)
        failed.remove(set.recipeId)
        scope.launch {
            val root = MediaHost.root ?: return@launch
            val gone = set.removable.count { File(root, it).let { f -> f.isFile && f.delete() } }
            version.intValue++
            Log.d(TAG, "offline: ${set.recipeId} removed, $gone files")
        }
    }
}

/** cook-find: the page's words for the download. */
internal object OfflineCopy {
    const val BUTTON = "Download for offline"
    const val WITH_VOICE = "Its clips, step photos and Liam's lines, so it cooks without a signal."
    const val NO_VOICE = "Its clips and step photos, so it cooks without a signal."
    const val READY = "Saved for offline"
    const val FAILED = "Some of it did not download. Check the connection and try again."
    const val WAITING = "Waiting for Wi-Fi to download"
    const val ASK_TITLE = "Use mobile data?"
    const val ASK_TEXT = "This recipe is a few megabytes. Download it now on mobile data, or wait for Wi-Fi? The app remembers your answer."
    const val WIFI = "Wait for Wi-Fi"
    const val MOBILE = "Use mobile data"
    fun setting(use: DataUse) = if (use == DataUse.MOBILE_OK) "Downloads may use mobile data." else "Downloads wait for Wi-Fi."
    fun running(percent: Int) = "Downloading for offline: $percent%"
}

/**
 * cook-find: the recipe page's download row: a button, then its progress, then "Saved for offline" with Remove. Nothing
 * without a media host. A kid's or a big kid's profile downloads the pictures only, never the coach.
 */
@Composable
internal fun OfflineRow(r: Recipe, kitchen: KitchenStore, modifier: Modifier = Modifier) {
    if (BuildConfig.MEDIA_BASE_URL.isEmpty()) return
    val app = LocalContext.current.applicationContext
    var asking by remember { mutableStateOf(false) }
    val use = remember(kitchen.version.intValue) { kitchen.dataUse }
    val go = { DataPolicy.go(kitchen.dataUse, Network.online(app), Network.unmetered(app)) }
    val who = LocalProfile.current
    val grownUp = who.kind == ProfileKind.ADULT && !who.isKid && !who.bigKid
    val voice = grownUp && com.bigpapituna.sharpears.extras.Extras.narratesCooking()
    val clips = r.clips.ifEmpty { ClipFeed.manifest.value?.clips?.get(r.id).orEmpty() }
    val cover = trendingPhoto(r.id)
    val set = remember(r.id, clips, cover, voice) { Offline.set(r, r.steps.indices.map { stepPhoto(r.id, it)?.path }, clips, cover, voice) }
    val units = remember(r.id, voice) { if (voice) listOf(Narration.recipe(r), Narration.pack(Narration.KITCHEN)) else emptyList() }
    if (set.files.isEmpty() && !set.voice) return
    val status by Narration.status.collectAsState()
    RecipeDownloads.version.intValue    // read here: a file written or removed draws the row again
    val run = RecipeDownloads.running[r.id]
    val voiceMissing = if (!set.voice) false else units.map { Narration.missing(it) }.let { m -> if (true in m) true else if (null in m) null else false }
    val state = Offline.state(set, RecipeDownloads::has, voiceMissing, running = run != null, failed = RecipeDownloads.failed[r.id] == true,
        waiting = RecipeDownloads.waiting[r.id] == true)
    /** cook-find: a tap on Download (or Try again): on mobile data with no answer yet, the question first. */
    fun ask() { if (go() == DataGo.ASK) asking = true else RecipeDownloads.start(set, units, go) }
    val still = reducedMotion()
    val c = MaterialTheme.colorScheme
    AnimatedContent(state, modifier.fillMaxWidth(), label = "offline", transitionSpec = {
        if (still) EnterTransition.None togetherWith ExitTransition.None
        else fadeIn(tween(150, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(120))
    }) { s ->
        Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when (s) {
                OfflineState.NONE -> {
                    OutlinedButton(onClick = { Log.d(TAG, "offline: ${r.id} asked"); ask() }, Modifier.heightIn(min = 48.dp)) {
                        Icon(painterResource(R.drawable.ic_download), contentDescription = null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp)); Text(OfflineCopy.BUTTON)
                    }
                    Text(if (set.voice) OfflineCopy.WITH_VOICE else OfflineCopy.NO_VOICE, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                OfflineState.WAITING -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(OfflineCopy.WAITING, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { RecipeDownloads.remove(set) }, Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
                }
                OfflineState.RUNNING -> {
                    val (done, total) = run ?: (0 to 0)
                    val v = units.mapNotNull { Narration.progress(it, status) }
                    val pct = Offline.percent(done, total, v.sumOf { it.done }, v.sumOf { it.total })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(OfflineCopy.running(pct), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { RecipeDownloads.remove(set) }, Modifier.heightIn(min = 48.dp)) { Text("Stop") }
                    }
                    LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                }
                OfflineState.FAILED -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(OfflineCopy.FAILED, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { ask() }, Modifier.heightIn(min = 48.dp)) { Text("Try again") }
                }
                OfflineState.READY -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                    Text(OfflineCopy.READY, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    TextButton(onClick = { Log.d(TAG, "offline: ${r.id} remove"); RecipeDownloads.remove(set) }, Modifier.heightIn(min = 48.dp)) { Text("Remove") }
                }
            }
            // cook-find: the answer, once given, as a setting to change here.
            if (use != DataUse.UNASKED && s != OfflineState.READY) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(OfflineCopy.setting(use), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    kitchen.dataUse = if (use == DataUse.MOBILE_OK) DataUse.WIFI_ONLY else DataUse.MOBILE_OK
                    Log.d(TAG, "offline: downloads ${kitchen.dataUse}")
                }, Modifier.heightIn(min = 48.dp)) { Text(if (use == DataUse.MOBILE_OK) "Wi-Fi only" else "Allow mobile data") }
            }
        }
    }
    // cook-find: the question, once: Wait for Wi-Fi is the default (the first button, and the answer when it is dismissed).
    if (asking) AlertDialog(onDismissRequest = { asking = false; kitchen.dataUse = DataUse.answered(null); RecipeDownloads.start(set, units, go) },
        title = { Text(OfflineCopy.ASK_TITLE) }, text = { Text(OfflineCopy.ASK_TEXT) },
        confirmButton = { TextButton(onClick = { asking = false; kitchen.dataUse = DataUse.answered(false); Log.d(TAG, "offline: wait for Wi-Fi"); RecipeDownloads.start(set, units, go) }) { Text(OfflineCopy.WIFI) } },
        dismissButton = { TextButton(onClick = { asking = false; kitchen.dataUse = DataUse.answered(true); Log.d(TAG, "offline: mobile data ok"); RecipeDownloads.start(set, units, go) }) { Text(OfflineCopy.MOBILE) } })
}

