package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson

/*
 * cook-step 5 (REPORT section 10 item 8, features 6): "I'm missing X". A step's "Missing something?" lists the ingredients it
 * uses; picking one shows its swaps from the kitchen's table, assets/cooking/swaps/substitutions.json (written by the content
 * writer, sharp-ears-audit/substitutions.json: {"version":1,"items":[{"ingredient","aliases","swaps":[{"use","ratio","note",
 * "allergen"?}],"no_swap","note"?}]}, "allergen" a list of FORMAT.md's labels). Text only: Liam does not say a swap until the
 * swaps are recorded. Android-free (SubstitutionsTest).
 */

/** One swap: what to use ([use], a sentence), how much ([ratio]), the catch ([note]), and any major allergen it adds. */
data class Swap(val use: String, val ratio: String, val note: String, val allergens: List<String> = emptyList())

/** An ingredient of the table, by its name and [aliases]; [noSwap]: nothing stands in for it, and [note] says what to do. */
data class SwapItem(val ingredient: String, val aliases: List<String>, val swaps: List<Swap>, val noSwap: Boolean = false, val note: String = "")

class SwapTable(val items: List<SwapItem>) {
    /** Every name and alias, as words (Substitutions.words), longest first: "unsalted butter" before "butter", "buttermilk" apart. */
    private val names: List<Pair<String, SwapItem>> =
        items.flatMap { i -> (listOf(i.ingredient) + i.aliases).map { Substitutions.words(it) to i } }.filter { it.first.isNotBlank() }
            .sortedByDescending { it.first.length }

    /**
     * The item for an ingredient line ("2 tbsp unsalted butter, softened", "1 onion, finely chopped"), by the longest of its
     * names or aliases the line holds as whole words (plurals as singulars: "2 onions"); null when none (a pan, a thermometer).
     */
    fun find(line: String): SwapItem? {
        val l = " ${Substitutions.words(line)} "
        return names.firstOrNull { (n, _) -> " $n " in l }?.second
    }

    /** The item named [name] (its ingredient or an alias), exactly; null for none. */
    fun named(name: String): SwapItem? = Substitutions.words(name).let { n -> names.firstOrNull { it.first == n }?.second }

    companion object { val NONE = SwapTable(emptyList()) }
}

object Substitutions {
    /** The table's file under assets/cooking (read through [Recipes.read], as the play file is). */
    const val FILE = "swaps/substitutions.json"

    /** The table, read once; a missing or bad file is an empty table (the step's button then says there is no swap). */
    val table: SwapTable by lazy { load() }

    fun load(log: (String) -> Unit = {}): SwapTable = runCatching {
        val read = Recipes.read ?: { name -> java.io.File("src/main/assets/cooking/$name").readText() }
        parse(read(FILE))
    }.getOrElse { log("swaps: ${it.message}; no swaps"); SwapTable.NONE }

    /** The table from its JSON, strictly: a bad item fails with its name and the field. */
    fun parse(json: String): SwapTable {
        val root = MiniJson.read(json) as? Map<*, *> ?: error("substitutions: expected an object")
        require((root["version"] as? Number)?.toInt() == 1) { "substitutions: version 1 expected, got ${root["version"]}" }
        val items = (root["items"] as? List<*> ?: error("substitutions: no items")).mapIndexed { i, any ->
            val o = any as? Map<*, *> ?: error("substitutions: item $i is not an object")
            val name = (o["ingredient"] as? String)?.takeIf { it.isNotBlank() } ?: error("substitutions: item $i has no ingredient")
            fun strings(key: String): List<String> = when (val v = o[key]) { null -> emptyList(); is List<*> -> v.map { it as? String ?: error("substitutions: $name $key") }
                else -> error("substitutions: $name $key is not a list") }
            val swaps = (o["swaps"] as? List<*> ?: error("substitutions: $name has no swaps list")).mapIndexed { j, s ->
                val m = s as? Map<*, *> ?: error("substitutions: $name swap $j")
                fun text(k: String) = (m[k] as? String)?.trim() ?: error("substitutions: $name swap $j has no $k")
                val allergen = when (val a = m["allergen"]) { null -> emptyList(); is String -> listOf(a); is List<*> -> a.map { it.toString() }
                    else -> error("substitutions: $name swap $j allergen") }
                Swap(text("use"), text("ratio"), text("note"), allergen)
            }
            val noSwap = o["no_swap"] == true
            require(noSwap || swaps.isNotEmpty()) { "substitutions: $name has no swaps and is not no_swap" }
            SwapItem(name, strings("aliases"), swaps, noSwap, (o["note"] as? String)?.trim().orEmpty())
        }
        return SwapTable(items)
    }

    /**
     * [text] as plain words for matching: lower case, anything not a letter a space, each word as a singular ("onions" onion,
     * "tomatoes" tomato, "berries" berry; a word of three letters or "ss" as it is). The same on both sides, so a name and a line agree.
     */
    fun words(text: String): String = text.lowercase().replace(Regex("[^a-z]+"), " ").trim().split(' ').filter { it.isNotEmpty() }
        .joinToString(" ") { w ->
            when {
                w.length <= 3 || w.endsWith("ss") -> w
                w.endsWith("ies") -> w.dropLast(3) + "y"
                w.endsWith("oes") -> w.dropLast(2)
                w.endsWith("s") -> w.dropLast(1)
                else -> w
            }
        }

    /**
     * The ingredient lines a step uses ([step]'s words against each of [ingredients]): a line whose table item (any of its
     * names) the step names, else one whose own longer words (four letters and up, not a measure) it names. None found: every
     * line, so the sheet is never empty for a step that cooks something.
     */
    fun forStep(step: String, ingredients: List<String>, table: SwapTable): List<String> {
        val said = " ${words(step)} "
        fun names(line: String): List<String> = table.find(line)?.let { i -> listOf(i.ingredient) + i.aliases }?.map(::words)
            ?: words(line.substringBefore(',').substringBefore('(')).split(' ').filter { it.length >= 4 && it !in MEASURES }
        val used = ingredients.filter { line -> names(line).any { it.isNotBlank() && " $it " in said } }
        return used.ifEmpty { ingredients }
    }

    /** Words of a line that are its amount, not the food (as words(): singular). */
    private val MEASURES = setOf("tbsp", "tablespoon", "teaspoon", "cup", "gram", "kilo", "litre", "liter", "pinch", "handful", "large", "small",
        "medium", "clove", "slice", "piece", "bunch", "sprig", "about", "fresh", "finely", "chopped", "sliced", "plus", "extra", "serve",
        "ounce", "pound", "half", "quarter", "thinly", "roughly", "grated", "minced", "diced", "peeled", "optional", "taste", "more")

    /**
     * The small line under a swap's [Swap.use]: how much ("1:1" reads "the same amount"), its catch, and what it adds for the
     * allergic: "How much: the same amount. A little less rich in baking. Contains soy."
     */
    fun detail(s: Swap): String = listOfNotNull(
        s.ratio.trim().takeIf { it.isNotEmpty() }?.let { "How much: ${if (it == "1:1") "the same amount" else it}" },
        s.note.trim().trimEnd('.').takeIf { it.isNotEmpty() }?.replaceFirstChar(Char::uppercase),
        s.allergens.takeIf { it.isNotEmpty() }?.let { "Contains ${it.joinToString(" and ")}" },
    ).joinToString(". ").let { if (it.isEmpty()) it else "$it." }

    /** What the sheet says when the table has nothing for [line]. */
    const val NOTHING = "There is no swap for this one in the kitchen's table."
}
