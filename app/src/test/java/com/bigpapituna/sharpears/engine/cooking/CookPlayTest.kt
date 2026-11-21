package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.engine.praise.PraiseStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * cook-play (engine/cooking/CookPlay.kt): the play file read strictly and whole, its targets for the content writer, the wait
 * moment's rules, the cards' ears, the new voice commands, the taste test on real steps, the turns, and CookLines.
 */
class CookPlayTest {
    private val file = File("src/main/assets/cooking/${CookPlay.FILE}")
    private fun read() = CookPlay.parse(file.readText())

    // ---- the content file -------------------------------------------------------------------------------------------------

    /** The whole file parses (every entry, every line checked by the parser) and the app's copy is the same. */
    @Test fun thePlayFileParsesWhole() {
        val p = read()
        for (k in WaitKind.entries) assertTrue("at least 3 ${k.name.lowercase()}", p.waits.count { it.kind == k } >= 3)
        assertTrue("at least 3 rescue problems", p.rescue.size >= 3)
        for (t in Taste.entries) assertTrue("a line for ${t.key}", p.taste[t].orEmpty().isNotEmpty())
        assertTrue("at least 3 yes chef lines", p.yesChef.size >= 3)
        for (w in p.waits) {
            assertEquals(w.id, 2, w.answers.size); assertEquals(w.id, 2, w.react.size)
            when (w.kind) {
                WaitKind.QUIZ -> { assertTrue(w.id, w.right in 0..1); assertTrue(w.id, w.react.all(String::isNotBlank)) }
                WaitKind.TEASE -> { assertEquals(-1, w.right); assertTrue(w.id, w.react.all(String::isNotBlank)) }
                WaitKind.DARE -> { assertEquals(CookPlay.DARE_ANSWERS, w.answers); assertTrue(w.react[0].isNotBlank()); assertEquals("", w.react[1]) }
            }
            assertTrue("${w.id}: a question or a dare ends the line", w.say.last() in ".?")
        }
        for (r in p.rescue) assertTrue(r.id, r.problem.isNotBlank() && r.fixes.size == 2)
        assertEquals(p, CookPlay.content)
        // Every line is new to the kitchen: none is a step, a tip or a bag line already (they would share one recording).
        val old = (Recipes.all.flatMap { r -> r.steps.flatMap { listOf(it.text, it.chat, it.ask) } } + PaceBag.entries.flatMap { it.lines }).toSet()
        for (l in p.lines()) assertFalse("\"$l\" is already a kitchen line", l in old)
    }

    /** What docs/cook-play-content.md asks the writer for; printed, not failed, until the file is full. */
    @Test fun theWritersTargets() {
        val p = read()
        val want = mapOf("quiz" to 24, "tease" to 24, "dare" to 12)
        for ((k, n) in want) println("play: ${k} ${p.waits.count { it.kind.name.lowercase() == k }} of $n")
        println("play: rescue ${p.rescue.size} of ${RESCUE.size}; missing ${RESCUE - p.rescue.map { it.id }.toSet()}")
        for (t in Taste.entries) println("play: taste.${t.key} ${p.taste[t].orEmpty().size} of 4")
        println("play: yesChef ${p.yesChef.size} of 16 (8 for anyone, 8 with a woman's and a man's take)")
        assertTrue("a rescue id outside the twelve: ${p.rescue.map { it.id } - RESCUE}", p.rescue.all { it.id in RESCUE })
    }

