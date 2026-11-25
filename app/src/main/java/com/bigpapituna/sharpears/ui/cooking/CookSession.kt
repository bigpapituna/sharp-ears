package com.bigpapituna.sharpears.ui.cooking

import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextDecoration
import com.bigpapituna.sharpears.ui.Good
import com.bigpapituna.sharpears.ui.motion.pulse
import com.bigpapituna.sharpears.ui.motion.rememberHaptics
import com.bigpapituna.sharpears.ui.reducedMotion
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.semantics.contentDescription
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
import com.bigpapituna.sharpears.engine.cooking.CardKind
import com.bigpapituna.sharpears.engine.cooking.Cook
import com.bigpapituna.sharpears.engine.cooking.CaptionMode
import com.bigpapituna.sharpears.engine.cooking.CookCaptions
import com.bigpapituna.sharpears.engine.cooking.CookCommand
import com.bigpapituna.sharpears.engine.cooking.CookEars
import com.bigpapituna.sharpears.engine.cooking.EarTap
import com.bigpapituna.sharpears.engine.cooking.CookPace
import com.bigpapituna.sharpears.engine.cooking.CookPlay
import com.bigpapituna.sharpears.engine.cooking.CookStep
import com.bigpapituna.sharpears.engine.cooking.CookTalk
import com.bigpapituna.sharpears.engine.cooking.CookTimers
import com.bigpapituna.sharpears.engine.cooking.CookTwo
import com.bigpapituna.sharpears.engine.cooking.KitchenTimer
import com.bigpapituna.sharpears.engine.cooking.NextMove
import com.bigpapituna.sharpears.engine.cooking.Pace
import com.bigpapituna.sharpears.engine.cooking.PlayCard
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.Servings
import com.bigpapituna.sharpears.engine.cooking.StepFit
import com.bigpapituna.sharpears.engine.cooking.Substitutions
import com.bigpapituna.sharpears.engine.cooking.SwapTable
import com.bigpapituna.sharpears.engine.cooking.TalkTurns
import com.bigpapituna.sharpears.engine.cooking.Talks
import com.bigpapituna.sharpears.engine.cooking.Taste
import com.bigpapituna.sharpears.engine.cooking.TimerAction
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.extras.Extras
import com.bigpapituna.sharpears.reminder.KitchenAlarm
import com.bigpapituna.sharpears.reminder.Reminder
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
 * cook-play (engine/cooking/CookPlay.kt, the words in assets/cooking/play/play.json): CHATTY, in a long timer's dead time, one
 * wait moment (a quiz, a tease, a dare) on a card under the step, answered by voice or its buttons, leaving quietly after
 * CookPlay.CARD_MS unanswered (three a cook, one a timer, never in a timer's last 30 seconds, never while something else is
 * on); NORMAL and CHATTY, a step that asks you to taste gets the taste card after its line (Salt, Something sharp, Heat,
 * Nothing). Help (the button or "help") opens "What's wrong?", a fix for each problem said in turn. "Yes chef" counts as Next
 * and every other one earns a praise line (not QUIET); "what's next" says the following step without moving on and shows it.
 * cook-two (engine/cooking/CookTwo.kt): with Cooking together on, the steps alternate between you and your date from the first
 * (each shows whose it is; its chip, or "swap", gives the step being cooked to the other), the coach hands the work over as the
 * turn changes (a line from the cook's bag before the step's own, once a step, not QUIET), the checklist is in two halves, the
 * wait moments are the pair's, and the pair has its own start line and dinner's finish line.
 */
