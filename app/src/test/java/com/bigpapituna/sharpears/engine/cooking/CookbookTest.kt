package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
