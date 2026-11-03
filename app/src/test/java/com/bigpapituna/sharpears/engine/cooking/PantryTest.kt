package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Test

/** "What have you got?": dinners that use what is picked, those using the most first; skills never. */
class PantryTest {
    private fun r(id: String, vararg ing: String, skill: Boolean = false) =
        Recipe(id, id.replaceFirstChar(Char::uppercase), if (skill) 0 else 2, 20, ing.toList(), listOf(CookStep("s")), skill)
    private val all = listOf(
        r("carbonara", "200 g spaghetti", "3 eggs", "Pecorino"),
        r("risotto", "Arborio rice", "Mushrooms", "1 onion", "Parmesan"),
        r("salmon", "2 salmon fillets", "1 lemon"),
        r("eggplant", "1 eggplant", "Olive oil"),
        r("eggs", "5 eggs", skill = true),
    )
    private fun ids(vararg have: String) = Pantry.filter(all, have.toSet()).map { it.id }

    @Test fun nothingPickedShowsEveryDinner() = assertEquals(listOf("carbonara", "risotto", "salmon", "eggplant"), ids())

    @Test fun aChipMatchesItsWordsNotPartsOfOthers() {
        assertEquals("eggplant has no egg", listOf("carbonara"), ids("Eggs"))
        assertEquals(listOf("carbonara"), ids("Pasta"))
        assertEquals(listOf("salmon"), ids("Fish"))
    }

    @Test fun moreMatchesFirstThenTitle() {
        assertEquals(listOf("risotto", "carbonara"), ids("Cheese", "Mushrooms"))
        assertEquals(listOf("carbonara", "risotto"), ids("Cheese"))
    }

    @Test fun nothingMatchesIsEmpty() = assertEquals(emptyList<String>(), ids("Beef"))

    @Test fun aDozenChips() = assertEquals(12, Pantry.CHIPS.size)
}
