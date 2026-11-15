package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.praise.PraiseStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * cook-talk: a recipe's talk file (engine/cooking/Talk.kt) reads strictly but never breaks its recipe, its tips and questions
 * take turns kept per profile (TalkTurns), and CookLines lists every one for Liam's recordings. The test data is a library
 * recipe with its talk.json (test/resources/talk) and the bundled files in assets/cooking/talk.
 */
class TalkTest {
    @get:Rule val tmp = TemporaryFolder()

    private val drop = File("src/test/resources/talk/sausage-peppers-sheet-pan")
    private val recipe = Recipes.parse("recipe.json", File(drop, "recipe.json").readText(), remote = true, id = "sausage-peppers-sheet-pan")
    private val talkText = File(drop, "talk.json").readText()

    /** A profile's store, as Prefs.praiseStore keeps it. */
    private class MapStore : PraiseStore {
        val map = HashMap<String, String>()
        override fun read(key: String) = map[key]
        override fun write(key: String, value: String) { map[key] = value }
    }

    /** A small recipe: step 0 with a chat and an ask, step 1 with neither, step 2 with a chat only. */
    private val tiny = Recipe("tiny-test", "Tiny", 1, 10, listOf("salt"), listOf(
        CookStep("Heat the pan.", chat = "A hot pan stops sticking.", ask = "Is the pan hot?"),
        CookStep("Add the salt."),
        CookStep("Stir it in.", chat = "Stir from the edges."),
    ))
    private val tinyTalk = RecipeTalk(mapOf(
        0 to StepTalk(listOf("Hover a hand over it to feel the heat.", "A drop of water should dance."), listOf("Does a drop of water sizzle?")),
        2 to StepTalk(listOf("Scrape the bottom as you go.")),
    ))

    @After fun unbind() { Recipes.read = null; Talks.remoteRead = null; Talks.remote.clear() }

    @Test fun aGoodTalkFileReadsAgainstItsRecipe() {
        val t = Talks.parse("recipes/sausage-peppers-sheet-pan/talk.json", talkText, recipe)
        assertEquals("every step has talk", recipe.steps.indices.toSet(), t.steps.keys)
        assertTrue("two more tips a step", t.steps.values.all { it.chat.size == 2 })
        for (i in recipe.steps.indices) {
            assertEquals("step $i: its own chat first", recipe.steps[i].chat, t.tips(recipe, i).first())
            assertEquals(3, t.tips(recipe, i).size)
            assertEquals("step $i: its own ask, then one more", if (recipe.steps[i].ask.isBlank()) 0 else 2, t.asks(recipe, i).size)
            t.asks(recipe, i).forEach { assertTrue("$it is a question", it.endsWith("?")) }
        }
        // Both lists are optional; an empty object is a recipe with no more lines.
        assertEquals(RecipeTalk(mapOf(1 to StepTalk(listOf("x"), emptyList()))), Talks.parse("t.json", """{"steps":{"1":{"chat":["x"]}}}""", recipe))
        assertEquals(RecipeTalk.NONE, Talks.parse("t.json", """{"steps":{}}""", recipe))
    }

    @Test fun aBadTalkFileFailsNamingItsFileAndField() {
        fun fails(json: String, want: String) {
            try { Talks.parse("recipes/x/talk.json", json, recipe); fail("$json should fail") }
            catch (e: IllegalArgumentException) { assertTrue("\"${e.message}\" names $want", e.message!!.startsWith("cooking/recipes/x/talk.json: $want")) }
        }
        fails("""{"steps":{},"tips":[]}""", "tips: unknown field")
        fails("""{"steps":{"0":{"chat":["a"],"tip":["b"]}}}""", "steps.0.tip: unknown field")
        fails("""{"steps":{"12":{"chat":["a"]}}}""", "steps.12: not a step")
        fails("""{"steps":{"one":{"chat":["a"]}}}""", "steps.one: not a step")
        fails("""{"steps":{"0":{"chat":"a"}}}""", "steps.0.chat: expected a list")
        fails("""{"steps":{"0":{"ask":["  "]}}}""", "steps.0.ask[0]: expected text")
        fails("""{"chat":[]}""", "chat: unknown field")
        fails("""{}""", "steps: missing")
        fails("""{"steps":""", "(file): not JSON")
    }

