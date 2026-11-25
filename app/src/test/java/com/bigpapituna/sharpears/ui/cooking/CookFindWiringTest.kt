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
}
