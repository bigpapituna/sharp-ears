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
/** The Skills road was this one level until 2.32.0; now only a skill no group lists would land in it (none does). */
const val COOK_SKILLS_ID = "cook-skills"
const val COOK_DINNERS_ID = "cook-dinners"

/** A section of the Skills shelves: its id, title, one-line description and its lessons' recipe ids. */
data class SkillGroup(val id: String, val title: String, val about: String, val ids: List<String>)

/**
 * 2.32.0 (docs/basics-road.md): the 40 skills in seven groups by kind, from knife and heat to the long pots; cook-basics3
 * (docs/basics-road-3.md): 30 more in five groups after them, 70 in twelve. cook-shelves: shown
 * as shelves, all open, in no order (ui/cooking/Skills.kt); the first group's title was "First moves", a stage, now what it
 * holds. Within a group a lesson that names another ("as in the white sauce lesson") still comes after it, but for two asides
 * about leftovers (poach keeps its liquid as a broth, roast chicken its carcass for the stock). Recipes.BUNDLED lists the
 * skills in this order. The 16 skills from before keep their ids, so their progress stands; the group ids are kept too
 * (nothing stores one).
 */
val SKILL_GROUPS: List<SkillGroup> = listOf(
    SkillGroup("cook-first-moves", "Knife, heat and salt", "The three things nearly every dish starts with.",
        listOf("knife-cuts", "garlic-ginger-herbs", "pan-heat", "season-to-taste", "saute-sweat", "caramelised-onions")),
    SkillGroup("cook-water", "Water and steam", "Boil, simmer, steam and poach: cooking with water.",
        listOf("rice", "pasta-water", "blanch-steam", "mashed-potatoes", "poach", "beans-lentils")),
    SkillGroup("cook-eggs-dough", "Eggs, batter and dough", "Eggs in every state, and what flour and eggs make together.",
        listOf("eggs-three-ways", "boiled-eggs", "omelette", "pancake-batter", "simple-dough")),
    SkillGroup("cook-browning", "Browning and crisping", "Salt ahead, then high heat for a crust, crisp skin and colour.",
        listOf("brine-marinate", "searing", "crisp-skin-fish", "breaded-cutlet", "stir-fry", "roast-vegetables", "roast-chicken")),
    SkillGroup("cook-pan-sauces", "Pan and flour sauces", "Sauces built in the pan, or thickened with a roux.",
        listOf("pan-sauce", "roux-white-sauce", "cheese-sauce", "gravy", "tomato-sauce", "brown-butter")),
    SkillGroup("cook-whisked", "Whisked and blended sauces", "Emulsions, a custard and a green sauce: oil, yolks and patience.",
        listOf("vinaigrette", "mayonnaise", "hollandaise", "custard", "pesto")),
    SkillGroup("cook-low-slow", "Low and slow", "Stocks, soups, a curry base and a braise: the long pots.",
        listOf("stock", "broth", "pureed-soup", "curry-base", "braise")),
    // cook-basics3 (docs/basics-road-3.md): 30 more in five groups, after the seven. A lesson that builds on another comes after
    // it: veloute after the white sauce, bearnaise after hollandaise, tadka after the spices, fresh pasta after its water.
    SkillGroup("cook-french-sauces", "French sauces", "Butter, cream, wine and stock: the sauces a restaurant kitchen is built on.",
        listOf("veloute", "brown-sauce", "red-wine-reduction", "mushroom-cream-sauce", "peppercorn-sauce", "beurre-blanc", "bearnaise")),
    SkillGroup("cook-stocks", "Stocks", "Vegetable, fish, dashi and brown beef: the liquids that sit under everything.",
        listOf("vegetable-stock", "fish-stock", "dashi", "brown-beef-stock")),
    SkillGroup("cook-world-sauces", "Sauces and spice from around the table",
        "Herbs, yogurt, tahini, peanut, soy and lime: the sauces of the other cuisines in the library.",
        listOf("fresh-salsa", "chimichurri", "yogurt-sauce", "tahini-sauce", "peanut-satay-sauce", "teriyaki-glaze", "nuoc-cham",
            "toast-grind-spices", "tadka")),
    SkillGroup("cook-rice-dough-fryer", "Rice, dough and the fryer",
        "Rice for the bowls, flatbread and pasta from flour, pickles, and hot oil used safely.",
        listOf("sushi-rice", "quick-pickles", "flatbread", "fresh-pasta", "deep-frying")),
    SkillGroup("cook-butter-sugar-meat", "Butter, sugar and meat",
        "Shaping and mixing: the butter and sugar behind baking, the chocolate and egg whites of dessert, and ground meat.",
        listOf("compound-butter", "creaming-butter-sugar", "meringue", "melting-chocolate", "ground-meat-shaping")),
)

