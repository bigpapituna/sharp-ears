package com.bigpapituna.sharpears.engine.cooking

/** cook-audit: what a tap on the session's "Voice off" chip does. */
enum class EarTap { ASK, RETRY }

/**
 * cook-audit: when a cook session asks for the microphone (the session audit: a cook-only user was never asked, and one
 * recogniser error turned voice off for the rest of the cook). Android-free, CookEarsTest.
 */
object CookEars {
    /**
     * As a session opens: the card ("Voice control", one sentence of why) once per profile, the first cook without the mic;
     * never again by itself, so a "Not now" or a denial is not nagged.
     */
    fun askOnOpen(allowed: Boolean, askedBefore: Boolean): Boolean = !allowed && !askedBefore

    /** The "Voice off" chip, tapped: ask for the mic when it is not allowed, else a fresh recogniser (it switched itself off). */
    fun onChipTap(allowed: Boolean): EarTap = if (allowed) EarTap.RETRY else EarTap.ASK
}
