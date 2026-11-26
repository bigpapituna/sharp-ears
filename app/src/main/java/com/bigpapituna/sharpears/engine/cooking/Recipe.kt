package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson

/*
 * Packs (2.20, docs/PACKS-PLAN.md "Cooking"): a recipe is a guided session, not a graded course. One file per recipe,
 * assets/cooking/<id>.json, read strictly: a bad file fails loudly with its name and the field, so the content agent's
 * JVM test (RecipeTest) catches it before the app does.
 */

// assets/cooking/<id>.json, one per recipe
data class Recipe(val id: String, val title: String, val serves: Int, val minutes: Int, val ingredients: List<String>,
                  val steps: List<CookStep>, val skill: Boolean = false,
                  /** 2.21: Tonight's shelves it sits on ([Recipes.SHELVES]); "Under 30 minutes" is worked out from [minutes]. */
                  val shelves: List<String> = emptyList(),
                  /** 2.21: a drink and a song mood for the table ("A glass of pinot noir, something slow with a piano"). */
                  val pairing: String? = null,
                  /** 2.21: "skill" for a skill, else one of [Recipes.CATEGORIES] ("dinner" when the file says none). */
                  val category: String = if (skill) "skill" else "dinner",
                  /** 2.21, a Trending recipe only: step index to its photo's path on the media host. */
                  val photos: Map<Int, String> = emptyMap(),
                  /** 2.21, a Trending recipe only: step index to its clip's path on the media host. */
                  val clips: Map<Int, String> = emptyMap(),
                  /** 2.21: what it contains for the allergic ("milk", "may contain nuts"), shown on the recipe page. */
                  val allergens: List<String> = emptyList(),
                  /** 2.21, Trending: the trend it comes from ("the viral yogurt tiramisu trend"). */
                  val inspiredBy: String? = null,
                  /** 2.23: about how many calories a serving has (0 = not known); "Under 500 calories" is worked out from it. */
                  val calories: Int = 0,
                  /**
                   * cook-find: the file says what it contains ("allergens" is there, even as []): an empty [allergens] is then "none of
                   * them". A file without it (a library recipe never labelled; since cook-safety every built-in dinner has one) is not labelled: its allergens are unknown, never "none".
                   */
                  val allergensLabelled: Boolean = false,
                  /** cook-filters: its cuisine, a key of [Cuisines.ALL] ("thai"), or null; read it through [Cuisines.of]. */
                  val cuisine: String? = null)
data class CookStep(val text: String, val seconds: Int = 0, val timer: Boolean = false, val checkIn: Int = 0,
                    val chat: String = "", val ask: String = "", val taste: Boolean? = null)
// seconds: expected time at the step (0 = untimed). timer: the step runs a kitchen timer the coach announces at the end.
// checkIn: seconds of silence before the coach asks whether you're still there (0 = never).
// 2.22, CookTalk.CHATTY only: chat, said after the step's text; ask, a yes / not yet question on whether the step is ready.
// 2.30.0, taste: the cook-play taste card on this step (true) or never (false); absent, its words decide (CookPlay.asksToTaste).
// Bundled recipes only: an installed older app reads a remote recipe.json strictly and would drop one carrying it.

object Recipes {
    /**
     * Every bundled recipe's id, in the order the course lists them (skills and dinners are split by `skill`). A new file in
     * assets/cooking needs its id here; RecipeTest fails on a file not listed and an id with no file. Files named coach_*.json
     * (the coach's rewrites, {"key","orig","coach"} rows) are not recipes and are never listed.
     */
    val BUNDLED: List<String> = listOf(
        // Skills, in the road's order: 2.32.0, the seven levels of SKILL_GROUPS (CourseCooking.kt, docs/basics-road.md); cook-basics3,
        // five more groups after them (docs/basics-road-3.md).
        *SKILL_GROUPS.flatMap { it.ids }.toTypedArray(),
        // Dinners, the quick and familiar first, the long simmer last.
        "garlic-tomato-spaghetti", "shakshuka", "potato-onion-frittata", "salmon-lemon-rice", "parmesan-risotto",
        "steak-pan-sauce-greens", "lemon-chicken-potatoes", "beef-bolognese",
        // 2.23: the light ones, each under 500 calories a serving.
        "lemon-garlic-chicken-beans", "cod-tomato-olive-beans", "chickpea-spinach-curry", "turkey-lettuce-cups",
    )