    @Test fun theParserIsStrict() {
        val good = """{"wait":[{"id":"q","kind":"quiz","say":"Salt or sugar?","answers":["Salt","Sugar"],"answer":0,"right":"Yes.","wrong":"No."}],
            "rescue":[{"id":"too-salty","problem":"Too salty","fix":["One.","Two."]}],
            "taste":{"salt":["S."],"sharp":["A."],"heat":["H."],"nothing":["N."]},"yesChef":["Lovely."]}"""
        val p = CookPlay.parse(good)
        assertEquals(listOf("Yes.", "No."), p.waits[0].react)
        assertEquals(listOf("No.", "Yes."), CookPlay.parse(good.replace("\"answer\":0", "\"answer\":1")).waits[0].react)
        fun bad(json: String, field: String) = try { CookPlay.parse(json); fail("no error for $field") } catch (e: IllegalArgumentException) {
            assertTrue("${e.message} names $field", e.message!!.startsWith("cooking/play/play.json: $field"))
        }
        bad(good.replace("\"yesChef\"", "\"yesChief\""), "yesChief")
        bad(good.replace("\"kind\":\"quiz\"", "\"kind\":\"riddle\""), "wait[0].kind")
        bad(good.replace(",\"answer\":0", ""), "wait[0].answer")
        bad(good.replace("[\"Salt\",\"Sugar\"]", "[\"Salt\",\"Sugar\",\"Flour\"]"), "wait[0].answers")
        bad(good.replace("\"right\":\"Yes.\"", "\"right\":\"Yes, next.\""), "wait[0].right")
        bad(good.replace("\"right\":\"Yes.\"", "\"right\":\"Yes!\""), "wait[0].right")
        bad(good.replace("\"right\":\"Yes.\"", "\"right\":\"Good girl.\""), "wait[0].right")
        bad(good.replace("\"right\":\"Yes.\"", "\"right\":\"Half or 1/2.\""), "wait[0].right")
        bad(good.replace("\"right\":\"Yes.\"", "\"right\":\"Yes\""), "wait[0].right")
        bad(good.replace("\"Salt\",\"Sugar\"", "\"Salt.\",\"Sugar\""), "wait[0].answers[0]")
        bad(good.replace("\"id\":\"q\"", "\"id\":\"Q 1\""), "wait[0].id")
        bad(good.replace("\"id\":\"too-salty\"", "\"id\":\"q\""), "rescue[0].id")
        bad(good.replace("[\"One.\",\"Two.\"]", "[\"One.\"]"), "rescue[0].fix")
        bad(good.replace("\"nothing\":[\"N.\"]", "\"nothing\":[]"), "taste.nothing")
        bad(good.replace(",\"nothing\":[\"N.\"]", ""), "taste.nothing")
        bad(good.replace("\"Lovely.\"", "\"S.\""), "(file)")                        // a line written twice
        bad(good.replace("\"kind\":\"quiz\"", "\"kind\":\"dare\""), "wait[0].answers")  // a dare has no answers of its own
        bad(good.replace("\"kind\":\"quiz\"", "\"kind\":\"tease\""), "wait[0].answer")  // nor a tease a right one
        bad("[]", "(file)")
    }

    @Test fun aMissingOrBadFileOffersNothing() {
        val was = Recipes.read
        try {
            val said = mutableListOf<String>()
            Recipes.read = { error("disk gone") }
            assertEquals(PlayContent.NONE, CookPlay.load { said += it })
            Recipes.read = { "{}" }
            assertEquals(PlayContent.NONE, CookPlay.load { said += it })
            assertEquals(2, said.size)
        } finally { Recipes.read = was }
    }

    // ---- while we wait ----------------------------------------------------------------------------------------------------

    private val timed = CookStep("Simmer the sauce for 10 minutes.", 600, timer = true)
    private fun due(step: CookStep = timed, timers: List<KitchenTimer> = listOf(KitchenTimer(3, null, 600_000)), now: Long = 0, quiet: Long = 5_000,
                    talk: CookTalk = CookTalk.CHATTY, onScreen: Boolean = true, busy: Boolean = false, offered: Int = 0, on: List<Int> = emptyList()) =
        CookPlay.waitDue(talk, step, 3, onScreen, timers, now, quiet, busy, offered, on)

    @Test fun aWaitMomentComesOnlyInALongTimersQuiet() {
        assertTrue(due())
        assertFalse("CHATTY only", due(talk = CookTalk.NORMAL)); assertFalse(due(talk = CookTalk.QUIET))
        assertFalse("a timed step only", due(step = CookStep("Stir.", 600)))
        assertFalse("its own timer running", due(timers = listOf(KitchenTimer(2, null, 600_000))))
        assertTrue("2 minutes left", due(now = 600_000 - CookPlay.WAIT_LEFT_MS))
        assertFalse("under 2 minutes left", due(now = 600_000 - CookPlay.WAIT_LEFT_MS + 1))
        assertFalse("its timer ended", due(now = 700_000))
        // Never in a timer's last 30 seconds: another timer ending before the card would leave keeps it off.
        assertFalse(due(timers = listOf(KitchenTimer(3, null, 600_000), KitchenTimer(1, null, CookPlay.LAST_MS + CookPlay.CARD_MS - 1))))
        assertTrue(due(timers = listOf(KitchenTimer(3, null, 600_000), KitchenTimer(1, null, CookPlay.LAST_MS + CookPlay.CARD_MS))))
        assertTrue("an ended timer does not count", due(timers = listOf(KitchenTimer(3, null, 600_000), KitchenTimer(1, null, 0, said = true))))
        assertFalse("the step's line and tip said, then a breath", due(quiet = CookPlay.QUIET_MS - 1))
        assertFalse("never over another line, a question, a card, the peek or the sheet", due(busy = true))
        assertFalse("the step on screen", due(onScreen = false))
        assertTrue(due(offered = CookPlay.PER_COOK - 1)); assertFalse("three a cook", due(offered = CookPlay.PER_COOK))
        assertFalse("one a timer", due(on = listOf(3))); assertTrue(due(on = listOf(2)))
    }

