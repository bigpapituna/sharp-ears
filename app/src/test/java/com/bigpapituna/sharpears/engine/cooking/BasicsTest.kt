package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * cook-basics: the eight fundamentals lessons (broth, roux and white sauce, tomato sauce, caramelised onions, roasting, pasta
 * and its water, mayonnaise, seasoning). Each is a skill with 8 to 12 steps, a tip on every step, step text and tips with no
 * number in digits (the voice reads "1/4" as "1 4"; a temperature is the one exception) and no word the recogniser takes for a
 * command, and a talk file that adds two tips to every step and one question to every step that asks one.
 */
class BasicsTest {
    companion object {
        val IDS = listOf("season-to-taste", "broth", "roux-white-sauce", "tomato-sauce", "caramelised-onions", "roast-vegetables", "pasta-water", "mayonnaise")
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    private val digits = Regex("""\d""")
    private val temperature = Regex("""\b(220|425|74|165)\b""")

    @Test fun eachIsASkillOfEightToTwelveStepsWithATipOnEveryStep() {
        for (id in IDS) {
            val r = Recipes.of(id)
            assertTrue("$id: a skill", r.skill && r.serves == 0)
            assertTrue("$id: ${r.steps.size} steps", r.steps.size in 8..12)
            r.steps.forEachIndexed { i, s ->
                assertTrue("$id step ${i + 1}: a tip that teaches why", s.chat.isNotBlank())
                assertTrue("$id step ${i + 1}: honest seconds", s.seconds > 0)
                assertEquals("$id step ${i + 1}: a long step checks in at 120", if (s.seconds > 300) 120 else 0, s.checkIn)
                for (t in listOfNotNull(s.text, s.chat, s.ask.ifBlank { null })) {
                    assertTrue("$id step ${i + 1}: digits in \"$t\"", digits.find(t.replace(temperature, "")) == null)
                    assertTrue("$id step ${i + 1}: \"$t\" has a long dash or a bang", t.none { it == '!' || it == '—' || it == '–' })
                    assertTrue("$id step ${i + 1}: \"$t\" has a command word", Regex("""\b(next|done|finished|repeat|again)\b|how long""", RegexOption.IGNORE_CASE).find(t) == null)
                }
            }
        }
    }

    @Test fun eachHasATalkFileThatAddsTwoTipsAndOneQuestionWhereTheStepAsks() {
        for (id in IDS) {
            val r = Recipes.of(id)
            val talk = Talks.of(r)
            assertTrue("$id: talk file read", talk != RecipeTalk.NONE)
            r.steps.forEachIndexed { i, s ->
                assertEquals("$id step ${i + 1}: its tip and two more", 3, talk.tips(r, i).size)
                assertEquals("$id step ${i + 1}", if (s.ask.isBlank()) 0 else 2, talk.asks(r, i).size)
            }
        }
    }

    @Test fun theRoadMeetsThemWhereALearnerWould() {
        val order = Recipes.BUNDLED.filter { Recipes.of(it).skill }
        assertEquals(16, order.size)
        assertTrue("seasoning comes right after pan heat", order.indexOf("season-to-taste") == order.indexOf("pan-heat") + 1)
        assertTrue("broth sits beside stock", order.indexOf("broth") == order.indexOf("stock") + 1)
        assertTrue("pasta beside rice", order.indexOf("pasta-water") == order.indexOf("rice") + 1)
        assertTrue("the white sauce after the pan sauce", order.indexOf("roux-white-sauce") > order.indexOf("pan-sauce"))
    }

    @Test fun theLessonsSayTheSafeThings() {
        fun all(id: String) = Recipes.of(id).steps.joinToString(" ") { it.text + " " + it.chat }
        assertTrue("broth: the chicken's safe temperature", "74 degrees Celsius" in all("broth") && "165 Fahrenheit" in all("broth"))
        assertTrue("broth: how it differs from stock", "Stock" in all("broth") && "broth" in all("broth"))
        assertTrue("broth: cooled and chilled within two hours", "within two hours" in all("broth"))
        assertTrue("mayonnaise: the raw egg caution leads", Recipes.of("mayonnaise").steps[0].text.let { "pasteurised" in it && "pregnant" in it })
        assertTrue("mayonnaise: kept cold for two days at most", "two days" in all("mayonnaise"))
    }

    @Test fun dinnersThatDoTheMoveShowItsChip() {
        fun skills(id: String) = Kitchen.skillsOf(Recipes.of(id)).map { it.recipeId }
        assertTrue("tomato-sauce" in skills("shakshuka"))
        assertTrue("pasta-water" in skills("garlic-tomato-spaghetti"))
        assertTrue("roast-vegetables" in skills("cod-tomato-olive-beans"))
        // The two with no chip: a dish pours broth in, and every dish tastes and salts.
        for (r in Recipes.all.filter { !it.skill }) assertTrue(r.id, skills(r.id).none { it == "broth" || it == "season-to-taste" })
    }
}