    /** Where the files come from: MainActivity binds the app's assets ("cooking/<id>.json" -> its text); a test binds the folder. */
    @Volatile var read: ((String) -> String)? = null

    /** The bundled recipes, read once. */
    val all: List<Recipe> by lazy {
        // Unbound only in a JVM test (MainActivity binds the app's assets at launch): the tests run in app/, beside the files.
        val r = read ?: { f -> java.io.File("src/main/assets/cooking/$f").readText() }
        BUNDLED.map { id -> "$id.json".let { f -> parse(f, r(f)) } }
    }

    fun of(id: String): Recipe = find(id) ?: error("no recipe \"$id\" (Recipes.BUNDLED, or a Trending one)")

    /**
     * 2.21: the Trending recipes read so far (ui/cooking/Trending.kt puts each one here as it arrives); [remoteRead] reads one
     * kept on disk from an earlier start, for a lesson restored before the feed has loaded.
     */
    val remote = java.util.concurrent.ConcurrentHashMap<String, Recipe>()
    @Volatile var remoteRead: ((String) -> Recipe?)? = null

    /** A bundled recipe, else a Trending one; null for neither. */
    fun find(id: String): Recipe? = all.firstOrNull { it.id == id } ?: remote[id] ?: remoteRead?.invoke(id)?.also { remote[id] = it }

    /**
     * cook-hosted: the built-in recipes' step clips, {recipeId: {stepIndex: path on the media host}}, from the host's
     * cooking/clips.json (engine/cooking/HostedClips.kt; ui/cooking/Media.kt ClipFeed sets it). Empty until it is read, and
     * for good with no media host or no kept copy offline: every step then shows its photo.
     */
    @Volatile var clips: Map<String, Map<Int, String>> = emptyMap()

    /**
     * Where [recipeId]'s step [index] clip streams from: null without a clip or without a media host ([base] empty). A Trending
     * or library recipe names its own clip paths (2.21); a built-in one's are in [clips].
     */
    fun clipUrl(base: String, recipeId: String, index: Int): String? = if (base.isEmpty()) null else clipPath(recipeId, index)?.let { base + it }

    /** cook-find: [recipeId]'s step [index] clip as a path on the media host (and in its mirror, once downloaded), or null. */
    fun clipPath(recipeId: String, index: Int): String? {
        remote[recipeId]?.let { r -> return r.clips[index] }
        return clips[recipeId]?.get(index)
    }

    /** 2.21: Tonight's tagged shelves (engine/cooking/Kitchen.kt Shelf); a Trending recipe's unknown ones are dropped. */
    val SHELVES = listOf("date-night", "comfort", "impress")
    /**
     * 2.21: what a dish is (a skill's category is "skill"), in the order Trending's chips, Tonight's kind shelves and the
     * picker's kinds show them. cook-lunch: "lunch" added (Roy, 2026-11-23), and the meals in the day's order (Breakfast, Lunch,
     * Dinners, then the rest). An older version drops a library or Trending entry whose category it does not know, that entry
     * alone (TrendingManifest.parse), so a "lunch" recipe on the host never costs an older phone the rest of the library.
     */
    val CATEGORIES = listOf("breakfast", "lunch", "dinner", "side", "snack", "dessert", "drink")

    /** A path on the media host read from a remote file: relative, plain characters, no way out of the folder it is kept in. */
    fun safePath(p: String): Boolean = Regex("[a-z0-9][a-z0-9/_.-]*").matches(p) && ".." !in p && "//" !in p

    private val TOP = setOf("id", "title", "serves", "minutes", "ingredients", "steps", "skill", "shelves", "pairing", "category", "allergens", "inspiredBy", "calories", "cuisine")
    private val REMOTE = setOf("photos", "clips")
    private val STEP = setOf("text", "seconds", "timer", "checkIn", "chat", "ask")

