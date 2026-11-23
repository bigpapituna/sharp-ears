package com.bigpapituna.sharpears.engine.cooking

import kotlin.random.Random

/*
 * 2.27 "What should I eat?" (Roy, 2026-11-12: "very simple questions ... so they're not lost searching through hundreds of
 * recipes"). Up to four questions, one at a time: the kind of dish, the time, the main thing in it, the mood. cook-pick (Roy,
 * 2026-11-20): each question lists every choice in its usual order; one that would leave no dish shows greyed out and cannot be
 * tapped, and a question is skipped only when every choice but "Anything" would leave none, so the flow never dead-ends. Then every dish that fits (cook-pick: no cap of three and no "Show me others"). Android-free (PickerTest);
 * ui/cooking/WhatToEat.kt draws it.
 */

/** What a question asks; the flow asks them in this order. */
enum class Ask { KIND, TIME, PROTEIN, MOOD }

/** One choice: [key] is what is kept in the answers, [label] its button, [phrase] its words in the summary ("up to 30 minutes"). */
class PickChoice(val key: String, val label: String, val phrase: String, val test: (Recipe) -> Boolean)

/**
 * A question as shown: its words and every choice in order (the last is always [Picker.ANY]'s); [empty] the keys of those that
 * would leave no dish (shown greyed out, not tappable). "Anything" is never empty.
 */
data class PickQuestion(val ask: Ask, val title: String, val choices: List<PickChoice>, val empty: Set<String> = emptySet()) {
    /** Whether [c] can be tapped: it leads to at least one dish. */
    fun open(c: PickChoice): Boolean = c.key !in empty
}

/** What a dish is mostly about, from its ingredient lines ([Picker.protein]). */
enum class Protein { CHICKEN, MEAT, FISH, VEGETARIAN, OTHER }

object Picker {
    /** The key of every question's "Anything" / "Surprise me". */
    const val ANY = "any"

    private val TITLES = mapOf(Ask.KIND to "What are you after?", Ask.TIME to "How much time do you have?",
        Ask.PROTEIN to "What sounds good?", Ask.MOOD to "What mood?")

    private val KIND_LABELS = mapOf("breakfast" to "Breakfast", "lunch" to "Lunch", "dinner" to "Dinner", "side" to "A side",
        "snack" to "A snack", "dessert" to "Dessert", "drink" to "A drink")

    /** Every choice of [ask], "Anything" last; the kinds are those of [Recipes.CATEGORIES]. */
    private fun choices(ask: Ask): List<PickChoice> = when (ask) {
        Ask.KIND -> Recipes.CATEGORIES.map { c -> KIND_LABELS.getValue(c).let { l -> PickChoice(c, l, l) { it.category == c } } } +
            PickChoice(ANY, "Surprise me", "") { true }
        Ask.TIME -> listOf(
            PickChoice("15", "About 15 minutes", "about 15 minutes") { it.minutes <= QUICK_MINUTES },
            PickChoice("30", "Up to 30 minutes", "up to 30 minutes") { it.minutes <= Kitchen.QUICK_MINUTES },
            PickChoice("60", "Up to an hour", "up to an hour") { it.minutes <= 60 },
            PickChoice(ANY, "No rush", "") { true })
        Ask.PROTEIN -> listOf(
            PickChoice("chicken", "Chicken", "chicken") { protein(it.ingredients) == Protein.CHICKEN },
            PickChoice("meat", "Beef, pork or lamb", "beef, pork or lamb") { protein(it.ingredients) == Protein.MEAT },
            PickChoice("fish", "Fish or seafood", "fish or seafood") { protein(it.ingredients) == Protein.FISH },
            PickChoice("veg", "Vegetarian", "vegetarian") { protein(it.ingredients) == Protein.VEGETARIAN },
            PickChoice(ANY, "Anything", "") { true })
        Ask.MOOD -> listOf(
            PickChoice("light", "Something light", "something light") { it.calories in 1..Kitchen.LIGHT_CALORIES },
            PickChoice("comfort", "Comfort food", "comfort food") { "comfort" in it.shelves },
            PickChoice("date-night", "Date night", "date night") { "date-night" in it.shelves },
            PickChoice("impress", "Impress someone", "to impress") { "impress" in it.shelves },
            PickChoice(ANY, "Anything", "") { true })
    }

    /** "About 15 minutes" takes a dish of up to this many (a 20-minute fried rice is quick enough). */
    const val QUICK_MINUTES = 20

