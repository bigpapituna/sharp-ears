package com.bigpapituna.sharpears.engine.voice

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.RecipeTalk
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.Talks
import com.bigpapituna.sharpears.engine.playground.PLAYGROUND_LEVELS
import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.theory.THEORY_LESSONS
import com.bigpapituna.sharpears.ui.cooking.PREP_LINE
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.33.0 (hosted narration): every lesson's own lines are what the catalog lists for it, and the export the staging scripts
 * (scripts/stage_coach_audio.py, scripts/stage_voice_audio.py) read to tell a lesson's lines from a shared pack's.
 */
class SpokenGroupsTest {
    private val titles = Regex("\"title\": \"([^\"]+)\",\\s*\"composer\"").findAll(File("src/main/assets/songs/index.json").readText()).map { it.groupValues[1] }.toList()

    @Test fun aLessonsLinesAreTheCatalogsLinesForIt() {
        val all = SpokenCatalog.all(titles).toSet()
        for (l in Courses.lessons()) assertTrue(l.id, SpokenGroups.lesson(l).all { it in all })
        for ((_, l) in THEORY_LESSONS) assertTrue(l.id, SpokenGroups.theory(l).all { it in all })
        val kid = SpokenCatalog.kidLines().toSet()
        for (l in PLAYGROUND_LEVELS.flatMap { it.lessons }) assertTrue(l.id, SpokenGroups.lesson(l).filterNot { it.startsWith("Next: the lesson") }.all { it in kid })
    }

    /** 2.39.0: the feedback's fixed sentences are catalog lines (so coach_bank.py keeps their takes) with no live number. */
    @Test fun theFeedbackIsInTheCatalogAndHasNoLiveNumbers() {
        val all = SpokenCatalog.all(titles).toSet()
        val feedback = SpokenCatalog.feedback()
        assertTrue(feedback.size > 200)
        for (l in feedback) {
            assertTrue(l, l in all)
            // The only digits are the spot-on line's fixed "80 milliseconds" and its note count (1 to 16, a closed set).
            assertTrue(l, !Regex("\\d").containsMatchIn(l.replace(Regex("^Spot on: all \\d+ notes within 80 milliseconds\\."), "")))
            assertTrue(l, "ms" !in l.split(' ') && "percent" !in l && '—' !in l && '–' !in l)
        }
    }

    /**
     * 2.33.0: what stays in the APK so a fresh install speaks offline: the first run's middle C, the first grown-up lesson ("sit")
     * and the first Playground page's lesson, a lesson's outcome lines and cheers, the Playground's call-outs, the kitchen's own
     * line and its checklist line, and the first skill on the cooking road (knife-cuts, for the coach). scripts/stage_*_audio.py
     * leave these takes bundled.
     */
    private fun starter(): List<String> = buildList {
        com.bigpapituna.sharpears.engine.nav.FirstRun.FIRST_NOTE_STEPS.forEach { add(it.text) }
        addAll(SpokenGroups.lesson(Courses.lesson(com.bigpapituna.sharpears.engine.nav.FirstRun.FIRST_LESSON)!!))
        addAll(SpokenGroups.lesson(PLAYGROUND_LEVELS.first().lessons.first()))
        addAll(SpokenCatalog.OUTCOMES); addAll(com.bigpapituna.sharpears.engine.CHEER_TITLES); add(com.bigpapituna.sharpears.engine.HIGH_FIVE)
        add("Ready when you are. Play the first note.")
        addAll(com.bigpapituna.sharpears.engine.playground.PlaygroundLines.CALL_OUTS)
        add(com.bigpapituna.sharpears.engine.cooking.COOK_ALONG); add(PREP_LINE)
        addAll(CookLines.of(Recipes.of(com.bigpapituna.sharpears.engine.cooking.SKILL_GROUPS.first().ids.first())))
    }.map(SpokenCatalog::normalize).distinct()

    /**
     * With SPOKEN_GROUPS_OUT set (a file; COOK_RECIPES as CookingVoiceTest.exportTheLines takes it, the library's folders), every
     * spoken line as [{key, text, groups}]: "lesson:<id>" (every subject's, the Playground's), "theory:<id>", "recipe:<id>"
     * (CookLines.of with its talk file), "cook" (CookLines.fixed and the checklist's line), "kid" (SpokenCatalog.kidLines),
     * "feedback" (2.39.0: SpokenCatalog.feedback), "catalog" (SpokenCatalog.all with the songs' titles). Without it, nothing.
     */
    @Test fun exportTheGroups() {
        val out = System.getenv("SPOKEN_GROUPS_OUT")?.takeIf { it.isNotBlank() } ?: return
        val rows = LinkedHashMap<String, Pair<String, LinkedHashSet<String>>>()
        fun add(text: String, group: String) { val n = SpokenCatalog.normalize(text); rows.getOrPut(SpokenCatalog.key(n)) { n to LinkedHashSet() }.second += group }
        for (l in Courses.lessons() + PLAYGROUND_LEVELS.flatMap { it.lessons }) SpokenGroups.lesson(l).forEach { add(it, "lesson:${l.id}") }
        for ((_, l) in THEORY_LESSONS) SpokenGroups.theory(l).forEach { add(it, "theory:${l.id}") }
        val more = System.getenv("COOK_RECIPES").orEmpty().split(';').filter { it.isNotBlank() }.flatMap { dir ->
            File(dir).listFiles { f -> File(f, "recipe.json").isFile }.orEmpty().sortedBy { it.name }.map {
                val r = Recipes.parse("${it.name}.json", File(it, "recipe.json").readText(), remote = true, id = it.name)
                r to (File(it, "talk.json").takeIf(File::isFile)?.let { f -> runCatching { Talks.parse("${it.name}/talk.json", f.readText(), r) }.getOrNull() } ?: RecipeTalk.NONE)
            }
        }
        for ((r, t) in Recipes.all.map { it to Talks.of(it) } + more) CookLines.of(r, t).forEach { add(it, "recipe:${r.id}") }
        (CookLines.fixed() + PREP_LINE).forEach { add(it, "cook") }
        SpokenCatalog.kidLines().forEach { add(it, "kid") }
        SpokenCatalog.games().forEach { add(it, "games") }
        SpokenCatalog.feedback().forEach { add(it, "feedback") }      // 2.39.0: the steps' and games' spoken feedback, fixed sentences
        starter().forEach { add(it, "starter") }
        SpokenCatalog.all(titles).forEach { add(it, "catalog") }
        File(out).writeText(MiniJson.write(rows.map { (k, v) -> mapOf("key" to k, "text" to v.first, "groups" to v.second.toList()) }))
        println("spoken: ${rows.size} lines exported to $out")
    }
}
