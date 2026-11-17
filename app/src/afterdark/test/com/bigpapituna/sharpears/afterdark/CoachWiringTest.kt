package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.extras.Extras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.16, the coach voice wired in (read from the sources, as the other wiring tests do): every place in the app that hands a
 * moment to the door asks the profile's own kid flag first; the door asks the wall (CoachGate) at every moment and the setting
 * shows for a grown-up only, behind the parent gate, with the one-time notice; nothing of it reaches the brief or the tester's
 * events but the one boolean; the What's new line is the extra's own.
 */
class CoachWiringTest {
    private val main = File("src/main/java/com/bigpapituna/sharpears")
    private val here = File("src/afterdark/java/com/bigpapituna/sharpears")
    private fun src(path: String) = File(main, path).readText()
    private fun mine(path: String) = File(here, path).readText()

    @Test fun everyCallerAsksTheProfileFirst() {
        val cheer = src("ui/pup/CheerPop.kt")
        assertTrue("val extra = if (profileKid) null else com.bigpapituna.sharpears.extras.Extras.line(com.bigpapituna.sharpears.extras.Moment.of(c.trigger), c.count)" in cheer)
        assertTrue("val taken = if (profileKid || !extra) null else com.bigpapituna.sharpears.extras.Extras.line(com.bigpapituna.sharpears.extras.Moment.STEP_PASSED" in cheer)
        assertTrue("if (!profileKid) com.bigpapituna.sharpears.extras.Extras.say(com.bigpapituna.sharpears.extras.Moment.MISTAKE)" in cheer)
        assertTrue("if (!profileKid) com.bigpapituna.sharpears.extras.Extras.say(com.bigpapituna.sharpears.extras.Moment.HARD)" in cheer)
        // profileKid is the profile's isKid (a big kid too), never the skin.
        assertTrue("profileKid = anyKid" in src("ui/LessonScreen.kt") && "val anyKid = who.isKid" in src("ui/LessonScreen.kt"))
        assertTrue("profileKid = com.bigpapituna.sharpears.ui.family.LocalProfile.current.isKid" in src("ui/PlayerScreen.kt"))
        val lesson = src("ui/LessonScreen.kt")
        assertFalse("2.19.0: no START greeting stacked before a step's words", "extras.Moment.START)" in lesson)
        assertTrue("if (!anyKid) com.bigpapituna.sharpears.extras.Extras.say(com.bigpapituna.sharpears.extras.Moment.finish(" in lesson)
        assertTrue("if (!anyKid) com.bigpapituna.sharpears.extras.Extras.say(if (fails >= 2)" in lesson)
        assertTrue("if (!who.isKid && stars >= 2) LaunchedEffect(e) { com.bigpapituna.sharpears.extras.Extras.say(" in src("ui/RunRecap.kt"))
        val activity = src("MainActivity.kt")
        assertTrue("if (!current.isKid) com.bigpapituna.sharpears.extras.Extras.say(com.bigpapituna.sharpears.extras.Moment.COMEBACK)" in activity)
        assertTrue("if (!profile.isKid) com.bigpapituna.sharpears.extras.Extras.say(" in activity)
        // Every say and line in the app sits behind one of those checks.
        val calls = main.walkTopDown().filter { it.extension == "kt" }.sumOf { f ->
            Regex("""Extras\.(say|line)\(""").findAll(f.readText()).count() }
        assertEquals(9, calls)          // 2.19.0: the START greeting before a step's words is gone
    }

    @Test fun theDoorAsksTheWallAtEveryMoment() {
        val host = mine("afterdark/CoachHost.kt")
        val flat = host.replace(Regex("""\s+"""), " ")
        // 2.17: held lines (a profile's first lesson until a step is passed) are asked with the wall.
        assertTrue("fun line(m: Moment, count: Int?, afterMs: Long): ExtraLine? { if (!on() || busy || held) return null" in flat)
        assertTrue("fun say(m: Moment) { if (!on() || busy || held) return" in flat)
        assertTrue("CoachGate.on(p, v, PlainLook.cheerFrequency(plain, pr.cheerFrequency), plain)" in host)
        assertTrue("private fun voice(): String? = CoachGate.voiceOf(prefs?.extraString(CoachGate.KEY), voices().map { it.id })" in host)
        // The profile is read live (MainActivity hands { profiles.current }), so a kind changed in Family holds at once.
        assertTrue("com.bigpapituna.sharpears.extras.Extras.open(this, { profiles.current }, prefs, mic, voice)" in src("MainActivity.kt"))
    }

    /**
     * 2.30.0: a voice note (the finish screen's, the Cookbook's) keeps the coach busy and holds the speaker for the app
     * (Voice.extraTalking), so no coach line starts over it and a cook's timer line at the finish waits for its end.
     */
    @Test fun aVoiceNoteIsNotTalkedOver() {
        val flat = mine("afterdark/CoachHost.kt").replace(Regex("""\s+"""), " ")
        assertTrue("private val busy get() = pending != null || playing != null || note != null" in flat)
        assertTrue("note = token voice?.extraTalking?.value = true player.play(n.path" in flat)
        assertTrue("if (note === token) { note = null; settle() }" in flat)
        assertTrue("if (due.isNotEmpty() && !voice.extraTalking.value) {" in src("ui/cooking/CookSession.kt"))
    }

