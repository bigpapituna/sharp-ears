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
     * that were; inside that, shuffled by [seed] (one a day, so it changes tomorrow; [shown] holds the card still within the day).
     */
    fun order(fits: List<Recipe>, hour: Int, recent: Set<String>, seed: Long): List<Recipe> {
        val kind = Picker.suggestedKind(hour)
        fun tier(r: Recipe): Int = (when { r.category == kind -> 0; r.category in MEALS -> 1; else -> 2 }) * 2 + if (r.id in recent) 1 else 0
        return fits.filter { !it.skill }.distinctBy { it.id }.shuffled(Random(seed)).sortedBy(::tier)
    }

    /**
     * walk-238 (the pick swapped by itself as a feed loaded): the card shows [held], today's pick once shown, for as long as it
     * is in [order]; else the first. [order] is computed again whenever the dishes change (the library and Trending arrive
     * after the first frame, a cook is logged, the hour's kind turns), and the day's shuffle of a longer list starts somewhere
     * else, so the card must not follow its first. Null when nothing fits.
     */
    fun shown(order: List<Recipe>, held: String?): Recipe? = order.firstOrNull { it.id == held } ?: order.firstOrNull()

    /** "Something else": the dish after [current] in [order], round again after the last (the first when [current] is not in it). */
    fun next(order: List<Recipe>, current: Recipe?): Recipe? {
        if (order.isEmpty()) return null
        val i = order.indexOfFirst { it.id == current?.id }
        return order[(i + 1) % order.size]
    }

    /** What KitchenStore keeps for the day's pick: "<epoch day>:<recipe id>". */
    fun hold(epochDay: Long, id: String): String = "$epochDay:$id"

    /** The pick kept in [kept] when it was kept on [epochDay], else null (a new day picks again). */
    fun heldOn(kept: String?, epochDay: Long): String? {
        val parts = kept?.split(':', limit = 2)?.takeIf { it.size == 2 } ?: return null
        return parts[1].takeIf { parts[0].toLongOrNull() == epochDay && it.isNotEmpty() }
    }

    /** Today's seed: the day, so the pick is the same all day and a new one tomorrow. */
    fun seed(epochDay: Long, profileId: String): Long = epochDay * 31 + profileId.hashCode()

    /** The line under the pick: how long it takes, and whether it is new to this cook ([cooked]: every recipe id cooked). */
    fun why(r: Recipe, cooked: Set<String>): String =
        Kitchen.time(r) + if (r.id in cooked) ", one you have made before" else ", and new to you"
}