    /**
     * Reads one recipe file ([file] is its name, "eggs.json", for the messages). Strict: unknown fields, a wrong type, an id
     * that is not the file's name, an empty list, a timer with no time, a dinner without `serves` are all errors naming
     * "cooking/<file>: <field>". 2.21: a [remote] file (a Trending recipe.json, whose id must be [id]) may also carry "photos"
     * and "clips" ({"<step index>": "<path on the media host>"}), and a shelf it names that this version does not know is dropped.
     * 2.30.0: a bundled file's step may carry "taste" (CookStep.taste); a remote one may not.
     */
    fun parse(file: String, json: String, remote: Boolean = false, id: String = file.removeSuffix(".json")): Recipe {
        fun fail(field: String, why: String): Nothing = throw IllegalArgumentException("cooking/$file: $field: $why")
        val root = runCatching { MiniJson.read(json) }.getOrElse { fail("(file)", "not JSON (${it.message})") } as? Map<*, *>
            ?: fail("(file)", "expected an object")
        val top = if (remote) TOP + REMOTE else TOP
        (root.keys - top).firstOrNull()?.let { fail("$it", "unknown field (fields: ${top.joinToString()})") }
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

        val rid = str(root, "id", "id")
        if (rid != id) fail("id", "\"$rid\" is not " + if (remote) "the manifest's id \"$id\"" else "the file's name")
        val skill = bool(root, "skill", "skill")
        val serves = int(root, "serves", "serves", if (skill) 0 else null)
        if (!skill && serves < 1) fail("serves", "a dinner serves at least 1")
        val ingredients = list("ingredients").mapIndexed { i, v ->
            (v as? String)?.trim()?.ifEmpty { null } ?: fail("ingredients[$i]", "expected text")
        }.ifEmpty { fail("ingredients", "empty") }
        val steps = list("steps").mapIndexed { i, v ->
            val at = "steps[$i]"
            val m = v as? Map<*, *> ?: fail(at, "expected an object")
            val fields = if (remote) STEP else STEP + "taste"
            (m.keys - fields).firstOrNull()?.let { fail("$at.$it", "unknown field (fields: ${fields.joinToString()})") }
            val step = CookStep(str(m, "text", "$at.text"), int(m, "seconds", "$at.seconds", 0), bool(m, "timer", "$at.timer"),
                int(m, "checkIn", "$at.checkIn", 0), if (m["chat"] == null) "" else str(m, "chat", "$at.chat"),
                if (m["ask"] == null) "" else str(m, "ask", "$at.ask"),
                if (m["taste"] == null) null else bool(m, "taste", "$at.taste"))
            if (step.timer && step.seconds == 0) fail("$at.timer", "a timer needs seconds")
            step
        }.ifEmpty { fail("steps", "empty") }
        fun texts(k: String): List<String> = (root[k] ?: emptyList<Any>()).let { it as? List<*> ?: fail(k, "expected a list") }
            .mapIndexed { i, v -> (v as? String)?.trim()?.ifEmpty { null } ?: fail("$k[$i]", "expected text") }
        // A Trending recipe's shelves may name ones this version does not have ("trending", its category): those are dropped.
        val shelves = texts("shelves").filter { it in SHELVES || if (remote) false else fail("shelves", "\"$it\" is not a shelf (${SHELVES.joinToString()})") }
        fun opt(k: String) = if (root[k] == null) null else str(root, k, k)
        val category = opt("category") ?: if (skill) "skill" else "dinner"
        if (skill && category != "skill") fail("category", "a skill's category is skill")
        if (!skill && category !in CATEGORIES) fail("category", "\"$category\" is not one of ${CATEGORIES.joinToString()}")
        fun paths(k: String): Map<Int, String> = (root[k] ?: emptyMap<String, Any>()).let { it as? Map<*, *> ?: fail(k, "expected an object") }
            .entries.associate { (i, p) ->
                val n = (i as String).toIntOrNull()?.takeIf { it in steps.indices } ?: fail("$k.$i", "not a step index")
                n to ((p as? String)?.takeIf(::safePath) ?: fail("$k.$i", "expected a plain relative path"))
            }
        return Recipe(rid, str(root, "title", "title"), serves, int(root, "minutes", "minutes", null), ingredients, steps, skill,
            shelves, opt("pairing"), category, paths("photos"), paths("clips"), texts("allergens"), opt("inspiredBy"),
            int(root, "calories", "calories", 0), allergensLabelled = root.containsKey("allergens"),
            // cook-filters: a cuisine this version does not know is dropped from a remote file, an error in a bundled one.
            cuisine = opt("cuisine")?.let { c -> c.takeIf { it in Cuisines.ALL } ?: if (remote) null else fail("cuisine", "\"$c\" is not one of ${Cuisines.ALL.keys.joinToString()}") })
    }
}