@Composable
fun CookSession(game: Game.CookSession, deps: LessonDeps, onEnded: (Report) -> Unit, modifier: Modifier = Modifier) {
    val recipe = remember(game.recipeId) { Recipes.of(game.recipeId) }
    // 2.33.0: the recipe's recorded lines from the media host when cooking starts from anywhere (a lesson, Cook again, a restore).
    LaunchedEffect(recipe.id) { com.bigpapituna.sharpears.audio.Narration.want(com.bigpapituna.sharpears.audio.Narration.recipe(recipe)) }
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
    var askedAt by rememberSaveable { mutableLongStateOf(0L) }  // cook-audit: when the question waiting was asked (it expires)
    // cook-talk: the recipe's talk file (engine/cooking/Talk.kt; none or a bad one: the steps' own lines), whose turn it is
    // (kept per profile beside the praise bags) and the tips and questions this cook has heard (saved state like the rest).
    val talkLines = remember(recipe.id) { Talks.of(recipe) { Log.d(TAG, "cook: $it") } }
    val turns = remember(deps.prefs.profileId) { TalkTurns(deps.prefs.praiseStore) }
    val heard = rememberSaveable(saver = listSaver({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf<String>() }
    // cook-play: the play file (none or a bad one: no cards, no Help); the card under the step; the wait moments offered this cook
    // and the steps whose timer had one; the steps whose taste card has shown; the yes chefs heard; "what's next"'s peek (the step
    // shown, -1 none, steps.size the last step's line) and when; the rescue sheet, the problem picked and the fix said. All saved
    // state, so a recreate brings each back without saying it again.
    val play = remember { CookPlay.content }
    var card by rememberSaveable { mutableStateOf<PlayCard?>(null) }
    var waits by rememberSaveable { mutableIntStateOf(0) }
    val waitedOn = rememberSaveable(saver = listSaver({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf<Int>() }
    val tasted = rememberSaveable(saver = listSaver({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf<Int>() }
    var chefs by rememberSaveable { mutableIntStateOf(0) }
    var peek by rememberSaveable { mutableIntStateOf(-1) }
    var peekAt by rememberSaveable { mutableLongStateOf(0L) }
    var rescueOpen by rememberSaveable { mutableStateOf(false) }
    var rescueId by rememberSaveable { mutableStateOf<String?>(null) }
    var rescueFix by rememberSaveable { mutableStateOf("") }
    // cook-step 5: "Missing something?": the sheet open, the ingredient line picked (saved state); the swap table, read off the main
    // thread once a process (engine/cooking/Substitutions.kt).
    var swapOpen by rememberSaveable { mutableStateOf(false) }
    var swapPick by rememberSaveable { mutableStateOf<String?>(null) }
    val swapTable = remember { mutableStateOf<SwapTable?>(null) }
    LaunchedEffect(Unit) { swapTable.value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Substitutions.table } }
    // cook-audit: when Next last came (the double-tap guard; a recreate starts it again) and when the last step's Next armed the finish.
    val lastNext = remember { longArrayOf(0L) }
    var finishAt by rememberSaveable { mutableLongStateOf(0L) }
    // cook-two: Cooking together, as the recipe page left it when the session opened; the steps given to the other cook (CookTwo.whose),
    // the steps already handed over, and whether the pair was greeted. Saved state, so a recreate says none of it again.
    // 2.31.0: only where the build's extra offers it for this profile (Extras.together); a stored "on" elsewhere is not used.
    val together = rememberSaveable { kitchen.together && Extras.together() }
    val swapped = rememberSaveable(saver = listSaver({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf<Int>() }
    val handed = rememberSaveable(saver = listSaver({ it.toList() }, { it.toMutableStateList() })) { mutableStateListOf<Int>() }
    var greeted by rememberSaveable { mutableStateOf(false) }
    // 2.32.0 walk fix: the lines the voice cannot say (the coach on, a line he has not recorded: Voice.silent) and that are not
    // on screen already, each with when it leaves (CookPlay.readMs); shown on a card under the step (ShownCard). Not saved: a
    // recreate says nothing again, so it has nothing new to show.
    val shownLines = remember { mutableStateListOf<Pair<String, Long>>() }
    // cook-step 1: captions (engine/cooking/CookCaptions.kt). The lines said that are not on screen (and their Plain-look words),
    // so the one being said now (Voice.saying, read by the clock) shows under the step while it plays; the question waiting for a
    // yes keeps its words on the step. Never for a kid's profile (the kids wall; Voice.kid is the profile's own flags too).
    val who = com.bigpapituna.sharpears.ui.family.profile()
    val kidWall = who.isKid || who.bigKid
    val captioned = remember { HashSet<String>() }
    val caption = remember { mutableStateOf<String?>(null) }
    var askLine by rememberSaveable { mutableStateOf("") }
    // cook-step 4: the cook's mute (the header's speaker button): nothing is said for the rest of the cook, or until it is tapped
    // again; every line is written instead (CookCaptions). Not the phone's volume: the timers' chime still sounds (audio/Stage).
    var hushed by rememberSaveable { mutableStateOf(false) }
    fun captions() = CookCaptions.mode(kidWall || voice.kid(), voice.enabled, hushed = hushed, always = deps.prefs.captionsAlways)
    // cook-motion: a heard command flashes on the ear chip ("Heard: next", green, HEARD_MS) with a tick, so a voice command is
    // answered within a beat even before the step changes; "next" also presses the Next button, so voice and touch look alike.
    val caught = remember { mutableStateOf<Pair<String, Long>?>(null) }
    val nextPress = remember { MutableInteractionSource() }
    val prefs = deps.prefs
    val haptics = rememberHaptics().also { it.enabled = prefs.haptics }
    val scope = rememberCoroutineScope()
    val still = reducedMotion()
    fun heardFlash(c: CookCommand) {
        val answer = card?.takeIf { c.pick >= 0 }?.let { k -> if (k.kind == CardKind.TASTE) Taste.entries.getOrNull(c.pick)?.label else play.wait(k.id)?.answers?.getOrNull(c.pick) }
        caught.value = heardWords(c, answer) to SystemClock.elapsedRealtime()
        haptics.tick()
        if (c == CookCommand.NEXT && phase == Phase.COOK) scope.launch {
            val press = PressInteraction.Press(Offset.Zero)
            nextPress.emit(press); delay(140); nextPress.emit(PressInteraction.Release(press))
        }
    }

    /**
     * Says [line], unless [onScreen] (the step's words, a card's) captioned (CookCaptions): shown while it is said, or, when the
     * voice cannot say it or says nothing (guidance off with Always show, the mute), on the card for its reading time.
     */
    fun say(line: String, interrupt: Boolean = false, onScreen: Boolean = false) {
        val mode = captions()
        val silent = voice.silent(line)
        if (CookCaptions.timed(mode, onScreen, silent)) {
            shownLines += line to SystemClock.elapsedRealtime() + CookPlay.readMs(line)
            while (shownLines.size > SHOWN_AT_ONCE) shownLines.removeAt(0)     // ponytail: the newest two; quick taps skip the oldest
            Log.d(TAG, "cook: shown on a card (${if (silent) "not said" else mode.name.lowercase()}): \"$line\"")
        } else if (CookCaptions.whileSaid(mode, onScreen, silent)) {
            captioned += line; captioned += com.bigpapituna.sharpears.engine.family.PlainLook.calm(line, spoken = true)
        }
        if (hushed) { Log.d(TAG, "cook: muted, not said: \"$line\""); return }
        voice.speak(line, interrupt = interrupt)
    }
    /** cook-audit: the timers after a clear or an ack; one just put away has its alarm and notification taken down (KitchenAlarm). */
    fun putAway(next: List<KitchenTimer>) {
        next.filter { n -> n.cleared && timers.none { it.step == n.step && it.cleared } }.forEach { KitchenAlarm.cancel(context, it.step) }
        timers = next
    }
    /**
     * cook-step 2: [action] on [step]'s timer from its clock (CookTimers.act): ended timers are put away first (the screen was
     * seen), then its alarm follows it (CookTimers.alarmAt): set again at the new end (the same PendingIntent: the old time
     * goes), or taken down while it is paused. A timer started again or given a minute after it ended chimes and is said again.
     */
    fun timerAct(step: Int, action: TimerAction) {
        val t = SystemClock.elapsedRealtime()
        quietFrom = t
        putAway(CookTimers.ack(timers, t))
        timers = CookTimers.act(timers, step, action, steps[step].seconds, t)
        val mine = timers.firstOrNull { it.step == step } ?: return
        val alarm = CookTimers.alarmAt(mine, t)
        if (alarm != null) KitchenAlarm.schedule(context, mine) else KitchenAlarm.cancel(context, step)
        Log.d(TAG, "cook: step ${step + 1} timer ${action.name.lowercase()}, ${CookTimers.leftMs(mine, t) / 1000} s left, alarm ${if (alarm != null) "set" else "off"}")
    }
    /** cook-step 4: the mute on or off; on, what is being said stops now (the voice and the build's extra), the chime is untouched. */
    fun hush(by: String) {
        hushed = !hushed
        if (hushed) { voice.stop(); Extras.hush() }
        haptics.tick()
        Log.d(TAG, "cook: voice ${if (hushed) "muted" else "back on"} by $by on step ${at + 1}")
    }
    fun dropCard(why: String) { card?.let { Log.d(TAG, "cook: step ${it.step + 1} ${it.kind.name.lowercase()} card ${it.id} left ($why)"); card = null } }

    /** cook-two: the pair's line as the session opens, once (not QUIET). */
    fun greetTwo() {
        if (!together || greeted || talk == CookTalk.QUIET || play.two.start.isEmpty()) return
        greeted = true
        val line = Heated.next(CookTwo.START_BAG, play.two.start)
        Log.d(TAG, "cook: ${recipe.id} cooking together, start: \"$line\"")
        say(line)
    }
    /** cook-two: the coach hands the step being cooked to [to], a line from that cook's bag, once a step. */
    fun handOff(to: Cook) {
        val lines = CookTwo.handoffLines(to, play).takeIf { it.isNotEmpty() } ?: return
        handed += at
        val line = Heated.next(CookTwo.handoffBag(to), lines)
        Log.d(TAG, "cook: step ${at + 1} handed to ${to.name.lowercase()}: \"$line\"")
        say(line)
    }
    /** cook-two: the step being cooked goes to the other cook (its chip, or "swap"); the other steps keep theirs. */
    fun swap(by: String) {
        if (!together || phase != Phase.COOK) return
        val turned = CookTwo.swap(swapped.toList(), at)
        swapped.clear(); swapped.addAll(turned)
        Log.d(TAG, "cook: step ${at + 1} swapped by $by, ${CookTwo.whose(at, swapped).name.lowercase()} now")
        CookTwo.handoffOnSwap(at, swapped, handed, talk)?.let { handOff(it) }   // queued: the step's own words are not cut off
    }
    fun start(by: String) {
        if (phase != Phase.PREP) return
        Log.d(TAG, "cook: ${recipe.id} prep ${ticked.size}/${needs.size} ticked, started by $by")
        phase = Phase.COOK
    }
    fun ask(why: String) {
        dropCard("a question")
        asking = true; asks++; askedAt = SystemClock.elapsedRealtime()
        // cook-talk: the step's questions take turns (its ask, then its talk file's); a step with none asks from the bag.
        val own = turns.ask(recipe, at, talkLines, heard)?.also { heard += it }
        val line = own ?: Heated.next(PaceBag.CHAT_ASK)
        askLine = line
        Log.d(TAG, "cook: step ${at + 1} asks ($why, ${asks}/${CookPace.MAX_ASKS}${if (own != null) ", ${talkLines.asks(recipe, at).indexOf(own) + 1} of ${talkLines.asks(recipe, at).size}" else ", bag"}): \"$line\"")
        say(line)
    }
    fun next(by: String, react: Boolean = talk != CookTalk.QUIET) {
        if (phase != Phase.COOK) return
        val t = SystemClock.elapsedRealtime()
        // cook-audit: a double tap is one Next; the last step's first Next only asks (the button reads "Tap again to finish").
        when (CookPace.nextMove(lastNext[0], finishAt, t, lookingBack = view != at, last = at == steps.lastIndex)) {
            NextMove.DROP -> { Log.d(TAG, "cook: next by $by ${t - lastNext[0]} ms after the last, dropped"); return }
            NextMove.RETURN -> { lastNext[0] = t; Log.d(TAG, "cook: back from step ${view + 1} to step ${at + 1} by $by"); view = at; return }
            NextMove.ARM -> { lastNext[0] = t; finishAt = t; Log.d(TAG, "cook: finish armed by $by"); return }
            NextMove.MOVE -> lastNext[0] = t
        }
        dropCard("moved on"); peek = -1
        val step = steps[at]
        val pace = CookPace.graded(t - stepAt, step.seconds, at, timers, t)
        paces += pace
        val line = if (react) pace?.bag?.let(Heated::next) else null
        Log.d(TAG, "cook: ${recipe.id} step ${at + 1}/${steps.size} next by $by after ${(t - stepAt) / 100 / 10.0} s " +
            "(expected ${step.seconds} s): ${pace?.name?.lowercase() ?: "untimed"}${line?.let { " \"$it\"" } ?: ""}")
        line?.let { say(it, interrupt = true) }
        putAway(CookTimers.clear(timers, at, t))
        if (at == steps.lastIndex) {
            stars = CookPace.stars(paces)
            Log.d(TAG, "cook: ${recipe.id} finished, ${paces.count { it == Pace.LATE }} step(s) over double time, $stars stars")
            val finish = CookPace.finish(stars, CookPace.rushed(paces))
            // 2.22.1 (QA K-09): the dinner bag's lines are for a dinner; a snack, side or dessert gets the stars line, as a skill does
            // (cook-lunch: a lunch and a breakfast too; DINNER_DONE says "dinner" all through).
            val dinner = recipe.category == "dinner"
            // cook-two: cooked together, the pair's finish line in place of the dinner's.
            doneLine.value = if (!dinner) finish else if (together && play.two.finish.isNotEmpty()) Heated.next(CookTwo.FINISH_BAG, play.two.finish)
                else Heated.next(PaceBag.DINNER_DONE)
            if (talk != CookTalk.QUIET) {
                say(finish, interrupt = line == null && react, onScreen = !dinner)   // not over CHAT_YES; a skill shows it as its finish line
                if (dinner) say(doneLine.value, onScreen = true)
            }
            phase = Phase.FINISH
        } else { at++; view = at }
    }
    /**
     * cook-audit: the step before the one on screen, shown (a look-back: the step being cooked, its clock and its timers stay;
     * nothing is said or graded). Next then reads "Back to step N" and returns, as from a timer's step.
     */
    fun back(by: String) {
        if (phase != Phase.COOK || view == 0) return
        view = CookPace.back(view); peek = -1
        putAway(CookTimers.clear(timers, view, SystemClock.elapsedRealtime()))
        Log.d(TAG, "cook: back to step ${view + 1} by $by (cooking step ${at + 1})")
    }
    /** cook-play: a wait moment from the bag (every one before any repeats, per profile), on a card, its question said. */
    fun offerWait(t: Long) {
        // heat-dial: at the coach's dial (Heated), each moment by its question's recording. cook-two: together, the pair's set only.
        val m = play.wait(Heated.next(CookTwo.waitBag(together), CookTwo.waits(play, together).map { it.id }, spoken = { id -> play.wait(id)?.say ?: id })) ?: return
        waits++; waitedOn += at
        card = PlayCard(CardKind.valueOf(m.kind.name), m.id, at, t)
        Log.d(TAG, "cook: step ${at + 1} wait moment ${m.id} ($waits of ${CookPlay.PER_COOK}): \"${m.say}\"")
        say(m.say, onScreen = true)
    }
    /** cook-play: the card's answer [i] (a button or its words): the line for it said and shown, a skipped dare just leaves. */
    fun answer(i: Int, by: String) {
        val c = card?.takeIf { it.picked < 0 } ?: return
        val line = when (c.kind) {
            CardKind.TASTE -> Taste.entries.getOrNull(i)?.let { t -> play.taste[t]?.takeIf { it.isNotEmpty() }?.let { CookPlay.turn(deps.prefs.praiseStore, "taste.${t.key}", it) } }
            // heat-dial: a tease's answer with several reactions draws one at the coach's dial.
            else -> play.wait(c.id)?.let { w -> w.reacts.getOrNull(i)?.let { r -> if (r.size > 1) Heated.next("cook.react.${w.id}.$i", r) else r.firstOrNull() } }
        } ?: return
        val right = play.wait(c.id)?.right?.takeIf { it >= 0 }?.let { if (it == i) ", right" else ", wrong" }.orEmpty()
        Log.d(TAG, "cook: step ${c.step + 1} ${c.kind.name.lowercase()} card ${c.id} answered ${i + 1} by $by$right${if (line.isBlank()) ", nothing said" else ": \"$line\""}")
        if (line.isBlank()) { card = null; return }
        card = c.copy(picked = i, reply = line, since = SystemClock.elapsedRealtime())
        say(line, interrupt = true, onScreen = true)
    }
    fun command(c: CookCommand, by: String) {
        quietFrom = SystemClock.elapsedRealtime()
        // cook-audit: anything the cook says or taps means the screen was seen: a timer that is up is put away.
        if (phase == Phase.COOK) putAway(CookTimers.ack(timers, quietFrom))
        when {
            phase == Phase.PREP -> when (c) {
                CookCommand.NEXT, CookCommand.YES, CookCommand.YES_CHEF -> start(by)
                CookCommand.NOT_YET, CookCommand.SWAP -> {}
                CookCommand.BACK -> {}
                else -> say(PREP_LINE, interrupt = true)
            }
            phase == Phase.FINISH -> {}
            c.pick >= 0 -> answer(c.pick, by)
            // cook-play: "yes chef" is Next (or the question's yes); every other one, the first too, a praise line in place of the pace's.
            c == CookCommand.YES_CHEF -> {
                chefs++
                val praise = if (talk != CookTalk.QUIET && play.yesChef.isNotEmpty() && CookPlay.chefPraises(chefs))
                    Heated.next("cook.chef", play.yesChef) else null
                Log.d(TAG, "cook: yes chef $chefs by $by${praise?.let { ": \"$it\"" } ?: ""}")
                when {
                    praise != null -> { asking = false; say(praise, interrupt = true); next(by, react = false) }
                    asking -> command(CookCommand.YES, by)
                    else -> next(by)
                }
            }
            c == CookCommand.WHATS_NEXT -> {
                peek = at + 1; peekAt = SystemClock.elapsedRealtime()
                val line = steps.getOrNull(peek)?.text ?: CookPlay.LAST_STEP
                Log.d(TAG, "cook: what's next on step ${at + 1} by $by: \"$line\"")
                say(line, interrupt = true, onScreen = true)
            }
            c == CookCommand.HELP -> if (play.rescue.isNotEmpty()) { Log.d(TAG, "cook: help opened by $by"); rescueOpen = true; rescueId = null }
            // cook-audit: on the last step the first yes only arms the finish and the question stays open, so a second yes ends it.
            c == CookCommand.YES && asking && at == steps.lastIndex && view == at && !CookPace.finishConfirmed(finishAt, SystemClock.elapsedRealtime()) -> next(by, react = false)
            c == CookCommand.YES || c == CookCommand.NOT_YET -> if (asking) {
                asking = false
                Log.d(TAG, "cook: step ${at + 1} answered ${c.name.lowercase()} by $by")
                if (c == CookCommand.YES) { say(Heated.next(PaceBag.CHAT_YES), interrupt = true); next(by, react = false) }
                else say(Heated.next(PaceBag.CHAT_NOT_YET), interrupt = true)
            }
            c == CookCommand.SWAP -> swap(by)
            c == CookCommand.BACK -> back(by)
            c == CookCommand.NEXT -> next(by)
            c == CookCommand.REPEAT -> { Log.d(TAG, "cook: step ${view + 1} repeat by $by"); say(steps[view].text, interrupt = true, onScreen = true) }
            else -> CookPace.howLong(steps[view], view, timers, SystemClock.elapsedRealtime()).let { Log.d(TAG, "cook: how long by $by: \"$it\""); say(it, interrupt = true) }
        }
    }
    val onCommand by rememberUpdatedState(::command)

    // cook-audit: the first timer a profile starts asks for notifications (Android 13 on), once: an alarm off screen needs them.
    val notifyAsk = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        Log.d(TAG, "cook: notifications ${if (ok) "allowed" else "not allowed"} for the timers")
    }
    fun askNotify() {
        if (android.os.Build.VERSION.SDK_INT < 33 || Reminder.canNotify(context) || kitchen.notifyAsked) return
        kitchen.notifyAsked = true
        Log.d(TAG, "cook: asking for notifications (the first timer)")
        notifyAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    // The mic is the session's: the note matcher must not hold it too.
    // cook-play: the card's answers are heard while it waits for one (CookPlay.ears), never otherwise.
    val picks by rememberUpdatedState(CookPlay.ears(card, play))
    val onHeard by rememberUpdatedState(::heardFlash)
    val ears = remember { CookListener(context, { h -> CookCommand.of(h, picks) }) { c, heard -> onHeard(c); onCommand(c, "voice (\"$heard\")") } }
    // cook-audit: the microphone asked for in the kitchen's own words (MicTrust.kitchenCard), by itself once a profile
    // (CookEars.askOnOpen), then from the "Mic off" chip, which also starts a recogniser that switched itself off again.
    fun earsAgain() {
        if (phase == Phase.FINISH) return
        ears.retry(deps.mic.hasPermission())
        if (voice.speaking.value || voice.extraTalking.value) ears.pause()
    }
    val micAsk = com.bigpapituna.sharpears.ui.rememberMicAsk(deps.mic, kitchen = true) { granted ->
        Log.d(TAG, "cook: microphone ${if (granted) "allowed, voice control on" else "not allowed, the buttons"}")
        if (granted) earsAgain()
    }
    fun earTap() = when (CookEars.onChipTap(deps.mic.hasPermission())) { EarTap.ASK -> micAsk.ask(); EarTap.RETRY -> earsAgain() }
    val view0 = LocalView.current
    DisposableEffect(ears) {
        if (deps.mic.source.value != null) { deps.mic.stop(); Log.d(TAG, "cook: piano mic stopped, the session owns the mic") }
        com.bigpapituna.sharpears.audio.Stage.init(context)      // cook-audit: the timers' chime (the bank is loaded once a process)
        val allowed = deps.mic.hasPermission()
        ears.open(allowed)
        if (CookEars.askOnOpen(allowed, kitchen.micAsked)) { kitchen.micAsked = true; Log.d(TAG, "cook: asking for the microphone (the first cook without it)"); micAsk.ask() }
        view0.keepScreenOn = true        // hands are busy: the screen stays on while the session is open
        onDispose { ears.release(); view0.keepScreenOn = false }
    }
    // The app's own voice comes out of the speaker next to the mic: the recogniser waits while it talks.
    val talking = voice.speaking.value || voice.extraTalking.value
    LaunchedEffect(talking) { if (talking) ears.pause() else { delay(300); ears.resume() } }

    // cook-audit: past the checklist, Back (the gesture, and the header's arrow, which LessonScreen sends the same way) asks
    // first; Leave hands it on to the lesson's own Back (MainActivity: the voice stopped, back to where the dish was opened).
    val backs = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    var leaveAsk by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = phase == Phase.COOK && !leaving) { Log.d(TAG, "cook: back on step ${at + 1}, asking first"); leaveAsk = true }
    LaunchedEffect(leaving) { if (leaving) backs?.onBackPressed() }
    if (leaveAsk && phase == Phase.COOK) AlertDialog(onDismissRequest = { leaveAsk = false }, title = { Text(LEAVE_ASK) },
        text = { Text("Your place and your timers stop if you leave.") },
        confirmButton = { TextButton(onClick = { leaveAsk = false; Log.d(TAG, "cook: kept cooking") }) { Text("Keep cooking") } },
        dismissButton = { TextButton(onClick = { leaveAsk = false; Log.d(TAG, "cook: left on step ${at + 1}"); leaving = true }) { Text("Leave") } })

    LaunchedEffect(phase == Phase.PREP) { if (phase == Phase.PREP) { Log.d(TAG, "cook: ${recipe.id} prep, ${needs.size} things, talk ${talk.name.lowercase()}"); if (talk != CookTalk.QUIET) { greetTwo(); say(PREP_LINE) } } }
    // QA-2.21 K-02: the mic closes at the finish, not when the screen goes (the camera and the rating come first).
    LaunchedEffect(phase == Phase.FINISH) { if (phase == Phase.FINISH) ears.release() }
    // cook-audit: a finished cook has no timers: their alarms and notifications go.
    LaunchedEffect(phase == Phase.FINISH) { if (phase == Phase.FINISH) KitchenAlarm.cancelAll(context, steps.size) }
    // cook-audit: whether the cook is on screen (an alarm that fires then posts nothing: the chime has it); back on screen, a
    // posted "Time's up" goes (the chips say it). A recreate or a restore sets every running timer's alarm again; leaving the
    // cook takes them all down, but not when Android only destroys the activity behind the cook's back (they still go off).
    val life = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val timersNow by rememberUpdatedState(timers)
    DisposableEffect(life) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_START) { KitchenAlarm.inFront = true; KitchenAlarm.clearPosted(context, steps.size) }
            if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) KitchenAlarm.inFront = false
        }
        life.lifecycle.addObserver(obs)
        if (phase == Phase.COOK) CookTimers.running(timersNow, SystemClock.elapsedRealtime()).forEach { KitchenAlarm.schedule(context, it) }
        onDispose {
            life.lifecycle.removeObserver(obs); KitchenAlarm.inFront = false
            val activity = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<android.app.Activity>().firstOrNull()
            val behindTheBack = life.lifecycle.currentState == androidx.lifecycle.Lifecycle.State.DESTROYED && activity?.isFinishing == false
            if (behindTheBack) Log.d(TAG, "cook: activity destroyed, the timers' alarms stay") else KitchenAlarm.cancelAll(context, steps.size)
        }
    }
    // Each step: said as it opens, its clock started, its timer (if it has one) started.
    LaunchedEffect(at, phase == Phase.COOK) {
        if (phase != Phase.COOK) return@LaunchedEffect
        val t = SystemClock.elapsedRealtime()
        if (opened == at) return@LaunchedEffect        // 2.22.1: back after a recreate, the step already open: nothing again
        opened = at
        val step = steps[at]
        stepAt = t; quietFrom = t; checkedIn = false; asking = false; asks = 0
        if (step.timer) timers = CookTimers.start(timers, at, step.seconds, CookTimers.shortName(step.text), t)
        // cook-audit: its alarm for when the cook is off screen, and (Android 13 on, the first timer a profile starts) the
        // notification permission that alarm needs.
        if (step.timer) timers.firstOrNull { it.step == at && t < it.endsAt }?.let { KitchenAlarm.schedule(context, it); askNotify() }
        Log.d(TAG, "cook: ${recipe.id} step ${at + 1}/${steps.size} (${step.seconds} s${if (step.timer) ", timer \"${CookTimers.shortName(step.text) ?: "step ${at + 1}"}\", ${timers.count { now < it.endsAt }} running" else ""}${if (step.checkIn > 0) ", check-in ${step.checkIn} s" else ""}${if (together) ", ${CookTwo.whose(at, swapped).name.lowercase()}" else ""})")
        // cook-two: the pair greeted as the session opens (a dish with no checklist); as the turn changes, the step handed over first.
        if (together) {
            if (at == 0) greetTwo()
            CookTwo.handoffAt(at, swapped, handed, talk)?.let { handOff(it) }
        }
        // cook-variety: the opener for the moment (Heated.opener), CHAT_START's place; the page's kind is not drawn again so soon.
        if (talk == CookTalk.CHATTY && at == 0) say(Heated.opener(recipe, PaceBag.CHAT_START, kitchen.book.cooks(), page = false))
        say(step.text, onScreen = true)
        // cook-talk: the step's next tip in turn (its chat, then its talk file's), never one this cook has heard; none once all are.
        if (talk == CookTalk.CHATTY) turns.tip(recipe, at, talkLines, heard)?.let { tip ->
            heard += tip
            Log.d(TAG, "cook: step ${at + 1} tip ${talkLines.tips(recipe, at).indexOf(tip) + 1} of ${talkLines.tips(recipe, at).size}")
            say(tip)
        }
        // cook-play: a step that asks you to taste gets the taste card after its line, once (NORMAL and CHATTY).
        if (talk != CookTalk.QUIET && play.taste.isNotEmpty() && at !in tasted && CookPlay.asksToTaste(step)) {
            tasted += at
            card = PlayCard(CardKind.TASTE, "taste", at, t)
            Log.d(TAG, "cook: step ${at + 1} taste card")
            say(CookPlay.TASTE_ASK, onScreen = true)
        }
    }
    // The clock: every timer's end (on the steps and at the finish) and the step's check-in.
    LaunchedEffect(Unit) {
        // cook-play: when the voice last talked (a clock like now, not saved: after a recreate it counts from the return).
        var voiceAt = SystemClock.elapsedRealtime()
        while (true) {
            now = SystemClock.elapsedRealtime()
            val talkingNow = voice.speaking.value || voice.extraTalking.value
            if (talkingNow) voiceAt = now
            // 2.32.0 walk fix: only while cooking; a finished cook shows no timers and says no "Time's up".
            if (phase == Phase.COOK) {
                val due = CookTimers.due(timers, now)
                // cook-audit: the timer's own chime as it ends, at once (not the voice's queue: never late, never cut off by a tap,
                // with Spoken guidance off too); its chip reads "Time's up" until the cook has seen it (CookTimers.ack).
                val ring = CookTimers.toRing(timers, now)
                if (ring.isNotEmpty()) {
                    timers = CookTimers.rung(timers, ring)
                    val sounded = com.bigpapituna.sharpears.audio.Stage.timerUp()
                    // cook-audit: on screen the chime had it; its alarm would post nothing, so it goes now.
                    if (KitchenAlarm.inFront) ring.forEach { KitchenAlarm.cancel(context, it.step) }
                    haptics.success()        // cook-motion: once as a timer ends (its chip and clock pulse until seen)
                    Log.d(TAG, "cook: timer chime for step ${ring.joinToString { "${it.step + 1}" }}${if (sounded) "" else " (no sound bank)"}")
                }
                // 2.30.0: the build's extra talking through the speaker (Voice.extraTalking: a coach line, or the voice note on
                // the finish screen, Extras.CookNote) is not talked over: a timer's line waits for its end, then is said.
                if (due.isNotEmpty() && !voice.extraTalking.value) {
                    voiceAt = now
                    timers = CookTimers.said(timers, due)
                    due.forEach { t -> CookTimers.line(t).let { Log.d(TAG, "cook: step ${t.step + 1} timer up: \"$it\""); say(it) } }
                    if (talk == CookTalk.CHATTY && phase == Phase.COOK && asks == 0 && due.any { it.step == at }) ask("its timer ended")
                }
            }
            val askIn = if (asks == 0) CookPace.askAfter(steps[at]) else CookPace.REASK
            if (talk == CookTalk.CHATTY && phase == Phase.COOK && !asking && card == null && !swapOpen && asks < CookPace.MAX_ASKS && askIn > 0 && now - quietFrom >= askIn * 1000L)
                ask("${(now - quietFrom) / 1000} s quiet")
            if (talk == CookTalk.NORMAL && phase == Phase.COOK && CookPace.checkInDue(now - quietFrom, steps[at].checkIn, checkedIn)) {
                checkedIn = true
                val line = Heated.next(PaceBag.CHECK_IN)
                Log.d(TAG, "cook: step ${at + 1} check-in after ${(now - quietFrom) / 1000} s quiet: \"$line\"")
                say(line)
            }
            // cook-play: a card leaves on its time (or a wait card as a timer nears its end), the peek on its; a wait moment when due.
            card?.let { c ->
                if (!talkingNow && CookPlay.cardOver(c, now, voiceAt)) dropCard(if (c.picked < 0) "no answer" else "its reply shown")
                else if (c.kind != CardKind.TASTE && c.picked < 0 && CookPlay.timerClosing(timers, now)) dropCard("a timer nears its end")
            }
            shownLines.removeAll { it.second <= now }
            caption.value = CookCaptions.current(voice.saying(), captioned)
            if (peek >= 0 && !talkingNow && now - maxOf(peekAt, voiceAt) >= CookPlay.PEEK_MS) peek = -1
            // cook-audit (session audit: "okay" minutes later still answered yes and moved on): the question goes CookPace.ASK_MS
            // after the voice stopped asking it, and the next one comes CookPace.REASK later (quiet from now).
            if (asking && !talkingNow && CookPace.askExpired(askedAt, voiceAt, now)) {
                asking = false; quietFrom = now
                Log.d(TAG, "cook: step ${at + 1}'s question expired unanswered")
            }
            if (phase == Phase.COOK && CookTwo.waits(play, together).isNotEmpty() && CookPlay.waitDue(talk, steps[at], at, view == at, timers, now,
                    quietMs = now - maxOf(voiceAt, quietFrom, stepAt), busy = asking || card != null || peek >= 0 || rescueOpen || swapOpen, offered = waits, offeredOn = waitedOn))
                offerWait(now)
            delay(250)
        }
    }

    // cook-step 3 (audit ux 9): a phone on its side (StepFit.compact) gives the step its rows back: less padding, no dish thumbnail,
    // the step bar inside the header row, the timer chips in one row that scrolls; CookStepLayout puts the clip beside the words.
    val window = androidx.compose.ui.platform.LocalConfiguration.current
    val compact = StepFit.compact(window.screenWidthDp, window.screenHeightDp)
    val onBarTap: (KitchenTimer) -> Unit = { t ->
        Log.d(TAG, "cook: step bar, step ${t.step + 1}'s timer tapped (${CookTimers.leftMs(t, now) / 1000} s left), showing it")
        view = t.step
        putAway(CookTimers.clear(timers, t.step, now))
    }
    val bar = CookTimers.shown(timers)
    // The slim bar: every timer, unless the only one is the step on screen (its own clock is below).
    val chipsOn = phase == Phase.COOK && (bar.size > 1 || bar.singleOrNull()?.step?.let { it != view } == true)
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)) {
        // 2.32.0 walk fix: a skill's finish has no status row (it said "Ready" beside nothing that listens); a dinner's says it is ready.
        if (phase != Phase.FINISH || recipe.category == "dinner") Row(verticalAlignment = Alignment.CenterVertically) {
            // 2.20 merge: the dish (or the skill) in the header; 2.21: a Trending dish's own photo too.
            if (!compact) {
                RecipeImage(recipe.id, Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.size(10.dp))
            }
            Text(when (phase) { Phase.PREP -> "Before you start"; Phase.FINISH -> "Dinner's ready"
                else -> "Step ${view + 1} of ${steps.size}" }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (compact && phase == Phase.COOK) {
                Spacer(Modifier.size(12.dp))
                // walk-238 (on its side with four timers the chips took a row and left the step one and a half lines): while timers
                // run, their chips take the step bar's place in this row (a timed segment does what a chip does); else the bar.
                if (chipsOn) TimerBar(bar, now, view, oneRow = true, Modifier.weight(1f), onTap = onBarTap)
                else StepBar(steps, at, view, timers, now, still, Modifier.weight(1f), onTap = onBarTap)
                Spacer(Modifier.size(12.dp))
            } else Spacer(Modifier.weight(1f))
            if (phase != Phase.FINISH) EarChip(ears.state, card?.takeIf { it.picked < 0 && phase == Phase.COOK }?.let(CookPlay::earsHint) ?: if (phase == Phase.COOK && CookPace.finishArmed(finishAt, now)) FINISH_AGAIN_EARS else if (asking) ASK_HINT
                else if (together && phase == Phase.COOK) "Say next, swap, repeat" else null, caught.value, onTap = ::earTap, short = largeText())
            // walk-238: the mute only while something can talk (the voice on, or the coach narrating), or while it is on.
            if (phase == Phase.COOK && (voice.enabled || Extras.narratesCooking() || hushed)) HushButton(hushed) { hush("button") }
        }
        // cook-motion: where you are in the dish, one segment a step (a dot over a timed one); a segment whose timer runs shows its step.
        if (phase == Phase.COOK && !compact) StepBar(steps, at, view, timers, now, still, onTap = onBarTap)
        // 2.32.0: on the checklist and the finish, what the voice could not say shows over them (the pair's start, the dinner's stars line).
        // cook-step 1: and the caption of the line being said (the checklist's line).
        val said = CookCaptions.lines(shownLines.map { it.first }, caption.value)
        if (phase != Phase.COOK && said.isNotEmpty()) ShownCard(said, Modifier.heightIn(max = 160.dp), announce = shownLines.isNotEmpty())
        when (phase) {
            Phase.PREP -> Prep(needs, ticked, Modifier.weight(1f), together, onReady = { start("button") }, onSkip = { start("skip") })
            Phase.FINISH -> {
                CookFinish(recipe, kitchen, doneLine.value, together, onDone = { onEnded(Report(emptyList(), 0, 0, null, extraScore = CookPace.score(stars), rounds = steps.size)) }, Modifier.weight(1f), haptics)
            }
            Phase.COOK -> {
                val step = steps[view]
                // On its side the chips are in the header row (above).
                if (chipsOn && !compact) TimerBar(bar, now, view) { t ->
                    Log.d(TAG, "cook: timer of step ${t.step + 1} tapped (${CookTimers.leftMs(t, now) / 1000} s left), showing it")
                    view = t.step
                    putAway(CookTimers.clear(timers, t.step, now))
                }
                val shown = card?.takeIf { it.step == view }
                // cook-motion: what an extra showed last, so it can leave with its words (they empty before it has gone).
                val last = remember { arrayOfNulls<Any>(3) }
                // cook-step 1: the caption with them; the question waiting for a yes shows with its hint instead (below).
                val lines = said.filter { !(asking && it == askLine) }.also { if (it.isNotEmpty()) last[0] = it }
                shown?.let { last[1] = it }
                if (peek >= 0) last[2] = peek
                val rise = with(LocalDensity.current) { 24.dp.roundToPx() }
                // 2.20.2: the step's photo, or its streamed clip (StepClip.kt); 2.26.1: arranged by CookLayout.kt.
                CookStepLayout(stepAspect(recipe.id, view), Modifier.weight(1f), extra = (if (shown != null || peek >= 0) playCardRoom(shown) else 0.dp) + if (together) TURN_ROOM else 0.dp,
                    picture = { StepPicture(recipe.id, view, it) },
                    // cook-motion: the step's words move with it (they swapped with nothing while the photo faded): up and in going
                    // on, down and in going back (a timer's step, then back to the step being cooked).
                    text = { m, small -> AnimatedContent(view, m.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        transitionSpec = { stepWords(still, targetState > initialState, rise) }, label = "step words") { v ->
                        // cook-audit: words longer than their room fade at the bottom while more is below (large text), and scroll.
                        val words = rememberScrollState()
                        // cook-step 5: "Missing something?" under the words, in their scroll (no row of its own: on its side the words keep it).
                        Column(Modifier.fillMaxWidth().moreBelow(words).verticalScroll(words)) {
                            Text(steps[v].text, style = MaterialTheme.typography.headlineSmall.copy(fontSize = if (small) 22.sp else 26.sp, lineHeight = if (small) 29.sp else 34.sp),
                                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth())
                            if (needs.isNotEmpty()) TextButton(onClick = {
                                quietFrom = SystemClock.elapsedRealtime(); swapOpen = true; swapPick = null
                                Log.d(TAG, "cook: missing something? on step ${v + 1}")
                            }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 0.dp)) { Text(MISSING, style = MaterialTheme.typography.titleSmall) }
                        }
                    } },
                    clock = { slim -> StepClock(step, timers.firstOrNull { it.step == view }, now, slim) { a -> timerAct(view, a) } },
                    extras = {
                        // cook-two: whose step it is; a tap gives the step being cooked to the other cook (a timer's step shown: just whose).
                        if (together) TurnChip(CookTwo.whose(view, swapped), view == at) { command(CookCommand.SWAP, "button") }
                        // 2.32.0: what the voice could not say (a handoff, a tip, a pace line...), for its reading time. Weighted, so
                        // it gives way to the card below (measured first) and scrolls when the room is short.
                        // cook-motion: each extra comes and goes with a short fade and grows its room (CookLayout eases the picture).
                        @Suppress("UNCHECKED_CAST")
                        AnimatedVisibility(lines.isNotEmpty(), Modifier.weight(1f, fill = false), enter = EXTRA_IN, exit = EXTRA_OUT) {
                            ShownCard((last[0] as? List<String>).orEmpty(), announce = shownLines.isNotEmpty())
                        }
                        // CHATTY's question waits for a yes: what to say, on the step as well as in the header chip. cook-step 1: with
                        // captions, the question's own words over it (and with the mic off too: a question nobody can read is lost).
                        val askWords = askLine.takeIf { it.isNotBlank() && captions() != CaptionMode.NONE }
                        AnimatedVisibility(asking && shown == null && (ears.state == EarState.LISTENING || askWords != null), enter = EXTRA_IN, exit = EXTRA_OUT) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                askWords?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface) }
                                if (ears.state == EarState.LISTENING) Text(ASK_HINT, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        // cook-play: the card under the step (a wait moment's or the taste card), else "what's next"'s peek.
                        AnimatedVisibility(shown != null, enter = EXTRA_IN, exit = EXTRA_OUT) {
                            (shown ?: last[1] as? PlayCard)?.let { k ->
                                PlayCardView(k, play, haptics, hint = CookPlay.earsHint(k).takeIf { ears.state == EarState.LISTENING }) { i -> command(CookCommand.entries[CookCommand.PICK_1.ordinal + i], "button") }
                            }
                        }
                        AnimatedVisibility(shown == null && peek >= 0, enter = EXTRA_IN, exit = EXTRA_OUT) {
                            val p = if (peek >= 0) peek else (last[2] as? Int ?: 0)
                            PeekCard(if (p < steps.size) p + 1 else null, steps.getOrNull(p)?.text ?: CookPlay.LAST_STEP) { peek = -1 }
                        }
                    },
                    buttons = {
                        // 2.32.0 walk fix: Help is an outlined button like Repeat (it was plain text between two buttons).
                        // cook-motion: all three at least 56 dp (wet hands); under 380 dp Next has a row of its own, about 64 dp tall.
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val narrow = maxWidth < NARROW_BUTTONS
                            val side = Modifier.heightIn(min = MID_COOK_BUTTON)
                            val pair: @Composable (Modifier) -> Unit = { m ->
                                OutlinedButton(onClick = { command(CookCommand.REPEAT, "button") }, m.then(side), contentPadding = SMALL_BUTTON) { Text("Repeat") }
                                if (play.rescue.isNotEmpty()) OutlinedButton(onClick = { command(CookCommand.HELP, "button") }, m.then(side), contentPadding = SMALL_BUTTON) { Text("Help") }
                            }
                            val next: @Composable (Modifier) -> Unit = { m ->
                                ChunkyButton(onClick = { command(CookCommand.NEXT, "button") }, m, interactionSource = nextPress) {
                                    Text(if (view != at) "Back to step ${at + 1}" else if (at == steps.lastIndex) (if (CookPace.finishArmed(finishAt, now)) FINISH_AGAIN else "Finish")
                                        else "Next", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                            // cook-audit: the step before, a look-back (CookPace.back); an icon, so the row keeps its width at large text.
                            // walk-238 (S4: a bare grey arrow read as decoration): outlined like Repeat and Help beside it.
                            val previous: @Composable () -> Unit = {
                                androidx.compose.material3.OutlinedIconButton(onClick = { command(CookCommand.BACK, "button") }, Modifier.size(MID_COOK_BUTTON), enabled = view > 0) {
                                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Previous step")
                                }
                            }
                            if (narrow) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { previous(); pair(Modifier.weight(1f)) }
                                next(Modifier.fillMaxWidth().heightIn(min = NEXT_ALONE))
                            } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                previous()
                                pair(Modifier)
                                next(Modifier.weight(1f).heightIn(min = MID_COOK_BUTTON))
                            }
                        }
                    })
                if (rescueOpen) RescueSheet(play.rescue, rescueId, rescueFix,
                    onPick = { r ->
                        quietFrom = SystemClock.elapsedRealtime()
                        rescueId = r.id; rescueFix = CookPlay.turn(deps.prefs.praiseStore, "fix.${r.id}", r.fixes)
                        Log.d(TAG, "cook: help, ${r.id}: \"$rescueFix\"")
                        say(rescueFix, interrupt = true, onScreen = true)
                    },
                    onBack = { rescueId = null }, onDismiss = { rescueOpen = false; rescueId = null })
                // cook-step 5: the shown step's ingredients and their swaps; written, not said (no recordings of them yet).
                val table = swapTable.value
                if (swapOpen && table != null) SwapSheet(Substitutions.forStep(steps[view].text, needs, table), table, swapPick,
                    onPick = { line ->
                        quietFrom = SystemClock.elapsedRealtime(); swapPick = line
                        val item = table.find(line)
                        Log.d(TAG, "cook: missing \"$line\" on step ${view + 1}: ${item?.let { if (it.noSwap) "${it.ingredient}, no swap" else "${it.ingredient}, ${it.swaps.size} swap(s)" } ?: "not in the table"}")
                    },
                    onBack = { swapPick = null }, onDismiss = { swapOpen = false; swapPick = null })
            }
        }
    }
}

