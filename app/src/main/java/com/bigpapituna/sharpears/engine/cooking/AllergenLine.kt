package com.bigpapituna.sharpears.engine.cooking

/**
 * walk-238: a recipe page's allergen line, from its label (Recipe.allergens). The label lists gluten and its grain as two entries
 * ("gluten", "wheat"), which read as a repeat; the line says "gluten (wheat)" as a packet does. Alcohol says that not all of it
 * cooks off (cook-safety: "most of the alcohol", never "it cooks off"). Anything else is shown as the label has it, in order.
 * Android-free (AllergenLineTest).
 */
object AllergenLine {
    private val GRAINS = listOf("wheat", "barley", "rye", "spelt", "oats")
    const val ALCOHOL = "alcohol (not all of it cooks off)"

    /**
     * "Contains milk, gluten (wheat). May contain mustard." A "may contain" entry (the library labels write "may contain mustard")
     * goes in its own sentence: the walk-238 re-walk saw "Contains may contain mustard".
     */
    fun of(label: List<String>): String {
        val entries = label.map { it.trim() }.filter { it.isNotEmpty() }
        val (may, sure) = entries.partition { it.lowercase().startsWith(MAY) }
        val contains = merged(sure)
        val mayNot = merged(may.map { it.substring(MAY.length).trim() }.filter { it.isNotEmpty() }).filter { it !in contains }
        return listOfNotNull(contains.takeIf { it.isNotEmpty() }?.let { "Contains " + it.joinToString(", ") },
            mayNot.takeIf { it.isNotEmpty() }?.let { "May contain " + it.joinToString(", ") }).joinToString(". ") +
            if (contains.isNotEmpty() && mayNot.isNotEmpty()) "." else ""
    }

    private const val MAY = "may contain"

    /** Gluten with its grains in brackets, alcohol with its note, the rest as written, in order, once each. */
    private fun merged(plain: List<String>): List<String> {
        val grains = plain.filter { it.lowercase() in GRAINS }
        val hasGluten = plain.any { it.lowercase() == "gluten" }
        return plain.mapNotNull { e ->
            val l = e.lowercase()
            when {
                l == "gluten" -> if (grains.isEmpty()) e else "gluten (${grains.joinToString(", ") { it.lowercase() }})"
                hasGluten && l in GRAINS -> null
                l == "alcohol" -> ALCOHOL
                else -> e
            }
        }.distinct()
    }
}
