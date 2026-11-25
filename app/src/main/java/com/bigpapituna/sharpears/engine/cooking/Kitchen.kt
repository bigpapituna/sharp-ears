package com.bigpapituna.sharpears.engine.cooking

/*
 * 2.21 kitchen (CLAUDE.md "2.21.0 kitchen"): cooking is three areas, not one road. Tonight is a menu of shelves, Skills the
 * skills as a road (eight, 40 in seven levels since 2.32.0, shelves since cook-shelves, 70 in twelve with cook-basics3), the
 * Cookbook what you have cooked. The rules behind Tonight's cards and the recipe page live here, Android-free (KitchenTest):
 * the shelves, the skills a dish uses, its difficulty, servings and the week's grocery list.
 */

/** Tonight's shelves, in the order they show. Trending is the media host's (Trending.kt); the pantry is "What have you got?". */
enum class Shelf(val title: String, val tag: String? = null) {
    TRENDING("Trending this week"), QUICK("Under 30 minutes"), LIGHT("Under 500 calories"), DATE_NIGHT("Date night", "date-night"),
    COMFORT("Comfort food", "comfort"), IMPRESS("Impress someone", "impress"), PANTRY("What have you got?");
}

/** A skill a dish uses: the skill lesson's recipe id and its chip's words. */
data class SkillChip(val recipeId: String, val label: String)

object Kitchen {
    /** "Under 30 minutes" is the recipe's own total time, never a tag (no dinner on it that takes longer). */
    const val QUICK_MINUTES = 30
    /** 2.23: "Under 500 calories" is a serving's own calories; a dish that doesn't say is never on it. */
    const val LIGHT_CALORIES = 500

