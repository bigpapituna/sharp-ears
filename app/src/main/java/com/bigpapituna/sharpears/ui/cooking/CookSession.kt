package com.bigpapituna.sharpears.ui.cooking

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.engine.Report
import com.bigpapituna.sharpears.engine.cooking.CookCommand
import com.bigpapituna.sharpears.engine.cooking.CookPace
import com.bigpapituna.sharpears.engine.cooking.CookStep
import com.bigpapituna.sharpears.engine.cooking.CookTalk
import com.bigpapituna.sharpears.engine.cooking.CookTimers
import com.bigpapituna.sharpears.engine.cooking.KitchenTimer
import com.bigpapituna.sharpears.engine.cooking.Pace
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.Servings
import com.bigpapituna.sharpears.engine.cooking.TalkTurns
import com.bigpapituna.sharpears.engine.cooking.Talks
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.ui.ChunkyButton
import com.bigpapituna.sharpears.ui.LessonDeps
import com.bigpapituna.sharpears.ui.Numeric
import kotlinx.coroutines.delay

/** The session's three parts (2.21): what you need on the counter, the steps, the finish. */
private enum class Phase { PREP, COOK, FINISH }

/** 2.21: said as the checklist opens. */
internal const val PREP_LINE = "First, get everything out. Tick each thing off as it lands on the counter."
/** A recipe with this many ingredients or fewer goes straight to its first step. */
internal const val PREP_MIN = 3

/**
 * A guided cooking session (packs, docs/PACKS-PLAN.md "Cooking"; 2.21 kitchen). It opens on the mise en place: each ingredient
 * (for the servings chosen on the recipe page) a box to tick, Ready or "next" starts, Skip too; a dish of two things or fewer
 * goes straight in. Then the step's text large, its picture, the mic's state, Repeat and Next. Each step's text is said as it
 * opens. A step with a timer starts one that keeps running after Next (CookTimers): a slim bar over the step shows every
 * timer with its time left, a tap shows that step (Next then goes back to the step being cooked), and the voice says "Time's
 * up: the onion." as each ends. Next (the button, or "next" / "done") grades the pace of the step being cooked against its
 * seconds (CookPace) and says a line from that pace's bag; a step's checkIn seconds with nothing said or tapped gets the
 * CHECK_IN line once. The last Next opens the finish (CookFinish: the coach's line, the plate's photo, a rating, a note, the
 * Cookbook, the share card); leaving it ends the session: [onEnded] gets a Report whose extraScore carries the stars
 * (CookPace.score), so LessonScreen passes the lesson unchanged. The session owns the mic: piano's MicInput is stopped if it
 * runs and never started here; the recogniser goes at the finish (the camera and the rating need no ears) or with the screen.
 * 2.22, how much the coach says (KitchenStore.talk): QUIET only the steps and the timers; NORMAL as above; CHATTY adds a
 * line as the first step opens, each step's chat after its text, and a question on whether the step is ready (its ask, else
 * CHAT_ASK) after CookPace.askAfter of quiet or as its timer ends, in place of the check-in: "yes" moves on (CHAT_YES, no
 * pace line), "not yet" waits (CHAT_NOT_YET) and asks again CookPace.REASK later, up to MAX_ASKS times a step.
 * cook-talk: a step's chat and ask are the first of its tips and questions; its recipe's talk file (engine/cooking/Talk.kt)
 * adds more, and they take turns (TalkTurns, kept per profile): each opening says the next tip not yet heard this cook, none
 * once all have been; each question is the next of the step's, and the bag's only when the step has none.
 */
