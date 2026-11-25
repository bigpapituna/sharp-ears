package com.bigpapituna.sharpears.engine

import com.bigpapituna.sharpears.engine.chess.COURSE_CHESS
import com.bigpapituna.sharpears.engine.playground.Game
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * The packs content: every cooking recipe parses and is well formed, every pantry chip is some dinner's ingredient, and the
 * chess course has unique prefixed ids and only the puzzle themes the puzzle set can serve (docs/PACKS-PLAN.md).
 */
class CourseContentTest {
    private val cooking = File("src/main/assets/cooking")
    private val themes = setOf("mateIn1", "mateIn2", "fork", "pin", "skewer", "discoveredAttack", "backRankMate", "hangingPiece", "opening", "endgame")
    private val chips = listOf("chicken", "eggs", "pasta", "rice", "tomatoes", "garlic", "onion", "cheese", "butter", "lemon", "fish", "beef", "potatoes", "greens")

    private class Recipe(val file: String, val map: Map<*, *>) {
        val id get() = map["id"] as String
        val skill get() = map["skill"] as Boolean
        val ingredients get() = (map["ingredients"] as List<*>).map { it as String }
        val steps get() = (map["steps"] as List<*>).map { it as Map<*, *> }
    }

    /** Every recipe file; coach_cooking.json beside them is the coach rewrite, not a recipe (cook-hosted: clips.json is on the host now). */
    private val recipes: List<Recipe> by lazy {
        val files = cooking.listFiles { f -> f.extension == "json" && f.nameWithoutExtension != "coach_cooking" }!!.sortedBy { it.name }
        files.map { Recipe(it.name, MiniJson.read(it.readText()) as Map<*, *>) }
    }

    @Test fun recipesHaveTheirFields() {
        assertEquals("70 skills and 12 dinners (2.23: four light ones; cook-basics: eight more skills; 2.32.0: 24 more; cook-basics3: 30 more)", 70 to 12, recipes.count { it.skill } to recipes.count { !it.skill })
        for (r in recipes) {
            for (k in listOf("id", "title", "serves", "minutes", "ingredients", "skill", "steps")) assertTrue("${r.file} lacks $k", k in r.map)
            assertEquals("id is the file name", r.file.removeSuffix(".json"), r.id)
            assertTrue("${r.file} title", (r.map["title"] as String).isNotBlank())
            assertTrue("${r.file} minutes", (r.map["minutes"] as Long) > 0)
            if (r.skill) assertEquals("${r.id}: a skill has no serves", 0L, r.map["serves"])
            else {
                assertTrue("${r.id}: serves", (r.map["serves"] as Long) > 0)
                assertTrue("${r.id}: 4 to 10 ingredients, has ${r.ingredients.size}", r.ingredients.size in 4..10)
            }
            assertTrue("${r.id}: 6 to 15 steps, has ${r.steps.size}", r.steps.size in 6..15)
            assertTrue("${r.id}: ingredients not blank", r.ingredients.all { it.isNotBlank() })
            for ((i, s) in r.steps.withIndex()) {
                val at = "${r.id} step ${i + 1}"
                for (k in listOf("text", "seconds", "timer", "checkIn")) assertTrue("$at lacks $k", k in s)
                val text = s["text"] as String
                assertTrue("$at: text", text.isNotBlank())
                assertFalse("$at: no exclamation marks in instructions", '!' in text)
                val seconds = s["seconds"] as Long
                assertTrue("$at: seconds >= 0", seconds >= 0)
                assertTrue("$at: timer is a boolean", s["timer"] is Boolean)
                val checkIn = s["checkIn"] as Long
                assertTrue("$at: checkIn >= 0", checkIn >= 0)
                if (seconds > 300) assertEquals("$at: a step over 300 s checks in at 120", 120L, checkIn)
                if (s["timer"] == true) assertTrue("$at: a timer step has a duration", seconds > 0)
            }
        }
    }

    @Test fun recipeIdsAreUnique() {
        val ids = recipes.map { it.id }
        assertEquals("duplicate recipe ids: ${ids.groupBy { it }.filterValues { it.size > 1 }.keys}", ids.size, ids.toSet().size)
    }

