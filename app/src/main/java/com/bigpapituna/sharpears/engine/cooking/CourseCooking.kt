package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.CourseLevel
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.plural
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.theory.PhotoVisual
import com.bigpapituna.sharpears.engine.theory.Scene

/*
 * The cooking course (packs, docs/PACKS-PLAN.md "Cooking"): Skills first (recipes with skill = true), then Dinners. Each
 * recipe is a `cook-<id>` lesson: one READ step (what you need, as scenes) and one Game.CookSession step, drawn by
 * ui/cooking/CookSession. Grown-ups only in v1 (Subject.forProfile, the core branch).
 */

const val COOK_PREFIX = "cook-"
const val COOK_SKILLS_ID = "cook-skills"
const val COOK_DINNERS_ID = "cook-dinners"

/** The step the session runs under: said as the session opens, before the recipe's first step. */
const val COOK_ALONG = "Cook along with me. Say next, or tap it, when a step is done."

/** The cooking course from the bundled recipes (Recipes.read must be bound: MainActivity does it at launch). */
val COURSE_COOKING: List<CourseLevel> by lazy { cookingCourse(Recipes.all) }

/** The lesson for [r]: `cook-<id>`, what you need, then the session. */
fun cookLesson(r: Recipe): CourseLesson = CourseLesson(COOK_PREFIX + r.id, r.title,
    if (r.skill) "A skill, about ${plural(r.minutes, "minute")}." else "Serves ${r.serves}, about ${plural(r.minutes, "minute")}.",
    listOf(needs(r),
        // A step with a game carries no exercise: ui/Subjects.kt SubjectStage draws the session.
        Step(StepKind.PLAY, COOK_ALONG, null, game = Game.CookSession(r.id))))

/**
 * packs-visuals: the technique photos (res/drawable-nodpi technique_*) shown over each "what you need" scene of a recipe, scene by
 * scene; a scene with none shows the recipe's own picture (ui/cooking recipeArt).
 */
internal val TECHNIQUE_PHOTOS: Map<String, List<List<String>>> = mapOf(
    "knife-cuts" to listOf(listOf("technique_claw_grip", "technique_dice", "technique_julienne", "technique_mince")),
    "pan-heat" to listOf(listOf("technique_pan_hot")),
    "pan-sauce" to listOf(listOf("technique_fond")),
    "stock" to listOf(listOf("technique_simmer_boil")),
    "vinaigrette" to listOf(listOf("technique_emulsion")),
    "rice" to listOf(listOf("technique_rice_ratio")),
    "searing" to listOf(listOf("technique_sear_crust", "technique_resting")),
    // cook-basics: no art of their own yet, so each borrows the closest technique photo (season-to-taste shows its skill picture).
    "broth" to listOf(listOf("technique_simmer_boil")),
    "roux-white-sauce" to listOf(listOf("technique_emulsion")),
    "tomato-sauce" to listOf(listOf("technique_simmer_boil")),
    "caramelised-onions" to listOf(listOf("technique_dice")),
    "roast-vegetables" to listOf(listOf("technique_sear_crust")),
    "pasta-water" to listOf(listOf("technique_simmer_boil")),
    "mayonnaise" to listOf(listOf("technique_emulsion")),
    "garlic-tomato-spaghetti" to listOf(listOf("technique_mince"), listOf("technique_chiffonade")),
    "shakshuka" to listOf(listOf("technique_dice"), listOf("technique_simmer_boil")),
    "potato-onion-frittata" to listOf(listOf("technique_dice"), listOf("technique_emulsion")),
    "salmon-lemon-rice" to listOf(listOf("technique_sear_crust"), listOf("technique_rice_ratio")),
    "parmesan-risotto" to listOf(listOf("technique_dice")),
    "steak-pan-sauce-greens" to listOf(listOf("technique_sear_crust"), listOf("technique_fond", "technique_resting")),
    "lemon-chicken-potatoes" to listOf(listOf("technique_sear_crust")),
    "beef-bolognese" to listOf(listOf("technique_dice"), listOf("technique_simmer_boil")),
)

