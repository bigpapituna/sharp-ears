package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.Cookbook
import com.bigpapituna.sharpears.engine.cooking.Cooked
import com.bigpapituna.sharpears.engine.cooking.KitchenStorage
import com.bigpapituna.sharpears.engine.family.AgeBand
import com.bigpapituna.sharpears.engine.family.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/**
 * cook-notes (CLAUDE.md "cook-notes: voice notes after dinner"): the kitchen's voice notes. The content file
 * (assets/coach/cook_notes.json) against its recording list (scripts/liam_cook_notes.json) and the parser's rules; which note a
 * cook earns (milestones first, then the sequence in order, once each, one a cook); the gate; what the kitchen keeps.
 */
class CookNotesTest {
    private val file = File("src/afterdark/assets/coach/cook_notes.json")
    private val notes = CookNotes.parse(file.readText())

    private class Store : KitchenStorage {
        val map = HashMap<String, String>()
        override fun get(key: String): String? = map[key]
        override fun put(key: String, value: String?) { if (value == null) map.remove(key) else map[key] = value }
    }

    // ---- the content file ----

    @Test fun theFileParsesAndEveryKeyIsItsOwn() {
        assertTrue(notes.isNotEmpty())
        assertEquals(notes.size, notes.map { it.key }.toSet().size)
        for (n in notes) {
            assertTrue(n.key, n.trigger == CookNotes.SEQ || n.trigger in CookNotes.MILESTONES)
            // The key is the note's own words' (SpokenCatalog.key of the "any" version, or of the "w" one), so it never names
            // another line's recording in the course folder.
            assertEquals(n.trigger, SpokenCatalog.key(n.captions["any"] ?: n.captions.getValue("w")), n.key)
        }
        // Nor 2.24's notes, nor a cooking or pace line's.
        val others = listOf("src/afterdark/assets/coach/notes.json", "src/main/assets/cooking/coach_cooking.json", "src/afterdark/coach/coach_pace.json")
            .flatMap { Regex("\"key\": \"([0-9a-f]{16})\"").findAll(File(it).readText()).map { m -> m.groupValues[1] }.toList() }.toSet()
        assertTrue(others.size > 1000)
        assertTrue(notes.filter { it.key in others }.toString(), notes.none { it.key in others })
    }

    @Test fun eachCaptionIsTheSpokenTextWithoutItsTag() {
        val tags = listOf("[warmly]", "[low voice]", "[seductive]", "[chuckles softly]")
        val spoken = (MiniJson.read(File("../scripts/liam_cook_notes.json").readText()) as List<*>).map { it as Map<*, *> }
        for (r in spoken) assertEquals(r.toString(), setOf("key", "for", "orig", "coach"), r.keys)
        val byVersion = spoken.associateBy { it["key"] as String to it["for"] as String }
        assertEquals("one recording row a version", spoken.size, byVersion.size)
        val shown = notes.flatMap { n -> n.captions.map { (f, c) -> (n.key to f) to c } }.toMap()
        assertEquals("the same notes and versions in both files", shown.keys, byVersion.keys)
        for ((version, caption) in shown) {
            val row = byVersion.getValue(version)
            val coach = row["coach"] as String
            val tag = tags.firstOrNull { coach.startsWith("$it ") }
            assertTrue("$version starts with one of the voice's tags: $coach", tag != null)
            val words = coach.removePrefix("$tag ")
            assertFalse("$version: one tag, at the start", '[' in words || ']' in words)
            assertEquals("$version: the caption is the spoken text minus its tag", words, caption)
            assertEquals("$version: orig is the words shown", caption, row["orig"])
        }
    }

    @Test fun theSamplesHoldOneOfEachKind() {
        assertTrue(notes.any { it.trigger == CookNotes.SEQ && it.captions.keys == setOf("any") })
        assertTrue(notes.any { it.trigger in CookNotes.MILESTONES })
        assertTrue(notes.any { it.captions.keys == setOf("w", "m") })
    }