    @Test fun theVoiceAsksTheDoorForANarrationFirst() {
        // 2.18: the speaking policy picks the narration before the recording (engine/voice RecordingChoice), the host asks the door.
        assertTrue("override fun narration(key: String) = com.bigpapituna.sharpears.extras.Extras.narration(key)" in src("audio/Voice.kt"))
        val policy = src("engine/voice/SpeakingPolicy.kt")
        assertTrue("narration != null && !kid -> Source.NARRATION to narration" in policy)
        assertTrue(policy.indexOf("Source.NARRATION to narration") < policy.indexOf("Source.RECORDING to recording"))
        val host = mine("afterdark/CoachHost.kt")
        // cook-notes: the check is course()'s, and narration never takes the Cookbook's way round Only with headphones.
        assertTrue("fun narration(key: String): String? = course(key, evenHushed = false)" in host)
        assertTrue("if (!CoachGate.narrates(p, v, PlainLook.on(p.audience, pr.plainLook)) || (!evenHushed && speakerHushed(pr))) return null" in host)
    }

    @Test fun theSettingIsAGrownUpsBehindTheGateWithTheNotice() {
        val ui = mine("afterdark/CoachUi.kt")
        assertTrue("if (!CoachGate.offered(me)) return" in ui)
        // From Off to a voice: the gate, then the notice once, then the question once.
        assertTrue("else -> gate.guard { proceed(voice.id) }" in ui)
        assertTrue("prefs.extraFlag(CoachGate.NOTICE_KEY) != true -> { turningOn = voice; notice = true" in ui)
        assertTrue("!CoachGate.answered(prefs.extraString(CoachGate.FOR_KEY)) -> { turningOn = voice; notice = false" in ui)
        assertTrue("prefs.setExtraFlag(CoachGate.NOTICE_KEY, true); proceed(waiting)" in ui)
        assertEquals("How should your coach talk to you?", CoachCopy.ASK)
        // 2.17 (audit M4): a third answer.
        assertEquals(listOf("As a woman", "As a man", "Just use my name"), listOf(CoachCopy.AS_WOMAN, CoachCopy.AS_MAN, CoachCopy.BY_NAME))
        assertTrue(CoachCopy.NOTICE.contains("flirty") && CoachCopy.NOTICE.contains("grown-ups") && CoachCopy.NOTICE_TITLE == "For adults only")
        assertTrue("if (!CoachGate.offered(LocalProfile.current) || LocalPlain.current.on) return" in ui)
        // Under Encouragement, in every layout that shows it.
        val settings = src("ui/SettingsScreen.kt")
        // 2.16.1: in the Playing tab, right under Encouragement, before Wrong keys and the reminder (SettingsTabsTest).
        val playing = settings.indexOf("SettingsTabs.Tab.PLAYING -> {")
        val enc = settings.indexOf("if (on(SettingsTabs.Item.ENCOURAGEMENT)) {")
        val part = settings.indexOf("if (on(SettingsTabs.Item.COACH_VOICE)) com.bigpapituna.sharpears.extras.Extras.SettingsPart(prefs) { Sub(it) }")
        val reminder = settings.indexOf("Sub(\"Reminder\")")
        assertTrue(playing in 0 until enc && enc < part && part < reminder)
    }

    @Test fun nothingButOneBooleanLeavesThePhone() {
        val all = here.walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertFalse("never the brief's settings log (it reaches the AI brief and the email)", "Briefs." in all)
        assertEquals(listOf("Tester.extra(PROPERTY, on)", "Tester.extra(VOICE_PROPERTY, if (on && v != null) v else CoachGate.OFF)",
            "Tester.extra(FOR_PROPERTY, CoachGate.forProperty(prefs?.extraString(CoachGate.FOR_KEY)))"), Regex("""Tester\.\w+\(.*\)$""", RegexOption.MULTILINE).findAll(all).map { it.value }.toList())
        assertEquals(listOf("coach_voice", "coach_voice_id", "coach_for"), listOf(CoachHost.PROPERTY, CoachHost.VOICE_PROPERTY, CoachHost.FOR_PROPERTY))
        val events = File(main, "analytics/EVENTS.md").readText()
        for (k in listOf("coach_voice", "coach_voice_id", "coach_for")) assertTrue(k, "`$k`" in events)
    }

    @Test fun whatsNewIsTheExtrasOwn() {
        assertTrue(Extras.BUILT)
        val lines = Extras.WHATS_NEW["2.16.0"]!!
        assertEquals(1, lines.size)
        assertTrue(lines[0].contains("Adults only"))
        assertFalse(lines[0].contains("!") || lines[0].contains("—"))
        val merged = com.bigpapituna.sharpears.engine.nav.Welcome.merged(Extras.WHATS_NEW)
        assertEquals(lines, com.bigpapituna.sharpears.engine.nav.Welcome.whatsNew("2.16.0", merged))
        // 2.16.1: the app's tabs line, then the coach's, naming the tab and the four voices.
        val now = com.bigpapituna.sharpears.engine.nav.Welcome.whatsNew("2.16.1", merged)
        assertEquals(2, now.size)
        assertTrue(now[0].startsWith("Settings are now grouped into tabs"))
        assertTrue(now[1].contains("Settings, Playing, under Encouragement") && now[1].contains("Sienna") && now[1].contains("Adults only"))
        assertFalse(now[1].contains("!") || now[1].contains("—"))
        // 2.16.2: Liam narrates the course; the coach's line only (the app has none of its own).
        assertEquals(listOf("Liam now talks you through every lesson."), com.bigpapituna.sharpears.engine.nav.Welcome.whatsNew("2.16.2", merged))
    }
}
