package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes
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
    private val course = File("src/afterdark/assets/coach/male_us/course").list()!!.filter { it.endsWith(".ogg") }
        .map { it.removeSuffix(".ogg").substringBefore('_') }.toSet()

    private fun keys(file: File): Set<String> = if (!file.isFile) emptySet()
        else (MiniJson.read(file.readText()) as List<*>).map { (it as Map<*, *>)["key"] as String }.toSet()

    /**
     * A line Liam has not recorded must be in scripts/liam_cooking_gap.json, the render list (its count is printed); once his
     * renders are in the course folder the list can go and this holds with none missing.
     */
    @Test fun liamNarratesEveryCookingLine() {
        val lines = (CookLines.fixed() + PREP_LINE + Recipes.all.flatMap(CookLines::of)).map(SpokenCatalog::key).toSet()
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
     */
    @Test fun exportTheLines() {
        val out = System.getenv("COOK_LINES_OUT")?.takeIf { it.isNotBlank() } ?: return
        val more = System.getenv("COOK_RECIPES").orEmpty().split(';').filter { it.isNotBlank() }.flatMap { dir ->
            File(dir).listFiles { f -> File(f, "recipe.json").isFile }.orEmpty().sortedBy { it.name }
                .map { Recipes.parse("${it.name}.json", File(it, "recipe.json").readText(), remote = true, id = it.name) }
        }
        val rows = LinkedHashMap<String, Map<String, String>>()
        fun add(text: String, kind: String, recipe: String) { val k = SpokenCatalog.key(text); rows.putIfAbsent(k, mapOf("key" to k, "text" to text, "kind" to kind, "recipe" to recipe)) }
        add(PREP_LINE, "fixed", "")
        for (l in CookLines.fixed()) add(l, when {
            l.startsWith("Time's up on step") -> "timer"
            l.startsWith("About ") || l.startsWith("This step takes") || l.startsWith("Another timer") || l == "The timer is up." || l == "Take as long as you need." -> "how long"
            else -> "fixed"
        }, "")
        fun kinds(r: Recipe) = r.steps.flatMap { listOf(it.text to "step", it.chat to "chat", it.ask to "ask") }.toMap()
        for (r in Recipes.all + more) {
            val of = kinds(r).mapKeys { SpokenCatalog.normalize(it.key) }
            for (l in CookLines.of(r)) add(l, of[l] ?: if (l.startsWith("Time's up on step")) "timer" else "needs", r.id)
        }
        File(out).writeText(MiniJson.write(rows.values.toList()))
        println("cooking: ${rows.size} lines exported to $out")
    }
}