/**
 * The step's own timer, big (its time left, or "Time's up"), else "About ..." for a step with seconds, else nothing.
 * [slim]: the timer as one row, its time and its word side by side (CookStepLayout under a stacked picture).
 */
@Composable
private fun StepClock(step: CookStep, mine: KitchenTimer?, now: Long, slim: Boolean = false, onAct: (TimerAction) -> Unit = {}) {
    // cook-motion: a timer that is up and not seen yet pulses (CookTimers.clear marks it seen); still with reduced motion.
    val up = mine != null && step.timer && !mine.cleared && CookTimers.leftMs(mine, now) == 0L
    if (step.timer && mine != null && slim) {
        val left = CookTimers.leftMs(mine, now)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            // cook-step 2: the word under the time, so the controls keep their width on a phone.
            Column(Modifier.weight(1f)) {
                Text(CookPace.clock(left), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.pulse(up),
                    color = clockInk(mine, left))
                Text(clockWord(mine, left), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TimerControls(mine, left, onAct)
        }
    } else if (step.timer && mine != null) {
        val left = CookTimers.leftMs(mine, now)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(CookPace.clock(left), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, modifier = Modifier.pulse(up),
                color = clockInk(mine, left))
            Text(clockWord(mine, left), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TimerControls(mine, left, onAct)
        }
    } else if (step.seconds > 0) {
        Text("About ${CookPace.words(step.seconds * 1000L)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** cook-step 2: the clock's ink: the accent once it is up, dimmed while paused. */
@Composable
private fun clockInk(t: KitchenTimer, left: Long): Color = when {
    left <= 0 -> MaterialTheme.colorScheme.primary
    t.paused -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.onSurface
}

/** cook-step 2: the word under or beside the clock. */
private fun clockWord(t: KitchenTimer, left: Long): String = when { left <= 0 -> CookPace.TIMER_UP; t.paused -> TIMER_PAUSED; else -> "Timer" }

/**
 * cook-step 2 (audit ux 5): the step's own timer in the cook's hands: Pause or Resume while it has time left, Start again, and
 * "+1 min" (which brings an ended one back). 56 dp each (wet hands); the icon flips with a short fade (a cut with reduced motion).
 */
@Composable
private fun TimerControls(t: KitchenTimer, left: Long, onAct: (TimerAction) -> Unit) {
    val still = reducedMotion()
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (left > 0) IconButton(onClick = { onAct(if (t.paused) TimerAction.RESUME else TimerAction.PAUSE) }, Modifier.size(MID_COOK_BUTTON)) {
            androidx.compose.animation.Crossfade(t.paused, animationSpec = if (still) snap() else tween(150), label = "pause icon") { paused ->
                Icon(painterResource(if (paused) R.drawable.ic_play_arrow else R.drawable.ic_pause), contentDescription = if (paused) "Resume the timer" else "Pause the timer")
            }
        }
        IconButton(onClick = { onAct(TimerAction.RESTART) }, Modifier.size(MID_COOK_BUTTON)) {
            Icon(painterResource(R.drawable.ic_replay), contentDescription = "Start the timer again")
        }
        TextButton(onClick = { onAct(TimerAction.EXTEND) }, Modifier.heightIn(min = MID_COOK_BUTTON).semantics { contentDescription = "Add a minute to the timer" },
            contentPadding = PaddingValues(horizontal = 12.dp)) {
            Text(PLUS_MINUTE, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** cook-step 2: the clock's words while paused, and its "+1 min". */
internal const val TIMER_PAUSED = "Paused"
internal const val PLUS_MINUTE = "+1 min"

/**
 * The mise en place: each thing the dish needs, a box to tick; Ready (or "next") starts the steps, Skip does too. cook-two:
 * [together], in two halves, "You" and "Your date", the things taken in turn (CookTwo.halves); ticking is as before.
 */
@Composable
private fun Prep(needs: List<String>, ticked: MutableList<Int>, modifier: Modifier, together: Boolean, onReady: () -> Unit, onSkip: () -> Unit) {
    // cook-motion: once the last thing is ticked, Ready pops once (1 to 1.06 and back, a settled spring): your turn to start.
    val all = needs.isNotEmpty() && ticked.size >= needs.size
    val ready = remember { Animatable(1f) }
    val still = reducedMotion()
    LaunchedEffect(all) { if (all && !still) { ready.animateTo(1.06f, tween(140, easing = FastOutSlowInEasing)); ready.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 500f)) } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Get everything out", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        Text("${ticked.size} of ${needs.size} on the counter", style = Numeric.merge(MaterialTheme.typography.bodyMedium), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            @Composable fun item(i: Int) {
                val on = i in ticked
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Checkbox) { if (on) ticked -= i else ticked += i }
                    .padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                    // cook-motion: a ticked thing steps back, muted and struck through, so what is still to get stands out.
                    val ink by animateColorAsState(if (on) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurface,
                        if (still) snap() else tween(150), label = "ticked")
                    Text(needs[i], style = MaterialTheme.typography.bodyLarge.copy(textDecoration = if (on) TextDecoration.LineThrough else null), color = ink)
                }
            }
            if (!together) needs.indices.forEach { item(it) }
            else CookTwo.halves(needs.size).toList().zip(listOf(CookTwo.YOU, CookTwo.DATE)).forEach { (half, who) ->
                if (half.isNotEmpty()) Text(who, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp).semantics { heading() })
                half.forEach { item(it) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onSkip) { Text("Skip") }
            ChunkyButton(onClick = onReady, Modifier.weight(1f).heightIn(min = MID_COOK_BUTTON).graphicsLayer { scaleX = ready.value; scaleY = ready.value }) {
                Text("Ready", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** 2.32.0: the lines the card shows at once (a step's handoff and tip, say). */
private const val SHOWN_AT_ONCE = 2

/** 2.32.0: Repeat and Help, a little narrower than an OutlinedButton's own padding, so Next keeps its width on a phone. */
private val SMALL_BUTTON = PaddingValues(horizontal = 18.dp, vertical = 8.dp)

/** cook-two: the room [TurnChip] takes above the step's buttons (CookStepLayout's extra). cook-motion: the chip is 48 dp now. */
private val TURN_ROOM = 52.dp

/** cook-motion: a button used mid-cook (Repeat, Help, Next, Ready), floury hands: 56 dp at least. */
internal val MID_COOK_BUTTON = 56.dp
/** cook-motion: under this width Next has a row of its own, [NEXT_ALONE] tall. */
private val NARROW_BUTTONS = 380.dp
private val NEXT_ALONE = 64.dp

/** cook-audit: the question Back asks mid-cook. */
internal const val LEAVE_ASK = "Leave this cook?"

/** cook-audit: the last step's Next once armed (CookPace.FINISH_CONFIRM_MS), on the button; the ear chip says it too. */
internal const val FINISH_AGAIN = "Tap again to finish"
internal const val FINISH_AGAIN_EARS = "Say next again to finish"

/** cook-motion: CHATTY's question's answers, in the header chip and on the step. */
internal const val ASK_HINT = "Say yes or not yet"

/** cook-motion: how long a heard command shows on the ear chip ("Heard: next"). */
internal const val HEARD_MS = 900L

/** cook-motion: an extra under the step (a card, a peek, a shown line) comes in with a fade as its room grows, and leaves the same way. */
private val EXTRA_IN = fadeIn(tween(150)) + expandVertically(tween(220, easing = FastOutSlowInEasing))
private val EXTRA_OUT = fadeOut(tween(120)) + shrinkVertically(tween(220, easing = FastOutSlowInEasing))

/** cook-motion: a step's words, [rise] px up and in going on (down and in going back), 220 ms; a cut with reduced motion. */
private fun stepWords(still: Boolean, forward: Boolean, rise: Int): ContentTransform =
    if (still) EnterTransition.None togetherWith ExitTransition.None
    else ContentTransform(
        slideInVertically(tween(220, easing = FastOutSlowInEasing)) { if (forward) rise else -rise } + fadeIn(tween(220, easing = FastOutSlowInEasing)),
        slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { if (forward) -rise else rise } + fadeOut(tween(150)),
        sizeTransform = SizeTransform(clip = true) { _, _ -> tween(220, easing = FastOutSlowInEasing) })

/** cook-motion: what the ear chip says it heard ("next", "yes chef", a card's answer as its words). */
internal fun heardWords(c: CookCommand, answer: String?): String = when {
    c.pick >= 0 -> answer?.lowercase() ?: "answer ${c.pick + 1}"
    c == CookCommand.WHATS_NEXT -> "what's next"
    else -> c.name.lowercase().replace('_', ' ')
}

/**
 * cook-motion: the dish's progress under the header, one segment a step: the steps done and the one being cooked filled (the fill
 * grows in 250 ms as a step is reached), the one on screen when it is not the one being cooked outlined, a small dot over a
 * step with a timer (the accent while it runs or is up). A segment whose timer has not been put away is a tap target that shows
 * its step, as its chip in the timer bar does. Hidden from TalkBack but for those targets: the header says "Step 3 of 8".
 */
@Composable
private fun StepBar(steps: List<CookStep>, at: Int, view: Int, timers: List<KitchenTimer>, now: Long, still: Boolean, modifier: Modifier = Modifier, onTap: (KitchenTimer) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().height(20.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        steps.forEachIndexed { i, s ->
            val t = timers.firstOrNull { it.step == i && !it.cleared }
            val fill by animateFloatAsState(if (i <= at) 1f else 0f, if (still) snap() else tween(250, easing = FastOutSlowInEasing), label = "step fill")
            val tap = if (t != null && i != view) Modifier.clickable(role = Role.Button, onClickLabel = "Show step ${i + 1}, ${CookTimers.label(t)} timer") { onTap(t) } else Modifier
            Column(Modifier.weight(1f).fillMaxSize().then(tap), verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(when {
                    !s.timer -> Color.Transparent
                    t != null -> if (CookTimers.leftMs(t, now) == 0L) c.primary else c.secondary
                    else -> c.outlineVariant
                }))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(c.surfaceContainerHighest)
                    .then(if (i == view && view != at) Modifier.background(c.secondary.copy(alpha = 0.5f), CircleShape) else Modifier)) {
                    Box(Modifier.fillMaxWidth(fill).fillMaxSize().background(if (i == at) c.primary else c.primary.copy(alpha = 0.55f), CircleShape))
                }
            }
        }
    }
}

/**
 * cook-step 4 (audit ux 11, the doorbell): the cook's mute, a toggle: the speaker, or the speaker struck through in the accent
 * while muted. 56 dp (wet hands); the icon swaps with a 150 ms fade (a cut with reduced motion).
 */
@Composable
private fun HushButton(hushed: Boolean, onTap: () -> Unit) {
    val still = reducedMotion()
    androidx.compose.material3.IconToggleButton(checked = hushed, onCheckedChange = { onTap() }, modifier = Modifier.size(MID_COOK_BUTTON)) {
        androidx.compose.animation.Crossfade(hushed, animationSpec = if (still) snap() else tween(150), label = "mute icon") { off ->
            Icon(painterResource(if (off) R.drawable.ic_volume_off else R.drawable.ic_volume_up), contentDescription = MUTE_LABEL,
                tint = if (off) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** cook-step 4: the mute's name for TalkBack (the toggle reads on or off itself). */
internal const val MUTE_LABEL = "Mute the voice for this cook"

/** cook-two: whose step it is; [canSwap] (the step being cooked is on screen), a tap gives it to the other cook. */
@Composable
private fun TurnChip(who: Cook, canSwap: Boolean, onSwap: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (who == Cook.YOU) c.primaryContainer else c.secondaryContainer)
        .then(if (canSwap) Modifier.clickable(role = Role.Button, onClickLabel = if (who == Cook.YOU) "Give this step to your date" else "Take this step yourself") { onSwap() } else Modifier)
        .padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(who.label, style = MaterialTheme.typography.labelLarge, color = if (who == Cook.YOU) c.onPrimaryContainer else c.onSecondaryContainer)
        if (canSwap) {
            Spacer(Modifier.size(10.dp))
            Text("Tap to swap", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        }
    }
}

/**
 * The running timers, slim: each one's name and time left (ended ones in the accent), the one on screen marked; a tap shows its step.
 * cook-motion: each chip 48 dp tall (it was about 32); one that is up pulses until it is tapped (put away).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerBar(timers: List<KitchenTimer>, now: Long, showing: Int, oneRow: Boolean = false, modifier: Modifier = Modifier, onTap: (KitchenTimer) -> Unit) {
    val c = MaterialTheme.colorScheme
    val chips: @Composable () -> Unit = { timers.forEach { t -> key(t.step) {
            val left = CookTimers.leftMs(t, now)
            val up = left == 0L
            val bg = when { up -> c.primary; t.step == showing -> c.secondaryContainer; else -> c.surfaceContainerHigh }
            val ink = if (up) c.onPrimary else c.onSurface
            Row(Modifier.heightIn(min = 48.dp).pulse(up).clip(CircleShape).background(bg).clickable(role = Role.Button, onClickLabel = "Show step ${t.step + 1}") { onTap(t) }
                .padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_timer), contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(CookTimers.label(t), style = MaterialTheme.typography.labelLarge, color = ink)
                Spacer(Modifier.size(8.dp))
                Text(if (up) CookTimers.UP else CookPace.clock(left), style = Numeric.merge(MaterialTheme.typography.labelLarge), color = ink)
            }
        } } }
    // cook-audit (walk 131: three timers took three rows at font scale 2 and left the step two lines): at large text, one row that
    // scrolls sideways (every chip reachable); else they wrap. cook-step 3: and on a phone on its side ([oneRow]), where a second row
    // is a line of the step's words.
    Box(modifier) {
        if (largeText() || oneRow) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
        // 2.32.0 walk fix: the chips wrap onto a second row (a LazyRow clipped the first and last of three on a phone).
        else FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { chips() }
    }
}

/**
 * The mic's state in words: what you can say ([hint]: a question's or a card's answers), waiting for the voice, or off (the buttons).
 * cook-motion: [heard] (its words and when) turns it green for [HEARD_MS]: "Heard: next".
 * walk-238 ("Voice off" beside the mute while Liam talked read as a bug): the chip is about listening, so it says "Mic" and wears
 * the mic (struck through when off); the speaker beside it is the only thing about speaking.
 */
@Composable
private fun EarChip(state: EarState, hint: String?, heard: Pair<String, Long>? = null, onTap: (() -> Unit)? = null,
                    /** cook-audit: large text (the chip wrapped to three lines at font scale 2 and crowded "Step 6 of 13"): a word or two. */
                    short: Boolean = false) {
    val (dot, words) = when (state) {
        EarState.LISTENING -> Color(0xFF4CAF50) to (if (short) "Listening" else hint ?: "Say next, repeat, how long")
        EarState.PAUSED -> Color(0xFFFFB300) to (if (short) "Mic paused" else "Mic paused while I talk")
        EarState.STARTING -> Color(0xFFFFB300) to (if (short) "Mic starting" else "Starting the mic")
        EarState.OFF -> MaterialTheme.colorScheme.outline to (if (short) MIC_OFF else if (onTap != null) VOICE_OFF_TAP else "$MIC_OFF, use the buttons")
    }
    val flash = remember(heard) { mutableStateOf(heard != null && SystemClock.elapsedRealtime() - heard.second < HEARD_MS) }
    LaunchedEffect(heard) { if (heard != null) { delay((HEARD_MS - (SystemClock.elapsedRealtime() - heard.second)).coerceAtLeast(0)); flash.value = false } }
    val on = flash.value && heard != null
    val bg by animateColorAsState(if (on) Good.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceContainerHigh, tween(150), label = "heard")
    // cook-audit: off, the chip is a button (48 dp of touch around the pill): the mic asked for, or a fresh recogniser.
    val tap = if (state == EarState.OFF && onTap != null) Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Turn on voice commands") { onTap() } else Modifier
    Box(tap, contentAlignment = Alignment.Center) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(if (state == EarState.OFF) R.drawable.ic_mic_off else R.drawable.ic_mic), contentDescription = null,
            tint = if (on) Good else dot, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(4.dp))
        Text(if (on) "Heard: ${heard!!.first}" else words, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
    }
}

/** cook-audit: the "Mic off" chip, a button now (walk-238: "Mic", not "Voice", which is what the speaker button mutes). */
internal const val MIC_OFF = "Mic off"
internal const val VOICE_OFF_TAP = "$MIC_OFF, tap to turn on"
