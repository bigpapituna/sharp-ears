package com.bigpapituna.sharpears.ui.playground

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.engine.Report
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.playground.StageGames.forStage
import com.bigpapituna.sharpears.ui.LessonDeps
import com.bigpapituna.sharpears.ui.SharpEarsTheme
import com.bigpapituna.sharpears.ui.Stage

/*
 * The Playground's registry (2.1): the steps of Pup's Playground that the embedded player cannot show draw their own
 * stage here. LessonScreen asks [hasPlaygroundStage] for the step it is on and, when true, shows [PlaygroundStage]
 * where it would show the embedded PlayerScreen (the pup's instruction above it stays as it is). See INTEGRATION.md.
 */

/** True when the Playground draws [step] itself; otherwise the embedded player runs it. */
fun hasPlaygroundStage(step: Step): Boolean = step.game != null && step.exercise != null

/**
 * What a stage keeps across the lesson's "Try again" (each try makes the stage anew): the concert's song, so a kid who
 * played nothing does not pick it again every try (QA 2.8.3). LessonScreen provides one per lesson it shows.
 */
val LocalStageMemo = androidx.compose.runtime.staticCompositionLocalOf<MutableMap<String, Any>?> { null }

/**
 * The stage for a Playground game step, in the lesson's one raised dark panel. It runs the step (its own microphone,
 * input and sound) and calls [onEnded] once with the run's report, as the embedded player's onFinished does, so
 * LessonScreen's exerciseEnded(step, report) grades and moves on unchanged. [inject] is the debug microphone
 * injection for the step opened first (MicInput.startInjection, plus "claps:" and "dyn:", see [debugInjection]).
 * Key the call on the step and its retry count, as LessonScreen keys the player, so a retry starts fresh.
 */
@Composable
fun PlaygroundStage(step: Step, lessonId: String, deps: LessonDeps, inject: String?, onEnded: (Report) -> Unit, modifier: Modifier = Modifier) {
    // Time at the stage is practice, as the embedded player's is (engine/playground/StageTime.kt).
    if (com.bigpapituna.sharpears.engine.playground.StageTime.counts(step.game)) CountsAsPractice(step, deps)
    // 2.15: the could-not-hear hint a stage sets (StageHearing), drawn over the stage's top; one per step.
    val hearing = androidx.compose.runtime.remember(step) { StageHearing() }
    val kid = com.bigpapituna.sharpears.ui.family.LocalProfile.current.kidSkin
    SharpEarsTheme(dark = true) {
        Box(modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).background(Stage)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalStageHearing provides hearing) {
            when (val g = step.game) {
                Game.HIGH_LOW -> HighLowStage(step, lessonId, deps, inject, onEnded)
                Game.KEY_HUNT -> KeyHuntStage(step, lessonId, deps, inject, onEnded)
                Game.CLAP -> ClapStage(step, lessonId, deps, inject, onEnded)
                Game.SOFT_LOUD -> SoftLoudStage(step, lessonId, deps, inject, onEnded)
                Game.CONCERT -> ConcertStage(step, lessonId, deps, inject, onEnded)
                Game.ECHO -> EchoStage(step, lessonId, deps, inject, onEnded)
                Game.CHORD -> ChordStage(step, lessonId, deps, inject, onEnded)
                Game.SOFT_LOUD_TUNE -> TuneStage(step, lessonId, deps, inject, onEnded)
                Game.SET_LIST -> SetListStage(step, lessonId, deps, inject, onEnded)
                // 2.3, the workshop and the fair (part A).
                Game.PICK -> PickStage(step, lessonId, deps, inject, onEnded)
                Game.HAND -> HandStage(step, lessonId, deps, inject, onEnded)
                Game.PEDAL -> PedalStage(step, lessonId, deps, inject, onEnded)
                Game.BALLOONS -> BalloonStage(step, lessonId, deps, inject, onEnded)
                Game.CAROUSEL -> CarouselStage(step, lessonId, deps, inject, onEnded)
                Game.STRONGMAN -> StrongmanStage(step, lessonId, deps, inject, onEnded)
                Game.PHOTO -> PhotoStage(step, lessonId, deps, inject, onEnded)
                // 2.3, the treehouse and the night sky: their data by step text (engine/playground/StageGames.kt).
                Game.COPY -> CopyStage(forStage(step), step, lessonId, deps, inject, onEnded)
                Game.TAP -> TapStage(forStage(step), step, lessonId, deps, inject, onEnded)
                Game.BEAT -> BeatStarsStage(forStage(step), step, lessonId, deps, inject, onEnded)
                Game.HIGHER_LOWER -> HigherLowerStage(forStage(step), step, lessonId, deps, inject, onEnded)
                Game.LOUD_QUIET -> LoudQuietStage(forStage(step), step, lessonId, deps, inject, onEnded)
                Game.TEMPO -> TempoStage(forStage(step), step, lessonId, deps, inject, onEnded)
                Game.SKY_CHORD -> SkyChordStage(step, lessonId, deps, inject, onEnded)
                Game.JAM -> StarJamStage(forStage(step), step, lessonId, deps, inject, onEnded)
                // packs 2.20.0: the chess steps' boards (ui/chess).
                is Game.ChessPuzzle -> com.bigpapituna.sharpears.ui.chess.ChessPuzzleStage(g, onEnded)
                is Game.ChessReach -> com.bigpapituna.sharpears.ui.chess.ChessReachStage(g, onEnded)
                null -> {}
            }
            }
            hearing.cause?.let { cause ->
                com.bigpapituna.sharpears.ui.hints.NotHeardHint(cause, kid,
                    onCloser = { hearing.cause = null; android.util.Log.d(com.bigpapituna.sharpears.TAG, "playground: not heard, move closer") },
                    onTouch = { hearing.cause = null; hearing.touchOnly = true
                        android.util.Log.d(com.bigpapituna.sharpears.TAG, "playground: not heard, this step on the screen's keys") },
                    modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter).padding(top = 8.dp, start = 10.dp, end = 10.dp))
            }
        }
    }
}

