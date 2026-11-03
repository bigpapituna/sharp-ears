package com.bigpapituna.sharpears.engine.cooking

/*
 * 2.21 kitchen (CLAUDE.md "2.21.0 kitchen"): cooking is three areas, not one road. Tonight is a menu of shelves, Skills the
 * eight skills as a short road, the Cookbook what you have cooked. The rules behind Tonight's cards and the recipe page live
 * here, Android-free (KitchenTest): the shelves, the skills a dish uses, its difficulty, servings and the week's grocery list.
 */

/** Tonight's shelves, in the order they show. Trending is the media host's (Trending.kt); the pantry is "What have you got?". */
enum class Shelf(val title: String, val tag: String? = null) {
    TRENDING("Trending this week"), QUICK("Under 30 minutes"), DATE_NIGHT("Date night", "date-night"),
    COMFORT("Comfort food", "comfort"), IMPRESS("Impress someone", "impress"), PANTRY("What have you got?");
}

/** A skill a dish uses: the skill lesson's recipe id and its chip's words. */
data class SkillChip(val recipeId: String, val label: String)

object Kitchen {
    /** "Under 30 minutes" is the recipe's own total time, never a tag (no dinner on it that takes longer). */
    const val QUICK_MINUTES = 30

    /** The dishes on [shelf] (skills are never on Tonight); Trending and the pantry are filled by their own rules. */
    fun shelf(recipes: List<Recipe>, shelf: Shelf): List<Recipe> = recipes.filter { !it.skill }.filter { r ->
        when (shelf) {
            Shelf.QUICK -> r.minutes <= QUICK_MINUTES
            Shelf.TRENDING, Shelf.PANTRY -> true
            else -> shelf.tag in r.shelves
        }
    }

    /**
     * The skills and the words in a step that mean a dish uses them, the telling ones first: on a tie a dish is about its
     * searing before its chopping (knife work and pan heat are in nearly everything, so they come last).
     */
    private val SKILLS: List<Pair<SkillChip, List<String>>> = listOf(
        SkillChip("searing", "Searing") to listOf("sear", "skin side down", "without moving", "leave them alone"),
        SkillChip("pan-sauce", "Pan sauce") to listOf("browned bits", "deglaze", "pan sauce"),
        SkillChip("eggs-three-ways", "Eggs") to listOf("egg"),
        SkillChip("rice", "Rice") to listOf("rice"),
        SkillChip("stock", "Stock") to listOf("stock"),
        SkillChip("vinaigrette", "Dressing") to listOf("vinaigrette", "dressing", "dress the"),
        SkillChip("knife-cuts", "Knife work") to listOf("dice", "mince", "chop", "slice", "julienne", "halve"),
        SkillChip("pan-heat", "Pan heat") to listOf("shimmer", "heat the oil", "heat the olive oil", "heavy pan"),
    )

    /**
     * The skills [r] uses, the most used first, at most three: a skill counts when a step's words name its move. A skill
     * itself has none (it is the lesson).
     */
    // ponytail: keywords over the step text, not a tagged list per step; good enough for chips, change if a dish gets one wrong.
    fun skillsOf(r: Recipe): List<SkillChip> {
        if (r.skill) return emptyList()
        val texts = r.steps.map { " " + it.text.lowercase() }
        return SKILLS.map { (chip, words) -> chip to texts.count { t -> words.any { it in t } } }.filter { it.second > 0 }
            .sortedByDescending { it.second }.take(3).map { it.first }
    }

    /** "Easy", "Medium" or "Involved", from its steps, its timers and the skills it asks for. */
    fun difficulty(r: Recipe): String {
        val score = r.steps.size + r.steps.count { it.timer } + 2 * skillsOf(r).size
        return when { score <= 15 -> "Easy"; score <= 24 -> "Medium"; else -> "Involved" }
    }

    /** A timed step this long or longer (a freeze, a long simmer) is waiting, not cooking: the card shows it apart. */
    const val WAIT_SECONDS = 30 * 60

    /**
     * The time as a card says it: "35 min", or the hands-on time and the wait when a step waits half an hour or more ("10 min +
     * 2 h wait" for clusters that freeze for two hours). "Under 30 minutes" still goes by the whole of it.
     */
    fun time(r: Recipe): String {
        val wait = r.steps.filter { it.timer && it.seconds >= WAIT_SECONDS }.sumOf { it.seconds } / 60
        fun t(m: Int) = if (m >= 60 && m % 60 == 0) "${m / 60} h" else if (m > 90) "${m / 60} h ${m % 60} min" else "$m min"
        return if (wait == 0 || wait >= r.minutes) t(r.minutes) else "${t(r.minutes - wait)} + ${t(wait)} wait"
    }