    @Test fun aCardLeavesQuietlyOnItsTime() {
        val c = PlayCard(CardKind.QUIZ, "q", 0, since = 1_000)
        assertFalse(CookPlay.cardOver(c, 1_000 + CookPlay.CARD_MS - 1, voiceAt = 0))
        assertTrue(CookPlay.cardOver(c, 1_000 + CookPlay.CARD_MS, voiceAt = 0))
        assertFalse("counted from the voice's last word", CookPlay.cardOver(c, 1_000 + CookPlay.CARD_MS, voiceAt = 5_000))
        val answered = c.copy(picked = 0, reply = "Right.", since = 40_000)
        assertFalse(CookPlay.cardOver(answered, 40_000 + CookPlay.REPLY_MS - 1, voiceAt = 0))
        assertTrue(CookPlay.cardOver(answered, 40_000 + CookPlay.REPLY_MS, voiceAt = 0))
        assertTrue(CookPlay.timerClosing(listOf(KitchenTimer(0, null, 100_000)), 100_000 - CookPlay.LAST_MS))
        assertFalse(CookPlay.timerClosing(listOf(KitchenTimer(0, null, 100_000)), 100_000 - CookPlay.LAST_MS - 1))
        assertFalse("ended", CookPlay.timerClosing(listOf(KitchenTimer(0, null, 100_000)), 100_000))
        // Saved state: a card goes into the Bundle.
        assertTrue(c is java.io.Serializable)
    }

    // ---- the ears ---------------------------------------------------------------------------------------------------------

    @Test fun theNewCommandsAndTheOldOnes() {
        assertEquals(CookCommand.YES_CHEF, CookCommand.of("yes chef"))
        assertEquals(CookCommand.YES_CHEF, CookCommand.of("Yes, chef!"))
        assertEquals(CookCommand.WHATS_NEXT, CookCommand.of("What's next?"))
        assertEquals(CookCommand.WHATS_NEXT, CookCommand.of("what is next"))
        assertEquals(CookCommand.HELP, CookCommand.of("help"))
        assertEquals(CookCommand.HELP, CookCommand.of("I need help"))
        assertNull("a long sentence with the word in it", CookCommand.of("the stalks help each half hold its shape"))
        assertEquals(CookCommand.NEXT, CookCommand.of("okay I'm done"))
        assertEquals(CookCommand.YES, CookCommand.of("yes"))
        assertEquals(CookCommand.NOT_YET, CookCommand.of("not yet"))
        assertEquals(CookCommand.HOW_LONG, CookCommand.of("how long"))
        assertNull("no card, no pick", CookCommand.of("first"))
        assertNull(CookCommand.of("salt"))
        assertEquals(-1, CookCommand.NEXT.pick); assertEquals(0, CookCommand.PICK_1.pick); assertEquals(3, CookCommand.PICK_4.pick)
    }

