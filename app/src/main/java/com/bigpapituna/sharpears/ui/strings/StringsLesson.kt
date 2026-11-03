package com.bigpapituna.sharpears.ui.strings

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.audio.MicInput
import com.bigpapituna.sharpears.audio.Sampler
import com.bigpapituna.sharpears.engine.MatcherConfig
import com.bigpapituna.sharpears.engine.strings.Instrument
import com.bigpapituna.sharpears.ui.Lane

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
