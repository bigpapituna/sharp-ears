package com.bigpapituna.sharpears.engine.cooking

/*
 * cook-two (Roy: a date-night mode where the coach cooks with a couple and hands the work back and forth): "Cooking together"
 * on the recipe page (KitchenStore.together, per profile, off by default). There is no second profile: the second cook is
 * "your date", on screen and in speech, never a word that gives them a gender. Android-free; the session wires it
 * (ui/cooking/CookSession.kt), the words are play.json's "two" (CookPlay.parse, TwoContent; docs/cook-two-content.md).
 *
 * ponytail: the steps alternate, one cook a step. True side-by-side jobs (one chops while the other heats the pan) need each
 * recipe written for two (which jobs run at once, who holds the knife), so they are not built; a recipe field if Roy wants them.
 */

/** Whose step it is. */
enum class Cook(val label: String) { YOU("Your turn"), DATE("Your date's turn") }

object CookTwo {
    /** The bags the session draws from (Praise.bags, per profile), one per kind; the wait moments rotate apart from the solo ones. */
    const val TO_YOU_BAG = "cook.two.you"
    const val TO_DATE_BAG = "cook.two.date"
    const val WAIT_BAG = "cook.wait.two"
    const val START_BAG = "cook.two.start"
    const val FINISH_BAG = "cook.two.finish"

    /** The checklist's two halves' headings. */
    const val YOU = "You"
    const val DATE = "Your date"

    /** Step [step]'s cook: alternating from you on the first step, each step in [swapped] given to the other. */
    fun whose(step: Int, swapped: Collection<Int>): Cook = if ((step % 2 == 1) != (step in swapped)) Cook.DATE else Cook.YOU

    /** [swapped] with [step] given to the other cook (swapped back if it was); the other steps keep their cook. */
    fun swap(swapped: List<Int>, step: Int): List<Int> = if (step in swapped) swapped - step else swapped + step

    /**
     * The cook step [at] is handed to as it opens: its cook when that is not the step before's, so a line is said only when
     * the turn changes; none on the first step (the start line greets the pair), at [CookTalk.QUIET], or on a step already
     * handed over ([handed]).
     */
    fun handoffAt(at: Int, swapped: Collection<Int>, handed: Collection<Int>, talk: CookTalk): Cook? {
        if (talk == CookTalk.QUIET || at <= 0 || at in handed) return null
        return whose(at, swapped).takeIf { it != whose(at - 1, swapped) }
    }

    /** The cook step [at] goes to on a swap ([swapped] after it): the turn changed, so a handoff, unless [handed] or QUIET. */
    fun handoffOnSwap(at: Int, swapped: Collection<Int>, handed: Collection<Int>, talk: CookTalk): Cook? =
        if (talk == CookTalk.QUIET || at in handed) null else whose(at, swapped)

    /** The handoff line's bag and lines for [to]. */
    fun handoffBag(to: Cook): String = if (to == Cook.YOU) TO_YOU_BAG else TO_DATE_BAG
    fun handoffLines(to: Cook, play: PlayContent): List<String> = if (to == Cook.YOU) play.two.toYou else play.two.toDate

    /** The wait moments drawn: the pair's while cooking together (the solo ones never), else the solo ones; and their bag. */
    fun waits(play: PlayContent, together: Boolean): List<WaitMoment> = if (together) play.two.waits else play.waits
    fun waitBag(together: Boolean): String = if (together) WAIT_BAG else "cook.wait"

    /** What you need, in two halves: [YOU]'s the first, third... items, [DATE]'s the second, fourth... (the checklist's places). */
    fun halves(count: Int): Pair<List<Int>, List<Int>> = (0 until count).partition { it % 2 == 0 }
}
