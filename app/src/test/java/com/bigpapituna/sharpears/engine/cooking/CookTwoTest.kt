package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.praise.Heat
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.engine.praise.PraiseBags
import com.bigpapituna.sharpears.engine.praise.PraiseStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.util.Random

/**
 * cook-two (engine/cooking/CookTwo.kt, play.json's "two"): the section read strictly and whole, the writer's targets, the
 * turns and the swap, when the coach hands a step over, the pair's wait moments in place of the solo ones, the checklist's
 * halves and the "swap" command.
 */
class CookTwoTest {
    private val file = File("src/main/assets/cooking/${CookPlay.FILE}")
    private fun read() = CookPlay.parse(file.readText())

    // ---- the content -------------------------------------------------------------------------------------------------------

    /** The whole file parses with its "two" (every line checked by the parser), 3 samples of each kind, each with its heat. */
    @Test fun theTwoSectionParsesWhole() {
        val p = read()
        val t = p.two
        assertEquals(p, CookPlay.content)
        for ((kind, lines) in listOf("toYou" to t.toYou, "toDate" to t.toDate, "start" to t.start, "finish" to t.finish))
            assertTrue("at least 3 $kind", lines.size >= 3)
        assertTrue("at least 3 questions for two", t.waits.count { it.kind == WaitKind.TEASE } >= 3)
        assertTrue("at least 3 dares for two", t.waits.count { it.kind == WaitKind.DARE } >= 3)
        // Every line for two is a bag line with its heat written down: a line by its words, a wait moment by its id.
        for (l in t.toYou + t.toDate + t.start + t.finish) assertTrue("\"$l\" carries its heat", p.heat[l] in Heat.RANGE)
        for (w in t.waits) assertTrue("${w.id} carries its heat", p.heat[w.id] in Heat.RANGE)
        assertTrue("the samples span the dial", (t.toYou + t.toDate + t.start + t.finish).map { p.heat.getValue(it) }.toSet() == Heat.RANGE.toSet())
        // The pair's wait moments are their own set: none is a solo one, and each is found by id like a solo one.
        assertTrue(t.waits.none { w -> p.waits.any { it.id == w.id } })
        for (w in t.waits) assertEquals(w, p.wait(w.id))
        // Every line for two is said (CookLines.play, so the recording road takes it) and is a bag line (the dial picks it).
        val bag = p.bagLines().toSet()
        for (l in t.lines()) { assertTrue(l, l in bag); assertTrue(l, com.bigpapituna.sharpears.engine.SpokenCatalog.normalize(l) in CookLines.play()) }
        // None is a kitchen line already, nor the dinner's own finish.
        val old = (Recipes.all.flatMap { r -> r.steps.flatMap { listOf(it.text, it.chat, it.ask) } } + PaceBag.entries.flatMap { it.lines }).toSet()
        for (l in t.lines()) assertFalse("\"$l\" is already a kitchen line", l in old)
    }

    /** What docs/cook-two-content.md asks the writer for; printed, not failed, until the file is full. */
    @Test fun theWritersTargets() {
        val p = read()
        val t = p.two
        fun heats(lines: List<String>) = (1..3).joinToString(" / ") { h -> "${lines.count { p.heat[it] == h }}" }
        println("two: toYou ${t.toYou.size} of 20 (heat 1 / 2 / 3: ${heats(t.toYou)})")
        println("two: toDate ${t.toDate.size} of 20 (heat 1 / 2 / 3: ${heats(t.toDate)})")
        val q = t.waits.filter { it.kind != WaitKind.DARE }; val d = t.waits.filter { it.kind == WaitKind.DARE }
        println("two: questions ${q.size} of 12 (heat 1 / 2 / 3: ${(1..3).joinToString(" / ") { h -> "${q.count { p.heat[it.id] == h }}" }})")
        println("two: dares ${d.size} of 12 (heat 1 / 2 / 3: ${(1..3).joinToString(" / ") { h -> "${d.count { p.heat[it.id] == h }}" }})")
        println("two: start ${t.start.size} of 10 (heat 1 / 2 / 3: ${heats(t.start)})")
        println("two: finish ${t.finish.size} of 10 (heat 1 / 2 / 3: ${heats(t.finish)})")
        val sweetShort = listOf("toYou" to t.toYou, "toDate" to t.toDate, "start" to t.start, "finish" to t.finish)
            .filter { (_, l) -> l.count { p.heat[it] == Heat.SWEET } < 4 }.map { it.first } +
            listOf("wait").filter { t.waits.count { p.heat[it.id] == Heat.SWEET } < 4 }
        println("two: kinds with fewer than 4 sweet lines (want 4 each): $sweetShort")
        assertTrue(t.waits.isNotEmpty())
    }

