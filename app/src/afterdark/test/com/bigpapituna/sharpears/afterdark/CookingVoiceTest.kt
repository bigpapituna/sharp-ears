package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.RecipeTalk
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.Talks
import com.bigpapituna.sharpears.ui.cooking.PREP_LINE
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.27.2 (Roy: "make sure that Liam's voice is the only one playing"): with the coach on, a cooking lesson says only Liam's
 * recorded lines (SpeakingPolicy.World.narratedOnly), so every line it can say should have one: the fixed lines and the bundled
 * recipes' (engine/cooking/CookLines), and every row of coach_cooking.json (the library's and Trending's lines, rows written by
 * scripts/stage_library.py and scripts/cooking_gap.py).
 */
class CookingVoiceTest {
    // cook-audio (2.33.0): the recipes' own lines are recorded in hosted/ (out of the APK, fetched per recipe), the rest bundled.
    private val course = listOf("src/afterdark/assets/coach/male_us/course", "../hosted/coach/male_us/course").flatMap { File(it).list()!!.toList() }
        .filter { it.endsWith(".ogg") }.map { it.removeSuffix(".ogg").substringBefore('_') }.toSet()

    /**
     * 2.30.0 (cook-fun): the cooking road's own lesson lines as LessonScreen says them (SpokenCatalog.all's lesson part for the
     * cooking course: a reading step's whole text beside its scenes, "Next: the lesson <title>" at a skill's finish), which
     * CoachRulesTest's "Liam narrates every grown-up line" asks for and the cook session's lines (CookLines) do not hold.
     */
    private fun lessonLines(): List<String> {
        val cooking = com.bigpapituna.sharpears.engine.subject.Courses.of(com.bigpapituna.sharpears.engine.subject.Subject.COOKING).flatMap { it.lessons }
        return SpokenCatalog.all(lessons = cooking) - SpokenCatalog.all(lessons = emptyList()).toSet()
    }

    /** heat-dial: the catalog's grown-up lines, every subject's (CoachRulesTest's "grown" without the kitchen's own). */
    private fun courseLines(): List<String> {
        val titles = Regex("\"title\": \"([^\"]+)\",\\s*\"composer\"").findAll(File("src/main/assets/songs/index.json").readText()).map { it.groupValues[1] }.toList()
        val kid = SpokenCatalog.kidLines().map(SpokenCatalog::normalize).toSet()
        return SpokenCatalog.all(titles, com.bigpapituna.sharpears.engine.subject.Courses.lessons()).filter { it !in kid }
    }

    private fun keys(file: File): Set<String> = if (!file.isFile) emptySet()
        else (MiniJson.read(file.readText()) as List<*>).map { (it as Map<*, *>)["key"] as String }.toSet()

    /**
     * A line Liam has not recorded must be in scripts/liam_cooking_gap.json, the render list (its count is printed); once his
     * renders are in the course folder the list can go and this holds with none missing.
     */
    @Test fun liamNarratesEveryCookingLine() {
        val lines = (CookLines.fixed() + PREP_LINE + Recipes.all.flatMap(CookLines::of) + lessonLines()).map(SpokenCatalog::key).toSet()
        val want = lines + keys(File("src/main/assets/cooking/coach_cooking.json"))
        val gap = keys(File("../scripts/liam_cooking_gap.json"))
        val missing = want - course
        println("cooking: ${want.size} lines, ${missing.size} without Liam's narration (scripts/liam_cooking_gap.json lists ${gap.size})")
        assertTrue("${(missing - gap).size} cooking lines have no narration of Liam's and are not in scripts/liam_cooking_gap.json " +
            "(run scripts/cooking_gap.py): ${(missing - gap).take(10)}", (missing - gap).isEmpty())
    }

