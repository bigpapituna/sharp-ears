package com.bigpapituna.sharpears.ui.strings

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.audio.MicInput
import com.bigpapituna.sharpears.audio.Sampler
import com.bigpapituna.sharpears.engine.MatcherConfig
import com.bigpapituna.sharpears.engine.strings.Instrument
import com.bigpapituna.sharpears.ui.Lane
import kotlinx.coroutines.delay

/**
 * 2.20: while a ukulele or guitar lesson ([lessonId]'s prefix) is open, its notes sound as the instrument ([Sampler.instrument])
 * and the mic listens with the strings' preset ([MatcherConfig.strings]); both go back to the piano when it closes. Returns the
 * lesson's lane for its player steps, null for a piano lesson.
 */
@Composable
fun rememberStringsLane(lessonId: String, sampler: Sampler, mic: MicInput): Lane? {
    val inst = Instrument.ofLesson(lessonId)
    DisposableEffect(inst) {
        if (inst == null) return@DisposableEffect onDispose {}
        sampler.instrument(inst)
        val piano = mic.matcher.config
        mic.matcher.config = MatcherConfig.strings(piano)
        Log.d(TAG, "strings: $lessonId plays as the ${inst.title.lowercase()}, mic preset odd ${mic.matcher.config.oddRatio}")
        onDispose {
            sampler.instrument(null)
            // Only the preset's fields go back: anything else changed meanwhile (the sensitivity) stays.
            mic.matcher.config = mic.matcher.config.copy(oddRatio = piano.oddRatio, octaveCheckInChords = piano.octaveCheckInChords)
            Log.d(TAG, "strings: back to the piano")
        }
    }
    return remember(inst) { inst?.let(::FretboardLane) }
}

/**
 * 2.22.1 (QA S-06): whether [lessonId]'s notes may start: always for a piano lesson, for a ukulele or guitar one once its samples
 * have settled ([Sampler.instrumentReady]). A step that auto-started before then played its first notes as the piano.
 * ponytail: a set that never answers (no pool, a stuck decoder) lets the step go after [SET_WAIT_MS] with the piano.
 */
@Composable
fun stringsSoundReady(lessonId: String, sampler: Sampler): Boolean {
    val inst = Instrument.ofLesson(lessonId) ?: return true
    var waited by remember(inst) { mutableStateOf(false) }
    LaunchedEffect(inst) { delay(SET_WAIT_MS); waited = true }
    return waited || sampler.instrumentReady(inst)
}

/** How long a strings step waits for its samples before it plays with the piano's. */
const val SET_WAIT_MS = 10_000L