/**
 * cook-shelves: the Skills tab's "Start here" shelf (the fundamentals, shown until each is done) and its one "try this next"
 * pick. Android-free (SkillShelvesTest). Ids here are recipe ids; [done] takes a lesson id (`cook-<id>`), as Prefs keeps it.
 */
object SkillShelves {
    val START_HERE = listOf("knife-cuts", "pan-heat", "season-to-taste", "saute-sweat", "eggs-three-ways")

    /**
     * Start here as it shows: the ones not done yet, so it shrinks and then goes. 2.34.0: without [pick] (tryNext's), the big card
     * right above it, so a lesson is not shown three times on one screen (it keeps its own shelf).
     */
    fun startHere(done: (String) -> Boolean, pick: String? = null): List<String> = START_HERE.filter { it != pick && !done(COOK_PREFIX + it) }

    /**
     * The one pick: the first skill not done in the group of the skill cooked last ([cooked]: recipe ids, newest first, any
     * dish), else the first of Start here not done, else the first skill not done anywhere; null once every skill is done.
     */
    fun tryNext(cooked: List<String>, done: (String) -> Boolean): String? {
        fun open(ids: List<String>) = ids.firstOrNull { !done(COOK_PREFIX + it) }
        val last = cooked.firstOrNull { id -> SKILL_GROUPS.any { id in it.ids } }
        return SKILL_GROUPS.firstOrNull { last in it.ids }?.let { open(it.ids) } ?: open(START_HERE) ?: open(SKILL_GROUPS.flatMap { it.ids })
    }

