package com.bigpapituna.sharpears.ui.cooking

import com.bigpapituna.sharpears.engine.cooking.Taste
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.32.0 walk fixes whose rule lives in a composable: the JVM reads the source (the rules themselves are in StepRoomTest,
 * CookTimersTest, VoicePolicyTest and CookNotesTest). Each was seen on the emulator before and after (D:\ai\sharp-ears-walk-232\fixed).
 */
class WalkFixWiringTest {
    private fun src(path: String) = File("src/main/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")
    private val s = src("ui/cooking/CookSession.kt")

    @Test fun theStepColumnIsSharedByStepRoom() {
        val layout = src("ui/cooking/CookLayout.kt")
        assertTrue("StepRoom.of(h," in layout && "maxIntrinsicHeight(w)" in layout)
        // The card's own words are whole and scroll; no ellipsis at three lines.
        val cards = src("ui/cooking/PlayCards.kt")
        assertFalse("maxLines = 3" in cards)
        assertTrue("Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())" in cards)
    }

    @Test fun aLineTheVoiceCannotSayIsShown() {
        // cook-step 1: the rule is CookCaptions.timed now (a silent line with the voice on, as before; CookCaptionsTest).
        assertTrue("val silent = voice.silent(line)" in s && "if (CookCaptions.timed(mode, onScreen, silent)) {" in s)
        assertTrue("shownLines += line to SystemClock.elapsedRealtime() + CookPlay.readMs(line)" in s)
        assertTrue("shownLines.removeAll { it.second <= now }" in s)
        // cook-motion: it comes and goes (AnimatedVisibility), still weighted so it gives way to the card below.
        assertTrue("AnimatedVisibility(lines.isNotEmpty(), Modifier.weight(1f, fill = false), enter = EXTRA_IN, exit = EXTRA_OUT) {" in s)
        assertTrue("val said = CookCaptions.lines(shownLines.map { it.first }, caption.value)" in s && "val lines = said.filter {" in s)
        assertTrue("checklist and finish too", "if (phase != Phase.COOK && said.isNotEmpty()) ShownCard(" in s)
        // What is on screen already is not shown twice: the step, its card's question and reply, the taste ask, a fix, the peek.
        for (onScreen in listOf("say(step.text, onScreen = true)", "say(m.say, onScreen = true)", "say(CookPlay.TASTE_ASK, onScreen = true)",
                "say(rescueFix, interrupt = true, onScreen = true)", "say(line, interrupt = true, onScreen = true)"))
            assertTrue(onScreen, onScreen in s)
        // The handoff goes through say like any line, so it is shown when not said.
        assertTrue("say(line)\n    }\n    /** cook-two: the step being cooked goes to the other cook" in s)
    }

    @Test fun aFinishedCookHasNoTimersAndNoStatus() {
        assertTrue("if (phase == Phase.COOK) {\n                val due = CookTimers.due(timers, now)" in s)
        assertFalse("TimerBar(CookTimers.shown(timers).filter { !it.said }, now, -1)" in s)
        assertTrue("if (phase != Phase.FINISH || recipe.category == \"dinner\") Row(" in s)
        assertFalse("else \"Ready\"" in s)
        assertTrue("LaunchedEffect(phase == Phase.FINISH) { if (phase == Phase.FINISH) ears.release() }" in s)
    }

    @Test fun theTimerBarWrapsAndHelpIsAButton() {
        assertTrue("FlowRow(Modifier.fillMaxWidth()" in s && "LazyRow(" !in s)
        assertTrue("OutlinedButton(onClick = { command(CookCommand.HELP, \"button\") }, m.then(side), contentPadding = SMALL_BUTTON) { Text(\"Help\") }" in s)
        assertTrue("every taste answer is one short word", Taste.entries.all { ' ' !in it.label && it.label.length <= 7 })
    }

    @Test fun lessonScreenGivesACookSessionNoBackAndATwoLineTitle() {
        val lesson = src("ui/LessonScreen.kt")
        assertTrue("maxLines = if (cookWide && !cookShort) 2 else 1" in lesson)     // cook-step 3: one line on its side
        assertTrue("!kid && !finished && !cookWide && (index > 0" in lesson)
        assertTrue("if (!cookWide || finished) Row(" in lesson)
    }
}