@Composable
fun CookSession(game: Game.CookSession, deps: LessonDeps, onEnded: (Report) -> Unit, modifier: Modifier = Modifier) {
    val recipe = remember(game.recipeId) { Recipes.of(game.recipeId) }
    val steps = recipe.steps
    val voice = deps.voice
    val context = LocalContext.current
    val kitchen = remember(deps.prefs.profileId) { KitchenStore(context, deps.prefs.profileId) }
    val needs = remember(recipe.id) { recipe.ingredients.map { Servings.scale(it, recipe.serves, kitchen.book.servings(recipe.id) ?: recipe.serves) } }
    // 2.22.1 (review R-01): the session's place, its clocks and its timers are saved state, so a dark-mode flip, a locale change,
    // the camera trip and a process death bring it back where it was. The clocks are elapsedRealtime, which keeps counting while
    // the process is gone (only a reboot resets it, and a reboot drops the saved state too), so a timer's end stays right.
    var phase by rememberSaveable { mutableStateOf(if (recipe.ingredients.size < PREP_MIN) Phase.COOK else Phase.PREP) }
    val ticked = rememberSaveable(saver = listSaver({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf<Int>() }
    var at by rememberSaveable { mutableIntStateOf(0) }          // the step being cooked
    var view by rememberSaveable { mutableIntStateOf(0) }        // the step shown (a timer's, when tapped)
    var opened by rememberSaveable { mutableIntStateOf(-1) }     // the step whose opening (said, clock, timer) is done
    var stepAt by rememberSaveable { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var quietFrom by rememberSaveable { mutableLongStateOf(stepAt) }
    var now by remember { mutableLongStateOf(stepAt) }
    var checkedIn by rememberSaveable { mutableStateOf(false) }
    var timers by rememberSaveable { mutableStateOf(emptyList<KitchenTimer>()) }
    var stars by rememberSaveable { mutableIntStateOf(0) }       // the finish's stars, once the last step is done
    val doneLine = rememberSaveable { mutableStateOf("") }
    val paces = rememberSaveable { mutableListOf<Pace?>() }
    val talk = remember { kitchen.talk }
    var asking by rememberSaveable { mutableStateOf(false) }     // CHATTY: a question waits for yes / not yet
    var asks by rememberSaveable { mutableIntStateOf(0) }        // questions asked on this step
    // cook-talk: the recipe's talk file (engine/cooking/Talk.kt; none or a bad one: the steps' own lines), whose turn it is
    // (kept per profile beside the praise bags) and the tips and questions this cook has heard (saved state like the rest).
    val talkLines = remember(recipe.id) { Talks.of(recipe) { Log.d(TAG, "cook: $it") } }
    val turns = remember(deps.prefs.profileId) { TalkTurns(deps.prefs.praiseStore) }
    val heard = rememberSaveable(saver = listSaver({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf<String>() }

    fun say(line: String, interrupt: Boolean = false) = voice.speak(line, interrupt = interrupt)

    fun start(by: String) {
        if (phase != Phase.PREP) return
        Log.d(TAG, "cook: ${recipe.id} prep ${ticked.size}/${needs.size} ticked, started by $by")
        phase = Phase.COOK
    }
    fun ask(why: String) {
        asking = true; asks++
        // cook-talk: the step's questions take turns (its ask, then its talk file's); a step with none asks from the bag.
        val own = turns.ask(recipe, at, talkLines, heard)?.also { heard += it }
        val line = own ?: PaceBag.CHAT_ASK.next()
        Log.d(TAG, "cook: step ${at + 1} asks ($why, ${asks}/${CookPace.MAX_ASKS}${if (own != null) ", ${talkLines.asks(recipe, at).indexOf(own) + 1} of ${talkLines.asks(recipe, at).size}" else ", bag"}): \"$line\"")
        say(line)
    }
    fun next(by: String, react: Boolean = talk != CookTalk.QUIET) {
        if (phase != Phase.COOK) return
        val t = SystemClock.elapsedRealtime()
        if (view != at) { Log.d(TAG, "cook: back from step ${view + 1} to step ${at + 1} by $by"); view = at; return }
        val step = steps[at]
        val pace = CookPace.of(t - stepAt, step.seconds)
        paces += pace
        val line = if (react) pace?.bag?.next() else null
        Log.d(TAG, "cook: ${recipe.id} step ${at + 1}/${steps.size} next by $by after ${(t - stepAt) / 100 / 10.0} s " +
            "(expected ${step.seconds} s): ${pace?.name?.lowercase() ?: "untimed"}${line?.let { " \"$it\"" } ?: ""}")
        line?.let { say(it, interrupt = true) }
        timers = CookTimers.clear(timers, at, t)
        if (at == steps.lastIndex) {
            stars = CookPace.stars(paces)
            Log.d(TAG, "cook: ${recipe.id} finished, ${paces.count { it == Pace.LATE }} step(s) over double time, $stars stars")
            val finish = CookPace.finish(stars, CookPace.rushed(paces))
            // 2.22.1 (QA K-09): the dinner bag's lines are for a dinner; a snack, side or dessert gets the stars line, as a skill does.
            val dinner = recipe.category == "dinner"
            doneLine.value = if (dinner) PaceBag.DINNER_DONE.next() else finish
            if (talk != CookTalk.QUIET) {
                say(finish, interrupt = line == null && react)   // not over CHAT_YES
                if (dinner) say(doneLine.value)
            }
            phase = Phase.FINISH
        } else { at++; view = at }
    }
    fun command(c: CookCommand, by: String) {
        quietFrom = SystemClock.elapsedRealtime()
        when {
            phase == Phase.PREP -> when (c) {
                CookCommand.NEXT, CookCommand.YES -> start(by)
                CookCommand.NOT_YET -> {}
                else -> say(PREP_LINE, interrupt = true)
            }
            phase == Phase.FINISH -> {}
            c == CookCommand.YES || c == CookCommand.NOT_YET -> if (asking) {
                asking = false
                Log.d(TAG, "cook: step ${at + 1} answered ${c.name.lowercase()} by $by")
                if (c == CookCommand.YES) { say(PaceBag.CHAT_YES.next(), interrupt = true); next(by, react = false) }
                else say(PaceBag.CHAT_NOT_YET.next(), interrupt = true)
            }
            c == CookCommand.NEXT -> next(by)
            c == CookCommand.REPEAT -> { Log.d(TAG, "cook: step ${view + 1} repeat by $by"); say(steps[view].text, interrupt = true) }
            else -> CookPace.howLong(steps[view], view, timers, SystemClock.elapsedRealtime()).let { Log.d(TAG, "cook: how long by $by: \"$it\""); say(it, interrupt = true) }
        }
    }
    val onCommand by rememberUpdatedState(::command)

    // The mic is the session's: the note matcher must not hold it too.
    val ears = remember { CookListener(context) { c, heard -> onCommand(c, "voice (\"$heard\")") } }
    val view0 = LocalView.current
    DisposableEffect(ears) {
        if (deps.mic.source.value != null) { deps.mic.stop(); Log.d(TAG, "cook: piano mic stopped, the session owns the mic") }
        ears.open(deps.mic.hasPermission())
        view0.keepScreenOn = true        // hands are busy: the screen stays on while the session is open
        onDispose { ears.release(); view0.keepScreenOn = false }
    }
    // The app's own voice comes out of the speaker next to the mic: the recogniser waits while it talks.
    val talking = voice.speaking.value || voice.extraTalking.value
    LaunchedEffect(talking) { if (talking) ears.pause() else { delay(300); ears.resume() } }

    LaunchedEffect(phase == Phase.PREP) { if (phase == Phase.PREP) { Log.d(TAG, "cook: ${recipe.id} prep, ${needs.size} things, talk ${talk.name.lowercase()}"); if (talk != CookTalk.QUIET) say(PREP_LINE) } }
    // QA-2.21 K-02: the mic closes at the finish, not when the screen goes (the camera and the rating come first).
    LaunchedEffect(phase == Phase.FINISH) { if (phase == Phase.FINISH) ears.release() }
    // Each step: said as it opens, its clock started, its timer (if it has one) started.
    LaunchedEffect(at, phase == Phase.COOK) {
        if (phase != Phase.COOK) return@LaunchedEffect
        val t = SystemClock.elapsedRealtime()
        if (opened == at) return@LaunchedEffect        // 2.22.1: back after a recreate, the step already open: nothing again
        opened = at
        val step = steps[at]
        stepAt = t; quietFrom = t; checkedIn = false; asking = false; asks = 0
        if (step.timer) timers = CookTimers.start(timers, at, step.seconds, CookTimers.shortName(step.text), t)
        Log.d(TAG, "cook: ${recipe.id} step ${at + 1}/${steps.size} (${step.seconds} s${if (step.timer) ", timer \"${CookTimers.shortName(step.text) ?: "step ${at + 1}"}\", ${timers.count { now < it.endsAt }} running" else ""}${if (step.checkIn > 0) ", check-in ${step.checkIn} s" else ""})")
        if (talk == CookTalk.CHATTY && at == 0) say(PaceBag.CHAT_START.next())
        say(step.text)
        // cook-talk: the step's next tip in turn (its chat, then its talk file's), never one this cook has heard; none once all are.
        if (talk == CookTalk.CHATTY) turns.tip(recipe, at, talkLines, heard)?.let { tip ->
            heard += tip
            Log.d(TAG, "cook: step ${at + 1} tip ${talkLines.tips(recipe, at).indexOf(tip) + 1} of ${talkLines.tips(recipe, at).size}")
            say(tip)
        }
    }
    // The clock: every timer's end (on the steps and at the finish) and the step's check-in.
    LaunchedEffect(Unit) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            if (phase != Phase.PREP) {
                val due = CookTimers.due(timers, now)
                if (due.isNotEmpty()) {
                    timers = CookTimers.said(timers, due)
                    due.forEach { t -> CookTimers.line(t).let { Log.d(TAG, "cook: step ${t.step + 1} timer up: \"$it\""); say(it) } }
                    if (talk == CookTalk.CHATTY && phase == Phase.COOK && asks == 0 && due.any { it.step == at }) ask("its timer ended")
                }
            }
            val askIn = if (asks == 0) CookPace.askAfter(steps[at]) else CookPace.REASK
            if (talk == CookTalk.CHATTY && phase == Phase.COOK && !asking && asks < CookPace.MAX_ASKS && askIn > 0 && now - quietFrom >= askIn * 1000L)
                ask("${(now - quietFrom) / 1000} s quiet")
            if (talk == CookTalk.NORMAL && phase == Phase.COOK && CookPace.checkInDue(now - quietFrom, steps[at].checkIn, checkedIn)) {
                checkedIn = true
                val line = PaceBag.CHECK_IN.next()
                Log.d(TAG, "cook: step ${at + 1} check-in after ${(now - quietFrom) / 1000} s quiet: \"$line\"")
                say(line)
            }
            delay(250)
        }
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 2.20 merge: the dish (or the skill) in the header; 2.21: a Trending dish's own photo too.
            RecipeImage(recipe.id, Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.size(10.dp))
            Text(when (phase) { Phase.PREP -> "Before you start"; Phase.FINISH -> if (recipe.category == "dinner") "Dinner's ready" else "Ready"
                else -> "Step ${view + 1} of ${steps.size}" }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.weight(1f))
            if (phase != Phase.FINISH) EarChip(ears.state, asking)
        }
        when (phase) {
            Phase.PREP -> Prep(needs, ticked, Modifier.weight(1f), onReady = { start("button") }, onSkip = { start("skip") })
            Phase.FINISH -> {
                if (timers.any { !it.said }) TimerBar(CookTimers.shown(timers).filter { !it.said }, now, -1) {}
                CookFinish(recipe, kitchen, doneLine.value, onDone = { onEnded(Report(emptyList(), 0, 0, null, extraScore = CookPace.score(stars), rounds = steps.size)) }, Modifier.weight(1f))
            }
            Phase.COOK -> {
                val step = steps[view]
                val bar = CookTimers.shown(timers)
                // The slim bar: every timer, unless the only one is the step on screen (its own clock is below).
                if (bar.size > 1 || bar.singleOrNull()?.step?.let { it != view } == true) TimerBar(bar, now, view) { t ->
                    Log.d(TAG, "cook: timer of step ${t.step + 1} tapped (${CookTimers.leftMs(t, now) / 1000} s left), showing it")
                    view = t.step
                    timers = CookTimers.clear(timers, t.step, now)
                }
                // 2.20.2: the step's photo, or its streamed clip (StepClip.kt); 2.26.1: arranged by CookLayout.kt.
                CookStepLayout(stepAspect(recipe.id, view), Modifier.weight(1f),
                    picture = { StepPicture(recipe.id, view, it) },
                    text = { m, small -> Text(step.text, style = MaterialTheme.typography.headlineSmall.copy(fontSize = if (small) 22.sp else 26.sp, lineHeight = if (small) 29.sp else 34.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = m.fillMaxWidth().verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite }) },
                    clock = { slim -> StepClock(step, timers.firstOrNull { it.step == view }, now, slim) },
                    buttons = {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { command(CookCommand.REPEAT, "button") }) { Text("Repeat") }
                            ChunkyButton(onClick = { command(CookCommand.NEXT, "button") }, Modifier.weight(1f)) {
                                Text(if (view != at) "Back to step ${at + 1}" else if (at == steps.lastIndex) "Finish" else "Next", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    })
            }
        }
    }
}

/**
 * The step's own timer, big (its time left, or "Time's up"), else "About ..." for a step with seconds, else nothing.
 * [slim]: the timer as one row, its time and its word side by side (CookStepLayout under a stacked picture).
 */
@Composable
private fun StepClock(step: CookStep, mine: KitchenTimer?, now: Long, slim: Boolean = false) {
    if (step.timer && mine != null && slim) {
        val left = CookTimers.leftMs(mine, now)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(CookPace.clock(left), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                color = if (left > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(12.dp))
            Text(if (left > 0) "Timer" else CookPace.TIMER_UP, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else if (step.timer && mine != null) {
        val left = CookTimers.leftMs(mine, now)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(CookPace.clock(left), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold,
                color = if (left > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
            Text(if (left > 0) "Timer" else CookPace.TIMER_UP, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else if (step.seconds > 0) {
        Text("About ${CookPace.words(step.seconds * 1000L)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The mise en place: each thing the dish needs, a box to tick; Ready (or "next") starts the steps, Skip does too. */
@Composable
private fun Prep(needs: List<String>, ticked: MutableList<Int>, modifier: Modifier, onReady: () -> Unit, onSkip: () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Get everything out", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text("${ticked.size} of ${needs.size} on the counter", style = Numeric.merge(MaterialTheme.typography.bodyMedium), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            needs.forEachIndexed { i, line ->
                val on = i in ticked
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Checkbox) { if (on) ticked -= i else ticked += i }
                    .padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                    Text(line, style = MaterialTheme.typography.bodyLarge, color = if (on) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onSkip) { Text("Skip") }
            ChunkyButton(onClick = onReady, Modifier.weight(1f)) { Text("Ready", style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/** The running timers, slim: each one's name and time left (ended ones in the accent), the one on screen marked; a tap shows its step. */
@Composable
private fun TimerBar(timers: List<KitchenTimer>, now: Long, showing: Int, onTap: (KitchenTimer) -> Unit) {
    val c = MaterialTheme.colorScheme
    LazyRow(Modifier.fillMaxWidth(), contentPadding = PaddingValues(0.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(timers, key = { it.step }) { t ->
            val left = CookTimers.leftMs(t, now)
            val up = left == 0L
            val bg = when { up -> c.primary; t.step == showing -> c.secondaryContainer; else -> c.surfaceContainerHigh }
            val ink = if (up) c.onPrimary else c.onSurface
            Row(Modifier.clip(CircleShape).background(bg).clickable(role = Role.Button, onClickLabel = "Show step ${t.step + 1}") { onTap(t) }
                .padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_timer), contentDescription = null, tint = ink, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(CookTimers.label(t), style = MaterialTheme.typography.labelLarge, color = ink)
                Spacer(Modifier.size(8.dp))
                Text(if (up) "Up" else CookPace.clock(left), style = Numeric.merge(MaterialTheme.typography.labelLarge), color = ink)
            }
        }
    }
}

/** The mic's state in words: what you can say (yes or not yet while a question waits), waiting for the voice, or off (the buttons). */
@Composable
private fun EarChip(state: EarState, asking: Boolean) {
    val (dot, words) = when (state) {
        EarState.LISTENING -> Color(0xFF4CAF50) to if (asking) "Say yes or not yet" else "Say next, repeat, how long"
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