    @Test fun aCardsAnswersAreHeardWhileItWaits() {
        val play = CookPlay.parse("""{"wait":[
            {"id":"q","kind":"quiz","say":"Rest it?","answers":["Yes","No"],"answer":0,"right":"R.","wrong":"W."},
            {"id":"t","kind":"quiz","say":"True?","answers":["True","False"],"answer":1,"right":"R2.","wrong":"W2."},
            {"id":"m","kind":"tease","say":"Music or quiet?","answers":["Music","Quiet please"],"react":["A.","B."]},
            {"id":"d","kind":"dare","say":"Wipe it.","done":"D."}],
            "rescue":[],"taste":{"salt":["S."],"sharp":["A2."],"heat":["H."],"nothing":["N."]},"yesChef":["Y."]}""")
        fun card(id: String, kind: CardKind) = PlayCard(kind, id, 0, 0)
        val yesNo = CookPlay.ears(card("q", CardKind.QUIZ), play)
        assertEquals(CookCommand.PICK_1, CookCommand.of("yes", yesNo))
        assertEquals(CookCommand.PICK_2, CookCommand.of("no", yesNo))
        assertEquals(CookCommand.PICK_2, CookCommand.of("the second one", yesNo))
        assertEquals("yes chef is still yes chef", CookCommand.YES_CHEF, CookCommand.of("yes chef", yesNo))
        val tf = CookPlay.ears(card("t", CardKind.QUIZ), play)
        assertEquals(CookCommand.PICK_1, CookCommand.of("true", tf)); assertEquals(CookCommand.PICK_2, CookCommand.of("false", tf))
        val music = CookPlay.ears(card("m", CardKind.TEASE), play)
        assertEquals(CookCommand.PICK_2, CookCommand.of("quiet", music)); assertEquals(CookCommand.PICK_1, CookCommand.of("music", music))
        assertEquals("both heard: not a pick", CookCommand.NEXT, CookCommand.of("music quiet next", music))
        val dare = CookPlay.ears(card("d", CardKind.DARE), play)
        assertEquals("done is the dare's, not Next", CookCommand.PICK_1, CookCommand.of("done", dare))
        assertEquals(CookCommand.PICK_2, CookCommand.of("skip it", dare))
        val taste = CookPlay.ears(card("taste", CardKind.TASTE), play)
        assertEquals(CookCommand.PICK_1, CookCommand.of("a bit more salt", taste))
        assertEquals(CookCommand.PICK_2, CookCommand.of("some lemon", taste))
        assertEquals(CookCommand.PICK_3, CookCommand.of("more chilli", taste))
        assertEquals(CookCommand.PICK_4, CookCommand.of("nothing", taste))
        assertEquals("answered: none", emptyList<Set<String>>(), CookPlay.ears(card("q", CardKind.QUIZ).copy(picked = 0), play))
        assertEquals(emptyList<Set<String>>(), CookPlay.ears(null, play))
        assertEquals("Say first or second", CookPlay.earsHint(card("q", CardKind.QUIZ)))
    }

    /** The play file's own answers can be told apart by voice: each has a word of its own, or "first" / "second" at least. */
    @Test fun everyAnswerInTheFileCanBeSaid() {
        val p = read()
        for (w in p.waits) {
            val ears = CookPlay.ears(PlayCard(CardKind.valueOf(w.kind.name), w.id, 0, 0), p)
            w.answers.forEachIndexed { i, a ->
                assertEquals("${w.id}: \"$a\" by its own words", CookCommand.entries[CookCommand.PICK_1.ordinal + i], CookCommand.of(a, ears))
            }
        }
    }

    // ---- taste --------------------------------------------------------------------------------------------------------------

    @Test fun theTasteCardFollowsStepsThatAskToTaste() {
        assertTrue(CookPlay.asksToTaste("Taste the sauce and add salt if it needs it."))
        assertTrue(CookPlay.asksToTaste("Drain the pasta, toss it with the sauce, and taste for salt."))
        assertTrue(CookPlay.asksToTaste("Squeeze in the juice of half the lemon and season with salt."))
        assertFalse("raw food: nothing to taste yet", CookPlay.asksToTaste("Pat the fish dry and season it with salt and pepper."))
        assertFalse(CookPlay.asksToTaste("Season both sides with salt and pepper."))
        assertFalse(CookPlay.asksToTaste("Stir in the tomato paste."))
        assertFalse("seasoned is not season", CookPlay.asksToTaste("Add the seasoned rice."))
        // 2.30.0: a doneness check is not a seasoning one.
        assertFalse(CookPlay.asksToTaste("Taste a grain. It should be tender with a slight bite."))
        assertFalse(CookPlay.asksToTaste("Taste a strand. It should be tender outside, with a firm bite in the centre."))
        assertTrue(CookPlay.asksToTaste("Taste a spoonful. Add a pinch of salt if it needs it."))
        // 2.30.0: a bundled step's own "taste" wins over its words, both ways.
        assertFalse(CookPlay.asksToTaste(CookStep("Add one more pinch of salt, stir, and taste.", taste = false)))
        assertTrue(CookPlay.asksToTaste(CookStep("Stir it through.", taste = true)))
        val tasting = Recipes.all.flatMap { r -> r.steps.filter { CookPlay.asksToTaste(it) }.map { "${r.id}: ${it.text}" } }
        println("play: ${tasting.size} bundled steps get the taste card")
        // 2.32.0: 17, then 28 with cook-basics2 (Basics2PlayTest names its eleven); cook-basics3: 50 (Basics3PlayTest, 22 more).
        assertTrue(tasting.size in 6..54)
    }

