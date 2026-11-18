package com.bigpapituna.sharpears.ui

import com.bigpapituna.sharpears.engine.Exercise
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.StepKind
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.ui.playground.hasPlaygroundStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.20 (docs/PACKS-PLAN.md), read from the sources (composables): Home's subject chips and Learn per subject, the lesson runner's
 * host for a subject's own steps, and the player's notes and keys behind the [Lane] interface with the keyboard lane drawing
 * exactly what the player drew before.
 */
class SubjectWiringTest {
    private val root = File("src/main/java/com/bigpapituna/sharpears")
    private fun src(f: String) = File(root, f).readText().replace("\r\n", "\n")
    private val activity = src("MainActivity.kt")

    @Test fun homeChoosesTheSubjectAndLearnShowsItsRoad() {
        // 2.20 picker: the badge on every tab (HomeShell's subject slot) opens the gallery, whose pick lands on Learn.
        assertTrue("com.bigpapituna.sharpears.ui.SubjectBadge(chosen, rail, onClick = { subjectsOpen.value = true;" in activity)
        assertTrue("prefs.subject = sub; Log.d(TAG, \"subject: \${sub.id} chosen in the gallery\")\n" +
            "                                        screen = Screen.Home(HomeTab.LEARN)" in activity)
        assertTrue("route == \"subjects\" -> Screen.Home(HomeTab.TODAY).also { subjectsOpen.value = true }" in activity)
        assertTrue("!prefs.subjectGalleryShown" in activity && "prefs.subjectGalleryShown = true; subjectsOpen.value = true" in activity)
        assertTrue("SubjectChips" !in activity && "SubjectChips" !in src("ui/Subjects.kt"))
        val shell = src("ui/HomeShell.kt")
        assertTrue("header = subject?.let { { it(true) } }" in shell && "it(false) } }" in shell)
        assertTrue("path = learnPath, subject = subject," in activity)
        assertTrue("chords = if (current.mapHome || !piano) null else ({" in activity)
        val learn = src("ui/LearnScreen.kt")
        assertTrue("LearnTabs.tabs(kid, reader, com.bigpapituna.sharpears.engine.nav.Simple.shown(layout, more), subject)" in learn)
        assertTrue("if (path.lessons.isEmpty()) SubjectSoon(subject) else Road(" in learn)
        // Today on another subject: its card in place of piano's plan, piano's rows hidden; piano's Today as before.
        val today = src("ui/TodayScreen.kt")
        assertTrue("if (subjectCard != null) subjectCard() else TodayCardView(shown, goal, a, quest, showStart = welcomeBack == null)" in today)
        assertTrue("if (micBanner && !other)" in today && "if (!other) knownChords?.invoke()" in today && "if (!other) when (cont) {" in today)
        assertTrue("subjectCard = if (!otherSubject) null else { {" in activity)
    }

    @Test fun anySubjectsLessonOpensAndRestores() {
        // The debug route and a screen restored after a fold find any subject's lesson; its "Next lesson" is on its own road.
        // 2.22.1 (QA K-12): a recipe's bare id finds its "cook-" lesson; an unknown one opens Home, no NullPointerException.
        assertTrue("com.bigpapituna.sharpears.engine.subject.Courses.lesson(id) ?: com.bigpapituna.sharpears.engine.subject.Courses.lesson(com.bigpapituna.sharpears.engine.cooking.COOK_PREFIX + id)\n" +
            "                    ?: error(\"no lesson \\\"\$id\\\"\")" in activity)
        assertTrue("\"lesson\" -> arg.substringAfter(\":\").let { id -> com.bigpapituna.sharpears.engine.subject.Courses.lesson(id) }" in activity)
        assertTrue("com.bigpapituna.sharpears.engine.subject.Courses.path(sub)\n                                }.after(l) { prefs.lessonDone(it) }" in activity)
        assertTrue("com.bigpapituna.sharpears.engine.subject.Courses.path(subject)" in src("ui/LessonScreen.kt"))
    }

