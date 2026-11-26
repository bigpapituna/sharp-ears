package com.bigpapituna.sharpears.ui.cooking

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-find: the wiring that lives in composables the JVM can only read. The rules themselves are tested Android-free
 * (DishSearchTest, DishFiltersTest, TonightPickTest and the rest).
 */
class CookFindWiringTest {
    private fun src(path: String) = File("src/main/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")
    private val tonight = src("ui/cooking/Tonight.kt")

    /** Item 4: Plan my week's grocery list button sits above the dish rows, where it shows without scrolling. */
    @Test fun theGroceryButtonIsAtTheTop() {
        val plan = tonight.substring(tonight.indexOf("private fun PlanSheet("))
        val button = plan.indexOf("Text(\"Make the grocery list\")")
        assertTrue(button > 0 && button < plan.indexOf("dinners.forEach { r ->"))
        assertTrue(plan.indexOf("Text(\"Pick up to \${Cookbook.PLAN_MAX}.") < button)
    }

    /** Items 1 and 2: the search and the filters cover what Tonight shows; Plan my week keeps every dish. */
    @Test fun theSearchAndFiltersCoverTonight() {
        assertTrue("val fitted = remember(dinners, filter) { DishFilters.apply(dinners, filter) }" in tonight)
        assertTrue("DishSearch.search(fit, query)" in tonight && "Kitchen.shelf(fit, s)" in tonight && "Kitchen.byCategory(fit)" in tonight)
        assertTrue("WhatToEat(fit, kitchen," in tonight && "PlanSheet(Kitchen.plannable(dinners), kitchen, week" in tonight)
        assertTrue("if (!r.allergensLabelled) Text(NO_ALLERGEN_LABEL" in src("ui/cooking/RecipePage.kt"))
    }

    /** Item 5: the recipe page's cart and Plan my week put lines on the kept list; the week's list leaves the staples off. */
    @Test fun theShoppingListTakesTheDishAndTheWeek() {
        val page = src("ui/cooking/RecipePage.kt")
        assertTrue("val a = kitchen.shop.add(lines)" in page && "ShoppingSheet(kitchen, note, onDismiss = { shopping = null })" in page)
        assertTrue("val list = Shopping.without(all, staples)" in tonight && "val a = kitchen.shop.add(list)" in tonight)
        assertTrue("onValueChange = { onTick() }" in tonight && "kitchen.shop.have(item)" in tonight && "kitchen.shop.forget(st)" in tonight)
        // In the profile's own kitchen file, so backup, import and deleting the profile cover it.
        assertTrue("val shop = Shopping(storage)" in src("data/KitchenStore.kt"))
    }

    /** Item 6: a kid's or big kid's download is the pictures only; a downloaded clip plays from the mirror. */
    @Test fun aDownloadNeverFetchesTheCoachForAKid() {
        val d = src("ui/cooking/RecipeDownloads.kt")
        assertTrue("val grownUp = who.kind == ProfileKind.ADULT && !who.isKid && !who.bigKid" in d)
        assertTrue("val voice = grownUp && com.bigpapituna.sharpears.extras.Extras.narratesCooking()" in d)
        assertTrue("if (voice) listOf(Narration.recipe(r), Narration.pack(Narration.KITCHEN)) else emptyList()" in d)
        assertTrue("Offline.set(r, r.steps.indices.map { stepPhoto(r.id, it)?.path }, clips, cover, voice)" in d)
        assertTrue("OfflineRow(r" in src("ui/cooking/RecipePage.kt"))
        val clip = src("ui/cooking/StepClip.kt")
        assertTrue("if (kept != null) player.setMediaSource(ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context))" in clip)
    }

    /** Item 7: on mobile data the first download asks; Wait for Wi-Fi is the first button and what a dismissal keeps. */
    @Test fun mobileDataIsAskedAboutOnce() {
        val d = src("ui/cooking/RecipeDownloads.kt")
        assertTrue("fun ask() { if (go() == DataGo.ASK) asking = true else RecipeDownloads.start(set, units, go) }" in d)
        assertTrue("onDismissRequest = { asking = false; kitchen.dataUse = DataUse.answered(null)" in d)
        assertTrue("confirmButton = { TextButton(onClick = { asking = false; kitchen.dataUse = DataUse.answered(false)" in d)
        // The coach's lines wait with the files: wanted only once the network says go.
        val start = d.substring(d.indexOf("fun start(set: OfflineSet"))
        assertTrue(start.indexOf("while (go() != DataGo.NOW) delay(WAIT_POLL_MS)") < start.indexOf("voice.forEach { Narration.want(it) }"))
    }

    /** walk-238: Tonight's pick is held for the day once shown (TonightPickTest.aPickShownHoldsWhenAFeedAddsDishes has the rule). */
    @Test fun tonightsPickIsHeldOnceShown() {
        assertTrue("var held by remember(kitchen.profileId, day) { mutableStateOf(TonightPick.heldOn(kitchen.tonightPick, day)) }" in tonight)
        assertTrue("TonightPick.shown(picks, held)?.let { r ->" in tonight)
        assertTrue("LaunchedEffect(r.id, day) { if (r.id != held) { holdPick(r.id)" in tonight)
        assertTrue("onAgain = { TonightPick.next(picks, r)?.let { n -> holdPick(n.id)" in tonight)
        assertTrue("TonightPick.pick(" !in tonight && "var roll" !in tonight && "roll++" !in tonight)
    }
}
