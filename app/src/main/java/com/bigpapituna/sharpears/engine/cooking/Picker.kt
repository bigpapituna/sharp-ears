package com.bigpapituna.sharpears.engine.cooking

import kotlin.random.Random

/*
 * 2.27 "What should I eat?" (Roy, 2026-11-12: "very simple questions ... so they're not lost searching through hundreds of
 * recipes"). Up to four questions, one at a time: the kind of dish, the time, the main thing in it, the mood. Each question shows
 * only the choices that still lead to a dish, and a question whose every choice gives the same dishes is not asked, so the flow
 * never dead-ends. Then up to three picks, reshuffled on "Show me others". Android-free (PickerTest); ui/cooking/Picker.kt draws it.
 */

/** What a question asks; the flow asks them in this order. */
enum class Ask { KIND, TIME, PROTEIN, MOOD }

/** One choice: [key] is what is kept in the answers, [label] its button, [phrase] its words in the summary ("up to 30 minutes"). */
class PickChoice(val key: String, val label: String, val phrase: String, val test: (Recipe) -> Boolean)

/** A question as shown: its words and the choices still alive (the last is always [Picker.ANY]'s). */
data class PickQuestion(val ask: Ask, val title: String, val choices: List<PickChoice>)

/** What a dish is mostly about, from its ingredient lines ([Picker.protein]). */
enum class Protein { CHICKEN, MEAT, FISH, VEGETARIAN, OTHER }

object Picker {
    /** The key of every question's "Anything" / "Surprise me". */
    const val ANY = "any"
    /** How many picks show at once. */
    const val SHOWN = 3

    private val TITLES = mapOf(Ask.KIND to "What are you after?", Ask.TIME to "How much time do you have?",
        Ask.PROTEIN to "What sounds good?", Ask.MOOD to "What mood?")

    private val KIND_LABELS = mapOf("dinner" to "Dinner", "breakfast" to "Breakfast", "side" to "A side", "snack" to "A snack",
        "dessert" to "Dessert", "drink" to "A drink")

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
     * The next question worth asking after [answers], with only its live choices (each leads to at least one dish, and one that
     * gives exactly what "Anything" gives is left out); null when there is none left: show the picks. A question is not asked
     * when no choice but "Anything" is left, nor the main thing for a dessert or a drink. A question not asked is "Anything".
     */
    fun next(dishes: List<Recipe>, answers: Map<Ask, String>): PickQuestion? {
        val now = matches(dishes, answers)
        if (now.size <= 1) return null
        for (ask in Ask.entries) {
            if (ask in answers) continue
            if (ask == Ask.PROTEIN && answers[Ask.KIND] in setOf("dessert", "drink")) continue
            val live = choices(ask).filter { c -> c.key != ANY && now.count(c.test).let { it in 1 until now.size } }
            if (live.isNotEmpty()) return PickQuestion(ask, TITLES.getValue(ask), live + choices(ask).last())
        }
        return null
    }

    /** One plain line of what was asked for: "Dinner, up to 30 minutes, chicken"; "Anything at all" for all "Anything". */
    fun summary(answers: Map<Ask, String>): String = Ask.entries.mapNotNull { ask ->
        answers[ask]?.takeIf { it != ANY }?.let { key -> choices(ask).firstOrNull { it.key == key }?.phrase }
    }.joinToString(", ").ifEmpty { "Anything at all" }.replaceFirstChar(Char::uppercase)

    /**
     * Page [page] of [matches] shuffled by [seed]: [SHOWN] at a time, wrapping round (all of them when there are no more). The same seed
     * gives the same order, so "Show me others" is the next page and every dish comes up before one repeats.
     */
    fun picks(matches: List<Recipe>, seed: Long, page: Int = 0): List<Recipe> {
        if (matches.size <= SHOWN) return matches
        val order = matches.shuffled(Random(seed))
        return (0 until SHOWN).map { order[(page.mod(order.size) * SHOWN + it) % order.size] }
    }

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
