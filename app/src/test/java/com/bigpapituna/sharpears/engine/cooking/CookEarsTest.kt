package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MicTrust
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** cook-audit item 4: the kitchen asks for the microphone once by itself, then only when the "Voice off" chip is tapped. */
class CookEarsTest {
    @Test fun theFirstCookWithoutTheMicAsksOnceAndNeverNags() {
        // A profile's cooks in turn: what the session does as each opens, and the kitchen file's flag after it.
        var asked = false
        val opens = listOf(false, false, true, false).map { allowed ->
            CookEars.askOnOpen(allowed, asked).also { if (it) asked = true }
        }
        assertEquals("only the first cook without the mic asks", listOf(true, false, false, false), opens)
        assertFalse("a mic already allowed is never asked for", CookEars.askOnOpen(allowed = true, askedBefore = false))
        // The chip: not allowed asks (a tap is the cook's own choice, so after a "Not now" too); allowed starts the ears again.
        assertEquals(EarTap.ASK, CookEars.onChipTap(allowed = false))
        assertEquals(EarTap.RETRY, CookEars.onChipTap(allowed = true))
    }

    @Test fun theKitchenCardSaysWhyInOneSentenceAndIsAboutWordsNotNotes() {
        val c = MicTrust.kitchenCard()
        assertEquals("one sentence of why", 1, Regex("""[.!?](\s|$)""").findAll(c.lead).count())
        assertTrue("next" in c.lead && "microphone" in c.lead)
        assertFalse("never the piano's words", Regex("(?i)piano|notes you play|MIDI|keys").containsMatchIn(c.all))
        assertTrue("says no sound is kept or sent", "keeps none of the sound and sends none of it anywhere" in c.all)
        assertTrue("says how to turn it on later", "Voice off" in c.all)
        assertEquals(MicTrust.ALLOW, c.allow); assertEquals(MicTrust.NOT_NOW, c.notNow)
        // The card's copy rules (MicTrustTest.copyRules): no dashes, sentence-case headings.
        assertFalse(c.all.contains(Char(0x2014)) || c.all.contains(Char(0x2013)) || c.all.contains(" - "))
        for (h in c.sections.map { it.heading }) assertTrue(h, h.split(' ').drop(1).none { it.first().isUpperCase() })
    }
}
