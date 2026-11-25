package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** walk-238: "Contains gluten, wheat, milk" read as a repeat; the alcohol dishes did not say that not all of it cooks off. */
class AllergenLineTest {
    @Test fun glutenNamesItsGrainOnce() {
        assertEquals("Contains gluten (wheat), milk", AllergenLine.of(listOf("gluten", "wheat", "milk")))
        assertEquals("Contains gluten (wheat, barley)", AllergenLine.of(listOf("gluten", "wheat", "barley")))
        assertEquals("a grain without gluten stays as it is", "Contains wheat", AllergenLine.of(listOf("wheat")))
        assertEquals("Contains egg, milk", AllergenLine.of(listOf("egg", "milk")))
    }

    /** The re-walk: a library dish labelled only "may contain mustard" read "Contains may contain mustard". */
    @Test fun mayContainIsItsOwnSentence() {
        assertEquals("May contain mustard", AllergenLine.of(listOf("may contain mustard")))
        assertEquals("Contains milk. May contain gluten.", AllergenLine.of(listOf("milk", "May contain gluten")))
        assertEquals("Contains gluten (wheat). May contain sesame, peanuts.", AllergenLine.of(listOf("gluten", "may contain sesame", "wheat", "may contain peanuts")))
        assertEquals("one that is in it is not also a maybe", "Contains milk", AllergenLine.of(listOf("milk", "may contain milk")))
    }

    @Test fun alcoholSaysNotAllOfItCooksOff() {
        assertEquals("Contains milk, celery, sulphites, ${AllergenLine.ALCOHOL}", AllergenLine.of(listOf("milk", "celery", "sulphites", "alcohol")))
    }

    @Test fun everyBuiltInDinnerReadsWithoutARepeat() {
        for (r in Recipes.all.filter { it.allergens.isNotEmpty() }) {
            val line = AllergenLine.of(r.allergens)
            assertFalse("${r.id}: $line", "gluten, wheat" in line)
            for (a in r.allergens) assertTrue("${r.id}: $a is on the line", a.lowercase() in line.lowercase())
        }
    }
}
