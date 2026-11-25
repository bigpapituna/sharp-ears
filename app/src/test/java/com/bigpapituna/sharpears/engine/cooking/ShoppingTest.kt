package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** cook-find: the shopping list and the pantry that remembers (Shopping): merging, ticking, staples that drop off. */
class ShoppingTest {
    private class Mem : KitchenStorage {
        val m = mutableMapOf<String, String>()
        override fun get(key: String) = m[key]
        override fun put(key: String, value: String?) { if (value == null) m.remove(key) else m[key] = value }
    }

    @Test fun aLinesThingIsItsKey() {
        assertEquals("olive oil", Shopping.key("2 tablespoons olive oil"))
        assertEquals("olive oil", Shopping.key("Olive oil, for frying"))
        assertEquals("olive oil", Shopping.key("olive oil for the pan"))
        assertEquals("garlic", Shopping.key("4 cloves of garlic"))
        assertEquals("garlic", Shopping.key("4 garlic cloves"))
        assertEquals("salt", Shopping.key("a pinch of salt"))
        assertEquals("salt", Shopping.key("1 teaspoon salt"))
        assertEquals("onion", Shopping.key("2 large onions"))
        assertEquals("chopped tomato", Shopping.key("400 g tin of chopped tomatoes"))
        assertEquals("creme fraiche", Shopping.key("200 ml crème fraîche"))
        assertEquals("butter", Shopping.key("30 g butter (soft)"))
        assertEquals("", Shopping.key("2 tablespoons"))
    }

    @Test fun thePantrySubtractsItsStaplesAndNothingElse() {
        val staples = setOf("salt", "olive oil", "garlic")
        val lines = listOf("1 onion", "a pinch of salt", "2 tablespoons olive oil", "1 tablespoon sesame oil", "4 cloves of garlic", "1 tin of tomatoes", "salted butter")
        // Only the very thing: a sesame oil is not the olive oil, salted butter is not salt.
        assertEquals(listOf("1 onion", "1 tablespoon sesame oil", "1 tin of tomatoes", "salted butter"), Shopping.without(lines, staples))
        val a = Shopping.add(emptyList(), lines, staples)
        assertEquals(4, a.added)
        assertEquals(listOf("a pinch of salt", "2 tablespoons olive oil", "4 cloves of garlic"), a.skipped)
        assertEquals(lines, Shopping.without(lines, emptySet()))
    }

    @Test fun addingMergesWithWhatIsLeftToBuyAndKeepsTheTicked() {
        val items = listOf(ShopItem("1 onion"), ShopItem("1 lemon", done = true))
        val a = Shopping.add(items, listOf("2 onions", "1 lemon", "  ", "salt"), setOf("salt"))
        assertEquals(listOf(ShopItem("3 onions"), ShopItem("1 lemon"), ShopItem("1 lemon", done = true)), a.items)
        assertEquals(2, a.added)
        assertEquals(listOf("salt"), a.skipped)
    }

    @Test fun theStoreTicksClearsAndRemembersStaples() {
        val mem = Mem()
        val s = Shopping(mem)
        s.add(listOf("1 onion", "2 tablespoons olive oil", "1 lemon"))
        assertEquals(3, s.items().size)
        s.tick(2)
        assertTrue(s.items()[2].done)
        s.tick(2)
        assertTrue(!s.items()[2].done)
        s.tick(0)
        s.clearDone()
        assertEquals(listOf("2 tablespoons olive oil", "1 lemon"), s.items().map { it.text })
        // "I have this": a staple from now on, and gone from the list.
        s.have(s.items()[0])
        assertEquals(setOf("olive oil"), s.staples())
        assertEquals(listOf("1 lemon"), s.items().map { it.text })
        val again = s.add(listOf("olive oil, for frying", "1 lime"))
        assertEquals(listOf("olive oil, for frying"), again.skipped)
        assertEquals(listOf("1 lemon", "1 lime"), s.items().map { it.text })
        // Kept between visits: a new Shopping over the same file reads it back.
        assertEquals(s.items(), Shopping(mem).items())
        s.forget("olive oil")
        assertEquals(emptySet<String>(), s.staples())
        assertEquals(null, mem.m["staples"])
        s.clear()
        assertEquals(emptyList<ShopItem>(), s.items())
        assertEquals(null, mem.m["shopping"])
    }

    @Test fun aBadStoredListReadsAsNoneAndTheTextIsWhatIsLeft() {
        val mem = Mem().apply { m["shopping"] = "not json" }
        assertEquals(emptyList<ShopItem>(), Shopping(mem).items())
        assertEquals(listOf(ShopItem("a")), Shopping.decode("""[{"t":"a"},{"t":""},{"x":1},3]"""))
        val items = listOf(ShopItem("1 onion"), ShopItem("1 lemon", done = true), ShopItem("salt"))
        assertEquals(items, Shopping.decode(Shopping.encode(items)))
        assertEquals("Shopping list\n\n1 onion\nsalt", Shopping.text(items))
    }
}
