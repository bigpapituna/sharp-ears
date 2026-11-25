package com.bigpapituna.sharpears.engine.voice

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** cook-audit item 11: what a spoken line does as the phone's audio focus changes (audio/ClipPlayer.kt). */
class FocusRuleTest {
    @Test fun theRuleUsesAndroidsValues() {
        assertEquals(AudioManager.AUDIOFOCUS_LOSS, FocusRule.LOSS)
        assertEquals(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, FocusRule.LOSS_TRANSIENT)
        assertEquals(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK, FocusRule.LOSS_TRANSIENT_CAN_DUCK)
    }

    @Test fun aCallOrAnAlarmStopsHimADuckDoesNot() {
        assertTrue("a phone call (transient loss)", FocusRule.stops(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT))
        assertTrue("another app's music took it for good", FocusRule.stops(AudioManager.AUDIOFOCUS_LOSS))
        assertFalse("the timer's dings or a navigation prompt: he is ducked, not stopped", FocusRule.stops(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK))
        assertFalse(FocusRule.stops(AudioManager.AUDIOFOCUS_GAIN))
        assertTrue(FocusRule.dropsHold(AudioManager.AUDIOFOCUS_LOSS))
        assertFalse("a short loss comes back by itself", FocusRule.dropsHold(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT))
        assertTrue("held over the gap between two queued lines", FocusRule.TAIL_MS in 300L..1_000L)
    }
}
