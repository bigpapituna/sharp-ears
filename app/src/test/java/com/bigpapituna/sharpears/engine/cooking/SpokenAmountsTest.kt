package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.theory.spokenTheory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * cook-safety: "1 1/2 tablespoons" was said "1 1 2 tablespoons" (spokenTheory turns "4/4" into "4 4", and a recipe's "what you
 * need" line went through it). The voice now gets [spokenAmounts]' words; the screen keeps the written fraction.
 */
class SpokenAmountsTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File(RecipeTest.DIR, it).readText() } }
    }

    @Test fun fractionsBecomeWordsAWholeCookWouldSay() {
        assertEquals("one and a half tablespoons olive oil", spokenAmounts("1 1/2 tablespoons olive oil"))
        assertEquals("half a teaspoon smoked paprika", spokenAmounts("1/2 teaspoon smoked paprika"))
        assertEquals("a quarter of a teaspoon salt", spokenAmounts("1/4 teaspoon salt"))
        assertEquals("a quarter of an onion", spokenAmounts("1/4 onion"))
        assertEquals("half an aubergine", spokenAmounts("1/2 aubergine"))
        assertEquals("three quarters of a cup milk", spokenAmounts("3/4 cup milk"))
        assertEquals("two and a quarter cups flour", spokenAmounts("2 1/4 cups flour"))
        assertEquals("a third of a cup sugar", spokenAmounts("1/3 cup sugar"))
        assertEquals("12 and a half", spokenAmounts("12 1/2"))
    }

    @Test fun otherNumbersAreLeftAlone() {
        assertEquals("400 g tin of tomatoes, about 2 cups", spokenAmounts("400 g tin of tomatoes, about 2 cups"))
        assertEquals("2 tins of chickpeas, 400 g each", spokenAmounts("2 tins of chickpeas, 400 g each"))
        // a fraction we have no word for stays as written (the music rule then reads it as before)
        assertEquals("2/5 of the pot", spokenAmounts("2/5 of the pot"))
        assertEquals("10/12", spokenAmounts("10/12"))
    }

    @Test fun longTimesAreSaidInHours() {
        assertEquals("1 minute", spokenMinutes(1))
        assertEquals("45 minutes", spokenMinutes(45))
        assertEquals("119 minutes", spokenMinutes(119))
        assertEquals("2 hours", spokenMinutes(120))
        assertEquals("4 and a half hours", spokenMinutes(270))
        assertEquals("2 hours and 35 minutes", spokenMinutes(155))
        assertEquals("6 hours and 50 minutes", spokenMinutes(410))
    }

    /** The scene's caption keeps the digits the cook reads; what is said has no "1 2" left of a "1/2". */
    @Test fun aWhatYouNeedLineIsSaidInWordsAndShownAsWritten() {
        val r = Recipes.all.first { it.id == "shakshuka" }.copy(ingredients = listOf("1 1/2 tablespoons olive oil", "1/2 teaspoon salt", "1/4 onion"), minutes = 270)
        val scene = cookLesson(r).steps[0].scenes.single()
        assertTrue(scene.caption, scene.caption.contains("1 1/2 tablespoons olive oil, 1/2 teaspoon salt, 1/4 onion"))
        assertTrue(scene.caption, scene.caption.contains("takes about 270 minutes"))
        val said = spokenTheory(scene.say)
        assertEquals("This serves ${r.serves} and takes about 4 and a half hours. You need one and a half tablespoons olive oil, half a teaspoon salt, a quarter of an onion.", said)
        assertFalse(said, said.contains("1 1 2"))
    }

    /** Every bundled recipe: no spoken "what you need" line holds a bare "digit space digit" a slash was turned into. */
    @Test fun noBundledRecipeIsSaidWithAStrippedSlash() {
        val mangled = Regex("""(?<![\w.])\d+ \d+(?![\w.%])""")
        for (r in Recipes.all) for (scene in cookLesson(r).steps[0].scenes) {
            val said = spokenTheory(scene.say)
            assertFalse("${r.id}: \"$said\" has a fraction with its slash stripped", mangled.containsMatchIn(said))
            assertFalse("${r.id}: \"$said\" still holds a slash", '/' in said)
        }
    }
}