    @Test fun everyPantryChipIsADinnersIngredient() {
        val dinners = recipes.filter { !it.skill }
        for (chip in chips) assertTrue("no dinner uses $chip", dinners.any { d -> d.ingredients.any { chip in it.lowercase() } })
    }

    @Test fun coachFileCoversEveryStepWithTheSpokenKey() {
        val rows = (MiniJson.read(File("src/afterdark/coach/coach_cooking.json").readText()) as List<*>).map { it as Map<*, *> }
        val byKey = rows.associateBy { it["key"] as String }
        assertEquals("one row per key", rows.size, byKey.size)
        for (r in recipes) for (s in r.steps) {
            val text = s["text"] as String
            val row = byKey[sha1Key(text)]
            assertTrue("${r.id}: no coach row for \"$text\"", row != null)
            assertEquals(text, row!!["orig"])
            val coach = row["coach"] as String
            assertTrue("coach line starts with a delivery tag: $coach", Regex("^\\[[a-z ]+] ").containsMatchIn(coach))
            assertFalse("no exclamation marks: $coach", '!' in coach)
            assertTrue("the coach line keeps the instruction: $coach", text in coach)
        }
    }

    // SpokenCatalog.key, kept here so the check does not touch the app's voice code.
    private fun sha1Key(text: String): String {
        val normal = text.replace(Regex("\\s+"), " ").trim()
        assertEquals(SpokenCatalog.key(text), MessageDigest.getInstance("SHA-1").digest(normal.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }.take(16))
        return SpokenCatalog.key(text)
    }

    @Test fun chessCourseShape() {
        val lessons = COURSE_CHESS.flatMap { it.lessons }
        assertEquals("20 lessons", 20, lessons.size)
        assertEquals("4 levels", 4, COURSE_CHESS.size)
        val ids = lessons.map { it.id }
        assertEquals("duplicate chess lesson ids", ids.size, ids.toSet().size)
        assertTrue("every lesson id starts with chess-", ids.all { it.startsWith("chess-") })
        for (l in lessons) {
            assertTrue("${l.id}: title", l.title.isNotBlank())
            assertTrue("${l.id}: a one-sentence summary", l.summary.isNotBlank() && l.summary.count { it == '.' } <= 1 && '!' !in l.summary)
            assertTrue("${l.id}: starts with a READ", l.steps.first().kind == StepKind.READ)
            for (s in l.steps) {
                assertFalse("${l.id}: no exclamation marks: ${s.text}", '!' in s.text)
                when (s.kind) {
                    StepKind.READ -> assertTrue("${l.id}: a READ step has scenes", s.scenes.isNotEmpty() && s.scenes.all { it.caption.isNotBlank() })
                    StepKind.PLAY -> {
                        assertTrue("${l.id}: a game step carries a chess game", s.game is Game.ChessPuzzle || s.game is Game.ChessReach)
                        assertEquals("${l.id}: a game step has no exercise", null, s.exercise)
                    }
                    else -> error("${l.id}: unexpected step kind ${s.kind}")
                }
            }
        }
    }

    @Test fun chessPuzzleThemesAndBands() {
        val games = COURSE_CHESS.flatMap { it.lessons }.flatMap { it.steps }.mapNotNull { it.game }
        val puzzles = games.filterIsInstance<Game.ChessPuzzle>()
        assertTrue(puzzles.isNotEmpty())
        for (p in puzzles) {
            assertTrue("unknown puzzle theme ${p.theme}", p.theme in themes)
            assertTrue("rating band ${p.rating}", !p.rating.isEmpty() && p.rating.first >= 400 && p.rating.last <= 1400)
            assertTrue("count ${p.count}", p.count in 1..10)
        }
        assertTrue("every theme is taught", puzzles.map { it.theme }.toSet() == themes)
        for (r in games.filterIsInstance<Game.ChessReach>()) {
            assertTrue("piece ${r.piece}", r.piece in listOf("K", "Q", "R", "B", "N", "P"))
            assertTrue("square ${r.from}", Regex("^[a-h][1-8]$").matches(r.from))
        }
    }
}
