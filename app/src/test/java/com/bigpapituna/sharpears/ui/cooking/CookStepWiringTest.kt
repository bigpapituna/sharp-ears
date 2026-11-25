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
}
