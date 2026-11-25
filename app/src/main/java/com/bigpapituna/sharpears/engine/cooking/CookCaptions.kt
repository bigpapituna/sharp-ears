package com.bigpapituna.sharpears.engine.cooking

/**
 * cook-step 1 (audit ux 6, REPORT section 2 item 11): what the kitchen's voice says, written under the step. Before, a line
 * reached the screen only when the coach was on and had no recording of it (Voice.silent); the tip after a step, the "is it
 * ready?" question, the timer lines, the pace lines and the how-long answer were heard or lost.
 * - [CaptionMode.WHILE_SAID]: the voice talks; each line that is not on screen already (the step's own words, a card's) is shown
 *   while it is the line being said (Voice.saying), so the caption follows the voice through its queue. A line the voice cannot
 *   say (Voice.silent) is shown for its reading time, as before.
 * - [CaptionMode.BY_READING]: nothing is said (Spoken guidance off with "Always show what Liam says" on, or the cook's own
 *   mute): every such line is shown for its reading time (CookPlay.readMs).
 * - [CaptionMode.NONE]: Spoken guidance off and the switch off; and always on a kid's profile (the kids wall: cooking is for
 *   grown-ups, Subject.forProfile, and no coach text ever shows for a kid).
 * Android-free (CookCaptionsTest).
 */
enum class CaptionMode { NONE, WHILE_SAID, BY_READING }

object CookCaptions {
    /**
     * The mode for a profile: [kid] (its own isKid or bigKid), [spoken] (Spoken guidance on: Voice.enabled), [hushed] (the
     * cook's mute, item 4: on, nothing is said), [always] (Settings, "Always show what Liam says").
     */
    fun mode(kid: Boolean, spoken: Boolean, hushed: Boolean, always: Boolean): CaptionMode = when {
        kid -> CaptionMode.NONE
        spoken && !hushed -> CaptionMode.WHILE_SAID
        always || hushed -> CaptionMode.BY_READING
        else -> CaptionMode.NONE
    }

    /** [line] goes on the card for its reading time now: not on screen, and either nothing is said or the voice cannot say it. */
    fun timed(mode: CaptionMode, onScreen: Boolean, silent: Boolean): Boolean =
        !onScreen && when (mode) { CaptionMode.NONE -> false; CaptionMode.BY_READING -> true; CaptionMode.WHILE_SAID -> silent }

    /** [line] is shown while it is said ([current]): the voice talks, it can say it, and it is not on screen already. */
    fun whileSaid(mode: CaptionMode, onScreen: Boolean, silent: Boolean): Boolean = mode == CaptionMode.WHILE_SAID && !onScreen && !silent

    /** The caption now: the line being said ([saying]) when it is one of the session's own [captioned] lines, else none. */
    fun current(saying: String?, captioned: Collection<String>): String? = saying?.takeIf { it in captioned }

    /** The card's lines: the timed ones (oldest first), then the line being said unless it is one of them. */
    fun lines(timed: List<String>, saying: String?): List<String> = if (saying == null || saying in timed) timed else timed + saying
}
