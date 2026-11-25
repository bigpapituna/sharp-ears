package com.bigpapituna.sharpears.engine.cooking

import kotlin.random.Random

/*
 * cook-find (REPORT.md section 10 item 2, features.md 1): Tonight in one tap. One dish chosen from what fits Tonight's filters,
 * with "Something else" for the next. Android-free (TonightPickTest); ui/cooking/Tonight.kt draws the card.
 */

object TonightPick {
    /** The kinds that make a meal: after the hour's own kind, a pick falls back to these before a side, a snack or a drink. */
    private val MEALS = setOf("breakfast", "lunch", "dinner")

    /**
     * The order the picks come in for [fits] (skills never): the kind the hour suggests first (Picker.suggestedKind: breakfast,
     * lunch or dinner), then the other meals, then the rest; within each, dishes not cooked lately ([recent]) before those
     * that were; inside that, shuffled by [seed] (one a day, so the card holds still through the evening and changes tomorrow).
     */
    fun order(fits: List<Recipe>, hour: Int, recent: Set<String>, seed: Long): List<Recipe> {
        val kind = Picker.suggestedKind(hour)
        fun tier(r: Recipe): Int = (when { r.category == kind -> 0; r.category in MEALS -> 1; else -> 2 }) * 2 + if (r.id in recent) 1 else 0
        return fits.filter { !it.skill }.distinctBy { it.id }.shuffled(Random(seed)).sortedBy(::tier)
    }

    /** The [roll]th pick of [order] ("Something else" adds one), round again after the last; null when nothing fits. */
    fun pick(order: List<Recipe>, roll: Int): Recipe? = if (order.isEmpty()) null else order[Math.floorMod(roll, order.size)]

    /** Today's seed: the day, so the pick is the same all day and a new one tomorrow. */
    fun seed(epochDay: Long, profileId: String): Long = epochDay * 31 + profileId.hashCode()

    /** The line under the pick: how long it takes, and whether it is new to this cook ([cooked]: every recipe id cooked). */
    fun why(r: Recipe, cooked: Set<String>): String =
        Kitchen.time(r) + if (r.id in cooked) ", one you have made before" else ", and new to you"
}
