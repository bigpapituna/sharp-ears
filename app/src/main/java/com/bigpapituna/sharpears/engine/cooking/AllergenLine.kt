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

    fun of(label: List<String>): String {
        val plain = label.map { it.trim() }.filter { it.isNotEmpty() }
        val grains = plain.filter { it.lowercase() in GRAINS }
        val hasGluten = plain.any { it.lowercase() == "gluten" }
        val out = plain.mapNotNull { e ->
            val l = e.lowercase()
            when {
                l == "gluten" -> if (grains.isEmpty()) e else "gluten (${grains.joinToString(", ") { it.lowercase() }})"
                hasGluten && l in GRAINS -> null
                l == "alcohol" -> ALCOHOL
                else -> e
            }
        }.distinct()
        return "Contains " + out.joinToString(", ")
    }
}