    /**
     * scripts/cooking_gap.py's export: with COOK_LINES_OUT set (a file) and COOK_RECIPES (folders of <id>/recipe.json, split by
     * ';': the library's, a Trending week's), every cooking line as [{key, text, kind, recipe}]. Without them, nothing.
     * cook-talk: a recipe's tips and questions include its talk file's (a bundled one's from assets/cooking/talk, a folder's
     * <id>/talk.json beside its recipe.json); a talk.json that does not parse is skipped with a line printed, as
     * scripts/stage_library.py skips it, so what is exported is what the app can say.
     */
    @Test fun exportTheLines() {
        val out = System.getenv("COOK_LINES_OUT")?.takeIf { it.isNotBlank() } ?: return
        val more = System.getenv("COOK_RECIPES").orEmpty().split(';').filter { it.isNotBlank() }.flatMap { dir ->
            File(dir).listFiles { f -> File(f, "recipe.json").isFile }.orEmpty().sortedBy { it.name }.map {
                val r = Recipes.parse("${it.name}.json", File(it, "recipe.json").readText(), remote = true, id = it.name)
                val talk = File(it, "talk.json").takeIf(File::isFile)?.let { f ->
                    runCatching { Talks.parse("${it.name}/talk.json", f.readText(), r) }.onFailure { e -> println("cooking: skipped ${e.message}") }.getOrNull()
                }
                r to (talk ?: RecipeTalk.NONE)
            }
        }
        val rows = LinkedHashMap<String, Map<String, String>>()
        fun add(text: String, kind: String, recipe: String) { val k = SpokenCatalog.key(text); rows.putIfAbsent(k, mapOf("key" to k, "text" to text, "kind" to kind, "recipe" to recipe)) }
        add(PREP_LINE, "fixed", "")
        // heat-dial: a line drawn from a bag ("bag": the pace and kitchen bags, with the lines play.json adds to them; "play":
        // the wait moments, their reactions, the yes chef praise) is chosen by the dial, so it has no sweet or spicy take;
        // every other kind is a fixed line, said as it comes ("play fixed": a rescue fix, a taste line, the two code lines),
        // which scripts/cooking_gap.py gives a sweet take (<key>_s) when its coach text is more than a tag and the words.
        val content = com.bigpapituna.sharpears.engine.cooking.CookPlay.content
        val play = CookLines.play().toSet()
        val playBag = content.bagLines().map(SpokenCatalog::normalize).toSet()
        val bag = (com.bigpapituna.sharpears.engine.praise.PaceBag.entries.flatMap { it.lines } + content.bags.values.flatten()).map(SpokenCatalog::normalize).toSet()
        for (l in CookLines.fixed()) add(l, when {
            l in bag -> "bag"
            l in playBag -> "play"
            l in play -> "play fixed"
            l.startsWith("Time's up on step") -> "timer"
            l.startsWith("About ") || l.startsWith("This step takes") || l.startsWith("Another timer") || l == "The timer is up." || l == "Take as long as you need." -> "how long"
            else -> "fixed"
        }, "")
        // cook-variety: a dish's own openers (CookOpeners) are kind "opener": drawn from the dish's bag, so no sweet or spicy take.
        fun kinds(r: Recipe, t: RecipeTalk) = (com.bigpapituna.sharpears.engine.cooking.CookOpeners.of(r.id).map { it to "opener" } +
            r.steps.indices.flatMap { i -> listOf(r.steps[i].text to "step") + t.tips(r, i).map { it to "chat" } + t.asks(r, i).map { it to "ask" } }).toMap()
        for ((r, t) in Recipes.all.map { it to Talks.of(it) { m -> println("cooking: $m") } } + more) {
            val of = kinds(r, t).mapKeys { SpokenCatalog.normalize(it.key) }
            for (l in CookLines.of(r, t)) add(l, of[l] ?: if (l.startsWith("Time's up on step")) "timer" else "needs", r.id)
        }
        // 2.30.0: the road's lesson lines the session does not say itself (a line already listed keeps its kind).
        for (l in lessonLines()) add(l, "lesson", "")
        // heat-dial: every other subject's grown-up lines too (piano, guitar, ukulele, chess...: kind "course"), so the same
        // script lists their sweet takes; they are recorded already (CoachRulesTest), so they add no gap rows of their own.
        for (l in courseLines()) add(l, "course", "")
        File(out).writeText(MiniJson.write(rows.values.toList()))
        println("cooking: ${rows.size} lines exported to $out")
    }
}
