package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/**
 * cook-audit item 8 (walk.md: the salmon's "one and a half cups of water" read "1/2 and a half cups" at 1 and "2 and a half
 * cups" at 4). Every bundled recipe's list (and the library's, from SHARP_EARS_MEDIA when it is set, as LibraryTest) scaled to
 * 1, 2, 4 and 6 people: the faults found that way are gone, line by line and as rules over every line.
 */
class ServingsAuditTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    private fun s(line: String, from: Int, to: Int) = Servings.scale(line, from, to)

    @Test fun aWholeAndAHalfInWordsScalesAsOneAmount() {
        val water = "one and a half cups of water"           // salmon-lemon-rice, serves 2
        assertEquals(listOf("3/4 cup of water", water, "3 cups of water", "4 1/2 cups of water"), listOf(1, 2, 4, 6).map { s(water, 2, it) })
        assertEquals("2 1/2 teaspoons salt", s("1 and a quarter teaspoons salt", 2, 4))
        assertEquals("1 1/2 cups water", s("two and a half cups water", 5, 3))
        assertEquals(1.5, Servings.number("one and a half")!!, 0.0)
    }

    @Test fun theFaultsTheListsShowed() {
        // A share or a size never scales; a second amount after "and", "plus", "with" does.
        assertEquals("35 g dark chocolate, about 70 percent cocoa", s("70 g dark chocolate, about 70 percent cocoa", 2, 1))
        assertEquals("600 g beef mince, about 20 percent fat", s("300 g beef mince, about 20 percent fat", 2, 4))
        assertEquals("2 pieces fresh ginger, about 4 cm long", s("1 piece fresh ginger, about 4 cm long", 2, 4))
        assertEquals("75 g jasmine rice, and 140 ml water", s("150 g jasmine rice, and 280 ml water", 2, 1))
        assertEquals("1/2 tablespoon cornflour, plus 1/2 teaspoon for the sauce", s("1 tablespoon cornflour, plus 1 teaspoon for the sauce", 2, 1))
        assertEquals("4 teaspoons cornflour, stirred with 4 tablespoons cold water", s("2 teaspoons cornflour, stirred with 2 tablespoons cold water", 2, 4))
        // One piece weighs what it weighs: no "each" once the line counts one.
        assertEquals("1 salmon fillet, about 150 g", s("2 salmon fillets, about 150 g each", 2, 1))
        assertEquals("1 beef steak, about 250 g and 3 cm thick", s("2 beef steaks, about 250 g each and 3 cm thick", 2, 1))
        assertEquals("4 salmon fillets, about 150 g each", s("2 salmon fillets, about 150 g each", 2, 4))
        assertEquals("half a tin keeps the size of a tin", "1/2 tin of black beans, 400 g each", s("2 tins of black beans, 400 g each", 4, 1))
        // The counted word.
        assertEquals("1 boneless, skinless chicken breast, about 200 g in all", s("2 boneless, skinless chicken breasts, about 400 g in all", 2, 1))
        assertEquals("1 small boneless, skinless chicken breast, about 150 g", s("2 small boneless, skinless chicken breasts, about 150 g each", 2, 1))
        assertEquals("6 egg yolks", s("3 egg yolks", 2, 4))
        assertEquals("1/2 egg yolk", s("3 egg yolks", 6, 1))
        assertEquals("2 extra egg yolks", s("1 extra egg yolk", 2, 4))
        assertEquals("1 ramekin, about 150 ml", s("2 ramekins, about 150 ml each", 2, 1))
        assertEquals("2 ripe avocados", s("1 ripe avocado", 2, 4))
        assertEquals("1 English muffin", s("2 English muffins", 2, 1))
        assertEquals("4 paper muffin cases", s("6 paper muffin cases", 6, 4))
        assertEquals("1 ripe but firm pear, about 175 g in all", s("2 ripe but firm pears, about 350 g in all", 2, 1))
        assertEquals("2 x 400 g tins of black beans", s("1 x 400 g tin of black beans", 2, 4))
        assertEquals("1 sprig of rosemary", s("4 sprigs of rosemary", 4, 1))
        // Grams and millilitres whole ("7 1/2 g").
        assertEquals("8 g caster sugar", s("30 g caster sugar", 4, 1))
        assertEquals("7 ml whole milk, for the batter", s("60 ml whole milk, for the batter", 9, 1))
        // What was right stays right (2.22.1's rules).
        assertEquals("2 tins (400 g) of tomatoes", s("400 g tin of tomatoes", 2, 4))
        assertEquals("1 white fish fillet, such as cod or haddock, about 150 g", s("2 white fish fillets, such as cod or haddock, about 150 g each", 2, 1))
        assertEquals("2 white fish fillets, such as cod or haddock", s("1 white fish fillet, such as cod or haddock", 1, 2))
    }

    /** Every list the app can show, at 1, 2, 4 and 6: none of the faults above anywhere. */
    @Test fun everyListAtOneTwoFourAndSixPeople() {
        val lists = Recipes.all.filter { it.serves > 0 }.map { it.id to (it.serves to it.ingredients) }.toMutableList()
        val library = System.getenv("SHARP_EARS_MEDIA")?.let { File(it, "recipes") } ?: File("src/test/resources/library")
        library.listFiles().orEmpty().map { File(it, "recipe.json") }.filter { it.isFile }.forEach { f ->
            val m = MiniJson.read(f.readText()) as Map<*, *>
            lists += f.parentFile.name to (((m["serves"] as Number).toInt()) to (m["ingredients"] as List<*>).map { it as String })
        }
        assertTrue("the bundled dishes and the library fixture at least: ${lists.size}", lists.size > 12)
        val bad = mutableListOf<String>()
        for ((id, list) in lists) for (line in list.second) for (to in listOf(1, 2, 4, 6)) {
            val out = s(line, list.first, to)
            fun fail(why: String) { bad += "$id: \"$line\" for $to: \"$out\" ($why)" }
            if (Regex("""^\S+ and a (half|quarter)\b""").containsMatchIn(out) && out != line) fail("a word amount half scaled")
            if (Regex("""\d+(?: \d+/\d+)? (percent|%)""").findAll(out).map { it.value }.toList() != Regex("""\d+(?: \d+/\d+)? (percent|%)""").findAll(line).map { it.value }.toList()) fail("a share scaled")
            // A size in the tail is the piece's ("about 4 cm long"); a leading one is the amount ("a 2 cm piece of ginger" for 4 is 4 cm).
            fun sizes(t: String) = Regex("""\d+ (cm|mm)\b""").findAll(t.substringAfter(',', "")).map { it.value }.toList()
            if (sizes(out) != sizes(line)) fail("a size scaled")
            if (out.startsWith("1 ") && Regex("""\d\s*(g|ml|kg)\s+each\b""").containsMatchIn(out) && out != line) fail("each, of one")
            if (Regex("""^\d+ \d+/\d+ (g|ml)\b|^\d+/\d+ (g|ml)\b""").containsMatchIn(out)) fail("a fraction of a gram")
            if (Regex("""^1 (?!\d)(\S+ ){0,4}(eggs|fillets|steaks|breasts|thighs|chops|ramekins|avocados|aubergines|courgettes|pears|sprigs|muffins)\b""").containsMatchIn(out) &&
                !Regex("""\b(of|or|and)\b""").containsMatchIn(out.substringBefore(Regex("""(eggs|fillets|steaks|breasts|thighs|chops|ramekins|avocados|aubergines|courgettes|pears|sprigs|muffins)\b""").find(out)!!.value))) fail("one, plural")
            if (Regex("""\beggs (yolk|white)""").containsMatchIn(out)) fail("eggs yolks")
        }
        assertEquals(bad.joinToString("\n"), 0, bad.size)
    }
}
