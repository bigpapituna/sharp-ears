package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson

/*
 * Packs (2.20, docs/PACKS-PLAN.md "Cooking"): a recipe is a guided session, not a graded course. One file per recipe,
 * assets/cooking/<id>.json, read strictly: a bad file fails loudly with its name and the field, so the content agent's
 * JVM test (RecipeTest) catches it before the app does.
 */

// assets/cooking/<id>.json, one per recipe
data class Recipe(val id: String, val title: String, val serves: Int, val minutes: Int, val ingredients: List<String>,
                  val steps: List<CookStep>, val skill: Boolean = false)
data class CookStep(val text: String, val seconds: Int = 0, val timer: Boolean = false, val checkIn: Int = 0)
// seconds: expected time at the step (0 = untimed). timer: the step runs a kitchen timer the coach announces at the end.
// checkIn: seconds of silence before the coach asks whether you're still there (0 = never).

object Recipes {
    /**
     * Every bundled recipe's id, in the order the course lists them (skills and dinners are split by `skill`). A new file in
     * assets/cooking needs its id here; RecipeTest fails on a file not listed and an id with no file. Files named coach_*.json
     * (the coach's rewrites, {"key","orig","coach"} rows) are not recipes and are never listed.
     */
    val BUNDLED: List<String> = listOf(
        // Skills, in the plan's order (docs/PACKS-PLAN.md "Cooking").
        "knife-cuts", "pan-heat", "eggs-three-ways", "pan-sauce", "stock", "vinaigrette", "rice", "searing",
        // Dinners, the quick and familiar first, the long simmer last.
        "garlic-tomato-spaghetti", "shakshuka", "potato-onion-frittata", "salmon-lemon-rice", "parmesan-risotto",
        "steak-pan-sauce-greens", "lemon-chicken-potatoes", "beef-bolognese",
    )

    /** Where the files come from: MainActivity binds the app's assets ("cooking/<id>.json" -> its text); a test binds the folder. */
    @Volatile var read: ((String) -> String)? = null

    /** The bundled recipes, read once. */
    val all: List<Recipe> by lazy {
        // Unbound only in a JVM test (MainActivity binds the app's assets at launch): the tests run in app/, beside the files.
        val r = read ?: { f -> java.io.File("src/main/assets/cooking/$f").readText() }
        BUNDLED.map { id -> "$id.json".let { f -> parse(f, r(f)) } }
    }

    fun of(id: String): Recipe = all.firstOrNull { it.id == id } ?: error("no bundled recipe \"$id\" (Recipes.BUNDLED)")

    /**
     * 2.20.2: assets/cooking/clips.json ({recipeId: {stepIndex: "<file>.mp4"}}, written by scripts/encode_clips.py), the steps
     * whose photo gives way to a streamed clip. Not a recipe: RecipeTest skips it like coach_*.json.
     */
    val clips: Map<String, Map<Int, String>> by lazy {
        val r = read ?: { f -> java.io.File("src/main/assets/cooking/$f").readText() }
        (MiniJson.read(r("clips.json")) as Map<*, *>).entries.associate { (id, steps) ->
            id as String to (steps as Map<*, *>).entries.associate { (i, f) -> (i as String).toInt() to f as String }
        }
    }

    /** Where [recipeId]'s step [index] clip streams from: null without a clip or without a media host ([base] empty). */
    fun clipUrl(base: String, recipeId: String, index: Int): String? =
        clips[recipeId]?.get(index)?.takeIf { base.isNotEmpty() }?.let { "${base}cooking/$it" }

    private val TOP = setOf("id", "title", "serves", "minutes", "ingredients", "steps", "skill")
    private val STEP = setOf("text", "seconds", "timer", "checkIn")

    /**
     * Reads one recipe file ([file] is its name, "eggs.json", for the messages). Strict: unknown fields, a wrong type, an id
     * that is not the file's name, an empty list, a timer with no time, a dinner without `serves` are all errors naming
     * "cooking/<file>: <field>".
     */
    fun parse(file: String, json: String): Recipe {
        fun fail(field: String, why: String): Nothing = throw IllegalArgumentException("cooking/$file: $field: $why")
        val root = runCatching { MiniJson.read(json) }.getOrElse { fail("(file)", "not JSON (${it.message})") } as? Map<*, *>
            ?: fail("(file)", "expected an object")
        (root.keys - TOP).firstOrNull()?.let { fail("$it", "unknown field (fields: ${TOP.joinToString()})") }
        fun str(m: Map<*, *>, k: String, at: String): String = when (val v = m[k]) {
            null -> fail(at, "missing")
            is String -> v.trim().ifEmpty { fail(at, "empty") }
            else -> fail(at, "expected text")
        }
        fun int(m: Map<*, *>, k: String, at: String, default: Int?): Int = when (val v = m[k]) {
            null -> default ?: fail(at, "missing")
            is Long -> v.toInt().takeIf { it >= 0 } ?: fail(at, "must be 0 or more")
            else -> fail(at, "expected a whole number")
        }
        fun bool(m: Map<*, *>, k: String, at: String): Boolean = when (val v = m[k]) {
            null -> false
            is Boolean -> v
            else -> fail(at, "expected true or false")
        }
        fun list(k: String): List<*> = (root[k] ?: fail(k, "missing")) as? List<*> ?: fail(k, "expected a list")

        val id = str(root, "id", "id")
        if ("$id.json" != file) fail("id", "\"$id\" is not the file's name")
        val skill = bool(root, "skill", "skill")
        val serves = int(root, "serves", "serves", if (skill) 0 else null)
        if (!skill && serves < 1) fail("serves", "a dinner serves at least 1")
        val ingredients = list("ingredients").mapIndexed { i, v ->
            (v as? String)?.trim()?.ifEmpty { null } ?: fail("ingredients[$i]", "expected text")
        }.ifEmpty { fail("ingredients", "empty") }
        val steps = list("steps").mapIndexed { i, v ->
            val at = "steps[$i]"
            val m = v as? Map<*, *> ?: fail(at, "expected an object")
            (m.keys - STEP).firstOrNull()?.let { fail("$at.$it", "unknown field (fields: ${STEP.joinToString()})") }
            val step = CookStep(str(m, "text", "$at.text"), int(m, "seconds", "$at.seconds", 0), bool(m, "timer", "$at.timer"),
                int(m, "checkIn", "$at.checkIn", 0))
            if (step.timer && step.seconds == 0) fail("$at.timer", "a timer needs seconds")
            step
        }.ifEmpty { fail("steps", "empty") }
        return Recipe(id, str(root, "title", "title"), serves, int(root, "minutes", "minutes", null), ingredients, steps, skill)
    }
}
