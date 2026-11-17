package com.bigpapituna.sharpears.ui.cooking

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-two: where a rule lives in a composable the JVM can only read it. The rules themselves (turns, swap, handoffs, the
 * pair's set, the halves) are tested Android-free in engine/cooking/CookTwoTest; the Cookbook's mark in CookbookTest.
 */
class CookTwoWiringTest {
    private fun src(path: String) = File("src/main/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")
    private val s = src("ui/cooking/CookSession.kt")

    /** 2.22.1's rule: the turns, the steps handed over and the greeting are saved state, and a recreate says none of them again. */
    @Test fun theTurnsAreSavedAndARecreateSaysNothingAgain() {
        // 2.31.0 gate: and only where the build's extra offers it for the profile (never in a build without it, ExtrasDoorTest).
        assertTrue("val together = rememberSaveable { kitchen.together && Extras.together() }" in s)
        for (v in listOf("swapped", "handed")) assertTrue("$v is saved", Regex("""val $v = rememberSaveable[ ({]""").containsMatchIn(s))
        assertTrue("var greeted by rememberSaveable { mutableStateOf(false) }" in s)
        // The handoff is in the step's opening, after the recreate guard and before the step's own line.
        val opening = s.indexOf("if (opened == at) return@LaunchedEffect")
        val handoff = s.indexOf("CookTwo.handoffAt(at, swapped, handed, talk)?.let { handOff(it) }")
        assertTrue(opening in 1 until handoff && handoff < s.indexOf("say(step.text, onScreen = true)", opening))
        // Once a step: handOff marks it; the greeting once a cook, never QUIET.
        assertTrue("handed += at" in s && "if (!together || greeted || talk == CookTalk.QUIET || play.two.start.isEmpty()) return" in s)
        assertTrue("if (talk != CookTalk.QUIET) { greetTwo(); say(PREP_LINE) }" in s && "if (at == 0) greetTwo()" in s)
    }

    @Test fun theChipAndSwapGiveTheStepBeingCookedToTheOther() {
        assertTrue("c == CookCommand.SWAP -> swap(by)" in s && "CookCommand.NOT_YET, CookCommand.SWAP -> {}" in s)
        assertTrue("if (!together || phase != Phase.COOK) return" in s)
        assertTrue("val turned = CookTwo.swap(swapped.toList(), at)" in s)
        assertTrue("CookTwo.handoffOnSwap(at, swapped, handed, talk)?.let { handOff(it) }" in s)
        assertTrue("if (together) TurnChip(CookTwo.whose(view, swapped), view == at) { command(CookCommand.SWAP, \"button\") }" in s)
        // The checklist's halves; the pair's wait moments in place of the solo ones (CookTwo.waits picks the set).
        assertTrue("CookTwo.halves(needs.size)" in s && "Prep(needs, ticked, Modifier.weight(1f), together," in s)
        assertTrue("CookTwo.waits(play, together).isNotEmpty() && CookPlay.waitDue(" in s)
        assertTrue("Heated.next(CookTwo.waitBag(together), CookTwo.waits(play, together).map { it.id }" in s)
    }

    @Test fun theFinishAndTheCookbookCarryIt() {
        assertTrue("doneLine.value = if (!dinner) finish else if (together && play.two.finish.isNotEmpty()) Heated.next(CookTwo.FINISH_BAG, play.two.finish)" in s)
        assertTrue("CookFinish(recipe, kitchen, doneLine.value, together, onDone =" in s)
        val finish = src("ui/cooking/CookFinish.kt")
        assertTrue("Cooked(cookAt, r.id, AppClock.today(), r.category, r.shelves, together = together)" in finish)
        assertTrue("CookbookEntry(System.currentTimeMillis(), r.id, r.title, r.category, AppClock.today(), rating, notes.trim(), photo, together)" in finish)
        assertTrue("if (e.together) Text(COOKED_TOGETHER," in src("ui/cooking/CookbookTab.kt"))
        // The switch: per profile, on the recipe page, plain words.
        val page = src("ui/cooking/RecipePage.kt")
        assertTrue("var together by remember { mutableStateOf(kitchen.together) }" in page && "kitchen.together = it" in page)
        assertTrue("Text(\"Cooking together\"" in page)
        // 2.31.0 gate: the switch shows only where the build's extra offers it.
        assertTrue("if (com.bigpapituna.sharpears.extras.Extras.together()) Row(" in page)
        assertTrue(page.indexOf("Extras.together()") < page.indexOf("Text(\"Cooking together\""))
        assertTrue("get() = p.getString(\"together\", null) == \"on\"" in src("data/KitchenStore.kt"))
    }
}