    @Test fun aSubjectsStepDrawsItselfInTheSharedRunner() {
        val lesson = src("ui/LessonScreen.kt")
        val host = lesson.indexOf("} else if (hasSubjectStage(step)) {")
        assertTrue(host > 0 && host < lesson.indexOf("} else if (step.exercise == null) {"))
        assertTrue("SubjectStage(step, lesson.id, deps, onEnded = { exerciseEnded(step, it) }" in lesson)
        val stage = src("ui/Subjects.kt")
        // 2.20 merge: each subject's line draws its own stage now.
        assertTrue("is Game.ChessPuzzle -> Box(modifier) { com.bigpapituna.sharpears.ui.chess.ChessPuzzleStage(g, onEnded) }" in stage)
        assertTrue("is Game.ChessReach -> Box(modifier) { com.bigpapituna.sharpears.ui.chess.ChessReachStage(g, onEnded) }" in stage)
        assertTrue("is Game.CookSession -> com.bigpapituna.sharpears.ui.cooking.CookSession(g, deps, onEnded, modifier)" in stage)
        // The predicates: a subject's step is never a Playground stage, a Playground step never a subject's.
        val puzzle = Step(StepKind.PLAY, "Find the mate.", game = Game.ChessPuzzle("mateIn1", 400..800, 5))
        val withExercise = puzzle.copy(exercise = Exercise(right = "C4:1"))
        assertTrue(hasSubjectStage(puzzle))
        assertTrue(hasSubjectStage(Step(StepKind.PLAY, "Cook.", game = Game.CookSession("eggs"))))
        assertFalse(hasPlaygroundStage(puzzle))
        assertFalse(hasPlaygroundStage(withExercise))
        val clap = Step(StepKind.PLAY, "Clap.", Exercise(right = "C4:1"), game = Game.CLAP)
        assertTrue(hasPlaygroundStage(clap))
        assertFalse(hasSubjectStage(clap))
    }

    /**
     * 2.21 kitchen: cooking's Learn is Tonight (the shelves, the pantry its last shelf), Skills and the Cookbook; a dish from
     * Tonight opens at its session; every bundled recipe has its picture (a new one needs one). cook-shelves: Skills is open
     * shelves (ui/cooking/Skills.kt), not the road, which stays piano's and the other subjects'.
     */
    @Test fun cookingIsTonightSkillsAndCookbookAndEveryRecipeHasItsPicture() {
        val learn = src("ui/LearnScreen.kt")
        assertTrue("LearnTabs.Tab.ROAD -> androidx.compose.runtime.key(subject) {" in learn)
        assertTrue("LearnTabs.Tab.SKILLS -> skills?.invoke()" in learn)
        assertTrue("com.bigpapituna.sharpears.ui.cooking.KitchenSkills(kitchen, done = { pv >= 0 && prefs.lessonDone(it) }," in activity)
        val skills = src("ui/cooking/Skills.kt")
        assertTrue("no road on the shelves", listOf("Road(", "StopRow", "numberOf", "path.next").none { it in skills })
        assertTrue("LearnTabs.Tab.TONIGHT -> tonight?.invoke()" in learn)
        assertTrue("LearnTabs.Tab.COOKBOOK -> cookbook?.invoke { choose(LearnTabs.Tab.TONIGHT) }" in learn)
        assertTrue("PantryButton" !in learn && "levelExtra" !in learn)
        assertTrue("com.bigpapituna.sharpears.ui.cooking.KitchenTonight(kitchen, done = { pv >= 0 && prefs.lessonDone(it) }," in activity)
        assertTrue("onCook = { screen = Screen.Lesson(it, s, step = 1) }" in activity)
        assertTrue("com.bigpapituna.sharpears.ui.cooking.KitchenCookbook(kitchen," in activity)
        assertTrue("Shelf.PANTRY.title" in src("ui/cooking/Tonight.kt"))
        for (id in com.bigpapituna.sharpears.engine.cooking.Recipes.BUNDLED) assertTrue(id, com.bigpapituna.sharpears.ui.cooking.recipeArt(id) != null)
    }

    @Test fun thePlayerDrawsItsLaneThroughTheInterface() {
        val player = src("ui/PlayerScreen.kt")
        assertTrue("lane: Lane = KeyboardLane," in player)
        assertTrue("lane.Notes(LaneNotes(" in player)
        assertTrue("lane.Surface(LaneSurface(" in player)
        // The player no longer draws the keyboard lane's parts itself.
        for (part in listOf("NoteLane(", "Keyboard(", "GhostHand(", "KeyGlow(", "PointingHand(", "OctaveArrow(")) assertFalse(part, part in player)
        // The keyboard lane draws them as the player did: the notes, then the keys with the ghost hand and the stuck hints over them.
        val lane = src("ui/Lane.kt")
        val keyboard = lane.substringAfter("object KeyboardLane : Lane {")
        assertEquals(1, keyboard.split("NoteLane(").size - 1)
        val surface = keyboard.substringAfter("override fun Surface(")
        val order = listOf("Keyboard(", "GhostHand(", "KeyGlow(", "PointingHand(", "OctaveArrow(").map { surface.indexOf(it) }
        assertTrue("$order", order.all { it > 0 } && order == order.sorted())
        assertTrue("if (hint >= HintStep.GLOW && expected.isNotEmpty()) KeyGlow(pulsing," in surface)
        assertTrue("finger = fingers[point] ?: 2)" in surface)
    }
}