    /** "Next lesson" at the finish of the skill [lessonId]: [tryNext] with it cooked last and done (a lesson id); null for a dish. */
    fun after(lessonId: String, done: (String) -> Boolean): String? {
        val id = recipeIdOf(lessonId)?.takeIf { r -> SKILL_GROUPS.any { r in it.ids } } ?: return null
        return tryNext(listOf(id)) { it == lessonId || done(it) }?.let { COOK_PREFIX + it }
    }
}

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
    // 2.32.0 (cook-basics2): the 24 more, the same way (a scene with no list shows the lesson's stand-in picture).
    "garlic-ginger-herbs" to listOf(listOf("technique_mince", "technique_julienne", "technique_chiffonade"), listOf("technique_pan_hot")),
    "saute-sweat" to listOf(listOf("technique_dice", "technique_pan_hot")),
    "blanch-steam" to listOf(listOf("technique_simmer_boil")),
    "mashed-potatoes" to listOf(listOf("technique_simmer_boil")),
    "poach" to listOf(listOf("technique_simmer_boil"), listOf("technique_resting")),
    "beans-lentils" to listOf(listOf("technique_simmer_boil"), listOf("technique_simmer_boil")),
    "boiled-eggs" to listOf(listOf("technique_simmer_boil")),
    "omelette" to listOf(listOf("technique_pan_hot")),
    "pancake-batter" to listOf(listOf("technique_emulsion"), listOf("technique_pan_hot")),
    "simple-dough" to listOf(listOf("technique_pan_hot"), listOf("technique_pan_hot")),
    "brine-marinate" to listOf(listOf("technique_resting"), listOf("technique_sear_crust")),
    "crisp-skin-fish" to listOf(listOf("technique_pan_hot", "technique_sear_crust")),
    "breaded-cutlet" to listOf(listOf("technique_sear_crust"), listOf("technique_pan_hot")),
    "stir-fry" to listOf(listOf("technique_julienne", "technique_pan_hot"), listOf("technique_mince"), listOf("technique_pan_hot")),
    "roast-chicken" to listOf(listOf("technique_resting")),
    "cheese-sauce" to listOf(listOf("technique_emulsion"), listOf("technique_simmer_boil")),
    "gravy" to listOf(listOf("technique_fond"), listOf("technique_simmer_boil")),
    "brown-butter" to listOf(listOf("technique_fond")),
    "hollandaise" to listOf(listOf("technique_emulsion"), listOf("technique_emulsion")),
    "custard" to listOf(listOf("technique_emulsion")),
    "pesto" to listOf(listOf("technique_chiffonade", "technique_emulsion"), listOf("technique_chiffonade")),
    "pureed-soup" to listOf(listOf("technique_dice", "technique_simmer_boil"), listOf("technique_simmer_boil")),
    "curry-base" to listOf(listOf("technique_dice"), listOf("technique_mince"), listOf("technique_simmer_boil")),
    "braise" to listOf(listOf("technique_sear_crust"), listOf("technique_dice"), listOf("technique_simmer_boil")),
    // cook-basics3: the 30 more, the same way until their own photos come (scripts/basics3/photos.json has the briefs).
    "veloute" to listOf(listOf("technique_emulsion"), listOf("technique_simmer_boil")),
    "brown-sauce" to listOf(listOf("technique_dice", "technique_fond"), listOf("technique_simmer_boil")),
    "red-wine-reduction" to listOf(listOf("technique_fond"), listOf("technique_simmer_boil")),
    "mushroom-cream-sauce" to listOf(listOf("technique_pan_hot", "technique_sear_crust"), listOf("technique_fond")),
    "peppercorn-sauce" to listOf(listOf("technique_fond"), listOf("technique_simmer_boil")),
    "beurre-blanc" to listOf(listOf("technique_mince", "technique_simmer_boil"), listOf("technique_emulsion")),
    "bearnaise" to listOf(listOf("technique_emulsion"), listOf("technique_chiffonade")),
    "vegetable-stock" to listOf(listOf("technique_dice"), listOf("technique_simmer_boil")),
    "fish-stock" to listOf(listOf("technique_simmer_boil"), listOf("technique_dice")),
    "dashi" to listOf(listOf("technique_simmer_boil")),
    "brown-beef-stock" to listOf(listOf("technique_sear_crust"), listOf("technique_simmer_boil")),
    "fresh-salsa" to listOf(listOf("technique_dice", "technique_mince"), listOf("technique_chiffonade")),
    "chimichurri" to listOf(listOf("technique_chiffonade", "technique_mince"), listOf("technique_emulsion")),
    "yogurt-sauce" to listOf(listOf("technique_julienne", "technique_mince"), listOf("technique_chiffonade")),
    "tahini-sauce" to listOf(listOf("technique_emulsion", "technique_mince"), listOf("technique_emulsion")),
    "peanut-satay-sauce" to listOf(listOf("technique_mince", "technique_emulsion"), listOf("technique_simmer_boil"), listOf("technique_emulsion")),
    "teriyaki-glaze" to listOf(listOf("technique_simmer_boil"), listOf("technique_pan_hot")),
    "nuoc-cham" to listOf(listOf("technique_mince"), listOf("technique_emulsion")),
    "toast-grind-spices" to listOf(listOf("technique_pan_hot"), listOf("technique_pan_hot")),
    "tadka" to listOf(listOf("technique_pan_hot", "technique_mince"), listOf("technique_pan_hot")),
    "sushi-rice" to listOf(listOf("technique_rice_ratio"), listOf("technique_resting")),
    "quick-pickles" to listOf(listOf("technique_julienne"), listOf("technique_simmer_boil")),
    "flatbread" to listOf(listOf("technique_pan_hot"), listOf("technique_pan_hot")),
    "fresh-pasta" to listOf(listOf("technique_resting"), listOf("technique_simmer_boil")),
    "deep-frying" to listOf(listOf("technique_pan_hot"), listOf("technique_resting")),
    "compound-butter" to listOf(listOf("technique_mince", "technique_chiffonade"), listOf("technique_resting")),
    "creaming-butter-sugar" to listOf(listOf("technique_emulsion"), listOf("technique_emulsion")),
    "meringue" to listOf(listOf("technique_emulsion"), listOf("technique_emulsion")),
    "melting-chocolate" to listOf(listOf("technique_simmer_boil"), listOf("technique_emulsion")),
    "ground-meat-shaping" to listOf(listOf("technique_dice", "technique_mince"), listOf("technique_pan_hot")),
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
        val list = items.joinToString(", ") { it.replaceFirstChar(Char::lowercase) }
        // cook-safety: the screen shows "1 1/2 tablespoons" and the time in minutes; the voice says "one and a half" and hours.
        val spokenLead = if (i > 0 || r.skill) lead else "This serves ${r.serves} and takes about ${spokenMinutes(r.minutes)}. You need "
        Scene(lead + list + ".", PhotoVisual(photos, r.id, eachMs = if (photos.size > 1) 3000 else 4500),
            say = spokenAmounts(spokenLead + list + "."))
    }
    return Step(StepKind.READ, scenes.joinToString(" ") { it.caption }, scenes = scenes)
}

/**
 * The skill groups ([SKILL_GROUPS], each with those of [recipes] it lists, an empty one left out), then Dinners. A skill no
 * group lists (none bundled: RecipeTest holds that) is not lost: it goes in a last "More skills" level, [COOK_SKILLS_ID].
 */
fun cookingCourse(recipes: List<Recipe>): List<CourseLevel> {
    val skills = recipes.filter { it.skill }.associateBy { it.id }
    val listed = SKILL_GROUPS.flatMap { it.ids }.toSet()
    val rest = skills.values.filter { it.id !in listed }.map(::cookLesson)
    return SKILL_GROUPS.map { g -> CourseLevel(g.id, g.title, g.about, g.ids.mapNotNull(skills::get).map(::cookLesson)) }.filter { it.lessons.isNotEmpty() } +
        listOfNotNull(CourseLevel(COOK_SKILLS_ID, "More skills", "The moves every dinner is made of.", rest).takeIf { rest.isNotEmpty() }) +
        CourseLevel(COOK_DINNERS_ID, "Dinners", "Whole meals, a step at a time.", recipes.filter { !it.skill }.map(::cookLesson))
}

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
