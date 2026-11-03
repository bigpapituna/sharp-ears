package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** 2.22.1: the 2.21 code review's Servings findings (REVIEW-2.21-code.md R-08, R-09); each failed on 2.22.0. */
class ServingsReviewTest {
    // R-08: COUNTED words that end in "s" (glass) or need "es" (peach) get a bare "s" added; a plural "glasses" is never made single.
    @Test fun glassScalesToGlasses() = assertEquals("2 glasses of wine", Servings.scale("1 glass of wine", 1, 2))      // 2.22.0: "2 glasss of wine"

    @Test fun peachScalesToPeaches() = assertEquals("2 peaches", Servings.scale("1 peach", 1, 2))                       // 2.22.0: "2 peachs"

    @Test fun glassesScaleDownToOneGlass() = assertEquals("1 glass of wine", Servings.scale("2 glasses of wine", 2, 1)) // 2.22.0: "1 glasses of wine"

    @Test fun groceriesMergeGlassesWithoutATripleS() =
        assertEquals(listOf("2 glasses of milk"), Servings.groceries(listOf(listOf("1 glass of milk"), listOf("1 glass of milk"))))   // 2.22.0: "2 glasss of milk"

    // R-09: the bolognese's "400 g tin of tomatoes" is a tin size, not an amount: for 4 it becomes an 800 g tin that is not sold.
    @Test fun aTinSizeIsNotScaledAsAnAmount() {
        assertNotEquals("800 g tin of tomatoes", Servings.scale("400 g tin of tomatoes", 2, 4))
        assertEquals("2 tins (400 g) of tomatoes", Servings.scale("400 g tin of tomatoes", 2, 4))
        assertEquals("1/2 tin (400 g) of tomatoes", Servings.scale("400 g tin of tomatoes", 2, 1))
    }
}
