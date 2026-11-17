package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** 2.21: the Cookbook, the week's plan and the servings, kept per profile through a plain string store. */
class CookbookTest {
    private class Store : KitchenStorage {
        val map = HashMap<String, String>()
        override fun get(key: String): String? = map[key]
        override fun put(key: String, value: String?) { if (value == null) map.remove(key) else map[key] = value }
    }

    private val day = LocalDate.of(2026, 11, 3)

    @Test fun entriesAreKeptNewestFirstAndReadBack() {
        val store = Store()
        val book = Cookbook(store)
        assertEquals(emptyList<CookbookEntry>(), book.entries())
        val a = CookbookEntry(1L, "shakshuka", "Shakshuka", "dinner", day, 4, "More feta.\nAnd \"bread\".", "owner-1.jpg")
        val b = CookbookEntry(2L, "frozen-yogurt-berry-clusters", "Clusters", "snack", day.plusDays(1), 0, "", null)
        book.add(a); book.add(b)
        assertEquals(listOf(b, a), book.entries())
        assertEquals("a profile's store read again", listOf(b, a), Cookbook(store).entries())
        book.add(a.copy(rating = 5))
        assertEquals("the same entry saved again replaces it", listOf(a.copy(rating = 5), b), book.entries())
        // A store from a newer or broken version reads as what it can.
        store.map["cookbook"] = "[{\"at\":3,\"recipe\":\"x\",\"title\":\"X\",\"day\":\"2026-11-03\",\"rating\":9},{\"oops\":1}]"
        assertEquals(listOf(CookbookEntry(3L, "x", "X", "dinner", day, 5, "", null)), book.entries())
        store.map["cookbook"] = "not json"
        assertEquals(emptyList<CookbookEntry>(), book.entries())
    }

    @Test fun thePlanHoldsForItsWeekAndFiveAtMost() {
        val book = Cookbook(Store())
        assertEquals("2026-W45", Cookbook.week(day))
        assertEquals("2027-W01", Cookbook.week(LocalDate.of(2027, 1, 4)))
        assertEquals("the ISO year", "2026-W53", Cookbook.week(LocalDate.of(2027, 1, 1)))
        book.savePlan("2026-W45", listOf("a", "b", "c", "d", "e", "f"))
        assertEquals(listOf("a", "b", "c", "d", "e"), book.plan("2026-W45"))
        assertEquals("another week's plan is none", emptyList<String>(), book.plan("2026-W46"))
        book.savePlan("2026-W45", emptyList())
        assertEquals(emptyList<String>(), book.plan("2026-W45"))
    }

    @Test fun servingsAreKeptPerDish() {
        val book = Cookbook(Store())
        assertNull(book.servings("shakshuka"))
        book.saveServings("shakshuka", 4)
        assertEquals(4, book.servings("shakshuka"))
        book.saveServings("shakshuka", 99)
        assertEquals(Cookbook.SERVES_MAX, book.servings("shakshuka"))
    }

    @Test fun everyFinishedCookIsLoggedOnce() {
        val store = Store()
        val book = Cookbook(store)
        // Before the log: the plates saved stand in, so a profile that cooked before it is not on its first cook.
        book.add(CookbookEntry(1L, "shakshuka", "Shakshuka", "dinner", day, 4, "", null))
        assertEquals(listOf(Cooked(1L, "shakshuka", day, "dinner", rating = 4)), book.cooks())
        val a = Cooked(10L, "mug-cake", day.plusDays(1), "dessert", listOf("date-night"))
        assertTrue(book.cooked(a))
        assertFalse("the finish shown again is the same cook", book.cooked(a.copy(recipeId = "other")))
        assertEquals(listOf(a, Cooked(1L, "shakshuka", day, "dinner", rating = 4)), book.cooks())
        book.rate(10L, 5)
        book.rate(99L, 3)
        assertEquals(5, book.cooks().first().rating)
        assertEquals("a profile's store read again", book.cooks(), Cookbook(store).cooks())
        // Not a plate: a cook not saved to the Cookbook is logged all the same, and the Cookbook does not show it.
        assertEquals(1, book.entries().size)
        repeat(Cookbook.COOKS_MAX + 5) { book.cooked(Cooked(100L + it, "r", day, "dinner")) }
        assertEquals(Cookbook.COOKS_MAX, book.cooks().size)
        store.map["cooks"] = "[{\"at\":7,\"recipe\":\"x\",\"day\":\"2026-11-03\",\"rating\":9},{\"oops\":1}]"
        assertEquals(listOf(Cooked(7L, "x", day, "dinner", rating = 5)), book.cooks())
        store.map["cooks"] = "not json"
        assertEquals(emptyList<Cooked>(), book.cooks())
    }

    @Test fun theExtraKeepsItsStringsUnderItsOwnKeys() {
        val store = Store()
        val book = Cookbook(store)
        assertNull(book.extra("a"))
        book.setExtra("a", "1")
        assertEquals("1", book.extra("a"))
        assertEquals(setOf("extra:a"), store.map.keys)
        book.setExtra("a", null)
        assertTrue(store.map.isEmpty())
    }

    /** cook-two: a dish cooked together keeps its mark in the Cookbook and in the log; older entries read as before. */
    @Test fun aDishCookedTogetherKeepsItsMark() {
        val store = Store()
        val book = Cookbook(store)
        val alone = CookbookEntry(1L, "shakshuka", "Shakshuka", "dinner", day, 4, "", null)
        val two = CookbookEntry(2L, "steak-pan-sauce-greens", "Steak", "dinner", day, 5, "", "owner-2.jpg", together = true)
        book.add(alone); book.add(two)
        assertEquals(listOf(two, alone), Cookbook(store).entries())
        assertEquals("written only when true", 1, Regex("together").findAll(store.map.getValue("cookbook")).count())
        // An entry stored before cook-two (no field) reads as cooked alone; a stray value is not a yes.
        store.map["cookbook"] = "[{\"at\":3,\"recipe\":\"x\",\"title\":\"X\",\"day\":\"2026-11-03\",\"rating\":2,\"together\":\"yes\"},{\"at\":4,\"recipe\":\"y\",\"title\":\"Y\",\"day\":\"2026-11-03\",\"rating\":2}]"
        assertTrue(book.entries().none { it.together })
        // The log carries it too, and the plates standing in for an empty log keep it.
        val log = Cookbook(Store())
        log.add(two)
        assertTrue(log.cooks().single().together)
        assertTrue(log.cooked(Cooked(9L, "rice", day, "skill", together = true)))
        assertEquals("the new cook and the plate standing in", listOf(true, true), log.cooks().map { it.together })
        val solo = Cookbook(Store())
        solo.cooked(Cooked(1L, "rice", day, "skill"))
        assertFalse(solo.cooks().single().together)
        assertEquals(Cooked(9L, "rice", day, "skill", together = true), log.cooks().first())
        // The kitchen file is the profile's, in ProgressFiles.NAMES, so backup and import carry the string as it is.
        assertEquals(two, Cookbook.decode(Cookbook.encode(listOf(two))).single())
    }
}
