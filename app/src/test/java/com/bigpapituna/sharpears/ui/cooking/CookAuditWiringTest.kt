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
        assertTrue("if (phase == Phase.COOK) timers = CookTimers.ack(timers, quietFrom)" in s)
        assertTrue("Text(if (up) CookTimers.UP else CookPace.clock(left)" in s)
        val stage = src("audio/Stage.kt")
        assertTrue("setUsage(AudioAttributes.USAGE_ALARM)" in stage && "p.ding = it.load(app, R.raw.stage_ding, 1)" in stage)
    }

    /** Item 4: the kitchen asks through rememberMicAsk with its own card, once by itself, then from the chip. */
    @Test fun theKitchenAsksForTheMic() {
        assertTrue("rememberMicAsk(deps.mic, kitchen = true)" in s)
        assertTrue("if (CookEars.askOnOpen(allowed, kitchen.micAsked)) { kitchen.micAsked = true;" in s)
        assertTrue("caught.value, onTap = ::earTap)" in s && "EarTap.ASK -> micAsk.ask(); EarTap.RETRY -> earsAgain()" in s)
        assertTrue("if (granted) earsAgain()" in s && "ears.retry(deps.mic.hasPermission())" in s)
        assertTrue("if (kitchen) MicTrust.kitchenCard() else" in src("ui/MicCard.kt"))
        // The retry clears the OFF state that open(), listen() and resume() stop on.
        val ears = src("ui/cooking/CookListener.kt")
        assertTrue("paused = false; retries = 0; generation++\n        state = EarState.STARTING" in ears)
    }
}