    @Test fun theWritersFileIsComplete() {
        // Runs once the writer's notes replace the three samples (docs/cook-notes-content.md): 30 in the sequence, every milestone.
        assumeTrue("the 3 samples only; checked in full once the writer's notes are in", notes.size > 3)
        assertEquals(emptyList<String>(), CookNotes.gaps(notes))
        // cook-two: first-dinner-together is the twelfth.
        assertEquals(12, CookNotes.MILESTONES.size)
    }

    @Test fun theParserIsStrict() {
        fun row(key: String = "0123456789abcdef", trigger: String = "seq", forWho: String? = null, caption: String = "Well done.") =
            "{\"key\": \"$key\", \"trigger\": \"$trigger\"${forWho?.let { ", \"for\": \"$it\"" } ?: ""}, \"caption\": \"$caption\"}"
        fun bad(vararg rows: String, says: String) {
            val e = assertThrows(IllegalArgumentException::class.java) { CookNotes.parse("[${rows.joinToString(",")}]") }
            assertTrue("${e.message} says $says", says in e.message!!)
        }
        assertEquals(listOf(CookNote("0123456789abcdef", "seq", mapOf("any" to "Well done."))), CookNotes.parse("[${row()}]"))
        bad(row(key = "0123"), says = "16 lowercase hex")
        bad(row(trigger = "cook-4"), says = "unknown trigger \"cook-4\"")
        bad(row(forWho = "x"), says = "not any, w or m")
        bad(row(caption = "[warmly] Well done."), says = "a tag")
        bad(row(caption = "Well done — really."), says = "a dash")
        bad(row(caption = " Well done."), says = "padded")
        bad(row(), row(), says = "a second \"any\" version")
        bad(row(forWho = "w"), says = "one for a woman and one for a man")
        bad(row(), row(forWho = "w"), row(forWho = "m"), says = "versions")
        bad(row(forWho = "w"), row(forWho = "m", trigger = "first-cook"), says = "its other version says")
        bad(row(trigger = "cook-3"), row(key = "fedcba9876543210", trigger = "cook-3"), says = "two notes for \"cook-3\"")
        bad("{\"key\": \"0123456789abcdef\", \"trigger\": \"seq\", \"caption\": \"Hi.\", \"words\": \"x\"}", says = "unknown field \"words\"")
        assertTrue(CookNotes.gaps(CookNotes.parse("[${row()}]")).containsAll(listOf("seq: 1 of 30", "no note for five-stars")))
    }

    @Test fun aNoteIsNamedByItsFirstWords() {
        assertEquals("Leave the dishes for later", CookNotes.title("Leave the dishes for later. Put your feet up."))
        assertEquals("Your first dinner with me", CookNotes.title("Your first dinner with me, and you saw it through."))
        assertEquals("Mm, you listened so closely tonight", CookNotes.title("Mm, you listened so closely tonight. Hardly anyone does."))
        assertEquals("I keep glancing at the door...", CookNotes.title("I keep glancing at the door hoping you'll walk in"))
        assertEquals("Same time soon?", CookNotes.title("Same time soon?"))
        assertEquals("Stay.", CookNotes.title("Stay."))
    }

    // ---- earning ----

    private val day = LocalDate.of(2026, 11, 16)    // a Monday, 2026-W47
    private val seq = (1..4).map { CookNote("s$it", CookNotes.SEQ, mapOf("any" to "Seq $it.")) }
    private val pair = CookNote("pair", CookNotes.SEQ, mapOf("w" to "Good girl.", "m" to "Good boy."))
    private val miles = CookNotes.MILESTONES.map { CookNote("m-$it", it, mapOf("any" to "Milestone $it.")) }
    private val all = seq.take(2) + pair + seq.drop(2) + miles
    private val everything: (String) -> Boolean = { true }

    /** A profile's kitchen: each cook logged as CookFinish logs it, then earned as CoachHost.cookNote earns it. */
    private class Kitchen(val store: Store = Store()) {
        val book = Cookbook(store)
        val notes = CookNoteBook(book)
        var at = 1_000L
        fun cook(notes: List<CookNote>, day: LocalDate, recipe: String = "r${at}", category: String = "dinner", shelves: List<String> = emptyList(),
                 recorded: (String) -> Boolean = { true }, coachOn: Boolean = true): String? {
            at += 1_000
            book.cooked(Cooked(at, recipe, day, category, shelves))
            return if (coachOn) this.notes.earn(at, notes, recorded) else null
        }
    }

    @Test fun theSequenceGoesInOrderOneACook() {
        val k = Kitchen()
        // A sequence only: each cook the next, in file order, then nothing once every one is earned.
        val got = (1..7).map { k.cook(seq + pair, day.plusDays(it * 3L)) }
        assertEquals(listOf("s1", "s2", "s3", "s4", "pair", null, null), got)
        assertEquals(listOf("pair", "s4", "s3", "s2", "s1"), k.notes.earned().map { it.key })
        assertFalse(k.notes.next(seq + pair, everything))
    }

    @Test fun milestonesComeAheadOfTheSequence() {
        val k = Kitchen()
        val got = (1..6).map { k.cook(all, day.plusDays(it * 8L)) }    // a week apart or more: no three in a week
        // 1st cook: first-cook; 2nd: the sequence; 3rd: cook-3; 4th: the sequence; 5th: cook-5; 6th: the sequence.
        assertEquals(listOf("m-first-cook", "s1", "m-cook-3", "s2", "m-cook-5", "pair"), got)
    }

    /**
     * 2.31.0 gate: Sweet promises no innuendo, so a milestone whose note is hotter than the dial passes unheard (as one met with
     * the coach off does) and never comes back on a later cook; at a dial as hot as it, it comes as before.
     */
    @Test fun aMilestoneHotterThanTheDialPassesUnheard() {
        val flirtyFirst = listOf(CookNote("first", "first-cook", mapOf("any" to "First.")), CookNote("three", "cook-3", mapOf("any" to "Three."), heat = 1)) +
            (1..4).map { CookNote("s$it", CookNotes.SEQ, mapOf("any" to "Seq $it."), heat = 1) }
        val sweet = Kitchen()
        fun cookAt(k: Kitchen, i: Int, dial: Int): String? {
            k.at += 1_000
            k.book.cooked(Cooked(k.at, "r$i", day.plusDays(i * 8L), "dinner"))
            return k.notes.earn(k.at, flirtyFirst, everything, dial)
        }
        assertEquals("the first cook's note is flirty: Sweet hears the sequence", "s1", cookAt(sweet, 1, com.bigpapituna.sharpears.engine.praise.Heat.SWEET))
        assertEquals(emptyList<String>(), sweet.notes.due())
        assertEquals("s2", cookAt(sweet, 2, com.bigpapituna.sharpears.engine.praise.Heat.FLIRTY))
        assertEquals("a sweet milestone comes at Sweet", "three", cookAt(sweet, 3, com.bigpapituna.sharpears.engine.praise.Heat.SWEET))
        val flirty = Kitchen()
        assertEquals("first", cookAt(flirty, 1, com.bigpapituna.sharpears.engine.praise.Heat.FLIRTY))
        val spicy = Kitchen()
        assertEquals("Spicy takes a warmer one too", "first", cookAt(spicy, 1, com.bigpapituna.sharpears.engine.praise.Heat.SPICY))
    }

    @Test fun aCookThatMeetsSeveralGivesOneAndTheRestWait() {
        val k = Kitchen()
        // The first cook is a dessert from the date-night shelf: first-cook now, then first-dessert, then first-date-night.
        assertEquals("m-first-cook", k.cook(all, day, category = "dessert", shelves = listOf("date-night")))
        assertEquals(listOf("first-dessert", "first-date-night"), k.notes.due())
        assertTrue(k.notes.next(all, everything))
        assertEquals("m-first-dessert", k.cook(all, day.plusDays(8)))
        // The third cook, a skill, meets first-skill (2.32.0: a skill counts toward no count): it waits behind the one already due.
        assertEquals("m-first-date-night", k.cook(all, day.plusDays(16), category = "skill"))
        assertEquals(listOf("first-skill"), k.notes.due())
        // The third dish meets cook-3, which waits behind first-skill.
        assertEquals("m-first-skill", k.cook(all, day.plusDays(24)))
        assertEquals("m-cook-3", k.cook(all, day.plusDays(32)))
        assertEquals("the fifth dish met cook-5", "m-cook-5", k.cook(all, day.plusDays(40)))
        assertEquals("then the sequence", "s1", k.cook(all, day.plusDays(48)))
        assertEquals(emptyList<String>(), k.notes.due())
    }

    /**
     * 2.32.0 walk fix: after a braise lesson the note was "Your first dinner with me". A skill counts toward no count, and a note
     * that speaks of dinner waits for a dish; the skill hears first-skill, or the next note of the sequence that does not.
     */
    @Test fun aSkillLessonNeverHearsOfDinner() {
        val first = CookNote("first", "first-cook", mapOf("any" to "Your first dinner with me."))
        val skill = CookNote("skill", "first-skill", mapOf("any" to "You learned something today."))
        val three = CookNote("three", "cook-3", mapOf("any" to "Three dinners together now."))
        val dinnerSeq = CookNote("d1", CookNotes.SEQ, mapOf("w" to "Dinner looked gorgeous, girl.", "m" to "Dinner looked gorgeous, boy."))
        val plainSeq = CookNote("p1", CookNotes.SEQ, mapOf("any" to "Leave the dishes for later."))
        val notes = listOf(first, skill, three, dinnerSeq, plainSeq)
        val k = Kitchen()
        assertEquals("a skill first: first-skill, not first-cook", "skill", k.cook(notes, day, category = "skill"))
        assertEquals("then a skill hears the sequence, past the note about dinner", "p1", k.cook(notes, day.plusDays(8), category = "skill"))
        assertNull("nothing left that fits a skill", k.cook(notes, day.plusDays(16), category = "skill"))
        assertEquals(emptyList<String>(), k.notes.due())
        assertEquals("the first dish is the first cook", "first", k.cook(notes, day.plusDays(24)))
        assertEquals("d1", k.cook(notes, day.plusDays(32)))
        assertEquals("the third dish, whatever the skills between", "three", k.cook(notes, day.plusDays(40)))
        // Against the real file: every note a skill can hear says no "dinner"; the dinner ones are there for the dishes.
        val real = CookNotes.parse(file.readText())
        val forSkills = real.filter { !CookNotes.aboutDinner(it) }
        assertTrue(forSkills.any { it.trigger == "first-skill" } && forSkills.count { it.trigger == CookNotes.SEQ } >= 10)
        assertTrue(real.filter { it.trigger in listOf("first-cook", "cook-3", "cook-5", "cook-10", "cook-20", "three-in-a-week") }.all(CookNotes::aboutDinner))
    }

    /**
     * cook-lunch: a lunch counts as a dish (first-cook, cook-3...) but a note that speaks of dinner waits for a dinner, as after
     * a skill lesson: a lunch hears the next note that does not, and the milestone stays due.
     */
    @Test fun aLunchNeverHearsOfDinner() {
        val first = CookNote("first", "first-cook", mapOf("any" to "Your first dinner with me."))
        val dinnerSeq = CookNote("d1", CookNotes.SEQ, mapOf("any" to "Dinner looked gorgeous."))
        val plainSeq = CookNote("p1", CookNotes.SEQ, mapOf("any" to "Leave the dishes for later."))
        val notes = listOf(first, dinnerSeq, plainSeq)
        val k = Kitchen()
        assertEquals("a lunch first: the plain note, first-cook waits", "p1", k.cook(notes, day, category = "lunch"))
        assertEquals(listOf("first-cook"), k.notes.due())
        assertNull("nothing left that fits a lunch", k.cook(notes, day.plusDays(8), category = "lunch"))
        assertEquals("the dinner hears it", "first", k.cook(notes, day.plusDays(16)))
        assertEquals("d1", k.cook(notes, day.plusDays(24)))
        assertEquals("first-cook is met by the first dish, a lunch", listOf("first-cook"),
            CookNotes.met(listOf(Cooked(1, "r", day, "lunch"))))
    }

    @Test fun eachMilestoneIsMetAsItSays() {
        fun log(vararg c: Cooked) = c.toList()
        fun cooked(at: Long, recipe: String = "r$at", d: LocalDate = day, category: String = "dinner", shelves: List<String> = emptyList(), rating: Int = 0) =
            Cooked(at, recipe, d, category, shelves, rating)
        assertEquals(listOf("first-cook"), CookNotes.met(log(cooked(1))))
        assertEquals(emptyList<String>(), CookNotes.met(emptyList()))
        val twenty = (20 downTo 1).map { cooked(it.toLong(), d = day.minusDays(it * 8L)) }
        for (n in listOf(3, 5, 10, 20)) assertEquals("cook-$n", listOf("cook-$n"), CookNotes.met(twenty.takeLast(n)))
        assertEquals("a 4th cook meets no count", emptyList<String>(), CookNotes.met(twenty.takeLast(4)))
        assertEquals(listOf("first-dessert"), CookNotes.met(log(cooked(3, category = "dessert"), cooked(2, d = day.minusDays(9)), cooked(1, d = day.minusDays(30)))).filter { it != "cook-3" })
        assertEquals("a second dessert is not the first", emptyList<String>(),
            CookNotes.met(log(cooked(4, category = "dessert"), cooked(3, category = "dessert", d = day.minusDays(20)), cooked(2, d = day.minusDays(40)), cooked(1, d = day.minusDays(60)))))
        assertEquals(listOf("first-date-night"), CookNotes.met(log(cooked(2, shelves = listOf("comfort", "date-night")), cooked(1, d = day.minusDays(9)))))
        assertEquals(listOf("first-skill"), CookNotes.met(log(cooked(2, category = "skill"), cooked(1, d = day.minusDays(9)))))
        // Three in one ISO week (Monday to Sunday): the third, and still the fourth; not three across two weeks.
        val week = log(cooked(4, d = day.plusDays(6)), cooked(3, d = day.plusDays(2)), cooked(2, d = day), cooked(1, d = day.minusDays(1)))
        assertEquals(listOf("three-in-a-week"), CookNotes.met(week))
        assertFalse("Sunday the 15th is W46", "three-in-a-week" in CookNotes.met(week.drop(1)))
        assertTrue("and a fourth that week", "three-in-a-week" in CookNotes.met(listOf(cooked(5, d = day.plusDays(5))) + week))
        assertEquals(listOf("cooked-again"), CookNotes.met(log(cooked(2, recipe = "shakshuka"), cooked(1, recipe = "shakshuka", d = day.minusDays(9)))))
        // The plate before this cook was saved with five stars (the stars come after its finish screen).
        assertEquals(listOf("five-stars"), CookNotes.met(log(cooked(2), cooked(1, d = day.minusDays(9), rating = 5))))
        assertEquals("four stars", emptyList<String>(), CookNotes.met(log(cooked(2), cooked(1, d = day.minusDays(9), rating = 4))))
    }

    @Test fun aNoteIsEarnedOnceAndACookOnce() {
        val k = Kitchen()
        assertEquals("m-first-cook", k.cook(all, day))
        val at = k.at
        // The finish shown again (a recreate): the same note, nothing more earned.
        assertEquals("m-first-cook", k.notes.earn(at, all, everything))
        assertEquals("m-first-cook", k.notes.earn(at, all, everything))
        assertEquals(1, k.notes.earned().size)
        // A cook older than the last one heard earns nothing.
        k.book.cooked(Cooked(at - 500, "late", day, "dinner"))
        assertNull(k.notes.earn(at - 500, all, everything))
        // A cook not logged earns nothing.
        assertNull(k.notes.earn(at + 5_000, all, everything))
        assertEquals(1, k.notes.earned().size)
    }

    @Test fun theGate() {
        val k = Kitchen()
        // The coach off at the first cook (a kid, no voice, the Plain look, hushed: CoachHost.cookNote asks narratesCooking
        // first and does not earn): the second cook, with it on, is not a first cook and hears the sequence.
        assertNull(k.cook(all, day, coachOn = false))
        assertEquals("s1", k.cook(all, day.plusDays(8)))
        // A voice that has recorded none of them: nothing earned, nothing due, nothing next.
        val none = Kitchen()
        assertNull(none.cook(all, day, recorded = { false }))
        assertEquals(emptyList<String>(), none.notes.due())
        assertEquals(emptyList<EarnedNote>(), none.notes.earned())
        assertFalse(none.notes.next(all, { false }))
        // A milestone not recorded passes unheard; recorded later, it does not come back.
        val some = Kitchen()
        assertEquals("s1", some.cook(all, day, recorded = { it != "m-first-cook" }))
        assertEquals("s2", some.cook(all, day.plusDays(8)))
        // A note recorded for a woman and a man only (the pair): CoachHost's recorded() is the voice's file for the player, so a
        // player by name skips it and gets the next; it stays unearned for later.
        val byName = Kitchen()
        val got = (1..4).map { byName.cook(seq + pair, day.plusDays(it * 8L), recorded = { it != "pair" }) }
        assertEquals(listOf("s1", "s2", "s3", "s4"), got)
        assertEquals("pair", byName.cook(seq + pair, day.plusDays(40)))
        // The wall itself: kids and big kids are never offered the coach, so CookNoteCard and CookNotesSection draw nothing.
        assertFalse(CoachGate.narrates(Profile.kid("Mia", 1, reader = false, id = "p1"), "male_us", false))
        assertFalse(CoachGate.narrates(Profile.kid("Leo", 2, reader = true, id = "p2", band = AgeBand.BIG), "male_us", false))
        assertFalse("the Plain look", CoachGate.narrates(Profile.owner(), "male_us", true))
    }

    @Test fun theKitchenKeepsThem() {
        val store = Store()
        val k = Kitchen(store)
        k.cook(all, day, category = "dessert")
        k.cook(all, day.plusDays(8))
        val again = CookNoteBook(Cookbook(store))
        assertEquals("a profile's kitchen read again", k.notes.earned(), again.earned())
        assertEquals(listOf("m-first-dessert", "m-first-cook"), again.earned().map { it.key })
        assertEquals(listOf(day.plusDays(8), day), again.earned().map { it.day })
        // All of it under the Cookbook's "extra:" keys of the profile's kitchen file (ProgressFiles: backup, import, deletion).
        assertTrue(store.map.keys.toString(), store.map.keys.filter { it != "cooks" }.all { it.startsWith("extra:cookNotes") })
        // A broken value reads as none.
        store.map["extra:cookNotes"] = "not json"
        assertEquals(emptyList<EarnedNote>(), CookNoteBook(Cookbook(store)).earned())
        store.map["extra:cookNotesDue"] = "first-skill,bogus"
        assertEquals(listOf("first-skill"), CookNoteBook(Cookbook(store)).due())
    }

    // ---- wiring ----

    @Test fun theScreensAskTheDoor() {
        val main = File("src/main/java/com/bigpapituna/sharpears")
        val finish = File(main, "ui/cooking/CookFinish.kt").readText()
        assertTrue("val cookAt = rememberSaveable { System.currentTimeMillis() }" in finish)
        assertTrue("remember(cookAt) { kitchen.book.cooked(Cooked(cookAt, r.id, AppClock.today(), r.category, r.shelves, together = together)) }" in finish)
        assertTrue("com.bigpapituna.sharpears.extras.Extras.CookNote(kitchen, cookAt," in finish)
        assertTrue("kitchen.book.rate(cookAt, rating)" in finish)
        assertTrue("com.bigpapituna.sharpears.extras.Extras.CookNotes(kitchen," in File(main, "ui/cooking/CookbookTab.kt").readText())
        assertTrue("cooking = lesson.steps.any { it.game is com.bigpapituna.sharpears.engine.playground.Game.CookSession }" in File(main, "ui/LessonScreen.kt").readText())
        val host = File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CoachHost.kt").readText()
        assertTrue("the gate before anything is earned", "if (!narratesCooking()) return null\n        val notes = cookNotes()" in host.replace("\r\n", "\n"))
        val ui = File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CoachUi.kt").readText().replace("\r\n", "\n")
        for (f in listOf("CookNoteCard", "CookNotesSection")) assertTrue(f,
            Regex("fun $f\\([^\\n]*\\n    if \\(!CoachGate.offered\\(LocalProfile.current\\) \\|\\| LocalPlain.current.on\\) return").containsMatchIn(ui))
        assertTrue("if (cooking && remember { CoachHost.cookNotesHere() }) return" in ui)
    }
}