    @Test fun theTwoSectionIsStrict() {
        val solo = """"wait":[{"id":"q","kind":"quiz","say":"Salt or sugar?","answers":["Salt","Sugar"],"answer":0,"right":"Yes.","wrong":"No."}],
            "rescue":[{"id":"too-salty","problem":"Too salty","fix":["One.","Two."]}],
            "taste":{"salt":["S."],"sharp":["A."],"heat":["H."],"nothing":["N."]},"yesChef":["Lovely."]"""
        val two = """"two":{"toYou":[{"say":"Over to you.","heat":1}],"toDate":[{"say":"Over to your date.","heat":2}],
            "wait":[{"id":"t","kind":"dare","heat":3,"say":"Clink your glasses.","done":"Cheers to you both."}],
            "start":[{"say":"Two cooks tonight.","heat":1}],"finish":[{"say":"You two made that.","heat":3}]}"""
        val good = "{$solo,$two}"
        val p = CookPlay.parse(good)
        assertEquals(listOf("Over to you."), p.two.toYou)
        assertEquals(3, p.heat["t"]); assertEquals(1, p.heat["Two cooks tonight."])
        assertEquals("no two: none of it", TwoContent(), CookPlay.parse("{$solo}").two)
        fun bad(json: String, field: String) = try { CookPlay.parse(json); fail("no error for $field") } catch (e: IllegalArgumentException) {
            assertTrue("${e.message} names $field", e.message!!.startsWith("cooking/play/play.json: $field"))
        }
        bad(good.replace("\"toYou\":[{\"say\":\"Over to you.\",\"heat\":1}]", "\"toYou\":[\"Over to you.\"]"), "two.toYou[0]")   // a line without its heat
        bad(good.replace("{\"say\":\"Over to you.\",\"heat\":1}", "{\"say\":\"Over to you.\"}"), "two.toYou[0].heat")
        bad(good.replace("\"kind\":\"dare\",\"heat\":3,", "\"kind\":\"dare\","), "two.wait[0].heat")
        bad(good.replace("\"heat\":3,\"say\"", "\"heat\":4,\"say\""), "two.wait[0].heat")
        bad(good.replace("\"toDate\"", "\"toThem\""), "two.toThem")
        bad(good.replace(",\"finish\":[{\"say\":\"You two made that.\",\"heat\":3}]", ""), "two.finish")
        bad(good.replace("\"toYou\":[{\"say\":\"Over to you.\",\"heat\":1}]", "\"toYou\":[]"), "two.toYou")
        bad(good.replace("Over to your date.", "Over to her."), "two")                // a gender for your date
        bad(good.replace("Over to your date.", "Hand it to him."), "two")
        bad(good.replace("Over to your date.", "Time to swap."), "two.toDate[0].say")  // the command word
        bad(good.replace("Over to your date.", "Your date is up next."), "two.toDate[0].say")
        bad(good.replace("Two cooks tonight.", "Lovely."), "(file)")                    // a line written twice (a yes chef line)
        bad(good.replace("\"id\":\"t\"", "\"id\":\"q\""), "two.wait[0].id")            // ids are the file's, both sets
    }

    // ---- the turns ---------------------------------------------------------------------------------------------------------

    @Test fun theStepsAlternateFromTheFirstAndASwapChangesOnlyItsStep() {
        assertEquals(listOf(Cook.YOU, Cook.DATE, Cook.YOU, Cook.DATE, Cook.YOU), (0..4).map { CookTwo.whose(it, emptyList()) })
        val one = CookTwo.swap(emptyList(), 2)
        assertEquals(listOf(Cook.YOU, Cook.DATE, Cook.DATE, Cook.DATE, Cook.YOU), (0..4).map { CookTwo.whose(it, one) })
        assertEquals("swapped back", emptyList<Int>(), CookTwo.swap(one, 2))
        assertEquals(Cook.YOU, CookTwo.whose(1, CookTwo.swap(emptyList(), 1)))
        assertEquals("Your turn", Cook.YOU.label); assertEquals("Your date's turn", Cook.DATE.label)
    }