/** What you need, a scene per five things, each said aloud ("You need: ..."); a dinner's first scene says what it makes. */
private fun needs(r: Recipe): Step {
    val chunks = r.ingredients.chunked(5)
    val scenes = chunks.mapIndexed { i, items ->
        val lead = when {
            i > 0 -> "And "
            r.skill -> "You need "
            else -> "This serves ${r.serves} and takes about ${plural(r.minutes, "minute")}. You need "
        }
        val photos = TECHNIQUE_PHOTOS[r.id]?.getOrNull(i).orEmpty()
        Scene(lead + items.joinToString(", ") { it.replaceFirstChar(Char::lowercase) } + ".",
            PhotoVisual(photos, r.id, eachMs = if (photos.size > 1) 3000 else 4500))
    }
    return Step(StepKind.READ, scenes.joinToString(" ") { it.caption }, scenes = scenes)
}

fun cookingCourse(recipes: List<Recipe>): List<CourseLevel> = listOf(
    CourseLevel(COOK_SKILLS_ID, "Skills", "The moves every dinner is made of. No shopping.", recipes.filter { it.skill }.map(::cookLesson)),
    CourseLevel(COOK_DINNERS_ID, "Dinners", "Whole meals, a step at a time.", recipes.filter { !it.skill }.map(::cookLesson)),
)

/** The recipe behind a cooking lesson id, or null for any other lesson. */
fun recipeIdOf(lessonId: String): String? = lessonId.takeIf { it.startsWith(COOK_PREFIX) }?.removePrefix(COOK_PREFIX)

// ---- "What have you got?" ---------------------------------------------------------------------------------------------

/** A pantry chip: its [label] and the words in an ingredient line that count as it ("2 large eggs" has "eggs"). */
data class PantryChip(val label: String, val words: Set<String>)

object Pantry {
    /** The Dinners level's dozen chips. */
    val CHIPS: List<PantryChip> = listOf(
        PantryChip("Chicken", setOf("chicken")),
        PantryChip("Beef", setOf("beef", "steak", "steaks", "mince", "sirloin", "ribeye")),
        PantryChip("Fish", setOf("fish", "salmon", "cod", "halibut", "tuna", "trout", "haddock", "shrimp", "prawns")),
        PantryChip("Eggs", setOf("egg", "eggs")),
        PantryChip("Pasta", setOf("pasta", "spaghetti", "penne", "linguine", "fettuccine", "rigatoni", "tagliatelle", "orzo")),
        PantryChip("Rice", setOf("rice", "arborio", "basmati", "jasmine")),
        PantryChip("Potatoes", setOf("potato", "potatoes")),
        PantryChip("Tomatoes", setOf("tomato", "tomatoes")),
        PantryChip("Onions", setOf("onion", "onions", "shallot", "shallots")),
        PantryChip("Mushrooms", setOf("mushroom", "mushrooms")),
        PantryChip("Cheese", setOf("cheese", "parmesan", "cheddar", "mozzarella", "feta", "gruyere", "pecorino", "burrata", "ricotta")),
        PantryChip("Lemon", setOf("lemon", "lemons")),
    )

    private fun words(line: String) = line.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }.toSet()

    /** The chips [r] uses. */
    fun chipsOf(r: Recipe): Set<PantryChip> = r.ingredients.flatMap(::words).toSet().let { w -> CHIPS.filter { c -> c.words.any { it in w } }.toSet() }

    /**
     * The dinners to show for what you have ([have], chip labels): with nothing picked, every dinner; otherwise the ones that
     * use at least one picked chip, those using the most first, then by title. Skills are never in it (no shopping).
     */
    // ponytail: bundled recipes only; web search or suggestions need a server and a key, add when the bundled set runs out.
    fun filter(recipes: List<Recipe>, have: Set<String>): List<Recipe> {
        val dinners = recipes.filter { !it.skill }
        if (have.isEmpty()) return dinners
        return dinners.map { r -> r to chipsOf(r).count { it.label in have } }.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Recipe, Int>> { it.second }.thenBy { it.first.title }).map { it.first }
    }
}