    @Test fun aMissingOrBadTalkFileFallsBackToTheStepsOwnLines() {
        val rice = Recipes.all.first { it.id == "rice" }
        val logged = mutableListOf<String>()
        // Missing: the assets throw as AssetManager.open does.
        Recipes.read = { f -> if (f.startsWith("talk/")) throw java.io.FileNotFoundException(f) else File("src/main/assets/cooking", f).readText() }
        assertEquals(RecipeTalk.NONE, Talks.of(rice) { logged += it })
        assertTrue(logged.single(), "no talk file" in logged.single())
        // Bad: logged with its file and field, and the steps still say their own chat and ask.
        Recipes.read = { f -> if (f.startsWith("talk/")) """{"steps":{"0":{"tips":["x"]}}}""" else File("src/main/assets/cooking", f).readText() }
        val t = Talks.of(rice) { logged += it }
        assertEquals(RecipeTalk.NONE, t)
        assertTrue(logged.last(), "cooking/talk/rice.json: steps.0.tips: unknown field" in logged.last())
        rice.steps.indices.forEach { i -> assertEquals(listOf(rice.steps[i].chat).filter(String::isNotBlank), t.tips(rice, i)) }
        // A reader that fails some other way is caught too.
        Recipes.read = { f -> if (f.startsWith("talk/")) error("disk gone") else File("src/main/assets/cooking", f).readText() }
        assertEquals(RecipeTalk.NONE, Talks.of(rice) { logged += it })
        // A remote recipe with no talk anywhere, and one whose mirror read throws.
        assertEquals(RecipeTalk.NONE, Talks.of(recipe))
        Talks.remoteRead = { error("mirror gone") }
        assertEquals(RecipeTalk.NONE, Talks.of(recipe) { logged += it })
        assertTrue(logged.last(), "mirror gone" in logged.last())
        // The mirror's copy is used, and kept for the next session.
        val good = Talks.parse("t", talkText, recipe)
        Talks.remoteRead = { good }
        assertEquals(good, Talks.of(recipe))
        Talks.remoteRead = null
        assertEquals(good, Talks.of(recipe))
    }

    @Test fun everyBundledTalkFileReadsAndSaysNoCommand() {
        val files = File("src/main/assets/cooking/talk").listFiles { f -> f.extension == "json" }.orEmpty()
        for (f in files) {
            val id = f.nameWithoutExtension
            assertTrue("$id: a bundled recipe", id in Recipes.BUNDLED)
            val r = Recipes.all.first { it.id == id }
            val t = Talks.parse(Talks.bundledFile(id), f.readText(), r)
            for ((i, s) in t.steps) {
                // As RecipeTest's rule for a step's own chat and ask: never a line the recogniser takes for a command.
                for (l in s.chat + s.ask) assertTrue("$id step ${i + 1}: \"$l\" holds a command",
                    CookCommand.of(l).let { it == null || it == CookCommand.YES || it == CookCommand.NOT_YET })
                s.ask.forEach { assertTrue("$id step ${i + 1}: \"$it\" is a question", it.trimEnd().endsWith("?")) }
            }
            assertEquals("$id: Talks.of reads the same file", t, Talks.of(r))
        }
        println("talk: ${files.size} bundled talk files read")
    }

