package com.bigpapituna.sharpears.engine.cooking

/*
 * cook-find (REPORT.md section 3, features.md 13): Tonight's filters, a diet, allergens to leave out and the total time. A
 * safety feature first: a dish is kept by an allergen filter only when its file says what it contains ("allergens", the
 * library's "Contains" list) and nothing in it, or in its ingredient words, names that allergen. A built-in dish carries no
 * such list, so its allergens are unknown and an allergen filter leaves it out, never in. Android-free (DishFiltersTest).
 */

/** A diet, judged from the ingredient words and, for vegan, the allergen label. */
enum class Diet(val label: String) { VEGETARIAN("Vegetarian"), VEGAN("Vegan") }

/**
 * An allergen a cook can leave out: its chip's words, the label words that mean it (the library's "Contains" list, "may
 * contain" too), and ingredient words that mean it whatever the label says (a belt to the label's braces).
 */
enum class Allergen(val label: String, val labels: List<String>, val words: Regex, val except: Regex? = null) {
    MILK("Milk", listOf("milk", "dairy", "lactose"),
        Regex("""\b(milk|butter|buttermilk|cheese|cheddar|parmesan|mozzarella|feta|ricotta|mascarpone|paneer|halloumi|cream|creme|fraiche|yogh?urt|ghee|whey|custard)\b"""),
        Regex("""\b(coconut|oat|almond|soy|soya|rice|plant|nut|peanut|cocoa|shea|vegan|dairy-free)\s+(milk|butter|cream|yogh?urt|cheese)\b|\bcream of tartar\b|\bbutter beans?\b""")),
    EGG("Egg", listOf("egg", "eggs"), Regex("""\b(eggs?|yolks?|mayonnaise|mayo|meringue|aioli)\b"""), Regex("""\beggplant\b|\begg-free\b|\bvegan mayo""")),
    GLUTEN("Gluten", listOf("gluten", "wheat", "barley", "rye", "spelt", "oats"),
        Regex("""\b(flour|bread|breadcrumbs|pasta|spaghetti|noodles|couscous|bulgur|semolina|barley|rye|spelt|wheat|tortillas?|pitta|pita|naan|buns?|biscuits?|crackers?|cake|pastry|panko|soy sauce|beer|baguette|croutons?|orzo|penne|linguine|fettuccine|lasagne|macaroni|gnocchi)\b"""),
        Regex("""\b(gluten-free|rice|corn|gram|chickpea|almond|coconut|buckwheat|tapioca|potato)\s+(flour|noodles|pasta|tortillas?|bread)\b|\bcornflour\b|\brice paper\b|\btamari\b""")),
    PEANUTS("Peanuts", listOf("peanut", "peanuts"), Regex("""\b(peanuts?|groundnuts?|satay)\b""")),
    TREE_NUTS("Tree nuts", listOf("tree nuts", "nuts", "almonds", "walnuts", "cashews", "hazelnuts", "pecans", "pistachios"),
        Regex("""\b(almonds?|walnuts?|cashews?|hazelnuts?|pecans?|pistachios?|macadamias?|brazil nuts?|pine nuts|nuts|marzipan|praline|frangipane|nutella)\b"""),
        Regex("""\bnutmeg\b|\bcoconut\b|\bdoughnuts?\b|\bbutternut\b""")),
    SOY("Soy", listOf("soy", "soya", "soybeans"), Regex("""\b(soy|soya|tofu|tempeh|edamame|miso|tamari)\b""")),
    SESAME("Sesame", listOf("sesame"), Regex("""\b(sesame|tahini|furikake|za'?atar|hummus)\b""")),
    FISH("Fish", listOf("fish"), Regex("""\b(fish|salmon|cod|haddock|trout|tuna|anchov(y|ies)|sardines?|mackerel|halibut|sea bass|bream|tilapia|pollock|fish sauce|worcestershire)\b"""),
        Regex("""\b(vegetarian|vegan) worcestershire\b""")),
    SHELLFISH("Shellfish", listOf("crustaceans", "molluscs", "shellfish"),
        Regex("""\b(shrimps?|prawns?|crabs?|lobsters?|crayfish|langoustines?|mussels?|clams?|oysters?|scallops?|squid|octopus|calamari|oyster sauce)\b""")),
    MUSTARD("Mustard", listOf("mustard"), Regex("""\bmustard\b""")),
    CELERY("Celery", listOf("celery", "celeriac"), Regex("""\b(celery|celeriac)\b""")),
    SULPHITES("Sulphites", listOf("sulphites", "sulfites", "sulphur dioxide"),         // A plain white or rice vinegar is not counted (the library's labels do not either); wine, cider and balsamic are.
        Regex("""\b(wine|balsamic|dried apricots?|sherry|prosecco|champagne|vermouth|port|cider|dried fruit)\b"""));

