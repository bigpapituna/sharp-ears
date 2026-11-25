package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.family.Audience
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * cook-hello 2 (a decision for Roy, behind KitchenHello.OFFER_VOICE): a grown-up opening the kitchen for the first time with the
 * coach off is offered it once; never a kid, never with a voice on, never in the Plain look, never again once answered.
 */
class KitchenOfferTest {
    private val grown = Audience.GROWN_UP
    private fun offers(audience: Audience = grown, voiceChosen: Boolean = false, plain: Boolean = false, answered: Boolean = false,
                       cookedBefore: Boolean = false, pending: Boolean = false, on: Boolean = true) =
        KitchenHello.offers(audience, voiceChosen, plain, answered, cookedBefore, pending, on)

    @Test fun aGrownUpNewToTheKitchenIsOfferedItOnce() {
        assertTrue(KitchenHello.OFFER_VOICE)
        assertTrue(offers())
        assertFalse("answered Not now", offers(answered = true))
        assertFalse("not new: a cook is logged", offers(cookedBefore = true))
        // Its download runs (or failed) after Turn Liam on: the card stays to show it, cooked before or not.
        assertTrue(offers(cookedBefore = true, pending = true))
    }

    @Test fun neverWithAVoiceOnInThePlainLookOrSwitchedOff() {
        assertFalse(offers(voiceChosen = true))
        assertFalse(offers(voiceChosen = true, pending = true))
        assertFalse(offers(plain = true))
        assertFalse(offers(on = false))
        assertFalse(offers(on = false, pending = true))
    }

    @Test fun neverAKidWhateverIsStored() {
        for (kid in listOf(Audience.LITTLE_KID, Audience.BIG_KID))
            for (answered in listOf(true, false)) for (cooked in listOf(true, false)) for (pending in listOf(true, false))
                assertFalse("$kid", offers(kid, answered = answered, cookedBefore = cooked, pending = pending))
    }
}
