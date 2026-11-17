package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.subject.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * cook-basics: the eight fundamentals lessons (broth, roux and white sauce, tomato sauce, caramelised onions, roasting, pasta
 * and its water, mayonnaise, seasoning); 2.32.0 (cook-basics2): 24 more. Each is a skill with 8 to 12 steps, a tip on every
 * step, step text and tips with no number in digits (the voice reads "1/4" as "1 4"; a temperature is the one exception) and
 * no word the recogniser takes for a command, and a talk file that adds two tips to every step and one question to every step
 * that asks one. Each is read by the app's own parsers (Recipes.parse, Talks.parse), never a looser copy.
 */
class BasicsTest {
    companion object {
        val IDS = listOf("season-to-taste", "broth", "roux-white-sauce", "tomato-sauce", "caramelised-onions", "roast-vegetables", "pasta-water", "mayonnaise")
        /** 2.32.0: cook-basics2's 24. */
        val IDS2 = listOf("garlic-ginger-herbs", "saute-sweat", "blanch-steam", "mashed-potatoes", "poach", "beans-lentils", "boiled-eggs",
            "omelette", "pancake-batter", "simple-dough", "brine-marinate", "crisp-skin-fish", "breaded-cutlet", "stir-fry", "roast-chicken",
            "cheese-sauce", "gravy", "brown-butter", "hollandaise", "custard", "pesto", "pureed-soup", "curry-base", "braise")
        /** The 16 skills before 2.32.0: their ids are stored progress and must never change. */
        val OLD16 = listOf("knife-cuts", "pan-heat", "season-to-taste", "eggs-three-ways", "roast-vegetables", "caramelised-onions", "pan-sauce",
            "tomato-sauce", "roux-white-sauce", "stock", "broth", "vinaigrette", "mayonnaise", "rice", "pasta-water", "searing")
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    private val digits = Regex("""\d""")
    /** A temperature keeps its digits ("74 degrees Celsius, or 165 Fahrenheit"). */
    private val temperature = Regex("""\b\d+ (degrees|Fahrenheit)\b""")
    private val command = Regex("""\b(next|done|finished|repeat|again|help|swap)\b|how long|yes,? chef""", RegexOption.IGNORE_CASE)

    @Test fun eachIsReadByTheAppsOwnParsers() {
        for (id in IDS + IDS2) {
            val r = Recipes.parse("$id.json", File("src/main/assets/cooking/$id.json").readText())
            assertEquals(id, r.id)
            val talk = Talks.parse("talk/$id.json", File("src/main/assets/cooking/talk/$id.json").readText(), r)
            assertTrue("$id: talk file read", talk != RecipeTalk.NONE)
            assertEquals("$id: the course's lesson for it", "cook-$id", cookLesson(r).id)
        }
    }

    @Test fun eachIsASkillOfEightToTwelveStepsWithATipOnEveryStep() {
        for (id in IDS + IDS2) {
            val r = Recipes.of(id)
            assertTrue("$id: a skill", r.skill && r.serves == 0 && r.category == "skill")
            assertTrue("$id: ${r.steps.size} steps", r.steps.size in 8..12)
            val talk = Talks.of(r)
            r.steps.forEachIndexed { i, s ->
                assertTrue("$id step ${i + 1}: a tip that teaches why", s.chat.isNotBlank())
                assertTrue("$id step ${i + 1}: honest seconds", s.seconds > 0)
                assertEquals("$id step ${i + 1}: a long step checks in at 120", if (s.seconds > 300) 120 else 0, s.checkIn)
                for (t in listOfNotNull(s.text, s.ask.ifBlank { null }) + talk.tips(r, i) + talk.asks(r, i)) {
                    assertTrue("$id step ${i + 1}: digits in \"$t\"", digits.find(t.replace(temperature, "")) == null)
                    assertTrue("$id step ${i + 1}: \"$t\" has a long dash or a bang", t.none { it == '!' || it == '—' || it == '–' })
                    assertTrue("$id step ${i + 1}: \"$t\" has a command word", command.find(t) == null)
                }
            }
        }
    }

    @Test fun eachHasATalkFileThatAddsTwoTipsAndOneQuestionWhereTheStepAsks() {
        for (id in IDS + IDS2) {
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
        assertEquals(40, order.size)
        assertEquals("the road is the groups in order", SKILL_GROUPS.flatMap { it.ids }, order)
        assertTrue("every skill in one group", (OLD16 + IDS2).toSet() == order.toSet() && order.size == order.toSet().size)
        assertTrue("seasoning comes right after pan heat", order.indexOf("season-to-taste") == order.indexOf("pan-heat") + 1)
        assertTrue("broth sits beside stock", order.indexOf("broth") == order.indexOf("stock") + 1)
        assertTrue("pasta beside rice", order.indexOf("pasta-water") == order.indexOf("rice") + 1)
        assertTrue("the white sauce after the pan sauce", order.indexOf("roux-white-sauce") > order.indexOf("pan-sauce"))
        // A lesson that names another comes after it; the two asides about leftovers (poach's liquid, the chicken's carcass) are
        // the only ones that point ahead, and neither needs the other.
        val names = mapOf("knife lesson" to "knife-cuts", "pasta lesson" to "pasta-water", "white sauce lesson" to "roux-white-sauce",
            "sweating lesson" to "saute-sweat", "broth lesson" to "broth", "stock lesson" to "stock", "mayonnaise lesson" to "mayonnaise",
            "eggs three ways lesson" to "eggs-three-ways")
        val ahead = mutableListOf<String>()
        for (id in IDS + IDS2) {
            val r = Recipes.of(id)
            val words = (r.steps.indices.flatMap { Talks.of(r).tips(r, it) } + r.steps.map { it.text }).joinToString(" ")
            for ((name, other) in names) if (name in words && order.indexOf(other) > order.indexOf(id)) ahead += "$id names $other"
        }
        assertEquals(listOf("poach names broth", "roast-chicken names stock"), ahead.sorted())
    }

    @Test fun theSkillsRoadIsSevenNamedLevels() {
        val road = Courses.path(Subject.COOKING)
        assertEquals(7, road.levels.size)
        assertEquals(listOf("First moves", "Water and steam", "Eggs, batter and dough", "Browning and crisping", "Pan and flour sauces",
            "Whisked and blended sauces", "Low and slow"), road.levels.map { it.title })
        for (lv in road.levels) {
            assertTrue("${lv.title}: one line", lv.about.isNotBlank() && '\n' !in lv.about && lv.about.endsWith("."))
            assertTrue("${lv.title}: 5 to 7 lessons", lv.lessons.size in 5..7)
        }
        // The gallery and Today count the whole road, the dinners never.
        assertEquals("0 of 40 lessons", road.progressLine({ false }, { false }))
        assertEquals("16 of 40 lessons", road.progressLine({ it.removePrefix(COOK_PREFIX) in OLD16 }, { false }))
        // Progress kept for the old 16: each id is on the road still, and Start goes to the first one not done.
        for (id in OLD16) assertNotNull(id, road.lesson(COOK_PREFIX + id))
        assertEquals("cook-knife-cuts", road.next { false }?.id)
        assertEquals("with the old 16 done, Start is the first new lesson", "cook-garlic-ginger-herbs", road.next { it.removePrefix(COOK_PREFIX) in OLD16 }?.id)
        // Next lesson runs on from one level into the next, and past the last skill there is none.
        assertEquals("cook-rice", road.after(road.lesson("cook-caramelised-onions")!!)?.id)
        assertEquals("cook-braise", road.levels.last().lessons.last().id)
        assertNull(road.after(road.lesson("cook-braise")!!))
        assertEquals("a replay passes over what is done", "cook-crisp-skin-fish",
            road.after(road.lesson("cook-searing")!!) { it.removePrefix(COOK_PREFIX) in OLD16 }?.id)
        // A dinner is on no level and leads on to nothing; its "New to ...?" link opens the skill's own lesson.
        val dinner = Courses.lesson("cook-salmon-lemon-rice")!!
        assertNull(road.levelOf(dinner))
        assertNull(road.after(dinner))
        for (chip in Kitchen.skillsOf(Recipes.of("salmon-lemon-rice"))) assertNotNull(chip.recipeId, road.lesson(COOK_PREFIX + chip.recipeId))
        // Every new lesson is found by id (a debug route, a screen restored after a fold).
        for (id in IDS2) assertEquals(id, "cook-$id", Courses.lesson("cook-$id")?.id)
    }

    @Test fun theLessonsSayTheSafeThings() {
        fun all(id: String) = Recipes.of(id).steps.joinToString(" ") { it.text + " " + it.chat }
        assertTrue("broth: the chicken's safe temperature", "74 degrees Celsius" in all("broth") && "165 Fahrenheit" in all("broth"))
        assertTrue("broth: how it differs from stock", "Stock" in all("broth") && "broth" in all("broth"))
        assertTrue("broth: cooled and chilled within two hours", "within two hours" in all("broth"))
        assertTrue("mayonnaise: the raw egg caution leads", Recipes.of("mayonnaise").steps[0].text.let { "pasteurised" in it && "pregnant" in it })
        assertTrue("mayonnaise: kept cold for two days at most", "two days" in all("mayonnaise"))
        // 2.32.0: chicken is checked at 74 C wherever a lesson cooks it.
        for (id in listOf("poach", "brine-marinate", "breaded-cutlet", "stir-fry", "roast-chicken")) {
            val r = Recipes.of(id)
            assertTrue("$id: the chicken's safe temperature", r.steps.indices.any { i -> "74 degrees" in r.steps[i].text || Talks.of(r).tips(r, i).any { "74 degrees" in it } })
        }
    }

    @Test fun dinnersThatDoTheMoveShowItsChip() {
        fun skills(id: String) = Kitchen.skillsOf(Recipes.of(id)).map { it.recipeId }
        for (r in Recipes.all.filter { !it.skill }) println("chips: ${r.id} ${skills(r.id)}")
        assertTrue("tomato-sauce" in skills("shakshuka"))
        assertTrue("pasta-water" in skills("garlic-tomato-spaghetti"))
        assertTrue("roast-vegetables" in skills("cod-tomato-olive-beans"))
        // 2.32.0: the dinners that make a new lesson's move.
        assertTrue("crisp-skin-fish" in skills("salmon-lemon-rice"))
        assertTrue("blanch-steam" in skills("lemon-garlic-chicken-beans"))
        assertTrue("curry-base" in skills("chickpea-spinach-curry"))
        // The two with no chip: a dish pours broth in, and every dish tastes and salts.
        for (r in Recipes.all.filter { !it.skill }) assertTrue(r.id, skills(r.id).none { it == "broth" || it == "season-to-taste" })
        // A chip's lesson is a skill on the road.
        for (r in Recipes.all.filter { !it.skill }) for (s in skills(r.id)) assertTrue(s, Recipes.of(s).skill)
    }
}