    /** The dishes [answers] leave of [dishes] (skills never), in their order. */
    fun matches(dishes: List<Recipe>, answers: Map<Ask, String>): List<Recipe> = dishes.filter { r ->
        !r.skill && answers.all { (ask, key) -> key == ANY || choices(ask).firstOrNull { it.key == key }?.test?.invoke(r) ?: true }
    }

    /**
     * The next question after [answers], with every one of its choices; those that would leave no dish are in [PickQuestion.empty].
     * Null when there is none left: show the picks. cook-pick (Roy, 2026-11-20): every question is asked, even one that would not
     * narrow anything (2.27 skipped those and hid choices that gave what "Anything" gives); it is skipped only when every
     * choice but "Anything" would leave no dish (nothing to choose), and the main thing is never asked for a dessert or a
     * drink (a lunch is asked it, as a dinner is). One dish left (or none) goes straight to the picks. A question not asked is "Anything".
     */
    fun next(dishes: List<Recipe>, answers: Map<Ask, String>): PickQuestion? {
        val now = matches(dishes, answers)
        if (now.size <= 1) return null      // one dish left: straight to it (more questions would be one tap each)
        for (ask in Ask.entries) {
            if (ask in answers) continue
            if (ask == Ask.PROTEIN && answers[Ask.KIND] in setOf("dessert", "drink")) continue
            val all = choices(ask)
            val empty = all.filter { c -> c.key != ANY && now.none(c.test) }.mapTo(mutableSetOf()) { it.key }
            if (all.any { it.key != ANY && it.key !in empty }) return PickQuestion(ask, TITLES.getValue(ask), all, empty)
        }
        return null
    }

    /** One plain line of what was asked for: "Dinner, up to 30 minutes, chicken"; "Anything at all" for all "Anything". */
    fun summary(answers: Map<Ask, String>): String = Ask.entries.mapNotNull { ask ->
        answers[ask]?.takeIf { it != ANY }?.let { key -> choices(ask).firstOrNull { it.key == key }?.phrase }
    }.joinToString(", ").ifEmpty { "Anything at all" }.replaceFirstChar(Char::uppercase)

    /**
     * Every one of [matches], in the order the result shows them: shuffled by [seed] (one seed per opening, so a new look each
     * time and a list that holds still while it is open). cook-pick (Roy, 2026-11-20: "All available options should be shown"):
     * no cap of three and no "Show me others" paging; the first three are the three 2.27 showed first.
     */
    fun picks(matches: List<Recipe>, seed: Long): List<Recipe> = matches.shuffled(Random(seed))

    // ---- cook-motion: the flow's prefill and the results' shape ----------------------------------------------------------------

    /** cook-motion: the button words of [key] for [ask] ("Dinner", "Up to 30 minutes", "Surprise me"), for the answers' trail. */
    fun label(ask: Ask, key: String): String = choices(ask).firstOrNull { it.key == key }?.label ?: key

    /** [label], with the main thing's and the mood's "Anything" told apart ("Any main thing", "Any mood") on the trail. */
    fun trailLabel(ask: Ask, key: String): String = when {
        key != ANY -> label(ask, key)
        ask == Ask.PROTEIN -> "Any main thing"
        ask == Ask.MOOD -> "Any mood"
        else -> label(ask, key)
    }

    /** The kind the time of day suggests: breakfast before 11:00, lunch from 11:00 to 15:59 (cook-lunch), dinner from 16:00. */
    fun suggestedKind(hour: Int): String = when { hour < 11 -> "breakfast"; hour < 16 -> "lunch"; else -> "dinner" }

    /**
     * [q]'s choices in the order shown at [hour]: for the kind, the suggested one (when it leads to a dish) first, the rest in
     * their usual order, "Surprise me" last; any other question as it is. The suggested key, when it moved, is the second value.
     */
    fun ordered(q: PickQuestion, hour: Int): Pair<List<PickChoice>, String?> {
        val k = suggestedKind(hour).takeIf { q.ask == Ask.KIND && q.choices.any { c -> c.key == it && q.open(c) } } ?: return q.choices to null
        return (q.choices.filter { it.key == k } + q.choices.filter { it.key != k }) to k
    }

    /** [answers] kept as one string ("KIND=dinner;TIME=30"), for "Same as last time". */
    fun encode(answers: List<Pair<Ask, String>>): String = answers.joinToString(";") { (a, k) -> "${a.name}=$k" }

    /** [s] read back; an unknown question or a broken pair is left out, and so is everything after it (the order matters). */
    fun decode(s: String?): List<Pair<Ask, String>> {
        val out = mutableListOf<Pair<Ask, String>>()
        for (part in s.orEmpty().split(';').filter { it.isNotBlank() }) {
            val (a, k) = part.split('=', limit = 2).takeIf { it.size == 2 && it[1].isNotBlank() } ?: break
            out += (Ask.entries.firstOrNull { it.name == a } ?: break) to k
        }
        return out
    }

