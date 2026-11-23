package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.playground.Game
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** Every bundled recipe parses, is listed, and becomes a two-step `cook-<id>` lesson; a bad file names its file and field. */
class RecipeTest {
    companion object {
        val DIR = File("src/main/assets/cooking")
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File(DIR, it).readText() } }
    }

    @Test fun everyFileIsListedAndEveryIdHasAFile() {
        val files = DIR.listFiles { f -> f.extension == "json" && !f.name.startsWith("coach_") }!!.map { it.nameWithoutExtension }.toSet()
        assertEquals("assets/cooking files vs Recipes.BUNDLED", files, Recipes.BUNDLED.toSet())
        assertEquals("ids listed once", Recipes.BUNDLED.size, Recipes.BUNDLED.toSet().size)
    }

    @Test fun everyRecipeParsesWithSaneTimes() {
        for (r in Recipes.all) {
            assertTrue("${r.id}: steps", r.steps.isNotEmpty())
            r.steps.forEachIndexed { i, s ->
                assertTrue("${r.id} step ${i + 1}: a check-in comes before the step is twice over", s.checkIn == 0 || s.seconds == 0 || s.checkIn <= 2 * s.seconds)
                // 2.22: the chatty lines are said while the recogniser waits, but never one it would take for a command.
                for (l in listOf(s.chat, s.ask).filter(String::isNotBlank))
                    assertTrue("${r.id} step ${i + 1}: \"$l\" holds a command", CookCommand.of(l).let { it == null || it == CookCommand.YES || it == CookCommand.NOT_YET })
                if (s.ask.isNotBlank()) assertTrue("${r.id} step ${i + 1}: an ask is a question", s.ask.trimEnd().endsWith("?"))
            }
            if (!r.skill) assertTrue("${r.id}: a dinner serves someone", r.serves >= 1)
        }
    }

    /** 2.22.1: a dish's steps say "half the butter", "the water", never an amount: only the ingredients scale with the servings. */
    @Test fun aDishsStepsNameNoAmount() {
        val amount = Regex("""\b(\d+|a|one|two|three|half a|one and a half)\s+(cups?|tablespoons?|teaspoons?|g|ml|litres?|tins?)\b""",RegexOption.IGNORE_CASE)
        for (r in Recipes.all.filter { !it.skill }) r.steps.forEachIndexed { i, s ->
            assertTrue("${r.id} step ${i + 1}: \"${s.text}\" names an amount the servings can't scale", amount.find(s.text) == null)
        }
    }

    @Test fun theCourseIsSkillsThenDinnersEachTwoSteps() {
        val course = cookingCourse(Recipes.all)
        // 2.32.0: the skills in their seven levels (SKILL_GROUPS), then the dinners; no skill is left for "More skills".
        assertEquals(SKILL_GROUPS.map { it.id } + COOK_DINNERS_ID, course.map { it.id })
        // 2.20 merge: the content agent's 16, eight skills then eight dinners (the proof recipes are gone); 2.23: four light dinners;
        // cook-basics: eight more skills; 2.32.0: 24 more (cook-basics2).
        // cook-basics3: five more groups after the seven, 30 more skills.
        assertEquals(listOf(6, 6, 5, 7, 6, 5, 5, 7, 4, 9, 5, 5, 12), course.map { it.lessons.size })
        assertEquals(70, course.dropLast(1).sumOf { it.lessons.size })
        assertTrue(course[2].lessons.any { it.id == "cook-eggs-three-ways" })
        for (lv in course) for (l in lv.lessons) {
            assertTrue(l.id.startsWith(COOK_PREFIX))
            assertEquals(2, l.steps.size)
            assertEquals(StepKind.READ, l.steps[0].kind)
            assertTrue("${l.id}: ingredients as scenes", l.steps[0].scenes.isNotEmpty())
            assertEquals(Game.CookSession(recipeIdOf(l.id)!!), l.steps[1].game)
            assertTrue("2.20 merge: a game step carries no exercise (ui/Subjects.kt draws the session)", l.steps[1].exercise == null)
        }
        // Every ingredient is said in some scene.
        val eggs = course[2].lessons.first { it.id == "cook-eggs-three-ways" }
        Recipes.of("eggs-three-ways").ingredients.forEach { ing -> assertTrue(ing, eggs.steps[0].text.contains(ing.replaceFirstChar(Char::lowercase))) }
    }

    private fun bad(json: String, file: String = "x.json"): String =
        try { Recipes.parse(file, json); fail("parsed: $json"); "" } catch (e: IllegalArgumentException) { e.message!! }

    @Test fun strictErrorsNameTheFileAndTheField() {
        val ok = """{"id":"x","title":"T","serves":2,"minutes":10,"ingredients":["a"],"steps":[{"text":"s","seconds":5}]}"""
        assertEquals("x", Recipes.parse("x.json", ok).id)
        assertEquals("cooking/y.json: id: \"x\" is not the file's name", bad(ok, "y.json"))
        fun starts(prefix: String, msg: String) = assertTrue(msg, msg.startsWith(prefix))
        starts("cooking/x.json: serves: missing", bad(ok.replace("\"serves\":2,", "")))
        starts("cooking/x.json: steps[0].seconds: expected a whole number", bad(ok.replace("\"seconds\":5", "\"seconds\":\"5\"")))
        starts("cooking/x.json: steps[0].secs: unknown field", bad(ok.replace("\"seconds\":5", "\"secs\":5")))
        starts("cooking/x.json: steps[0].timer: a timer needs seconds", bad(ok.replace("\"seconds\":5", "\"timer\":true")))
        starts("cooking/x.json: serve: unknown field", bad(ok.replace("\"minutes\":10", "\"minutes\":10,\"serve\":1")))
        starts("cooking/x.json: ingredients: empty", bad(ok.replace("[\"a\"]", "[]")))
        starts("cooking/x.json: (file): not JSON", bad("{oops"))
        // A skill needs no serves.
        assertEquals(0, Recipes.parse("x.json", ok.replace("\"serves\":2,", "\"skill\":true,")).serves)
        // 2.21: shelves, category, pairing, allergens; a bundled file's shelf must be one Tonight has, and a skill is a skill.
        val full = Recipes.parse("x.json", ok.replace("\"minutes\":10", "\"minutes\":10,\"shelves\":[\"comfort\"],\"category\":\"dessert\",\"pairing\":\"Tea, a slow song\",\"allergens\":[\"milk\"]"))
        assertEquals(listOf("comfort"), full.shelves)
        assertEquals("dessert", full.category)
        assertEquals(listOf("milk"), full.allergens)
        assertEquals("dinner", Recipes.parse("x.json", ok).category)
        starts("cooking/x.json: shelves: \"trending\" is not a shelf", bad(ok.replace("\"minutes\":10", "\"minutes\":10,\"shelves\":[\"trending\"]")))
        starts("cooking/x.json: category: \"brunch\" is not one of", bad(ok.replace("\"minutes\":10", "\"minutes\":10,\"category\":\"brunch\"")))
        // cook-lunch: lunch is a kind of dish, bundled or remote.
        assertEquals("lunch", Recipes.parse("x.json", ok.replace("\"minutes\":10", "\"minutes\":10,\"category\":\"lunch\"")).category)
        assertEquals("lunch", Recipes.parse("r", ok.replace("\"minutes\":10", "\"minutes\":10,\"category\":\"lunch\""), remote = true, id = "x").category)
        assertEquals(listOf("breakfast", "lunch", "dinner", "side", "snack", "dessert", "drink"), Recipes.CATEGORIES)
        starts("cooking/x.json: category: a skill's category is skill", bad(ok.replace("\"serves\":2,", "\"skill\":true,\"category\":\"snack\",")))
        assertEquals(390, Recipes.parse("x.json", ok.replace("\"minutes\":10", "\"minutes\":10,\"calories\":390")).calories)
        starts("cooking/x.json: photos: unknown field", bad(ok.replace("\"minutes\":10", "\"minutes\":10,\"photos\":{}")))
        // A remote recipe drops the shelves it does not know and may not point a photo outside its folder.
        assertEquals(emptyList<String>(), Recipes.parse("r", ok.replace("\"minutes\":10", "\"minutes\":10,\"shelves\":[\"trending\"]"), remote = true, id = "x").shelves)
        starts("cooking/r: photos.0: expected a plain relative path", (runCatching {
            Recipes.parse("r", ok.replace("\"minutes\":10", "\"minutes\":10,\"photos\":{\"0\":\"../../x.webp\"}"), remote = true, id = "x")
        }.exceptionOrNull()!!.message!!))
    }
}
