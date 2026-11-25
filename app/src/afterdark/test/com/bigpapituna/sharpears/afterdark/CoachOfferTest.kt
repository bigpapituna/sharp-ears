package com.bigpapituna.sharpears.afterdark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-hello 2: the kitchen's offer of Liam (CoachHello.kt OfferCard) turns the coach on only the way Settings does: the parent
 * gate, then CoachTurnOn (the adults-only notice once, the question once, the pack's download). Read from the sources.
 */
class CoachOfferTest {
    private val here = File("src/afterdark/java/com/bigpapituna/sharpears")
    private fun mine(path: String) = File(here, path).readText()

    @Test fun theOfferGoesThroughTheGateAndTheNotice() {
        val hello = mine("afterdark/CoachHello.kt")
        assertTrue("gate.guard { turn.proceed(offer.voice) }" in hello)
        assertTrue("turn.Dialogs()" in hello)
        // Nothing in the offer sets the voice itself: only CoachTurnOn writes CoachGate.KEY.
        assertFalse("setExtraString(CoachGate.KEY" in hello)
        assertFalse("turnOn(" in hello)
        assertFalse("VoicePacks.download" in hello)
        // The offer asks KitchenHello.offers (OFFER_VOICE, never a kid), and a grown-up's kitchen only.
        assertTrue("KitchenHello.offers(me.audience, chosen, LocalPlain.current.on, answered, cooked, pending = pack != null)" in hello)
    }

    @Test fun settingsAndTheOfferShareOneWayOn() {
        val ui = mine("afterdark/CoachUi.kt")
        assertEquals(1, Regex("""VoicePacks\.download\(""").findAll(ui).count())
        assertEquals(1, Regex("""prefs\.setExtraString\(CoachGate\.KEY""").findAll(ui).count())
        assertTrue("val turn = rememberTurnOn(prefs)" in ui)
        assertTrue("    turn.Dialogs()\n}" in ui.replace("\r\n", "\n"))
        // Closing the notice or the question tells the offer, so it does not ask again.
        assertEquals(3, Regex("""declined\?\.invoke\(\)""").findAll(ui).count())
    }
}
