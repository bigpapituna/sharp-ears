package com.bigpapituna.sharpears.ui.cooking

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-audit (C:\Users\roy_y\OneDrive\Desktop\Claude Code\sharp-ears-audit): the fixes whose wiring lives in a composable the JVM
 * can only read. The rules themselves are tested Android-free (CookPaceTest, CookTimersTest and the rest).
 */
class CookAuditWiringTest {
    private fun src(path: String) = File("src/main/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")
    private val s = src("ui/cooking/CookSession.kt")

    /** Item 3: Back mid-cook asks first; the arrow goes the same way for a cook only; piano's arrow is as it was. */
    @Test fun backMidCookAsksFirst() {
        assertTrue("BackHandler(enabled = phase == Phase.COOK && !leaving)" in s)
        assertTrue("LaunchedEffect(leaving) { if (leaving) backs?.onBackPressed() }" in s)
        assertTrue("if (leaveAsk && phase == Phase.COOK) AlertDialog(" in s && "Text(\"Keep cooking\")" in s && "Text(\"Leave\")" in s)
        val lesson = src("ui/LessonScreen.kt")
        assertTrue("IconButton(onClick = { if (cookWide && onArrow == null && backs != null) backs.onBackPressed() else { voice.stop(); (onArrow ?: onBack)() } })" in lesson)
        // The lesson's own Back that Leave hands on to (and that the arrow reached before) is unchanged.
        assertTrue("BackHandler { voice.stop(); leave() }" in src("MainActivity.kt"))
    }

    /** Item 5: the chime is rung from the clock before (and outside) the voice's branch; any command puts an ended timer away. */
    @Test fun aTimerChimesOutsideTheVoice() {
        val ring = s.indexOf("val ring = CookTimers.toRing(timers, now)")
        val voiceBranch = s.indexOf("if (due.isNotEmpty() && !voice.extraTalking.value) {")
        assertTrue(ring in 1 until voiceBranch)
        assertTrue("val sounded = com.bigpapituna.sharpears.audio.Stage.timerUp()" in s)
        assertTrue("if (phase == Phase.COOK) putAway(CookTimers.ack(timers, quietFrom))" in s)
        assertTrue("Text(if (up) CookTimers.UP else CookPace.clock(left)" in s)
        val stage = src("audio/Stage.kt")
        assertTrue("setUsage(AudioAttributes.USAGE_ALARM)" in stage && "p.ding = it.load(app, R.raw.stage_ding, 1)" in stage)
    }

    /** Item 4: the kitchen asks through rememberMicAsk with its own card, once by itself, then from the chip. */
    @Test fun theKitchenAsksForTheMic() {
        assertTrue("rememberMicAsk(deps.mic, kitchen = true)" in s)
        assertTrue("if (CookEars.askOnOpen(allowed, kitchen.micAsked)) { kitchen.micAsked = true;" in s)
        assertTrue("caught.value, onTap = ::earTap" in s && "EarTap.ASK -> micAsk.ask(); EarTap.RETRY -> earsAgain()" in s)
        assertTrue("if (granted) earsAgain()" in s && "ears.retry(deps.mic.hasPermission())" in s)
        assertTrue("if (kitchen) MicTrust.kitchenCard() else" in src("ui/MicCard.kt"))
        // The retry clears the OFF state that open(), listen() and resume() stop on.
        val ears = src("ui/cooking/CookListener.kt")
        assertTrue("paused = false; retries = 0; generation++\n        state = EarState.STARTING" in ears)
    }

