package com.bigpapituna.sharpears.ui.cooking

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-play: where a rule lives in the composable (CookSession) the JVM can only read it. The rules themselves are tested
 * Android-free in engine/cooking/CookPlayTest.
 */
class CookPlayWiringTest {
    private fun src(path: String) = File("src/main/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")
    private val s = src("ui/cooking/CookSession.kt")

    @Test fun thePlayStateIsSavedAndARecreateSaysNothingAgain() {
        for (v in listOf("card", "waits", "chefs", "peek", "peekAt", "rescueOpen", "rescueId", "rescueFix"))
            assertTrue("$v is saved", Regex("""var $v by rememberSaveable[ ({]""").containsMatchIn(s))
        for (v in listOf("waitedOn", "tasted")) assertTrue("$v is saved", Regex("""val $v = rememberSaveable[ ({]""").containsMatchIn(s))
        // The taste card is offered in the step's opening, after the recreate guard: a recreate shows the saved card, says nothing.
        val opening = s.indexOf("if (opened == at) return@LaunchedEffect")
        assertTrue(opening > 0 && s.indexOf("say(CookPlay.TASTE_ASK, onScreen = true)") > opening)
        assertTrue("at !in tasted && CookPlay.asksToTaste(step)" in s && "talk != CookTalk.QUIET && play.taste.isNotEmpty()" in s)
        // A wait moment is offered from the clock only, through CookPlay.waitDue, with everything else that may be on as busy.
        // cook-step 5: the swap sheet holds them too.
        assertTrue("busy = asking || card != null || peek >= 0 || rescueOpen || swapOpen, offered = waits, offeredOn = waitedOn" in s)
        assertTrue("quietMs = now - maxOf(voiceAt, quietFrom, stepAt)" in s)
        assertTrue("say(m.say, onScreen = true)" in s && "waits++; waitedOn += at" in s)
    }

    @Test fun cardsLeaveAndNeverSpeakOverAnother() {
        assertTrue("if (!talkingNow && CookPlay.cardOver(c, now, voiceAt)) dropCard(" in s)
        assertTrue("c.kind != CardKind.TASTE && c.picked < 0 && CookPlay.timerClosing(timers, now)" in s)
        // Moving on and a question close the card; the CHATTY question waits for a card to leave.
        assertTrue("dropCard(\"moved on\"); peek = -1" in s && "dropCard(\"a question\")" in s)
        assertTrue("!asking && card == null && !swapOpen && asks < CookPace.MAX_ASKS" in s)     // cook-step 5: nor over the swap sheet
        // The recogniser hears the card's answers only while one waits, and pauses while the voice talks, as before.
        assertTrue("val picks by rememberUpdatedState(CookPlay.ears(card, play))" in s && "CookCommand.of(h, picks)" in s)
        assertTrue("LaunchedEffect(talking) { if (talking) ears.pause() else { delay(300); ears.resume() } }" in s)
        assertTrue("private val parse: (String) -> CookCommand?" in src("ui/cooking/CookListener.kt"))
        // 2.30.0: a timer's line waits while the build's extra talks (a coach line, the finish screen's voice note), then is said.
        assertTrue("if (due.isNotEmpty() && !voice.extraTalking.value) {" in s)
    }

    @Test fun theVoiceCommandsAndTheHelpButton() {
        assertTrue("c.pick >= 0 -> answer(c.pick, by)" in s)
        assertTrue("CookPlay.chefPraises(chefs)" in s && "talk != CookTalk.QUIET && play.yesChef.isNotEmpty()" in s)
        assertTrue("praise != null -> { asking = false; say(praise, interrupt = true); next(by, react = false) }" in s)
        assertTrue("CookCommand.NEXT, CookCommand.YES, CookCommand.YES_CHEF -> start(by)" in s)
        assertTrue("val line = steps.getOrNull(peek)?.text ?: CookPlay.LAST_STEP" in s)
        assertTrue("if (play.rescue.isNotEmpty()) OutlinedButton(onClick = { command(CookCommand.HELP, \"button\") }, m.then(side), contentPadding = SMALL_BUTTON) { Text(\"Help\") }" in s)
        assertTrue("rescueFix = CookPlay.turn(deps.prefs.praiseStore, \"fix.\${r.id}\", r.fixes)" in s)
        // A woman's or a man's take the player has no voice for is passed over (the coach on, nothing recorded: the line is shown).
        // heat-dial: the yes chef praise is a bag now, drawn at the coach's dial among the lines voiced for this player.
        assertTrue("Heated.next(\"cook.chef\", play.yesChef)" in s)
        val heated = src("ui/cooking/Heated.kt")
        assertTrue("fun voiced(line: String) = !Extras.narratesCooking() || Extras.narration(SpokenCatalog.key(line)) != null" in heated)
        assertTrue("val said = pool.filter { voiced(spoken(it)) }.ifEmpty { pool }" in heated)
    }
}
