package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson

/*
 * cook-find (REPORT.md section 10 item 7, features.md 3 and 4): a real shopping list. Lines come in from a recipe page or Plan
 * my week, merge with what is on the list already (Servings.groceries: "1 onion" and "2 onions" are "3 onions"), are ticked off
 * in the shop, and stay between visits. The pantry remembers the staples the cook says they always have ("I have this"), and
 * those lines drop off every list after. Kept in the profile's kitchen file (KitchenStore), Android-free (ShoppingTest).
 */

/** One line on the list: what to buy ([text], as a recipe writes it, merged) and whether it is ticked off ([done]). */
data class ShopItem(val text: String, val done: Boolean = false)

/** What [Shopping.add] did: the list after, and the lines it left off because the pantry has them. */
data class Added(val items: List<ShopItem>, val added: Int, val skipped: List<String>)

class Shopping(private val store: KitchenStorage) {
    fun items(): List<ShopItem> = runCatching { decode(store.get(LIST)) }.getOrDefault(emptyList())

    /** The staples this cook always has, by [key] ("olive oil", "salt"). */
    fun staples(): Set<String> = store.get(STAPLES)?.split('|')?.filter { it.isNotBlank() }?.toSet().orEmpty()

    /** [lines] onto the list (a staple left off), merged with what is not ticked yet. */
    fun add(lines: List<String>): Added = add(items(), lines, staples()).also { save(it.items) }

    /** The line at [index] ticked off or back on. */
    fun tick(index: Int) = save(items().mapIndexed { i, it -> if (i == index) it.copy(done = !it.done) else it })

    /** The ticked lines go (after the shop). */
    fun clearDone() = save(items().filter { !it.done })

    fun clear() = save(emptyList())

    /** "I have this": [item]'s thing becomes a staple, and every line on the list it names goes. */
    fun have(item: ShopItem) {
        val k = key(item.text)
        if (k.isEmpty()) return
        store.put(STAPLES, (staples() + k).sorted().joinToString("|"))
        save(items().filter { key(it.text) != k })
    }

    /** [staple] is not always there after all: it is on lists again from now on. */
    fun forget(staple: String) = (staples() - staple).let { s -> store.put(STAPLES, if (s.isEmpty()) null else s.sorted().joinToString("|")) }

    private fun save(items: List<ShopItem>) = store.put(LIST, if (items.isEmpty()) null else encode(items))

    companion object {
        private const val LIST = "shopping"
        private const val STAPLES = "staples"
        /** The most lines a list keeps (a list grows only by taps; this guards the preference file). */
        const val MAX = 200

        /** Amount and size words a line's thing is said with: never part of what it is. */
        private val UNITS = setOf("g", "kg", "mg", "ml", "l", "litre", "litres", "liter", "liters", "oz", "lb", "lbs", "cm", "mm", "x",
            "tablespoon", "tablespoons", "tbsp", "teaspoon", "teaspoons", "tsp", "cup", "cups", "pinch", "pinches", "handful", "handfuls",
            "small", "medium", "large", "big", "a", "an", "of", "the", "some", "few", "bunch", "bunches", "tin", "tins", "can", "cans",
            "jar", "jars", "packet", "packets", "bag", "bags", "clove", "cloves", "slice", "slices", "piece", "pieces", "sprig", "sprigs",
            "stalk", "stalks", "dash", "dashes", "splash", "drizzle", "knob", "half", "quarter", "one", "two", "three", "four", "five", "six",
            "and", "fresh", "good", "about", "plus", "extra", "heaped", "level", "generous")

        /**
         * What [line] names, as a staple is kept: lower case, no accents, before its first comma or bracket, without its amount,
         * units and sizes, each word singular ("2 tablespoons olive oil" and "olive oil, for frying" are "olive oil"; "4 cloves
         * of garlic" is "garlic"). Empty when nothing is left.
         */
        fun key(line: String): String = DishSearch.plain(line).substringBefore(',').substringBefore('(').substringBefore(" for ")
            .substringBefore(" or ").split(Regex("[^a-z]+")).filter { it.isNotEmpty() && it !in UNITS }.joinToString(" ") { single(it) }

        private fun single(w: String): String = when {
            w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
            w.length > 4 && (w.endsWith("oes") || w.endsWith("ches") || w.endsWith("shes")) -> w.dropLast(2)
            w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
            else -> w
        }

        /** [lines] without those whose thing is one of [staples]. */
        fun without(lines: List<String>, staples: Set<String>): List<String> = lines.filter { key(it) !in staples }

        /**
         * [lines] added to [items]: a staple's line left off, the rest merged with the lines not ticked yet (Servings.groceries,
         * in the order first seen); the ticked ones stay at the end as they were. A line that is ticked and comes again is a new
         * line to buy.
         */
        fun add(items: List<ShopItem>, lines: List<String>, staples: Set<String>): Added {
            val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }
            val (keep, skip) = clean.partition { key(it) !in staples }
            val open = Servings.groceries(listOf(items.filter { !it.done }.map { it.text }, keep)).map { ShopItem(it) }
            return Added((open + items.filter { it.done }).take(MAX), keep.size, skip)
        }

        /** The list as plain text for the share sheet: what is left to buy, one line each. */
        fun text(items: List<ShopItem>): String = "Shopping list\n\n" + items.filter { !it.done }.joinToString("\n") { it.text }

        fun encode(items: List<ShopItem>): String = MiniJson.write(items.map { mapOf("t" to it.text, "d" to it.done) })

        fun decode(text: String?): List<ShopItem> = if (text.isNullOrBlank()) emptyList() else (MiniJson.read(text) as List<*>).mapNotNull { v ->
            val m = v as? Map<*, *> ?: return@mapNotNull null
            (m["t"] as? String)?.takeIf { it.isNotBlank() }?.let { ShopItem(it, m["d"] == true) }
        }
    }
}
