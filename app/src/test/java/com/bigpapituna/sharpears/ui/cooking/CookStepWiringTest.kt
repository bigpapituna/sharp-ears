package com.bigpapituna.sharpears.ui.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-step (what the cook sees mid-cook): the wiring that lives in composables the JVM can only read. The rules are tested
 * Android-free (CookCaptionsTest and the others).
 */
class CookStepWiringTest {
    private fun src(path: String) = File("src/main/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")
    private val s = src("ui/cooking/CookSession.kt")

    /** Item 1: every line said goes through say, which captions it; the kids wall; the switch in Settings. */
    @Test fun whatTheVoiceSaysIsWrittenDown() {
        assertTrue("val kidWall = who.isKid || who.bigKid" in s)
        assertTrue("CookCaptions.mode(kidWall || voice.kid(), voice.enabled, " in s && "always = deps.prefs.captionsAlways)" in s)
        assertTrue("caption.value = CookCaptions.current(voice.saying(), captioned)" in s)
        assertTrue("captioned += line; captioned += com.bigpapituna.sharpears.engine.family.PlainLook.calm(line, spoken = true)" in s)
        // The session speaks only through say: no line can skip its caption.
        assertEquals(1, Regex("""voice\.speak\(""").findAll(s).count())
        assertTrue("        voice.speak(line, interrupt = interrupt)\n    }" in s)
        // The question keeps its words on the step while it waits.
        assertTrue("askLine = line" in s && "askWords?.let { Text(it" in s)
        assertTrue("val saying: String? get() = current?.text" in src("engine/voice/SpeakingPolicy.kt"))
        // Settings: grown-ups only, named for the coach when he is on.
        val settings = src("ui/SettingsScreen.kt")
        assertTrue("if (!me.isKid) Toggle(cookCaptionsTitle(com.bigpapituna.sharpears.extras.Extras.speakerName()), COOK_CAPTIONS_DETAIL," in settings)
        assertTrue("prefs.captionsAlways && v >= 0) { prefs.captionsAlways = it }" in settings)
        assertEquals("Always show what Liam says", com.bigpapituna.sharpears.ui.cookCaptionsTitle("Liam"))
        assertEquals("Always show what the kitchen says", com.bigpapituna.sharpears.ui.cookCaptionsTitle(null))
        // TalkBack does not read a caption over the voice saying it.
        assertTrue("announce = shownLines.isNotEmpty()" in s)
    }

    /** Item 2: the step's clock has Pause / Resume, Start again and +1 min; each sets or takes down the timer's alarm. */
    @Test fun theCookHasAHandOnTheTimer() {
        assertTrue("StepClock(step, timers.firstOrNull { it.step == view }, now, slim) { a -> timerAct(view, a) }" in s)
        assertTrue("putAway(CookTimers.ack(timers, t))\n        timers = CookTimers.act(timers, step, action, steps[step].seconds, t)" in s)
        assertTrue("if (alarm != null) KitchenAlarm.schedule(context, mine) else KitchenAlarm.cancel(context, step)" in s)
        assertEquals("both clocks have the controls", 2, Regex("""TimerControls\(mine, left, onAct\)""").findAll(s).count())
        assertTrue("TimerAction.RESUME else TimerAction.PAUSE" in s && "onAct(TimerAction.RESTART)" in s && "onAct(TimerAction.EXTEND)" in s)
        assertEquals("each control 56 dp", 3, Regex("""size\(MID_COOK_BUTTON\)\) \{|heightIn\(min = MID_COOK_BUTTON\)\.semantics""").findAll(
            s.substringAfter("private fun TimerControls(").substringBefore("internal const val TIMER_PAUSED")).count())
        // A paused timer's alarm never goes up, from the session or after a recreate (CookTimers.running leaves it out).
        assertTrue("if (t.paused) { cancel(context, t.step); return }" in src("reminder/KitchenAlarm.kt"))
        assertTrue("fun running(timers: List<KitchenTimer>, now: Long): List<KitchenTimer> = timers.filter { alarmAt(it, now) != null }" in src("engine/cooking/CookTimers.kt"))
    }

