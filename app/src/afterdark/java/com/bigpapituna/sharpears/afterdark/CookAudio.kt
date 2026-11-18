package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.audio.AudioHost
import com.bigpapituna.sharpears.engine.family.Profile

/*
 * cook-audio (2.33.0): the coach's course narration (Liam's: every subject's lessons, the kitchen, the voice notes) is on the
 * media host, not in the APK, but for a starter set (scripts/stage_coach_audio.py). It comes to the phone a lesson, a recipe or
 * a pack at a time through the app's narration queue (src/main audio/Narration.kt), which this build's coach adds its folder
 * to ([CoachAudio]): coach/<voice>/course/ on the host, filesDir/media/coach/<voice>/course/ on the phone. The wall is its
 * [CoachAudio.token]: nothing is asked of the host unless the coach is on for a grown-up.
 */

/** Who the coach's takes are for: the voice, how it talks to the player ("w", "m" or null), the Heat (1 to 3). */
data class AudioFor(val voice: String, val forWho: String?, val heat: Int)

object CookAudio {
    /**
     * The wall: takes are fetched only for a grown-up with the coach on (CoachGate.narrates: an ADULT profile that is not a kid
     * or a big kid, a voice chosen, the Plain look off). A kid's profile never asks, whatever is stored.
     */
    fun mayFetch(p: Profile, voice: String?, plain: Boolean): Boolean = CoachGate.narrates(p, voice, plain)

    /** [voice]'s course folder on the host and on the phone. */
    fun folder(voice: String) = "coach/$voice/course/"

    /** The take of [key] that plays for [f] among [names] (the heat's, the player's, the one for anyone: CoachGate.narrationOf). */
    fun pick(key: String, f: AudioFor, names: Set<String>): String? = CoachGate.narrationOf(key, f.forWho, names, f.heat)
}

/** The coach's hosted course in the app's narration queue (registered by CoachHost.open). */
internal object CoachAudio : AudioHost("coach") {
    override fun token(): AudioFor? = CoachHost.fetchFor()
    override fun folder(token: Any) = CookAudio.folder((token as AudioFor).voice)
    override fun bundled(token: Any) = CoachHost.bundled((token as AudioFor).voice)
    override fun pick(key: String, token: Any, names: Set<String>) = CookAudio.pick(key, token as AudioFor, names)
    override fun folders() = CoachHost.voices().map { CookAudio.folder(it.id) }
}