    /** The dishes on [shelf] (skills are never on Tonight); Trending and the pantry are filled by their own rules. */
    fun shelf(recipes: List<Recipe>, shelf: Shelf): List<Recipe> = recipes.filter { !it.skill }.filter { r ->
        when (shelf) {
            Shelf.QUICK -> r.minutes <= QUICK_MINUTES
            Shelf.LIGHT -> r.calories in 1..LIGHT_CALORIES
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
        // 2.22.1 (QA K-06): making stock (bones, a carcass, skimming), not pouring in a bought one ("warm vegetable stock").
        SkillChip("stock", "Stock") to listOf("bones", "carcass", "skim the", "skim off"),
        SkillChip("vinaigrette", "Dressing") to listOf("vinaigrette", "dressing", "dress the"),
        // cook-basics: a dish that really does the move. No chip for broth (a dish pours one in, as with stock) or seasoning
        // (every dish tastes and salts, so every card would carry it).
        SkillChip("tomato-sauce", "Tomato sauce") to listOf("add the tomatoes", "tip in the tomatoes", "crush the tomatoes"),
        SkillChip("pasta-water", "Pasta") to listOf("cooking water", "drain the pasta", "boiling water"),
        SkillChip("roux-white-sauce", "White sauce") to listOf("roux", "white sauce", "bechamel", "b\u00e9chamel"),
        SkillChip("caramelised-onions", "Caramelised onions") to listOf("caramelise", "caramelize"),
        SkillChip("roast-vegetables", "Roasting") to listOf("roast for", "roast the", "roast until"),
        SkillChip("mayonnaise", "Mayonnaise") to listOf("mayonnaise", "aioli"),
        // 2.32.0 (cook-basics2): only words a step says when it does the lesson's move. Bundled dinners today: the salmon shows
        // Crisp skin, the chicken and green beans Steaming, the chickpea curry Curry base, it and the turkey cups Garlic and
        // ginger. The rest name moves no bundled dinner makes yet (a library dish may: "stir-fry until", "the marinade").
        // No chip for a lesson a dish only borrows from (gravy, a custard, pesto stirred in) or whose words mislead ("batter",
        // "mash" in a banana bread).
        SkillChip("crisp-skin-fish", "Crisp skin") to listOf("fillets in the pan, skin side down", "skin side down in the pan"),
        SkillChip("blanch-steam", "Steaming") to listOf("blanch", "steam for"),
        SkillChip("curry-base", "Curry base") to listOf("curry powder", "garam masala", "cumin seeds"),
        SkillChip("garlic-ginger-herbs", "Garlic and ginger") to listOf("the ginger"),
        SkillChip("stir-fry", "Stir-fry") to listOf("stir-fry", "stir fry", "wok"),
        SkillChip("brine-marinate", "Marinating") to listOf("marinade", "marinate", "brine"),
        SkillChip("poach", "Poaching") to listOf("poach"),
        SkillChip("braise", "Braising") to listOf("braise"),
        SkillChip("brown-butter", "Brown butter") to listOf("brown butter"),
        SkillChip("beans-lentils", "Beans and lentils") to listOf("the lentils", "dried beans", "soak the beans"),
        // cook-basics3: the same rule; no bundled dinner makes one of these moves. Library dishes today: the salsa shows Fresh
        // salsa; the tzatziki dip, Greek bowls, fish tacos and lamb chops Yogurt sauce; the hummus and cauliflower Tahini; the
        // peanut noodles Peanut sauce; the miso and spicy salmon Glaze; the lemon loaf Creaming; the eton mess Meringue; the
        // brownies and berry clusters Melting chocolate; the meatballs and smash burgers Meatballs and patties; the garlic bread,
        // green beans and roast chicken Flavoured butter. No chip for a stock a dish pours in (vegetable or fish stock, as with
        // broth and Stock: "fish bones" and "beef bones" are making one), for bought pickles on a burger, or "deep fry", which a
        // "deep frying pan" holds.
        SkillChip("veloute", "Veloute") to listOf("veloute", "velout\u00e9"),
        SkillChip("brown-sauce", "Brown sauce") to listOf("espagnole", "demi-glace", "brown sauce"),
        SkillChip("red-wine-reduction", "Red wine reduction") to listOf("reduce the wine", "red wine sauce", "red wine reduction"),
        SkillChip("mushroom-cream-sauce", "Mushroom sauce") to listOf("mushroom sauce", "creamy mushroom"),
        SkillChip("peppercorn-sauce", "Peppercorn sauce") to listOf("peppercorn sauce", "pepper sauce"),
        SkillChip("beurre-blanc", "Beurre blanc") to listOf("beurre blanc"),
        SkillChip("bearnaise", "Bearnaise") to listOf("bearnaise", "b\u00e9arnaise"),
        SkillChip("fish-stock", "Fish stock") to listOf("fish bones", "fish heads", "fish frames"),
        SkillChip("dashi", "Dashi") to listOf("dashi", "kombu", "bonito"),
        SkillChip("brown-beef-stock", "Brown stock") to listOf("beef bones", "roast the bones", "roasted bones"),
        SkillChip("fresh-salsa", "Fresh salsa") to listOf("the salsa", "pico de gallo"),
        SkillChip("chimichurri", "Chimichurri") to listOf("chimichurri"),
        SkillChip("yogurt-sauce", "Yogurt sauce") to listOf("tzatziki", "raita", "wring out the water", "into the yogurt", "stir the yogurt"),
        SkillChip("tahini-sauce", "Tahini") to listOf("tahini"),
        SkillChip("peanut-satay-sauce", "Peanut sauce") to listOf("peanut sauce", "satay", "whisk the peanut butter"),
        SkillChip("teriyaki-glaze", "Glaze") to listOf("teriyaki", "mirin", "glaze"),
        SkillChip("nuoc-cham", "Nuoc cham") to listOf("nuoc cham"),
        SkillChip("toast-grind-spices", "Toasting spices") to listOf("toast the spices", "toast the cumin", "whole spices", "mortar"),
        SkillChip("tadka", "Tadka") to listOf("tadka", "tarka"),
        SkillChip("sushi-rice", "Sushi rice") to listOf("sushi rice", "short-grain rice"),
        SkillChip("quick-pickles", "Quick pickles") to listOf("quick pickle", "quick-pickle", "pickle the", "pickling"),
        SkillChip("flatbread", "Flatbread") to listOf("flatbread dough", "roll out the flatbread"),
        SkillChip("fresh-pasta", "Fresh pasta") to listOf("fresh pasta", "pasta dough", "pasta machine"),
        SkillChip("deep-frying", "Deep frying") to listOf("deep-fry", "deep-fried", "deep-fat"),
        SkillChip("compound-butter", "Flavoured butter") to listOf("compound butter", "garlic butter", "herb butter"),
        SkillChip("creaming-butter-sugar", "Creaming") to listOf("cream the butter", "pale and fluffy", "light and fluffy"),
        SkillChip("meringue", "Meringue") to listOf("meringue", "stiff peaks"),
        SkillChip("melting-chocolate", "Melting chocolate") to listOf("melt the chocolate", "melted chocolate", "ganache"),
        SkillChip("ground-meat-shaping", "Meatballs and patties") to listOf("meatball", "patties", "panade"),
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

    /** cook-lunch: the kinds Plan my week offers, the week's meals: lunches and dinners. */
    val PLAN_KINDS = setOf("lunch", "dinner")

    /**
     * 2.22.1 (QA K-09): what Plan my week offers: the dinners, not a Trending snack, side, dessert or drink. cook-lunch: the
     * lunches too (a week's groceries are for its lunches as much as its dinners), after the dinners, each kind in its order.
     */
    fun plannable(recipes: List<Recipe>): List<Recipe> = recipes.filter { !it.skill && it.category in PLAN_KINDS }.sortedBy { it.category != "dinner" }

    /** cook-lunch: what Tonight's line calls [ids] planned: "dinner" while every one is a dinner, else "meal" (a lunch among them). */
    fun planWord(ids: List<String>, recipes: List<Recipe>): String =
        if (ids.any { id -> recipes.firstOrNull { it.id == id }?.category.let { it != null && it != "dinner" } }) "meal" else "dinner"

    /**
     * 2.22.1 (review R-13): the saved plan as Plan my week opens: each dish it [offered], and each one the Trending feed names
     * but has not read yet ([loading]; null while the feed itself is not in), so opening the sheet early and saving keeps the
     * Trending dinners. A dish that left the feed goes.
     */
    fun planKept(saved: List<String>, offered: Set<String>, loading: Set<String>?): List<String> =
        saved.filter { it in offered || loading == null || it in loading }

    /** A category as a card's label ("Dessert"). */
    fun categoryLabel(category: String): String = category.replaceFirstChar(Char::uppercase)

    /** 2.26: Tonight's shelf per kind of dish, in [Recipes.CATEGORIES] order, only the kinds there are (skills never). */
    fun byCategory(recipes: List<Recipe>): List<Pair<String, List<Recipe>>> = Recipes.CATEGORIES
        .map { c -> c to recipes.filter { !it.skill && it.category == c } }.filter { it.second.isNotEmpty() }

    /** 2.26: a kind's shelf title ("Dinners", "Breakfast", "Desserts"); cook-lunch: "Lunch", as Breakfast is. */
    fun shelfTitle(category: String): String = when (category) {
        "breakfast" -> "Breakfast"
        "lunch" -> "Lunch"
        else -> categoryLabel(category) + "s"
    }
}

/**
 * Servings: the recipe page scales each ingredient line that starts with a number ("400 g tomatoes", "1 1/2 cups rice",
 * "3/4 teaspoon salt"); every other line ("salt", "a handful of basil") stays as written. 2.22.1 (QA K-05, review R-08, R-09): a
 * written amount leads too ("half a cup", "one tin"); a tin's size is not an amount ("400 g tin of tomatoes" for 4 is "2 tins
 * (400 g) of tomatoes"); a second amount after a comma scales with the first ("or one tin", "about 700 g") unless it is per
 * piece or a size ("about 250 g each and 3 cm thick"); the counted word is the noun, not the first word ("2 small red onions").
 */
// ponytail: the steps' own text ("four biscuits") is never scaled; the list is the one place the servings change.
object Servings {
    // cook-audit (walk.md, the salmon: "one and a half cups of water" read "1/2 and a half cups" at 1): a whole and a half or a
    // quarter in words is one amount ("one and a half", "2 and a quarter").
    private const val AMOUNT = """(?:\d+|one|two|three|four) and a (?:half|quarter)|\d+\s+\d+/\d+|\d+/\d+|\d+(?:\.\d+)?|half an?|one|two|three|four"""
    private val LEAD = Regex("""^($AMOUNT)(?=\s|$)""", RegexOption.IGNORE_CASE)
    private val MIXED = Regex("""^(\d+|one|two|three|four) and a (half|quarter)$""", RegexOption.IGNORE_CASE)
    /** A line led by a tin's size: "400 g tin of tomatoes". */
    private val TIN = Regex("""^(\d+(?:\.\d+)?\s*(?:g|ml))\s+(tin|can|jar)\b""")
    /**
     * A second amount in a line's tail: "or one tin", "about 700 g"; cook-audit: "and 280 ml water", "plus 1 teaspoon", "with
     * 2 tablespoons water" too (they stayed for two while the rice halved). Never a size or a share ("about 70 percent cocoa",
     * "about 4 cm long" scaled with the dish).
     */
    private val ALSO = Regex("""\b(?:or|about|and|plus|with)\s+($AMOUNT)(?=[\s,]|$)(?!\s*(?:percent|%|cm|mm|inch|inches|degrees)\b)""", RegexOption.IGNORE_CASE)
    /** A tail that says per piece or a size: its amounts never scale. */
    private val PER_PIECE = Regex("""\b(each|thick)\b""")
    /** cook-audit: a tail's per-piece weight ("about 150 g each"), said of one piece once the line counts one. */
    private val EACH = Regex("""(\d\s*(?:g|ml|kg))\s+each\b""")
    private val WORDS = mapOf("half a" to 0.5, "half an" to 0.5, "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0)
    /** Unit and item words that take an s past one (a scaled line says "2 cups", "3 onions", "2 glasses"). */
    private val COUNTED = setOf("cup", "tablespoon", "teaspoon", "clove", "onion", "lemon", "carrot", "egg", "fillet", "steak", "tin", "can",
        "slice", "lime", "banana", "apple", "pear", "peach", "thigh", "breast", "shallot", "tortilla", "bun", "mug", "glass", "scoop",
        "potato", "tomato", "cucumber", "stalk", "square", "pepper", "jar", "one",
        // cook-audit: every bundled and library recipe's list, scaled to 1, 2, 4 and 6 ("1 ramekins", "2 ripe avocado").
        "chop", "ramekin", "avocado", "aubergine", "courgette", "sausage", "piece", "yolk", "biscuit", "scallop", "sprig")
    /** cook-audit: adjectives a list puts a comma between ("boneless, skinless chicken breasts"): that comma ends no name. */
    private val LISTED = setOf("boneless", "skinless", "bone-in", "skin-on")

    /** [line] for [to] people instead of [from]; unchanged when it has no leading amount, [from] is 0 or nothing changes. */
    fun scale(line: String, from: Int, to: Int): String {
        if (from <= 0 || to == from) return line
        val l = tins(line)
        val m = LEAD.find(l) ?: return line
        val n = number(m.value) ?: return line
        val f = to.toDouble() / from
        val out = amounts(l.substring(m.range.last + 1), n * f, f)
        // cook-audit: "1 salmon fillet, about 150 g each" says "about 150 g".
        return if (number(format(n * f)) == 1.0) EACH.replace(out, "$1") else out
    }

    /** A line led by a tin's size as one tin of that size ("400 g tin of tomatoes" is "1 tin (400 g) of tomatoes"); else [line]. */
    private fun tins(line: String): String = TIN.find(line)?.let { m -> "1 ${m.groupValues[2]} (${m.groupValues[1]})" + line.substring(m.range.last + 1) } ?: line

    /** The leading quantity of [s] as a number ("1 1/2" is 1.5, "half a" 0.5), or null. */
    fun number(s: String): Double? {
        WORDS[s.trim().lowercase()]?.let { return it }
        MIXED.find(s.trim())?.let { m -> return (WORDS[m.groupValues[1].lowercase()] ?: m.groupValues[1].toDouble()) + if (m.groupValues[2].equals("half", true)) 0.5 else 0.25 }
        val parts = s.trim().split(Regex("\\s+"))
        return parts.sumOf { p ->
            if ('/' in p) p.split('/').let { (a, b) -> (a.toDoubleOrNull() ?: return null) / (b.toDoubleOrNull()?.takeIf { it > 0 } ?: return null) }
            else p.toDoubleOrNull() ?: return null
        }
    }

    /** [n] as a cook writes it: whole numbers from 10 up, otherwise to the quarter ("1 1/2", "3/4"), an eighth below; never 0. */
    fun format(n: Double): String {
        if (n >= 10) return Math.round(n).toString()
        if (n < 0.1875) return "1/8"
        val q = (Math.round(n * 4).toInt()).coerceAtLeast(1)
        val whole = q / 4
        val frac = when (q % 4) { 1 -> "1/4"; 2 -> "1/2"; 3 -> "3/4"; else -> null }
        return listOfNotNull(whole.takeIf { it > 0 }?.toString(), frac).joinToString(" ")
    }

    /** [rest] (the line after its amount) led by [n], and the amounts in its tail (after a comma) times [f]. */
    private fun amounts(rest: String, n: Double, f: Double): String {
        // cook-audit: the comma between two [LISTED] adjectives ("boneless, skinless chicken breasts") is not the tail's.
        val comma = Regex(",").findAll(rest).map { it.range.first }
            .firstOrNull { i -> rest.substring(0, i).trimEnd().substringAfterLast(' ').lowercase() !in LISTED } ?: -1
        return if (comma < 0) withNumber(rest, n) else withNumber(rest.substring(0, comma), n) + also(rest.substring(comma), f)
    }

    /** [tail]'s "or <amount>" and "about <amount>" times [f], each with its counted word; as written when it is per piece. */
    private fun also(tail: String, f: Double): String {
        if (f == 1.0 || PER_PIECE.containsMatchIn(tail)) return tail
        val found = ALSO.findAll(tail).toList()
        if (found.isEmpty()) return tail
        val out = StringBuilder()
        var from = 0
        found.forEachIndexed { i, m ->
            val a = m.groups[1]!!.range
            val end = found.getOrNull(i + 1)?.groups?.get(1)?.range?.first ?: tail.length
            out.append(tail, from, a.first).append(withNumber(tail.substring(a.last + 1, end), number(m.groupValues[1])!! * f))
            from = end
        }
        return out.toString()
    }

    private fun single(w: String): String = when {
        w.endsWith("es") && w.dropLast(2) in COUNTED -> w.dropLast(2)
        w.endsWith("s") && w.dropLast(1) in COUNTED -> w.dropLast(1)
        else -> w
    }
    private fun plural(w: String): String = if (w != "one" && w != "avocado" && listOf("s", "sh", "ch", "x", "o").any { w.endsWith(it) }) w + "es" else w + "s"
    /** Weights and volumes: "1 kg potatoes" stays potatoes. */
    private val METRIC = setOf("g", "kg", "ml", "l", "litre", "litres", "oz", "lb", "cm")

    /**
     * [rest] (the line after its number) led by [n], its counted word plural past one: the first of its next five words that
     * is one ("2 cups", "2 small red onions", "1 glass", cook-audit: "2 boneless, skinless chicken breasts", "2 x 400 g tins"),
     * looked for before a comma (not one between [LISTED] adjectives), "of", "or" or "and"; "egg yolks" counts the yolks. In
     * grams and millilitres the amount is whole (cook-audit: "7 1/2 g" read as a fraction of a gram).
     */
    private fun withNumber(rest: String, n: Double): String {
        val whole = Regex("""^\s*([A-Za-z]+)\b""").find(rest)?.groupValues?.get(1)?.lowercase() in setOf("g", "ml")
        val text = if (whole) maxOf(1L, Math.round(n)).toString() else format(n)
        val many = number(text)!! > 1.0
        val tokens = Regex("""\S+""").findAll(rest).toList()
        for ((i, t) in tokens.withIndex()) {
            if (i == 5) break
            val word = Regex("""^[A-Za-z-]+""").find(t.value) ?: continue
            val w = word.value.lowercase()
            if (w == "of" || w == "or" || w == "and" || (i == 0 && w in METRIC)) break
            val one = if (w == "muffins") "muffin" else single(w)
            // "egg yolks", "egg whites": the yolks or whites are counted, the egg is what they are of.
            val next = tokens.getOrNull(i + 1)?.value?.lowercase()?.trimEnd(',')
            if (one == "egg" && next != null && next.removeSuffix("s") in setOf("yolk", "white")) {
                val nt = tokens[i + 1]
                val nw = Regex("""^[A-Za-z-]+""").find(nt.value)!!
                val at = nt.range.first + nw.range.first
                return text + rest.replaceRange(at, at + nw.value.length, nw.value.lowercase().removeSuffix("s").let { if (many) it + "s" else it })
            }
            // "2 English muffins" counts the muffins, "6 paper muffin cases" the cases (not counted: as written).
            if (one in COUNTED || (one == "muffin" && (i == tokens.lastIndex || t.value.endsWith(',')))) {
                val at = t.range.first + word.range.first
                return text + rest.replaceRange(at, at + word.value.length, if (many) plural(one) else one)
            }
            if (t.value.endsWith(',') && w !in LISTED) break
        }
        return text + rest
    }


    /**
     * One shopping list for several dishes: lines that name the same thing are merged, their leading numbers added ("1 onion"
     * and "2 onions" are "3 onions", "salt" twice is "salt" once, two "400 g tin of tomatoes" are "2 tins (400 g) of tomatoes");
     * every other line stays as written, in the order first seen.
     */
    fun groceries(lists: List<List<String>>): List<String> {
        data class Line(val sum: Double?, val first: Double?, val rest: String)
        val merged = LinkedHashMap<String, Line>()     // what the line names -> the sum, the first amount, the rest as first written
        for (line in lists.flatten().map { it.trim() }.filter { it.isNotEmpty() }.map(::tins)) {
            val m = LEAD.find(line)
            val n = m?.let { number(it.value) }
            val rest = if (n == null) line else line.substring(m.range.last + 1)
            val key = (if (n == null) "" else "#") + rest.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ") { single(it) }
            val had = merged[key]
            merged[key] = if (had == null) Line(n, n, rest) else had.copy(sum = had.sum?.let { it + (n ?: 0.0) })
        }
        return merged.values.map { (sum, first, rest) -> if (sum == null || first == null) rest else amounts(rest, sum, sum / first) }
    }
}