    /** Item 3: on its side the clip is beside the words with the slim clock (StepFit), and the headers give back their rows. */
    @Test fun aPhoneOnItsSideKeepsTheWords() {
        val layout = src("ui/cooking/CookLayout.kt")
        assertTrue("val fit = StepFit.of(maxWidth.value, maxHeight.value, aspect, extra.value)" in layout)
        assertTrue("{ text(it, fit.smallWords) }, { clock(fit.slimClock) }" in layout && "picture(Modifier.width(fit.pictureW.dp).fillMaxHeight())" in layout)
        assertTrue("@androidx.compose.ui.tooling.preview.Preview(name = \"Cook step, phone on its side\", widthDp = 883, heightDp = 240" in layout)
        assertTrue("val compact = StepFit.compact(window.screenWidthDp, window.screenHeightDp)" in s)
        assertTrue("StepBar(steps, at, view, timers, now, still, Modifier.weight(1f), onTap = onBarTap)" in s)
        assertTrue("if (phase == Phase.COOK && !compact) StepBar(steps, at, view, timers, now, still, onTap = onBarTap)" in s)
        // walk-238: on its side the running timers' chips take the step bar's place in the header row (no row of their own).
        assertTrue("if (chipsOn) TimerBar(bar, now, view, oneRow = true, Modifier.weight(1f), onTap = onBarTap)" in s)
        assertTrue("if (chipsOn && !compact) TimerBar(bar, now, view)" in s)
        val lesson = src("ui/LessonScreen.kt")
        assertTrue("com.bigpapituna.sharpears.engine.cooking.StepFit.compact(it.screenWidthDp, it.screenHeightDp) }" in lesson)
        assertTrue("if (!kid && !cookShort) Text(" in lesson && "if (!cookShort) StepDots(" in lesson)
    }

    /** Item 4: one tap mutes the voice for the rest of the cook (saved state), its lines written instead; the chime is not touched. */
    @Test fun theCookCanMuteTheVoiceWithoutLeaving() {
        assertTrue(Regex("""var hushed by rememberSaveable[ ({]""").containsMatchIn(s))
        assertTrue("CookCaptions.mode(kidWall || voice.kid(), voice.enabled, hushed = hushed," in s)
        // say: captioned first, then nothing said while muted.
        val say = s.substringAfter("    fun say(line: String, interrupt: Boolean = false, onScreen: Boolean = false) {").substringBefore("\n    }\n")
        assertTrue(say.indexOf("CookCaptions.timed(mode, onScreen, silent)") in 0 until say.indexOf("if (hushed) {"))
        assertTrue(say.indexOf("if (hushed) {") < say.indexOf("voice.speak(line, interrupt = interrupt)"))
        assertTrue("if (hushed) { voice.stop(); Extras.hush() }" in s)
        assertTrue("if (phase == Phase.COOK && (voice.enabled || Extras.narratesCooking() || hushed)) HushButton(hushed) { hush(\"button\") }" in s)
        assertTrue("IconToggleButton(checked = hushed, onCheckedChange = { onTap() }, modifier = Modifier.size(MID_COOK_BUTTON))" in s)
        // The timers' chime is the Stage's own sound, outside say: muting never silences it.
        val hush = s.substringAfter("fun hush(by: String) {").substringBefore("\n    }")
        assertTrue("timerUp" !in hush && "Stage" !in hush)
    }

    /** Item 5: "Missing something?" under the step's words opens the step's ingredients and their swaps, written and never said. */
    @Test fun aMissingIngredientShowsItsSwap() {
        assertTrue("Column(Modifier.fillMaxWidth().moreBelow(words).verticalScroll(words)) {" in s)
        assertTrue("if (needs.isNotEmpty()) TextButton(onClick = {" in s && "Text(MISSING, style = MaterialTheme.typography.titleSmall)" in s)
        assertTrue("SwapSheet(Substitutions.forStep(steps[view].text, needs, table), table, swapPick," in s)
        assertTrue(Regex("""var swapOpen by rememberSaveable[ ({]""").containsMatchIn(s) && Regex("""var swapPick by rememberSaveable[ ({]""").containsMatchIn(s))
        assertTrue("rescueOpen || swapOpen," in s && "card == null && !swapOpen &&" in s)
        // Text only: nothing in the sheet or its wiring speaks.
        val sheet = src("ui/cooking/SwapSheet.kt")
        assertTrue("speak" !in sheet && "say(" !in sheet)
        val wiring = s.substringAfter("val table = swapTable.value").substringBefore("onDismiss = { swapOpen = false; swapPick = null })")
        assertTrue("say(" !in wiring && "speak" !in wiring)
        // The table ships as an asset, beside the play file (not a recipe: RecipeTest lists only the top folder).
        assertTrue(File("src/main/assets/cooking/swaps/substitutions.json").isFile)
    }
}