    @Test fun theCoachHandsAStepOverOnlyAsTheTurnChangesOnceAndNeverQuiet() {
        val none = emptyList<Int>()
        assertNull("the first step: the start line greets the pair", CookTwo.handoffAt(0, none, none, CookTalk.CHATTY))
        assertEquals(Cook.DATE, CookTwo.handoffAt(1, none, none, CookTalk.NORMAL))
        assertEquals(Cook.YOU, CookTwo.handoffAt(2, none, none, CookTalk.CHATTY))
        assertNull("QUIET says none", CookTwo.handoffAt(1, none, none, CookTalk.QUIET))
        assertNull("never twice for one step", CookTwo.handoffAt(1, none, listOf(1), CookTalk.CHATTY))
        // Step 2 given to your date (you, date, date, date, you): the turn changes at 1 and at 4 only.
        assertEquals(listOf(Cook.DATE, null, null, Cook.YOU), (1..4).map { CookTwo.handoffAt(it, listOf(2), none, CookTalk.CHATTY) })
        // Step 1 kept by you (you, you, you, date): no line until step 3.
        assertEquals(listOf(null, null, Cook.DATE), (1..3).map { CookTwo.handoffAt(it, listOf(1), none, CookTalk.NORMAL) })
        // A swap is a change of turn: the step goes over with a line, unless it was handed over already or the talk is QUIET.
        assertEquals(Cook.YOU, CookTwo.handoffOnSwap(1, listOf(1), none, CookTalk.NORMAL))
        assertEquals(Cook.DATE, CookTwo.handoffOnSwap(0, listOf(0), none, CookTalk.CHATTY))
        assertNull(CookTwo.handoffOnSwap(1, listOf(1), listOf(1), CookTalk.CHATTY))
        assertNull(CookTwo.handoffOnSwap(1, listOf(1), none, CookTalk.QUIET))
        val p = read()
        assertEquals(p.two.toYou, CookTwo.handoffLines(Cook.YOU, p)); assertEquals(p.two.toDate, CookTwo.handoffLines(Cook.DATE, p))
        assertNotEquals(CookTwo.handoffBag(Cook.YOU), CookTwo.handoffBag(Cook.DATE))
    }

    private class Store : PraiseStore { val m = HashMap<String, String>(); override fun read(key: String) = m[key]; override fun write(key: String, value: String) { m[key] = value } }

    /** Together, the pair's moments are drawn, every one before any repeats, in their own bag; the solo ones never. */
    @Test fun togetherThePairsWaitMomentsAreDrawnAndTheSoloOnesNever() {
        val p = read()
        assertEquals(p.two.waits, CookTwo.waits(p, together = true))
        assertEquals(p.waits, CookTwo.waits(p, together = false))
        assertEquals("cook.wait", CookTwo.waitBag(false)); assertEquals(CookTwo.WAIT_BAG, CookTwo.waitBag(true))
        val store = Store()
        val bags = PraiseBags(Random(7), store)
        val ids = CookTwo.waits(p, true).map { it.id }
        val drawn = List(ids.size) { bags.next(CookTwo.waitBag(true), ids) }
        assertEquals("every one before any repeats", ids.toSet(), drawn.toSet())
        assertTrue("never a solo one", drawn.none { d -> p.waits.any { it.id == d } })
        assertTrue("the solo rotation is untouched", store.m.keys == setOf(CookTwo.WAIT_BAG))
        // At the coach's dial, as the solo set is drawn (PraiseBags.heated): Sweet draws the pair's heat-1 moments only.
        val sweet = List(6) { bags.heated(CookTwo.waitBag(true), ids, Heat.SWEET) { p.heat[it] ?: Heat.DEFAULT } }
        assertTrue(sweet.all { p.heat[it] == Heat.SWEET })
        // The same limits as the solo ones: CookPlay.waitDue knows no set, so three a cook, one a timer, CHATTY only.
        val step = CookStep("Simmer it.", 600, timer = true)
        val timers = listOf(KitchenTimer(0, null, 600_000))
        assertTrue(CookPlay.waitDue(CookTalk.CHATTY, step, 0, true, timers, 0, 5_000, false, 0, emptyList()))
        assertFalse(CookPlay.waitDue(CookTalk.CHATTY, step, 0, true, timers, 0, 5_000, false, CookPlay.PER_COOK, emptyList()))
        assertFalse(CookPlay.waitDue(CookTalk.NORMAL, step, 0, true, timers, 0, 5_000, false, 0, emptyList()))
    }

    @Test fun theChecklistIsInTwoHalvesTakenInTurn() {
        assertEquals(listOf(0, 2, 4) to listOf(1, 3), CookTwo.halves(5))
        assertEquals(listOf(0) to emptyList<Int>(), CookTwo.halves(1))
        assertEquals("You", CookTwo.YOU); assertEquals("Your date", CookTwo.DATE)
    }

    @Test fun swapIsACommandAndNoLineSaysIt() {
        for (h in listOf("swap", "Swap.", "let's swap", "swap turns please")) assertEquals(h, CookCommand.SWAP, CookCommand.of(h))
        assertNotEquals(CookCommand.SWAP, CookCommand.of("swap the trays and turn them round"))
        assertEquals("yes chef first", CookCommand.YES_CHEF, CookCommand.of("yes chef swap"))
        assertTrue(CookPlay.lineProblem("Swap the trays and turn them round once they have had ten minutes.")!!.contains("SWAP"))
        // The enum keeps the card's picks last (CookCommand.pick counts from PICK_1).
        assertEquals(-1, CookCommand.SWAP.pick); assertEquals(0, CookCommand.PICK_1.pick)
    }
}
