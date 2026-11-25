package com.bigpapituna.sharpears.engine.voice

/**
 * cook-audit (audio audit: the app never asked for audio focus, so Liam talked over the cook's music and through a phone call):
 * what a spoken line does when the phone's audio focus changes (audio/ClipPlayer.kt asks for AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
 * while a line plays and gives it back [TAIL_MS] after the last one ends, so a run of lines ducks the music once). Android's
 * AudioManager values, Android-free (FocusRuleTest checks they match).
 */
object FocusRule {
    const val LOSS = -1
    const val LOSS_TRANSIENT = -2
    const val LOSS_TRANSIENT_CAN_DUCK = -3

    /** A call or an alarm (a loss, short or for good): the line stops, and what was queued after it. Ducking under another: it plays on. */
    fun stops(change: Int): Boolean = change == LOSS || change == LOSS_TRANSIENT

    /** Lost for good: the focus is not held any more and is asked for again by the next line. */
    fun dropsHold(change: Int): Boolean = change == LOSS

    /** Held this long after a line ends, so the next queued line does not let the music swell up between them. */
    const val TAIL_MS = 600L
}