    /** What the label says of this allergen: a "Contains" entry ("milk", "may contain gluten") names it. */
    fun labelled(entry: String): Boolean = entry.lowercase().trim().removePrefix("may contain").trim().let { e -> labels.any { it == e } }

    /** An ingredient line names it ("2 tablespoons butter"), and not only as a look-alike ("coconut milk", "nutmeg"). */
    fun named(line: String): Boolean {
        val l = DishSearch.plain(line)
        val stripped = except?.replace(l, " ") ?: l
        return words.containsMatchIn(stripped)
    }
}

/** What a dish is known to be for one allergen. */
enum class Known { FREE, CONTAINS, UNKNOWN }

/** Tonight's total-time choices: a dish's own [Recipe.minutes], at most [upTo] (from [from] for "over an hour"). */
enum class TimeBucket(val label: String, val from: Int, val upTo: Int) {
    QUICK("20 min or less", 0, 20), HALF("30 min or less", 0, 30), HOUR("An hour or less", 0, 60), LONG("Over an hour", 61, Int.MAX_VALUE);
    fun fits(r: Recipe): Boolean = r.minutes in from..upTo
}

/** cook-filters: the main-ingredient chips, by what Picker.protein reads from the ingredient lines (vegetarian is a Diet). */
enum class Main(val label: String, val protein: Protein) { CHICKEN("Chicken", Protein.CHICKEN), MEAT("Meat", Protein.MEAT), FISH("Fish and seafood", Protein.FISH) }

/** cook-filters: the cuisines a dish can have, key to its chip's words, in the chips' order. */
object Cuisines {
    val ALL: Map<String, String> = linkedMapOf("american" to "American", "british" to "British", "caribbean" to "Caribbean",
        "chinese" to "Chinese", "filipino" to "Filipino", "french" to "French", "indian" to "Indian", "italian" to "Italian",
        "japanese" to "Japanese", "korean" to "Korean", "lebanese" to "Lebanese", "mediterranean" to "Mediterranean",
        "mexican" to "Mexican", "thai" to "Thai", "vietnamese" to "Vietnamese", "west-african" to "West African")

    /** [r]'s cuisine: its file's own, else the tag kept in the app (CUISINE_TAGS), else null. */
    fun of(r: Recipe): String? = r.cuisine ?: CUISINE_TAGS[r.id]

    /** The cuisines [dishes] have, in [ALL]'s order (the sheet shows only these). */
    fun present(dishes: List<Recipe>): List<String> = dishes.mapNotNullTo(HashSet(), ::of).let { have -> ALL.keys.filter { it in have } }
}

/**
 * The filters on: meal kinds ([Recipes.CATEGORIES]), main ingredients and cuisines, any of each (a dish fits one of them);
 * one diet or none, the allergens to leave out, one time or none. Groups add up: a Thai lunch with chicken is all three.
 */
data class DishFilter(val diet: Diet? = null, val avoid: Set<Allergen> = emptySet(), val time: TimeBucket? = null,
                      val kinds: Set<String> = emptySet(), val mains: Set<Main> = emptySet(), val cuisines: Set<String> = emptySet()) {
    val isEmpty: Boolean get() = count == 0
    /** How many filters are on (the Filters button's count). */
    val count: Int get() = (if (diet == null) 0 else 1) + avoid.size + (if (time == null) 0 else 1) + kinds.size + mains.size + cuisines.size

    /** Kept as one string ("kind=lunch;main=CHICKEN;cuisine=thai;diet=VEGAN;avoid=MILK,EGG;time=HALF"); an unknown part is dropped. */
    fun encode(): String = listOfNotNull(
        kinds.takeIf { it.isNotEmpty() }?.let { k -> "kind=" + Recipes.CATEGORIES.filter { it in k }.joinToString(",") },
        mains.takeIf { it.isNotEmpty() }?.let { m -> "main=" + m.sortedBy { it.ordinal }.joinToString(",") { it.name } },
        cuisines.takeIf { it.isNotEmpty() }?.let { c -> "cuisine=" + Cuisines.ALL.keys.filter { it in c }.joinToString(",") },
        diet?.let { "diet=${it.name}" }, avoid.takeIf { it.isNotEmpty() }?.let { a -> "avoid=" + a.sortedBy { it.ordinal }.joinToString(",") { it.name } },
        time?.let { "time=${it.name}" }).joinToString(";")

    companion object {
        fun decode(s: String?): DishFilter {
            var f = DishFilter()
            for (part in s.orEmpty().split(';')) {
                val (k, v) = part.split('=', limit = 2).takeIf { it.size == 2 } ?: continue
                when (k) {
                    "diet" -> Diet.entries.firstOrNull { it.name == v }?.let { f = f.copy(diet = it) }
                    "avoid" -> f = f.copy(avoid = v.split(',').mapNotNull { n -> Allergen.entries.firstOrNull { it.name == n } }.toSet())
                    "time" -> TimeBucket.entries.firstOrNull { it.name == v }?.let { f = f.copy(time = it) }
                    "kind" -> f = f.copy(kinds = v.split(',').filter { it in Recipes.CATEGORIES }.toSet())
                    "main" -> f = f.copy(mains = v.split(',').mapNotNull { n -> Main.entries.firstOrNull { it.name == n } }.toSet())
                    "cuisine" -> f = f.copy(cuisines = v.split(',').filter { it in Cuisines.ALL }.toSet())
                }
            }
            return f
        }
    }
}

