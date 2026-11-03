package com.bigpapituna.sharpears.ui.cooking

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.Report
import com.bigpapituna.sharpears.engine.cooking.CookCommand
import com.bigpapituna.sharpears.engine.cooking.CookPace
import com.bigpapituna.sharpears.engine.cooking.Pace
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.ui.ChunkyButton
import com.bigpapituna.sharpears.ui.LessonDeps
import kotlinx.coroutines.delay

/**
 * A guided cooking session (packs, docs/PACKS-PLAN.md "Cooking"): the step's text large, its kitchen timer when it has one
 * (the voice says "Time's up." at the end), the mic's state, Repeat and Next. Each step's text is said as it opens. Next
 * (the button, or "next" / "done") grades the pace against the step's seconds (CookPace) and says a line from that pace's
 * bag; a step's checkIn seconds with nothing said or tapped gets the CHECK_IN line once. The last Next ends the session:
 * [onEnded] gets a Report whose extraScore carries the stars (CookPace.score), so LessonScreen passes the lesson unchanged.
 * The session owns the mic: piano's MicInput is stopped if it runs and never started here; the recogniser goes with the screen.
 */
@Composable
fun CookSession(game: Game.CookSession, deps: LessonDeps, onEnded: (Report) -> Unit, modifier: Modifier = Modifier) {
    val recipe = remember(game.recipeId) { Recipes.of(game.recipeId) }
    val steps = recipe.steps
    val voice = deps.voice
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    val step = steps[index]
    var stepAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var quietFrom by remember { mutableLongStateOf(stepAt) }
    var now by remember { mutableLongStateOf(stepAt) }
    var checkedIn by remember { mutableStateOf(false) }
    var timerSaid by remember { mutableStateOf(false) }
    var ended by remember { mutableStateOf(false) }
    val paces = remember { mutableListOf<Pace?>() }

    fun say(line: String, interrupt: Boolean = false) = voice.speak(line, interrupt = interrupt)

    fun next(by: String) {
        if (ended) return
        val t = SystemClock.elapsedRealtime()
        val step = steps[index]
        val pace = CookPace.of(t - stepAt, step.seconds)
        paces += pace
        val line = pace?.bag?.next()
        Log.d(TAG, "cook: ${recipe.id} step ${index + 1}/${steps.size} next by $by after ${(t - stepAt) / 100 / 10.0} s " +
            "(expected ${step.seconds} s): ${pace?.name?.lowercase() ?: "untimed"}${line?.let { " \"$it\"" } ?: ""}")
        line?.let { say(it, interrupt = true) }
        if (index == steps.lastIndex) {
            ended = true
            val stars = CookPace.stars(paces)
            Log.d(TAG, "cook: ${recipe.id} finished, ${paces.count { it == Pace.LATE }} step(s) over double time, $stars stars")
            say(CookPace.finish(stars), interrupt = line == null)
            onEnded(Report(emptyList(), 0, 0, null, extraScore = CookPace.score(stars), rounds = steps.size))
        } else index++
    }
    fun command(c: CookCommand, by: String) {
        quietFrom = SystemClock.elapsedRealtime()
        when (c) {
            CookCommand.NEXT -> next(by)
            CookCommand.REPEAT -> { Log.d(TAG, "cook: step ${index + 1} repeat by $by"); say(steps[index].text, interrupt = true) }
            CookCommand.HOW_LONG -> CookPace.howLong(steps[index], quietFrom - stepAt).let { Log.d(TAG, "cook: how long by $by: \"$it\""); say(it, interrupt = true) }
        }
    }
    val onCommand by rememberUpdatedState(::command)

    // The mic is the session's: the note matcher must not hold it too.
    val ears = remember { CookListener(context) { c, heard -> onCommand(c, "voice (\"$heard\")") } }
    val view = LocalView.current
    DisposableEffect(ears) {
        if (deps.mic.source.value != null) { deps.mic.stop(); Log.d(TAG, "cook: piano mic stopped, the session owns the mic") }
        ears.open(deps.mic.hasPermission())
        view.keepScreenOn = true        // hands are busy: the screen stays on while the session is open
        onDispose { ears.release(); view.keepScreenOn = false }
    }
    // The app's own voice comes out of the speaker next to the mic: the recogniser waits while it talks.
    val talking = voice.speaking.value || voice.extraTalking.value
    LaunchedEffect(talking) { if (talking) ears.pause() else { delay(300); ears.resume() } }

    // Each step: said as it opens, its clock started.
    LaunchedEffect(index) {
        val t = SystemClock.elapsedRealtime()
        val step = steps[index]
        stepAt = t; quietFrom = t; checkedIn = false; timerSaid = false
        Log.d(TAG, "cook: ${recipe.id} step ${index + 1}/${steps.size} (${step.seconds} s${if (step.timer) ", timer" else ""}${if (step.checkIn > 0) ", check-in ${step.checkIn} s" else ""})")
        say(step.text)
    }
    // The clock: the timer's end and the check-in.
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            val step = steps[index]
            if (!ended) {
                if (step.timer && !timerSaid && now - stepAt >= step.seconds * 1000L) {
                    timerSaid = true; Log.d(TAG, "cook: step ${index + 1} timer up"); say(CookPace.TIMER_UP)
                }
                if (CookPace.checkInDue(now - quietFrom, step.checkIn, checkedIn)) {
                    checkedIn = true
                    val line = PaceBag.CHECK_IN.next()
                    Log.d(TAG, "cook: step ${index + 1} check-in after ${(now - quietFrom) / 1000} s quiet: \"$line\"")
                    say(line)
                }
            }
            delay(250)
        }
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 2.20 merge: the dish (or the skill) in the header.
            recipeArt(recipe.id)?.let { RecipeThumb(it, 44); Spacer(Modifier.size(10.dp)) }
            Text("Step ${index + 1} of ${steps.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.weight(1f))
            EarChip(ears.state)
        }
        // 2.20.2: the step's photo, or its streamed clip (StepClip.kt).
        StepPicture(recipe.id, index, Modifier.fillMaxWidth().weight(1f))
        Text(step.text, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp, lineHeight = 34.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite })
        if (step.timer) {
            val left = step.seconds * 1000L - (now - stepAt)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (left > 0) CookPace.clock(left) else "0:00", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold,
                    color = if (left > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
                Text(if (left > 0) "Timer" else CookPace.TIMER_UP, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (step.seconds > 0) {
            Text("About ${CookPace.words(step.seconds * 1000L)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { command(CookCommand.REPEAT, "button") }) { Text("Repeat") }
            ChunkyButton(onClick = { command(CookCommand.NEXT, "button") }, Modifier.weight(1f), enabled = !ended) {
                Text(if (index == steps.lastIndex) "Finish" else "Next", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** The mic's state in words: listening (say next, repeat, how long), waiting for the voice, or off (the buttons). */
@Composable
private fun EarChip(state: EarState) {
    val (dot, words) = when (state) {
        EarState.LISTENING -> Color(0xFF4CAF50) to "Listening"
        EarState.PAUSED -> Color(0xFFFFB300) to "Paused while I talk"
        EarState.STARTING -> Color(0xFFFFB300) to "Starting the mic"
        EarState.OFF -> MaterialTheme.colorScheme.outline to "Voice off, use the buttons"
    }
    Row(Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.size(6.dp))
        Text(words, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