    /** A category as a card's label ("Dessert"). */
    fun categoryLabel(category: String): String = category.replaceFirstChar(Char::uppercase)
}

/**
 * Servings: the recipe page scales each ingredient line that starts with a number ("400 g tomatoes", "1 1/2 cups rice",
 * "3/4 teaspoon salt"); every other line ("salt", "a handful of basil") stays as written. Only the leading number changes,
 * so "2 beef steaks, about 250 g each" stays about 250 g each.
 */
object Servings {
    private val LEAD = Regex("""^(\d+\s+\d+/\d+|\d+/\d+|\d+(?:\.\d+)?)(?=\s|$)""")
    /** Unit and item words that take an s past one (a scaled line says "2 cups", "3 onions"). */
    private val COUNTED = setOf("cup", "tablespoon", "teaspoon", "clove", "onion", "lemon", "carrot", "egg", "fillet", "steak", "tin", "can",
        "slice", "lime", "banana", "apple", "pear", "peach", "thigh", "breast", "shallot", "tortilla", "bun", "mug", "glass", "scoop")

    /** [line] for [to] people instead of [from]; unchanged when it has no leading number, [from] is 0 or nothing changes. */
    fun scale(line: String, from: Int, to: Int): String {
        if (from <= 0 || to == from) return line
        val m = LEAD.find(line) ?: return line
        val n = number(m.value) ?: return line
        return withNumber(line.substring(m.range.last + 1), n * to / from)
    }

    /** The leading quantity of [s] as a number ("1 1/2" is 1.5), or null. */
    fun number(s: String): Double? {
        val parts = s.trim().split(Regex("\\s+"))
        return parts.sumOf { p ->
            if ('/' in p) p.split('/').let { (a, b) -> (a.toDoubleOrNull() ?: return null) / (b.toDoubleOrNull()?.takeIf { it > 0 } ?: return null) }
            else p.toDoubleOrNull() ?: return null
        }
    }

    /** [n] as a cook writes it: whole numbers from 10 up, otherwise to the quarter ("1 1/2", "3/4"); never 0. */
    fun format(n: Double): String {
        if (n >= 10) return Math.round(n).toString()
        val q = (Math.round(n * 4).toInt()).coerceAtLeast(1)
        val whole = q / 4
        val frac = when (q % 4) { 1 -> "1/4"; 2 -> "1/2"; 3 -> "3/4"; else -> null }
        return listOfNotNull(whole.takeIf { it > 0 }?.toString(), frac).joinToString(" ")
    }

    /** [rest] (the line after its number) led by [n], its first word plural past one when it is a counted word ("2 cups"). */
    private fun withNumber(rest: String, n: Double): String {
        val text = format(n)
        val w = Regex("""^\s+([a-z]+)""").find(rest) ?: return text + rest
        val v = w.groupValues[1]
        val single = if (v.endsWith("s") && v.dropLast(1) in COUNTED) v.dropLast(1) else v
        if (single !in COUNTED) return text + rest
        return text + rest.replaceRange(w.groups[1]!!.range, if (number(text)!! > 1.0) single + "s" else single)
    }

    /**
     * One shopping list for several dishes: lines that name the same thing are merged, their leading numbers added ("1 onion"
     * and "2 onions" are "3 onions", "salt" twice is "salt" once); every other line stays as written, in the order first seen.
     */
    fun groceries(lists: List<List<String>>): List<String> {
        val merged = LinkedHashMap<String, Pair<Double?, String>>()     // what the line names -> (sum, the rest as first written)
        for (line in lists.flatten().map { it.trim() }.filter { it.isNotEmpty() }) {
            val m = LEAD.find(line)
            val n = m?.let { number(it.value) }
            val rest = if (n == null) line else line.substring(m.range.last + 1)
            val key = (if (n == null) "" else "#") + rest.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
                .joinToString(" ") { w -> if (w.endsWith("s") && w.dropLast(1) in COUNTED) w.dropLast(1) else w }
            val had = merged[key]
            merged[key] = if (had == null) n to rest else (had.first?.let { it + (n ?: 0.0) }) to had.second
        }
        return merged.values.map { (n, rest) -> if (n == null) rest else withNumber(rest, n) }
    }
}
