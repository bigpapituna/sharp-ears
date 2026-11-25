package com.bigpapituna.sharpears.afterdark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-hello: Liam's intro in the kitchen (CoachHello.kt, read from the sources as the other wiring tests do): hosted under the
 * media host's cooking/ folder, offered only once the host said it is there, only to a grown-up with Liam narrating the kitchen,
 * never autoplayed; replayable from Tonight and from Settings > Coach voice; the coach's code sends nothing about it.
 */
class CoachHelloTest {
    private val here = File("src/afterdark/java/com/bigpapituna/sharpears")
    private fun mine(path: String) = File(here, path).readText()

    @Test fun theIntroIsHostedAndAskedForFirst() {
        assertEquals("cooking/intro/liam-intro.mp4", LiamIntro.PATH)
        val hello = mine("afterdark/CoachHello.kt")
        assertTrue("fun url(): String? = BuildConfig.MEDIA_BASE_URL.takeIf { it.isNotEmpty() }?.let { it + PATH }" in hello)
        assertTrue("try { there.value = HostedVideo.there(u) } finally { asking = false }" in hello)
        assertTrue("fun failed() { there.value = false }" in hello)
    }

    @Test fun onlyAGrownUpsKitchenWithLiamNarratingIt() {
        val hello = mine("afterdark/CoachHello.kt")
        // Both the row's question and the card itself ask the wall first, then the kitchen's own narration check.
        assertEquals(2, Regex("""if \(!CoachGate\.offered\(me\)\) return""").findAll(hello).count())
        assertEquals(2, Regex("""val narrates = remember\(pv, me\.id\) \{ CoachHost\.narratesCooking\(\) \}""").findAll(hello).count())
        // Play is a tap: nothing opens the player but the card's Play, the replay chip and the Settings row.
        assertEquals(1, Regex("""onPlay = \{ playing = false \}""").findAll(hello).count())
        assertEquals(1, Regex("""onClick = \{ playing = true \}, label""").findAll(hello).count())
    }

    @Test fun settingsHasTheReplayForAGrownUpWithAVoiceChosen() {
        val ui = mine("afterdark/CoachUi.kt")
        val gate = ui.indexOf("if (!CoachGate.offered(me)) return")
        val chosen = ui.indexOf("if (chosen != null) {")
        val replay = ui.indexOf("IntroReplayRow()")
        assertTrue(gate in 0 until chosen && chosen < replay)
    }

    @Test fun theCoachSendsNothingAboutIt() {
        val hello = mine("afterdark/CoachHello.kt")
        assertFalse("Tester." in hello || "Events." in hello || "Briefs." in hello)
    }
}