/**
 * While the app is on screen, the stage's time goes to today's practice (the daily goal, its cheer, bedtime and the paw
 * calendar read it): written every [StageTime.FLUSH_MS][com.bigpapituna.sharpears.engine.playground.StageTime.FLUSH_MS]
 * and when the stage ends or the app leaves the screen, as PlayerScreen writes its own.
 */
@Composable
private fun CountsAsPractice(step: Step, deps: LessonDeps) {
    val progress = com.bigpapituna.sharpears.ui.profile.LocalProgress.current
    val from = androidx.compose.runtime.remember { longArrayOf(0L) }
    fun flush() {
        val secs = ((System.currentTimeMillis() - from[0]) / 1000).toInt()
        if (secs <= 0) return
        from[0] += secs * 1000L
        deps.prefs.addPractice(com.bigpapituna.sharpears.data.AppClock.today(), secs)
        progress?.record(com.bigpapituna.sharpears.engine.progress.ProgressEvent.Practice(com.bigpapituna.sharpears.data.AppClock.now(), secs))   // after Prefs: the goal reads both
        android.util.Log.d(com.bigpapituna.sharpears.TAG, "playground: practice +$secs s (${step.game})")
    }
    if (com.bigpapituna.sharpears.ui.onScreen()) {
        androidx.compose.runtime.DisposableEffect(Unit) {
            from[0] = System.currentTimeMillis()
            val f = ::flush; com.bigpapituna.sharpears.data.Briefs.addFlusher(f)        // 2.14: the session's checkpoint and end ask too
            onDispose { com.bigpapituna.sharpears.data.Briefs.removeFlusher(f); flush() }
        }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            while (true) { kotlinx.coroutines.delay(com.bigpapituna.sharpears.engine.playground.StageTime.FLUSH_MS); flush() }
        }
    }
}
