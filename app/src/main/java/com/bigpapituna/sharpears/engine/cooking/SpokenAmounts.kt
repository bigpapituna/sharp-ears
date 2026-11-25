package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.plural

/*
 * cook-safety: how the voice should say an amount in a "what you need" line. The screen keeps "1 1/2 tablespoons"; the voice
 * said it "1 1 2 tablespoons" because spokenTheory (the music rule that makes "4/4" "4 4") strips every slash. A cooking line's
 * [com.bigpapituna.sharpears.engine.theory.Scene.say] goes through [spokenAmounts] first, so no "digit slash digit" is left for it.
 */

private val WHOLE_WORDS = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")

/** The fraction as it is said after a whole number ("1 1/2" is "one and a half"), or null for one we do not say. */
private fun mixedFraction(num: Int, den: Int): String? = when (num to den) {
    1 to 2 -> "a half"
    1 to 4 -> "a quarter"
    3 to 4 -> "three quarters"
    1 to 3 -> "a third"
    2 to 3 -> "two thirds"
    else -> null
}

/** A bare fraction as it is said before an item: "1/2 teaspoon" is "half a teaspoon", "1/4 onion" is "a quarter of an onion". */
private fun bareFraction(num: Int, den: Int): String? = when (num to den) {
    1 to 2 -> "half"
    1 to 4 -> "a quarter of"
    3 to 4 -> "three quarters of"
    1 to 3 -> "a third of"
    2 to 3 -> "two thirds of"
    else -> null
}

private fun wholeWord(n: Int): String = WHOLE_WORDS.getOrNull(n) ?: n.toString()

private val MIXED = Regex("""(?<![\d/])(\d+) (\d)/(\d)(?![\d/])""")
private val BARE = Regex("""(?<![\d/])(\d)/(\d)(?![\d/])( +)([A-Za-z]?)""")

/** [text] with every amount written as a fraction ("1 1/2", "1/2", "3/4") put into words, so the voice says it as a cook would. */
fun spokenAmounts(text: String): String =
    BARE.replace(MIXED.replace(text) { m ->
        val frac = mixedFraction(m.groupValues[2].toInt(), m.groupValues[3].toInt()) ?: return@replace m.value
        "${wholeWord(m.groupValues[1].toInt())} and $frac"
    }) { m ->
        val frac = bareFraction(m.groupValues[1].toInt(), m.groupValues[2].toInt()) ?: return@replace m.value
        val article = if (m.groupValues[4].lowercase() in listOf("a", "e", "i", "o", "u")) "an" else "a"
        "$frac $article${m.groupValues[3]}${m.groupValues[4]}"
    }

/** A dish's time as the voice says it: minutes up to two hours, then hours ("270 minutes" is "4 and a half hours"). */
fun spokenMinutes(minutes: Int): String {
    if (minutes < 120) return plural(minutes, "minute")
    val hours = minutes / 60
    return when (val rest = minutes % 60) {
        0 -> "$hours hours"
        30 -> "$hours and a half hours"
        else -> "$hours hours and ${plural(rest, "minute")}"
    }
}