    @Test fun tipsTakeTurnsAcrossSessionsKeptPerProfile() {
        val store = MapStore()
        val tips = tinyTalk.tips(tiny, 0)
        assertEquals(listOf("A hot pan stops sticking.", "Hover a hand over it to feel the heat.", "A drop of water should dance."), tips)
        // Each cook is a new session (a new TalkTurns, nothing heard): it starts where the last left off, and wraps.
        val said = List(4) { TalkTurns(store).tip(tiny, 0, tinyTalk, emptyList()) }
        assertEquals(tips + tips[0], said)
        assertTrue("kept in the profile's store, one value per recipe", store.map.keys == setOf("talk.tiny-test"))
        // Another profile has its own turns.
        assertEquals(tips[0], TalkTurns(MapStore()).tip(tiny, 0, tinyTalk, emptyList()))
        // Steps take turns apart: step 2's first is its own chat.
        assertEquals("Stir from the edges.", TalkTurns(store).tip(tiny, 2, tinyTalk, emptyList()))
        assertEquals(tips[1], TalkTurns(store).tip(tiny, 0, tinyTalk, emptyList()))
        // A step with no tip at all says none.
        assertNull(TalkTurns(store).tip(tiny, 1, tinyTalk, emptyList()))
    }

    @Test fun backOnAStepIsADifferentTipAndNoneOnceAllAreHeard() {
        val turns = TalkTurns(MapStore())
        val heard = mutableListOf<String>()
        val first = turns.tip(tiny, 0, tinyTalk, heard)!!.also { heard += it }
        val again = turns.tip(tiny, 0, tinyTalk, heard)!!.also { heard += it }
        assertNotEquals("back on the step: a different tip", first, again)
        val third = turns.tip(tiny, 0, tinyTalk, heard)!!.also { heard += it }
        assertEquals(tinyTalk.tips(tiny, 0).toSet(), setOf(first, again, third))
        assertNull("every tip of the step heard this session: none", turns.tip(tiny, 0, tinyTalk, heard))
        // A tip heard this session is passed over even when it is the step's turn (the turn moves past it).
        val store = MapStore()
        TalkTurns(store).tip(tiny, 0, tinyTalk, emptyList())            // the last cook said tip 1; tip 2 is next
        assertEquals(tinyTalk.tips(tiny, 0)[2], TalkTurns(store).tip(tiny, 0, tinyTalk, listOf(tinyTalk.tips(tiny, 0)[1])))
    }

    @Test fun questionsTakeTurnsAndThereIsAlwaysOneWhenTheStepHasAny() {
        val store = MapStore()
        val asks = tinyTalk.asks(tiny, 0)
        assertEquals(listOf("Is the pan hot?", "Does a drop of water sizzle?"), asks)
        assertEquals(asks + asks[0], List(3) { TalkTurns(store).ask(tiny, 0, tinyTalk, emptyList()) })
        // Within a cook, a second question is the other one; once both are heard it still asks (yes / not yet needs one).
        val turns = TalkTurns(MapStore())
        val heard = mutableListOf<String>()
        repeat(2) { heard += turns.ask(tiny, 0, tinyTalk, heard)!! }
        assertEquals(asks.toSet(), heard.toSet())
        assertTrue(turns.ask(tiny, 0, tinyTalk, heard) in asks)
        // No question of its own: the session asks from the CHAT_ASK bag.
        assertNull(turns.ask(tiny, 1, tinyTalk, emptyList()))
        assertNull(turns.ask(tiny, 2, tinyTalk, emptyList()))
        // No talk file: the step's own ask every time, as before.
        assertEquals(List(3) { "Is the pan hot?" }, List(3) { TalkTurns(MapStore()).ask(tiny, 0, RecipeTalk.NONE, emptyList()) })
    }

    @Test fun aTipAddedLaterComesUpNext() {
        val store = MapStore()
        // Before the talk file: the step's one chat, cook after cook.
        assertEquals(List(2) { "A hot pan stops sticking." }, List(2) { TalkTurns(store).tip(tiny, 0, RecipeTalk.NONE, emptyList()) })
        // The talk file arrives: the next cook hears a new tip, not the old one again.
        assertEquals("Hover a hand over it to feel the heat.", TalkTurns(store).tip(tiny, 0, tinyTalk, emptyList()))
        // A kept place that is not a number (an older or broken value) starts the step over.
        store.map["talk.tiny-test"] = "0c=x,junk"
        assertEquals("A hot pan stops sticking.", TalkTurns(store).tip(tiny, 0, tinyTalk, emptyList()))
    }