    /**
     * 2.30.0 (cook-fun): the taste card in the eight basics lessons. The seasoning lesson says what to add on its middle steps, so
     * the card asks only before the first pinch and at "ask what it needs"; the tomato sauce that tastes sharp wants sugar, not the
     * card's lemon; tasting a strand of pasta is a doneness check.
     */
    @Test fun theBasicsAskToTasteWhereTheCardHelps() {
        fun at(id: String) = Recipes.of(id).steps.withIndex().filter { CookPlay.asksToTaste(it.value) }.map { it.index }
        assertEquals(listOf(1, 7), at("season-to-taste"))
        assertEquals(listOf(9), at("broth"))
        assertEquals(listOf(7), at("roux-white-sauce"))
        assertEquals(emptyList<Int>(), at("tomato-sauce"))
        assertEquals(listOf(8), at("caramelised-onions"))
        assertEquals(listOf(8), at("roast-vegetables"))
        assertEquals(listOf(10), at("pasta-water"))
        assertEquals(listOf(6, 9), at("mayonnaise"))
        assertEquals("risotto's grain test", emptyList<Int>(), at("parmesan-risotto"))
    }

    /** 2.30.0: "taste" is a bundled recipe's field; a remote recipe.json keeps the old strict shape (older apps read it). */
    @Test fun onlyABundledStepSaysTaste() {
        val json = """{"id":"x","title":"X","serves":2,"minutes":10,"ingredients":["a"],"steps":[{"text":"Taste it.","taste":false}]}"""
        assertEquals(false, Recipes.parse("x.json", json).steps[0].taste)
        assertEquals(null, Recipes.parse("x.json", json.replace(""","taste":false""", "")).steps[0].taste)
        try { Recipes.parse("x.json", json, remote = true, id = "x"); fail("a remote step with taste") } catch (e: IllegalArgumentException) {
            assertTrue(e.message, "steps[0].taste" in e.message!!)
        }
        try { Recipes.parse("x.json", json.replace("false", "\"no\"")); fail("taste is true or false") } catch (e: IllegalArgumentException) {
            assertTrue(e.message, "steps[0].taste" in e.message!!)
        }
    }

    // ---- turns and praise ----------------------------------------------------------------------------------------------------

    private class Store : PraiseStore { val m = HashMap<String, String>(); override fun read(key: String) = m[key]; override fun write(key: String, value: String) { m[key] = value } }

    @Test fun linesTakeTurnsPerProfile() {
        val a = Store(); val b = Store()
        val lines = listOf("One.", "Two.", "Three.")
        assertEquals(listOf("One.", "Two.", "Three.", "One."), List(4) { CookPlay.turn(a, "x", lines) })
        assertEquals("another profile starts at the top", "One.", CookPlay.turn(b, "x", lines))
        assertEquals("another key has its own place", "One.", CookPlay.turn(a, "y", lines))
        assertEquals("passes over what ok refuses", "Three.", CookPlay.turn(a, "x", lines) { it != "Two." })
        assertEquals("none ok: the line at the place", "One.", CookPlay.turn(a, "x", lines) { false })
        assertEquals("a shorter list later wraps", "One.", CookPlay.turn(Store().apply { m["play.x"] = "7" }, "x", listOf("One.")))
    }

    @Test fun yesChefPraisesEveryOtherTime() {
        assertEquals(listOf(true, false, true, false, true), (1..5).map(CookPlay::chefPraises))
    }

    // ---- the voice road ----------------------------------------------------------------------------------------------------

    @Test fun cookLinesListEveryPlayLine() {
        val fixed = CookLines.fixed().toSet()
        val play = CookLines.play()
        assertTrue(CookPlay.TASTE_ASK in play && CookPlay.LAST_STEP in play)
        for (l in read().lines()) assertTrue("\"$l\" in CookLines", SpokenCatalog.normalize(l) in play && SpokenCatalog.normalize(l) in fixed)
        for (l in listOf(CookPlay.TASTE_ASK, CookPlay.LAST_STEP)) assertNull(CookPlay.lineProblem(l))
    }

    companion object {
        /** The rescue sheet's twelve problems (docs/cook-play-content.md), by id. */
        val RESCUE = setOf("too-salty", "too-bland", "too-sour", "too-spicy", "burnt-bits", "sauce-too-thin", "sauce-too-thick", "sauce-split",
            "sticking", "overcooked", "undercooked", "too-much-smoke")
    }
}