/** What [DishFilters.apply] leaves: the dishes [shown], and how many were left out only because their allergens are not known. */
data class Filtered(val shown: List<Recipe>, val unknown: Int)

object DishFilters {
    /** Words that make a dish not vegetarian although Picker.protein does not count them (its own comments name these). */
    private val NOT_VEGETARIAN = Regex("""\b(gelatin|gelatine|lard|suet|dripping|parmesan|parmigiano|pecorino|grana padano|rennet|anchov(y|ies)|bone marrow)\b""")
    /** A stock, broth or bouillon line: vegetarian only when it says it is vegetable (a plain "stock" may be chicken). */
    private val STOCK = Regex("""\b(stock|broth|bouillon)\b""")
    private val VEG_STOCK = Regex("""\b(vegetable|veg|veggie|mushroom|vegan|dashi-free|kombu)\s+(stock|broth|bouillon)\b""")
    /** Words that make a dish not vegan beyond milk and egg (which the label and [Allergen] cover). */
    private val NOT_VEGAN = Regex("""\b(honey|gelatin|gelatine|lard|ghee)\b""")

    /** What [r] is known to be for [a]: the label or the words name it, CONTAINS; labelled and neither does, FREE; else UNKNOWN. */
    fun known(r: Recipe, a: Allergen): Known = when {
        r.allergens.any(a::labelled) || r.ingredients.any(a::named) -> Known.CONTAINS
        r.allergensLabelled -> Known.FREE
        else -> Known.UNKNOWN
    }

    /**
     * [r] is vegetarian by its ingredient words: Picker reads it as vegetarian, and no gelatine, Parmesan or meat stock in it;
     * and its label, when it has one, names no fish or shellfish (a kimchi's fish sauce is on the label, not in the words).
     */
    fun vegetarian(r: Recipe): Boolean = Picker.protein(r.ingredients) == Protein.VEGETARIAN &&
        r.allergens.none { Allergen.FISH.labelled(it) || Allergen.SHELLFISH.labelled(it) } && r.ingredients.none { raw ->
        val l = raw.lowercase()
        NOT_VEGETARIAN.containsMatchIn(l) || (STOCK.containsMatchIn(l) && !VEG_STOCK.containsMatchIn(l))
    }

    /**
     * [r] is vegan: vegetarian, labelled free of milk and egg (an unlabelled dish cannot be told, so it is not), and no honey
     * or the like in its words.
     */
    fun vegan(r: Recipe): Boolean = vegetarian(r) && known(r, Allergen.MILK) == Known.FREE && known(r, Allergen.EGG) == Known.FREE &&
        r.ingredients.none { NOT_VEGAN.containsMatchIn(it.lowercase()) }

    fun fits(r: Recipe, f: DishFilter): Boolean = (f.time?.fits(r) ?: true) &&
        (f.kinds.isEmpty() || r.category in f.kinds) &&
        (f.cuisines.isEmpty() || Cuisines.of(r) in f.cuisines) &&
        (f.mains.isEmpty() || Picker.protein(r.ingredients).let { p -> f.mains.any { it.protein == p } }) && when (f.diet) {
        null -> true
        Diet.VEGETARIAN -> vegetarian(r)
        Diet.VEGAN -> vegan(r)
    } && f.avoid.all { known(r, it) == Known.FREE }

    /**
     * The dishes of [dishes] that [f] keeps, in their order, and how many it left out only because an allergen to avoid is
     * not known for them (Tonight says so, so no one takes an unlabelled dish for a safe one).
     */
    fun apply(dishes: List<Recipe>, f: DishFilter): Filtered {
        if (f.isEmpty) return Filtered(dishes, 0)
        val shown = dishes.filter { fits(it, f) }
        val unknown = dishes.count { r -> !fits(r, f) && fits(r, f.copy(avoid = emptySet())) && f.avoid.none { known(r, it) == Known.CONTAINS } }
        return Filtered(shown, unknown)
    }
}