    @Test fun cookLinesHoldEveryTalkVariant() {
        val t = Talks.parse("t", talkText, recipe)
        val lines = CookLines.of(recipe, t).toSet()
        val variants = t.steps.values.flatMap { it.chat + it.ask }
        assertTrue(variants.isNotEmpty())
        variants.forEach { assertTrue("\"$it\" is a cooking line", SpokenCatalog.normalize(it) in lines) }
        // Without its talk file a remote recipe has only its own lines.
        assertTrue(variants.none { SpokenCatalog.normalize(it) in CookLines.of(recipe).toSet() })
        // A bundled recipe's lines include its talk file's, read from assets/cooking/talk.
        for (r in Recipes.all) {
            val all = CookLines.of(r).toSet()
            val bt = Talks.of(r)
            r.steps.indices.forEach { i -> (bt.tips(r, i) + bt.asks(r, i)).forEach { assertTrue("${r.id}: \"$it\"", SpokenCatalog.normalize(it) in all) } }
        }
    }

    @Test fun theManifestNamesTheTalkFileAndTheMirrorKeepsIt() {
        val id = "sausage-peppers-sheet-pan"
        val manifest = """{"version":"2026-11-15-0000abcd","recipes":[
            {"id":"$id","title":"Sausage","photo":"recipes/$id/cover.webp","json":"recipes/$id/recipe.json","shelves":[],"category":"dinner","talk":"recipes/$id/talk.json"},
            {"id":"no-talk","title":"Plain","photo":"recipes/no-talk/cover.webp","json":"recipes/no-talk/recipe.json","shelves":[],"category":"dinner"},
            {"id":"bad-talk","title":"Bad","photo":"recipes/bad-talk/cover.webp","json":"recipes/bad-talk/recipe.json","shelves":[],"category":"dinner","talk":"../talk.json"}]}"""
        val m = TrendingManifest.parse(manifest)!!
        assertEquals(listOf("recipes/$id/talk.json", null, null), m.entries.map { it.talk })
        assertEquals("a bad talk path drops the talk, not the recipe", 3, m.entries.size)

        val host = mutableMapOf(TrendingManifest.LIBRARY to manifest, "recipes/$id/recipe.json" to File(drop, "recipe.json").readText(),
            "recipes/$id/talk.json" to talkText)
        var asked = 0
        val dir = tmp.newFolder("media")
        val cache = TrendingCache(dir, TrendingManifest.LIBRARY) { p -> asked++; host[p]?.toByteArray() }
        cache.refresh()
        val e = m.entries.first()
        val r = cache.recipe(e)!!
        val t = cache.talk(e, r)!!
        assertEquals(Talks.parse("t", talkText, r), t)
        assertTrue("kept in the mirror", File(dir, "recipes/$id/talk.json").isFile)
        assertEquals(t, cache.cachedTalk(r))
        assertNull("an entry naming none has none", cache.talk(m.entries[1], r))
        // Kept: not asked again unless fresh.
        val before = asked
        assertEquals(t, cache.talk(e, r))
        assertEquals(before, asked)
        // A bad upload under the same path: the kept copy stays (fresh), and a kept copy that no longer parses is deleted.
        host["recipes/$id/talk.json"] = """{"steps":{"0":{"tips":[]}}}"""
        val logged = mutableListOf<String>()
        assertEquals(t, cache.talk(e, r, fresh = true) { logged += it })
        assertTrue(logged.single(), "steps.0.tips: unknown field" in logged.single())
        File(dir, "recipes/$id/talk.json").writeText("not json")
        assertNull(cache.talk(e, r) { logged += it })
        assertTrue("the bad kept copy is gone", !File(dir, "recipes/$id/talk.json").isFile)
        // The host has none (an older staging): no talk, the recipe still reads.
        host.remove("recipes/$id/talk.json")
        assertNull(cache.talk(e, r))
        assertEquals(r, cache.recipe(e))
    }
}
