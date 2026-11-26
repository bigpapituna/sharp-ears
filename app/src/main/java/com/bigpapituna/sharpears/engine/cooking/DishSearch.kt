package com.bigpapituna.sharpears.engine.cooking

import java.text.Normalizer

/*
 * cook-find (REPORT.md section 3, features.md 14): a search box on Tonight over every dish, built-in and library, by its name
 * and its main ingredient. Android-free (DishSearchTest); ui/cooking/Tonight.kt draws the box and the results.
 */

object DishSearch {
    /** How many of a dish's first ingredient lines count as its main ingredient (a recipe lists its main thing first). */
    const val MAIN_LINES = 2

    /** The fewest letters a search needs before it narrows anything (one letter matches half the library). */
    const val MIN_CHARS = 2

    /** Words a search for a kind of food means, by what Picker.protein reads from the ingredient lines. */
    private val KINDS: Map<String, Protein> = mapOf(
        "chicken" to Protein.CHICKEN, "poultry" to Protein.CHICKEN, "turkey" to Protein.CHICKEN, "duck" to Protein.CHICKEN,
        "meat" to Protein.MEAT, "fish" to Protein.FISH, "seafood" to Protein.FISH,
        "veg" to Protein.VEGETARIAN, "veggie" to Protein.VEGETARIAN, "vegetarian" to Protein.VEGETARIAN)

    /** Words that say nothing about a dish ("a", "with"), dropped from a search and from what it is matched against. */
    private val STOP = setOf("a", "an", "and", "the", "of", "with", "in", "on", "or", "for", "to")

    /**
     * Every dish of [dishes] (skills never) that [query] finds, best first. Each word of the search must be found, in the
     * title or the main ingredient ([MAIN_LINES]); a word matches a word that starts with it, so a half-typed "chick" finds
     * chicken, and a plural finds its single ("eggs", "egg"). Ranked: the whole search in the title, then the title starting
     * with it, then every word in the title, then the main ingredient; a tie keeps the shelves' order. A blank search, or one
     * under [MIN_CHARS] letters, finds nothing (Tonight then shows its shelves).
     */
    fun search(dishes: List<Recipe>, query: String): List<Recipe> {
        val q = words(query)
        if (q.isEmpty() || q.sumOf { it.length } < MIN_CHARS) return emptyList()
        return dishes.filter { !it.skill }.mapIndexedNotNull { i, r -> score(r, q)?.let { Triple(r, it, i) } }
            .sortedWith(compareByDescending<Triple<Recipe, Int, Int>> { it.second }.thenBy { it.third }).map { it.first }
    }

    /** [r]'s score for the search words [q] (higher is better), or null when a word is found nowhere. */
    fun score(r: Recipe, q: List<String>): Int? {
        val title = words(r.title)
        val main = r.ingredients.take(MAIN_LINES).flatMap(::words)
        val kind = Picker.protein(r.ingredients)
        // cook-filters: its cuisine's words count as the main ingredient's ("thai" finds the Thai dishes, "west african" too).
        val cuisine = Cuisines.of(r)?.let { words(Cuisines.ALL.getValue(it)) }.orEmpty()
        var titleHits = 0
        for (w in q) {
            val inTitle = title.any { hit(w, it) }
            val inMain = main.any { hit(w, it) } || KINDS[w] == kind || cuisine.any { hit(w, it) }
            if (!inTitle && !inMain) return null
            if (inTitle) titleHits++
        }
        val phrase = q.joinToString(" ")
        val t = title.joinToString(" ")
        return when {
            t == phrase -> 1000
            t.startsWith(phrase) -> 800
            " $phrase" in " $t" -> 600
            else -> 0
        } + titleHits * 100 + (q.size - titleHits) * 10
    }

    /** Search word [w] finds dish word [d]: [d] starts with it, or they are the same word but for a plural ending. */
    private fun hit(w: String, d: String): Boolean = d.startsWith(w) || single(w) == single(d)

    private fun single(w: String): String = when {
        w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
        w.length > 4 && (w.endsWith("oes") || w.endsWith("shes") || w.endsWith("ches")) -> w.dropLast(2)
        w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
        else -> w
    }

    /** [s] as plain lower-case words: accents off ("creme brulee"), digits and punctuation out, [STOP] words dropped. */
    fun words(s: String): List<String> = plain(s).split(Regex("[^a-z]+")).filter { it.isNotEmpty() && it !in STOP }

    /** [s] in lower case with its accents off ("Crème fraîche" is "creme fraiche"), for matching words. */
    fun plain(s: String): String = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
}