    /**
     * The longest start of [last] that still leads somewhere in [dishes] (each answer a question would ask now, in turn, and
     * leaving a dish), for "Same as last time": a dish gone from the shelves, or a choice greyed out now, stops the replay there.
     */
    fun replay(dishes: List<Recipe>, last: List<Pair<Ask, String>>): List<Pair<Ask, String>> {
        val out = mutableListOf<Pair<Ask, String>>()
        for ((ask, key) in last) {
            val q = next(dishes, out.toMap()) ?: break
            if (q.ask != ask || q.choices.none { it.key == key && q.open(it) }) break
            out += ask to key
        }
        return out
    }

    /** The results' time bands, quickest first. */
    enum class Band(val title: String, val upTo: Int) { QUICK("Ready in 20 min", QUICK_MINUTES), MID("Up to 40 min", 40), LONG("Longer", Int.MAX_VALUE) }

    fun band(r: Recipe): Band = Band.entries.first { r.minutes <= it.upTo }

    /** How the results are ordered: as picked (the seed's), quickest first, lightest first (dishes with no calories last). */
    enum class Sort(val label: String) { PICKS("Our picks"), QUICKEST("Quickest"), LIGHTEST("Lightest") }

    /** Lightest is offered only when at least half of [picks] say their calories. */
    fun sorts(picks: List<Recipe>): List<Sort> =
        if (picks.count { it.calories > 0 } * 2 >= picks.size && picks.any { it.calories > 0 }) Sort.entries else listOf(Sort.PICKS, Sort.QUICKEST)

    fun sorted(picks: List<Recipe>, by: Sort): List<Recipe> = when (by) {
        Sort.PICKS -> picks
        Sort.QUICKEST -> picks.sortedBy { it.minutes }
        Sort.LIGHTEST -> picks.sortedBy { if (it.calories > 0) it.calories else Int.MAX_VALUE }
    }

    /**
     * The one to lead with ("Best match"): a dish this profile rated 4 or 5 ([ratings], by recipe id) and has not cooked in the
     * last week ([recent]); else one it has not cooked lately; else the first pick. Null for no picks.
     */
    fun best(picks: List<Recipe>, ratings: Map<String, Int>, recent: Set<String>): Recipe? =
        picks.firstOrNull { (ratings[it.id] ?: 0) >= 4 && it.id !in recent } ?: picks.firstOrNull { it.id !in recent } ?: picks.firstOrNull()

    // ponytail: words in the ingredient lines, not a tagged protein per recipe. Misses a meat the list names by a cut alone
    // ("2 chops") and calls a dish vegetarian when its stock cube or cheese is not (Parmesan's rennet, a "chicken" stock powder
    // named only as "stock"). Upgrade: a "protein" field in the recipe JSON, filled by the content agent.
    private val POULTRY = Regex("""\b(chicken|turkey|duck)\b""")
    private val MEAT = Regex("""\b(beef|steaks?|pork|sausages?|pancetta|bacon|ham|lamb|chorizo|prosciutto|salami|veal|venison)\b""")
    private val FISH = Regex("""\b(fish|salmon|cod|haddock|trout|tuna|shrimps?|prawns?|mussels?|anchov(y|ies)|crab|scallops?|clams?|squid|sardines?|mackerel)\b""")
    /** Lines that flavour a dish without being what it is about: they still make it not vegetarian. */
    private val FLAVOUR = Regex("""\b(stock|broth|fish sauce|worcestershire|bouillon)\b""")

    /**
     * What [ingredients] are mostly about: the first line naming poultry, meat or fish (a recipe lists its main thing first),
     * leaving out stock and sauces; vegetarian when no line names any; [Protein.OTHER] when only a stock or sauce does
     * ("chicken stock" in a mushroom risotto).
     */
    fun protein(ingredients: List<String>): Protein {
        var flavoured = false
        for (raw in ingredients) {
            val line = raw.lowercase()
            val p = when {
                POULTRY.containsMatchIn(line) -> Protein.CHICKEN
                FISH.containsMatchIn(line) -> Protein.FISH       // before meat: "salmon steaks" are fish
                MEAT.containsMatchIn(line) -> Protein.MEAT
                else -> null
            }
            if (p == null && "worcestershire" !in line) continue
            if (FLAVOUR.containsMatchIn(line)) { flavoured = true; continue }
            if (p != null) return p
        }
        return if (flavoured) Protein.OTHER else Protein.VEGETARIAN
    }
}