    /** Item 6: a running timer's alarm, exact where allowed, its receiver not exported; cancelled as it is put away or the cook ends. */
    @Test fun aTimerOffScreenHasAnAlarm() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue("<uses-permission android:name=\"android.permission.USE_EXACT_ALARM\" />" in manifest)
        assertTrue("<uses-permission android:name=\"android.permission.SCHEDULE_EXACT_ALARM\" android:maxSdkVersion=\"32\" />" in manifest)
        assertTrue("<receiver android:name=\".reminder.KitchenAlarmReceiver\" android:exported=\"false\" />" in manifest)
        val alarm = src("reminder/KitchenAlarm.kt")
        assertTrue("val exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()" in alarm)
        assertTrue("setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, t.endsAt, pi)" in alarm &&
            "setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, t.endsAt, pi)" in alarm)
        assertTrue("if (KitchenAlarm.inFront) {" in alarm && "if (!Reminder.canNotify(context))" in alarm)
        // The session: set as the step's timer starts (and the permission asked once), again after a recreate; down when put
        // away, at the finish and on leaving.
        assertTrue("?.let { KitchenAlarm.schedule(context, it); askNotify() }" in s)
        assertTrue("CookTimers.running(timersNow, SystemClock.elapsedRealtime()).forEach { KitchenAlarm.schedule(context, it) }" in s)
        assertTrue(".forEach { KitchenAlarm.cancel(context, it.step) }\n        timers = next" in s)
        assertTrue("LaunchedEffect(phase == Phase.FINISH) { if (phase == Phase.FINISH) KitchenAlarm.cancelAll(context, steps.size) }" in s)
        assertTrue("else KitchenAlarm.cancelAll(context, steps.size)" in s)
        assertTrue("if (android.os.Build.VERSION.SDK_INT < 33 || Reminder.canNotify(context) || kitchen.notifyAsked) return" in s)
        // Every clear goes through putAway.
        assertTrue("timers = CookTimers.clear(" !in s && "timers = CookTimers.ack(" !in s)
    }

    /** Item 7: no feed gives up for the process after one failed fetch; Tonight says so once, with Try again. */
    @Test fun aFeedThatCouldNotReachTheHostTriesAgain() {
        val media = src("ui/cooking/Media.kt")
        assertTrue("started = true" !in media)
        assertTrue(Regex("""if \(!tries\.begin\(asked\)\) return""").findAll(media).count() == 2)
        assertTrue("withRetries(name) { host = cache.refresh(); cache.fetched }" in media && "withRetries(\"clips\") { host = cache.refresh(); cache.fetched }" in media)
        assertTrue("if (m != null && (fresh || again.isNotEmpty())) cache.settle(m.entries.map { it.id })" in media)
        val tonight = src("ui/cooking/Tonight.kt")
        assertTrue("if (LibraryFeed.state.value == FeedState.FAILED && LibraryFeed.manifest.value == null) item(key = \"unreached\")" in tonight)
        assertTrue("LibraryFeed.start(asked = true); TrendingFeed.start(asked = true); ClipFeed.start(asked = true)" in tonight)
    }

    /** Item 10: at large text the timer chips take one row and the ear chip a word; words that do not fit fade and scroll. */
    @Test fun largeTextKeepsTheStepReadable() {
        assertTrue("if (largeText() || oneRow) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())" in s)     // cook-step 3: and on its side
        assertTrue("onTap = ::earTap, short = largeText())" in s)
        assertTrue("Modifier.fillMaxWidth().moreBelow(words).verticalScroll(words)" in s)
        val layout = src("ui/cooking/CookLayout.kt")
        assertTrue("internal const val LARGE_TEXT = 1.5f" in layout && "private val PICTURE_MIN = 64.dp" in layout)
        assertTrue("if (scroll.value < scroll.maxValue)" in layout)
    }

    /** Item 9: a host cover that cannot load ends on the cooking tile; the shimmer only while it may still come. */
    @Test fun aCoverThatCannotLoadShowsTheTile() {
        val media = src("ui/cooking/Media.kt")
        assertTrue("if (value == null) { failed?.value = true;" in media)
        val tonight = src("ui/cooking/Tonight.kt")
        assertTrue("rememberMedia(trending, maxOf(maxPx, 900), missed)" in tonight)
        assertTrue("if (art == null && (trending == null || (img == null && missed.value))) {\n        Image(painterResource(R.drawable.tile_cooking)" in tonight)
    }

    /** Item 11: the one clip player holds may-duck focus while a line plays; a call, an alarm or headphones out stop the queue. */
    @Test fun spokenLinesTakeAudioFocus() {
        val clip = src("audio/ClipPlayer.kt")
        assertTrue("AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)" in clip)
        assertTrue("if (!takeFocus()) {" in clip && "FocusRule.stops(change)" in clip)
        assertTrue("AudioManager.ACTION_AUDIO_BECOMING_NOISY" in clip && "if (!stopWhenUnplugged()) return" in clip)
        assertTrue("main.postDelayed(giveBack, FocusRule.TAIL_MS)" in clip)
        val voice = src("audio/Voice.kt")
        assertTrue("main.post { policy.stop() }" in voice && "narrating && com.bigpapituna.sharpears.extras.Extras.phonesOnly()" in voice)
        // The step clips stay silent and take no focus (ExoPlayer handles focus only when asked to).
        assertTrue("setAudioAttributes" !in src("ui/cooking/StepClip.kt"))
        // The timer's dings duck the music on their own.
        assertTrue("duckFor((TIMER_DINGS - 1) * TIMER_GAP_MS + TIMER_RING_MS)" in src("audio/Stage.kt"))
        File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CoachHost.kt").takeIf { it.exists() }?.readText()?.let { host ->
            assertTrue("p.onInterrupted = { why -> Log.d(TAG, \"coach: \$why, hushed\"); main.post { hush() } }" in host)
            assertTrue("p.stopWhenUnplugged = ::phonesOnly" in host && "ClipPlayer(" !in host.replace("ClipPlayer(c).also { p ->", ""))
        }
    }

    /** Extra (session S3): the recogniser is told the commands are English, whatever the phone's language. */
    @Test fun theRecogniserListensForEnglish() {
        val ears = src("ui/cooking/CookListener.kt")
        assertTrue(".putExtra(RecognizerIntent.EXTRA_LANGUAGE, COMMAND_LANGUAGE)" in ears && "const val COMMAND_LANGUAGE = \"en-US\"" in ears)
    }

    /** Extra: the yes / not-yet question expires from the session's clock; asking marks when. */
    @Test fun theQuestionExpires() {
        assertTrue("asking = true; asks++; askedAt = SystemClock.elapsedRealtime()" in s)
        assertTrue("if (asking && !talkingNow && CookPace.askExpired(askedAt, voiceAt, now)) {\n                asking = false; quietFrom = now" in s)
        assertTrue(Regex("""var askedAt by rememberSaveable[ ({]""").containsMatchIn(s))
    }
}
