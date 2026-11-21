package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.CookPlay
import com.bigpapituna.sharpears.engine.family.AgeBand
import com.bigpapituna.sharpears.engine.family.Profile
import com.bigpapituna.sharpears.engine.lessons.CheerFrequency
import com.bigpapituna.sharpears.engine.praise.Heat
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.engine.praise.PraiseBags
import com.bigpapituna.sharpears.extras.Moment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random

/**
 * heat-dial (CLAUDE.md "heat-dial", docs/heat-content.md): the Heat setting as stored, a fixed line's sweet and spicy takes
 * and their fallback, heat.json, the bank's lines, the voice notes of both sets at each setting, the gate, and the recording
 * list's _s and _h rows. Android-free (CoachHost's and the screens' rules by their source).
 */
class HeatDialTest {
    private val root = File("src/afterdark/assets/coach")
    private fun src(path: String) = File("src/afterdark/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")
    private fun main(path: String) = File("src/main/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")
    private val tags = listOf("[warmly] ", "[low voice] ", "[seductive] ", "[chuckles softly] ")
    private val never = Regex("\\b(sex|sexual|naked|nude|nipples?|cock|dick|penis|pussy|vagina|tits|boobs|ass|arse|fuck\\w*|shit\\w*|cum|orgasm\\w*|horny|moan\\w*|undress\\w*|bed|bedroom)\\b", RegexOption.IGNORE_CASE)

    @Test fun theSettingIsStoredByNameAndFlirtyWhenNeverSet() {
        assertEquals(Heat.FLIRTY, CoachGate.heatOf(null))
        assertEquals(Heat.FLIRTY, CoachGate.heatOf("hot"))
        assertEquals(listOf(1, 2, 3), CoachGate.HEATS.map(CoachGate::heatOf))
        assertEquals(listOf("sweet", "flirty", "spicy"), (1..3).map(CoachGate::heatWord))
        assertEquals(listOf("Sweet", "Flirty", "Spicy"), CoachCopy.HEAT_NAMES)
        assertEquals(3, CoachCopy.HEAT_LINES.size)
        for (l in CoachCopy.HEAT_LINES + CoachCopy.HEAT) assertFalse(l, '!' in l || '—' in l || '–' in l)
        // Kept where the coach voice is: the profile's own file, never the brief's settings log.
        assertEquals("coachHeat", CoachGate.HEAT_KEY)
        assertTrue("prefs.setExtraString(CoachGate.HEAT_KEY, CoachGate.heatWord(h))" in src("afterdark/CoachUi.kt"))
    }

    @Test fun aFixedLinePlaysItsSweetOrSpicyTakeWhenTheVoiceHasIt() {
        val files = setOf("abc.ogg", "abc_s.ogg", "abc_h.ogg", "def.ogg", "def_h.ogg", "gw_w.ogg", "gw_m.ogg", "gw_s.ogg", "ghi.ogg")
        assertEquals("abc_s.ogg", CoachGate.narrationOf("abc", null, files, Heat.SWEET))
        assertEquals("abc.ogg", CoachGate.narrationOf("abc", null, files, Heat.FLIRTY))
        assertEquals("abc.ogg", CoachGate.narrationOf("abc", null, files))
        assertEquals("abc_h.ogg", CoachGate.narrationOf("abc", null, files, Heat.SPICY))
        // No sweet take: the ordinary one. No spicy take: the ordinary one.
        assertEquals("def.ogg", CoachGate.narrationOf("def", "w", files, Heat.SWEET))
        assertEquals("def_h.ogg", CoachGate.narrationOf("def", "w", files, Heat.SPICY))
        assertEquals("ghi.ogg", CoachGate.narrationOf("ghi", "m", files, Heat.SPICY))
        // A woman's and a man's take: the sweet one is for anyone; at Flirty and Spicy the player's own.
        assertEquals("gw_s.ogg", CoachGate.narrationOf("gw", "m", files, Heat.SWEET))
        assertEquals("gw_m.ogg", CoachGate.narrationOf("gw", "m", files, Heat.SPICY))
        assertNull("not recorded: the normal voice", CoachGate.narrationOf("zzz", "w", files, Heat.SWEET))
        // The pack's course first, then the APK's, with the same order (VoicePacks).
        assertEquals("coach/male_us/course/abc_h.ogg", VoicePacks.narration(null, "abc", null, "male_us", files, heat = Heat.SPICY))
        assertTrue("narration asks at the profile's setting" , "return VoicePacks.narration(key, forWho(), v, files, heatDial(), CoachAudio.local(CookAudio.folder(v)))" in src("afterdark/CoachHost.kt"))
    }

    @Test fun heatJsonIsStrictAndNamesBagLinesOnly() {
        val map = HeatMap.parse(File(root, "heat.json").readText())
        assertTrue("3 samples at least", map.size >= 3)
        assertEquals(mapOf("a_01" to 1, "quiz-x" to 3, "0123456789abcdef" to 2), HeatMap.parse("""{"a_01": 1, "quiz-x": 3, "0123456789abcdef": 2}"""))
        for ((json, says) in listOf("""{"a": 4}""" to "not 1, 2 or 3", """{"a": "spicy"}""" to "not 1, 2 or 3", """{"A B": 1}""" to "not a line id",
                """[1]""" to "not an object", """{"a": null}""" to "no heat")) {
            val e = assertThrows(IllegalArgumentException::class.java) { HeatMap.parse(json) }
            assertTrue("${e.message} says $says", says in e.message!!)
        }
        // Every entry is a line drawn from a bag: a bank line's id (any voice), a wait moment's id, or the key of a pace or
        // kitchen line, a play bag line or a voice note. A fixed line's heat is its takes (_s, _h), never an entry here.
        val ids = root.listFiles { f -> f.isDirectory }!!.flatMap { CoachBank.parse(File(it, "lines.json").readText()).lines.map(CoachLine::id) }.toSet()
        val play = CookPlay.content
        val keys = (PaceBag.entries.flatMap { it.lines } + play.bagLines()).map(SpokenCatalog::key).toSet() +
            Regex("\"key\": \"([0-9a-f]{16})\"").findAll(File(root, "notes.json").readText()).map { it.groupValues[1] } +
            CookNotes.parse(File(root, "cook_notes.json").readText()).map { it.key }
        val waits = play.waits.map { it.id }.toSet()
        for (k in map.keys) assertTrue("heat.json: $k is no bag line's id or key", k in ids || k in waits || k in keys)
    }

    @Test fun theBankDrawsAtTheDial() {
        val json = (listOf("s1" to 1, "s2" to 1, "f1" to null, "f2" to null, "f3" to null, "h1" to 3, "h2" to 3)).joinToString(",", "[", "]") { (id, h) ->
            "{\"id\": \"$id\", \"moment\": \"step_passed\", \"for\": \"any\", \"caption\": \"Line $id.\", \"ms\": 1000${h?.let { ", \"heat\": $it" } ?: ""}}"
        }
        val bank = CoachBank.parse(json)
        assertEquals(listOf(1, 1, null, null, null, 3, 3), bank.lines.map { it.heat })
        val e = assertThrows(IllegalArgumentException::class.java) { CoachBank.parse(json.replace("\"heat\": 3}", "\"heat\": 5}")) }
        assertTrue(e.message!!, "lines.json: h1: heat is 5" in e.message!!)
        fun picks(dial: Int?, heats: Map<String, Int> = emptyMap()) = CoachBrain(1, PraiseBags(Random(1))).let { b ->
            List(30) { b.pick(Moment.STEP_PASSED, null, it * 100_000L, CheerFrequency.OFTEN, bank, null, dial, heats)!!.id } }
        assertTrue(picks(Heat.SWEET).all { it.startsWith("s") })
        assertTrue(picks(Heat.FLIRTY).let { p -> p.all { it[0] in "sf" } && p.toSet().size == 5 })
        assertTrue(picks(Heat.SPICY).let { p -> p.all { it[0] in "fh" } && p.count { it[0] == 'h' } > 30 * 2 / 5 })
        assertEquals("no dial: every line", 7, picks(null).toSet().size)
        // heat.json's word for a line without its own: f1 sweet joins the sweet ones; a line's own heat wins.
        assertEquals(setOf("s1", "s2", "f1"), picks(Heat.SWEET, mapOf("f1" to 1, "h1" to 1)).toSet())
        // A moment with no sweet line falls back to the nearest heat rather than going silent.
        val noSweet = CoachBank(bank.lines.filter { it.heat != 1 })
        val b = CoachBrain(2, PraiseBags(Random(2)))
        assertTrue(List(10) { b.pick(Moment.STEP_PASSED, null, it * 100_000L, CheerFrequency.OFTEN, noSweet, null, Heat.SWEET)!!.id }.all { it.startsWith("f") })
        // The host draws at the profile's setting, its heat.json beside it.
        val host = src("afterdark/CoachHost.kt")
        assertEquals(3, Regex(Regex.escape("forWho(), heatDial(), heats()) ?: return")).findAll(host).count())
        assertEquals(3, Regex(Regex.escape("brain.pick(")).findAll(host).count())
    }

    @Test fun theVoiceNotesOfBothSetsPassOverWhatTheDialDoesNotDraw() {
        val heats = listOf(2, 1, 3, 2, 1, 2)
        // No dial: in order, as ever.
        assertEquals(0 to 1, VoiceNotes.pick(0, heats, null))
        assertEquals(VoiceNotes.index(4, 6) to 5, VoiceNotes.pick(4, heats, null))
        // Sweet: the next heat-1 note, and the count after it (so the ones passed over are not given).
        assertEquals(1 to 2, VoiceNotes.pick(0, heats, Heat.SWEET))
        assertEquals(4 to 5, VoiceNotes.pick(2, heats, Heat.SWEET))
        assertEquals(0 to 1, VoiceNotes.pick(0, heats, Heat.SPICY))
        assertEquals(2 to 3, VoiceNotes.pick(1, heats, Heat.SPICY))
        // Nothing allowed: the nearest heat (none sweet: the 2s). 2.31.0 gate: the first names a count and is hotter than Sweet,
        // so that count passes without it, and the walk goes on to the nearest heat.
        assertEquals(2 to 3, VoiceNotes.pick(1, listOf(2, 3, 2), Heat.SWEET))
        assertEquals(2 to 3, VoiceNotes.pick(0, listOf(2, 3, 2), Heat.SWEET))
        assertNull(VoiceNotes.pick(0, emptyList(), Heat.SWEET))
        // A note the voice has not recorded is passed over too (a note added later waits for its recording, not the others).
        assertEquals(4 to 5, VoiceNotes.pick(0, heats, Heat.SWEET) { it != 1 })
        assertNull(VoiceNotes.pick(0, heats, Heat.SWEET) { false })
        assertTrue("LaunchedEffect(note) { CoachHost.noteGiven(note) }" in src("afterdark/CoachUi.kt"))

        // The kitchen's notes: the sequence passes over the ones the dial does not draw; they stay for another setting.
        val notes = listOf(CookNote("a", CookNotes.SEQ, mapOf("any" to "A."), heat = 3), CookNote("b", CookNotes.SEQ, mapOf("any" to "B.")),
            CookNote("c", CookNotes.SEQ, mapOf("any" to "C.")), CookNote("m", "first-cook", mapOf("any" to "M."), heat = 3))
        val all: (String) -> Boolean = { true }
        assertEquals("a", CookNotes.pick(notes, emptySet(), emptyList(), all)?.key)
        assertEquals("b", CookNotes.pick(notes, emptySet(), emptyList(), all, Heat.SWEET, mapOf("b" to 1))?.key)
        assertEquals("c", CookNotes.pick(notes, setOf("b"), emptyList(), all, Heat.SWEET, mapOf("b" to 1, "c" to 1))?.key)
        assertEquals("no sweet one left: the nearest", "b", CookNotes.pick(notes, emptySet(), emptyList(), all, Heat.SWEET)?.key)
        assertEquals("a", CookNotes.pick(notes, emptySet(), emptyList(), all, Heat.SPICY)?.key)
        // 2.31.0 gate: a milestone is its one note, given only at a dial at least as hot as it; else the sequence's note comes.
        assertEquals("m", CookNotes.pick(notes, emptySet(), listOf("first-cook"), all, Heat.SPICY)?.key)
        assertEquals("b", CookNotes.pick(notes, emptySet(), listOf("first-cook"), all, Heat.SWEET)?.key)
        assertEquals("b", CookNotes.pick(notes, emptySet(), listOf("first-cook"), all, Heat.FLIRTY)?.key)
        assertEquals("no dial: as before", "m", CookNotes.pick(notes, emptySet(), listOf("first-cook"), all)?.key)
        // The file's heat: optional, 1 to 3, the same on a note's two versions.
        val row = { f: String, h: String -> "{\"key\": \"0123456789abcdef\", \"trigger\": \"seq\", \"for\": \"$f\", \"caption\": \"Hi $f.\"$h}" }
        assertEquals(3, CookNotes.parse("[${row("any", ", \"heat\": 3")}]").single().heat)
        assertNull(CookNotes.parse("[${row("any", "")}]").single().heat)
        for ((rows, says) in listOf("[${row("any", ", \"heat\": 9")}]" to "not 1, 2 or 3",
                "[${row("w", ", \"heat\": 3")}, ${row("m", "")}]" to "its other version says")) {
            val e = assertThrows(IllegalArgumentException::class.java) { CookNotes.parse(rows) }
            assertTrue("${e.message} says $says", says in e.message!!)
        }
        val file = CookNotes.parse(File(root, "cook_notes.json").readText())
        assertTrue("3 sample notes with a heat", file.count { it.heat != null } >= 3)
        val host = src("afterdark/CoachHost.kt")
        assertTrue("earn(at, notes, { narration(it) != null }, heatDial(), heats())" in host)
        assertTrue("VoiceNotes.pick(given, list.map { it.third }, heatDial(), at) { narration(list[it].first) != null }" in host)
    }

    /**
     * 2.31.0 gate: a voice note that names a count ("Ten lessons") comes at that count at every dial, never earlier. The count
     * kept is the real number given; the walk's own place runs ahead of it past the notes the dial passes over.
     */
    @Test fun aNoteThatNamesACountComesAtItsCountAtEveryDial() {
        val map = HeatMap.parse(File(root, "heat.json").readText())
        val heats = (MiniJson.read(File(root, "notes.json").readText()) as List<*>).map { e ->
            val m = e as Map<*, *>
            (m["heat"] as Number?)?.toInt() ?: map[m["key"] as String] ?: Heat.DEFAULT
        }
        assertEquals(30, heats.size)
        for (c in VoiceNotes.COUNTED) assertEquals("note $c names a count, warmly", 1, heats[c])
        for (dial in listOf(Heat.SWEET, Heat.FLIRTY, Heat.SPICY)) {
            var given = 0
            var at = 0
            val got = List(40) {
                val (i, after) = VoiceNotes.pick(given, heats, dial, at)!!
                given++; at = after
                i
            }
            got.forEachIndexed { n, i ->
                if (i in VoiceNotes.COUNTED) assertEquals("dial $dial: note $i names a count, given as note ${n + 1}", i, n)
                else assertTrue("dial $dial: note $i at heat ${heats[i]}", heats[i] in Heat.allowed(dial))
            }
            for (c in VoiceNotes.COUNTED) assertEquals("dial $dial: note $c at its count", c, got[c])
            // Every other note the dial draws comes once before any comes again.
            val pool = heats.indices.filter { it !in VoiceNotes.COUNTED && heats[it] in Heat.allowed(dial) }
            assertEquals("dial $dial", pool.toSet(), got.filter { it !in VoiceNotes.COUNTED }.take(pool.size).toSet())
        }
        // A finish stores the real count and the walk's place apart.
        val host = src("afterdark/CoachHost.kt")
        assertTrue("val at = pr.extraString(VoiceNotes.AT_KEY)?.toIntOrNull() ?: given" in host)
        assertTrue("it.setExtraString(VoiceNotes.GIVEN_KEY, ((it.extraString(VoiceNotes.GIVEN_KEY)?.toIntOrNull() ?: 0) + 1).toString())" in host)
        assertTrue("n.after?.let { a -> it.setExtraString(VoiceNotes.AT_KEY, a.toString()) }" in host)
    }

    /** Kids never see the setting nor feel the dial: it is the coach's own (CoachGate.narrates), and the screens ask the wall. */
    @Test fun theDialIsTheCoachsAndOnlyAGrownUpsWhoChoseAVoice() {
        val little = Profile.kid("Mia", 1, reader = false, id = "p1")
        val big = Profile.kid("Leo", 2, reader = true, id = "p2", band = AgeBand.BIG)
        for (kid in listOf(little, big)) assertFalse(CoachGate.narrates(kid, "male_us", plain = false))
        assertFalse("no voice: no dial", CoachGate.narrates(Profile.owner(), null, plain = false))
        val host = src("afterdark/CoachHost.kt").replace(Regex("\\s+"), " ")
        assertTrue("if (!CoachGate.narrates(p, voice(), PlainLook.on(p.audience, pr.plainLook)) || speakerHushed(pr)) return null return heatDial()" in host)
        val ui = src("afterdark/CoachUi.kt")
        // Settings: under the woman or man question, so only with a voice chosen (and after the Plain look's return).
        val chosen = ui.indexOf("if (chosen != null) {")
        assertTrue(ui.indexOf("if (plain) { Text(CoachCopy.PLAIN") in 0 until chosen && ui.indexOf("HeatChoice(prefs, rows = true, heading = sub)") > chosen)
        // The recipe page: a grown-up, the Plain look off, a voice chosen.
        val part = ui.substring(ui.indexOf("internal fun CoachHeatPart()"))
        assertTrue("if (!CoachGate.offered(LocalProfile.current) || LocalPlain.current.on) return" in part)
        assertTrue("CoachGate.voiceOf(prefs.extraString(CoachGate.KEY)" in part && "HeatChoice(prefs, rows = false)" in part)
        val page = main("ui/cooking/RecipePage.kt")
        assertTrue(page.indexOf("com.bigpapituna.sharpears.extras.Extras.HeatPart()") > page.indexOf("Text(\"While you cook\""))
        // The session's bags ask the door's dial; without one they draw as before, less their spicy lines (2.31.0 gate).
        val heated = main("ui/cooking/Heated.kt")
        assertTrue("val dial = Extras.dial() ?: return Praise.bags.next(bag, Heat.unspiced(pool, ::heat))" in heated)
        assertTrue("play.heat[it] ?: Extras.heat(it) ?: Extras.heat(spoken(it)) ?: Heat.DEFAULT" in heated)
        assertTrue("return Praise.bags.heated(bag, said, dial, ::heat)" in heated)
        val session = main("ui/cooking/CookSession.kt")
        for (b in listOf("CHAT_ASK", "DINNER_DONE", "CHAT_YES", "CHAT_NOT_YET", "CHECK_IN")) assertTrue(b, "Heated.next(PaceBag.$b)" in session)
        // cook-variety: the first step's line is the moment's opener, every kind of it drawn through Heated.next at the dial too.
        assertTrue("Heated.opener(recipe, PaceBag.CHAT_START" in session)
        assertTrue("Opener.GENERIC -> next(generic)" in heated && "Opener.RECIPE -> next(CookOpeners.bag(r.id), own)" in heated && "else -> next(kind.bag!!)" in heated)
        assertTrue("pace?.bag?.let(Heated::next)" in session && "Heated.next(\"cook.chef\", play.yesChef)" in session)
        // cook-two: the wait moments are the pair's set while cooking together (CookTwo.waits, CookTwo.waitBag: "cook.wait" alone).
        assertTrue("Heated.next(CookTwo.waitBag(together), CookTwo.waits(play, together).map { it.id }" in session && "Heated.next(\"cook.react.\${w.id}.\$i\", r)" in session)
        assertTrue("Heated.next(CookTwo.handoffBag(to), lines)" in session && "Heated.next(CookTwo.START_BAG, play.two.start)" in session &&
            "Heated.next(CookTwo.FINISH_BAG, play.two.finish)" in session)
        assertFalse("no bag drawn round the dial", Regex("""PaceBag\.\w+\.next\(""").containsMatchIn(session + page))
    }

    /** The recording list (scripts/liam_cooking_gap.json, cooking_gap.py) carries the fixed lines' sweet and spicy takes. */
    @Test fun theRecordingListCarriesTheSweetAndSpicyTakes() {
        val gap = (MiniJson.read(File("../scripts/liam_cooking_gap.json").readText()) as List<*>).map { it as Map<*, *> }
        val stems = listOf(File(root, "male_us/course"), File("../hosted/coach/male_us/course")).flatMap { it.list()!!.toList() }
            .filter { it.endsWith(".ogg") }.map { it.removeSuffix(".ogg") }.toSet()
        for (r in gap) {
            val k = r["key"] as String
            // A woman's or a man's take of a voice note shares the key of the woman's words (cook-notes).
            if (r["for"] == null) assertEquals(r.toString(), k, SpokenCatalog.key(r["orig"] as String))
            val file = r["file"] as String? ?: continue
            assertTrue(r.toString(), file in setOf("${k}_w", "${k}_m", "${k}_s", "${k}_h"))
            if (file.endsWith("_s")) assertEquals("a sweet take is the plain words, warmly", "[warmly] ${r["orig"]}", r["coach"])
            if (file.endsWith("_s") || file.endsWith("_h")) assertFalse("no woman's or man's sweet or spicy take", "for" in r)
        }
        val bag = (PaceBag.entries.flatMap { it.lines } + CookPlay.content.bagLines()).map(SpokenCatalog::key).toSet()
        assertTrue("no bag line has a sweet take (the dial picks among them)", gap.none { (it["file"] as String?)?.endsWith("_s") == true && it["key"] in bag })
        // The fixed play lines whose take is more than a tag and the words have their sweet take listed or recorded.
        val takes = (MiniJson.read(File("src/afterdark/coach/coach_play.json").readText()) as List<*>).map { it as Map<*, *> }
        val fixed = (CookLines.play() - CookPlay.content.bagLines().map(SpokenCatalog::normalize).toSet()).toSet()
        val listed = gap.mapNotNull { r -> (r["file"] as String?)?.takeIf { it.endsWith("_s") } }.toSet()
        for (t in takes.filter { SpokenCatalog.normalize(it["orig"] as String) in fixed }) {
            val orig = t["orig"] as String; val coach = t["coach"] as String
            val plain = tags.any { coach == it + orig }
            val k = SpokenCatalog.key(orig)
            if (!plain) assertTrue("\"$orig\" wants a sweet take", "${k}_s" in listed || "${k}_s" in stems)
        }
        // The writer's spicy takes: a fixed line, its words kept whole, one tag, never explicit; each listed or recorded.
        val spicy = (MiniJson.read(File("src/afterdark/coach/coach_spicy.json").readText()) as List<*>).map { it as Map<*, *> }
        assertTrue("3 samples at least", spicy.size >= 3)
        val hot = gap.filter { (it["file"] as String?)?.endsWith("_h") == true }.associateBy { it["key"] }
        for (r in spicy) {
            assertEquals(r.toString(), setOf("orig", "coach"), r.keys)
            val orig = r["orig"] as String; val coach = r["coach"] as String
            val tag = tags.firstOrNull { coach.startsWith(it) }
            assertTrue("\"$coach\": one of the tags first", tag != null)
            assertFalse("\"$coach\": one tag", '[' in coach.removePrefix(tag!!) || ']' in coach.removePrefix(tag))
            assertTrue("\"$coach\": keeps the line's words whole", orig in coach)
            assertFalse("\"$coach\": never explicit", never.containsMatchIn(coach) || '!' in coach)
            assertFalse("\"$orig\" is a bag line: the dial picks those, they have no spicy take", SpokenCatalog.key(orig) in bag)
            val k = SpokenCatalog.key(orig)
            assertTrue("\"$orig\": its spicy take is listed or recorded", "${k}_h" in stems || hot[k]?.get("coach") == coach)
        }
    }

    /** New praise moments with their heat (scripts/liam_heat_moments.json), rendered by Liam and joined to lines.json by coach_heat.py. */
    @Test fun theNewMomentLinesAreInTheBank() {
        val rows = (MiniJson.read(File("../scripts/liam_heat_moments.json").readText()) as List<*>).map { it as Map<*, *> }
        assertTrue("3 samples at least", rows.size >= 3)
        val have = CoachBank.parse(File(root, "male_us/lines.json").readText()).lines.map { it.id }.toSet()
        val id = Regex("([a-z0-9_]+)_h(\\d\\d)(_[wm])?")
        for (r in rows) {
            assertEquals(r.toString(), setOf("id", "moment", "for", "heat", "caption", "coach"), r.keys)
            val m = id.matchEntire(r["id"] as String)
            assertTrue("${r["id"]}: <moment>_hNN, _w or _m for a woman's or a man's", m != null && m.groupValues[1] == r["moment"])
            assertTrue("${r["moment"]} is a bank", r["moment"] in CoachBank.MOMENTS)
            assertEquals(r.toString(), when (m!!.groupValues[3]) { "_w" -> "w"; "_m" -> "m"; else -> "any" }, r["for"])
            assertTrue(r.toString(), (r["heat"] as Number).toInt() in Heat.RANGE)
            assertEquals("${r["id"]}: in lines.json exactly when its recording is in the bank (coach_heat.py leaves out lines over 90 characters or 8 s)",
                File(root, "male_us/${r["id"]}.ogg").isFile, r["id"] in have)
            val coach = r["coach"] as String
            val tag = tags.firstOrNull { coach.startsWith(it) }
            assertTrue("\"$coach\": one of the tags first", tag != null && '[' !in coach.removePrefix(tag) && ']' !in coach.removePrefix(tag))
            assertEquals("the caption is the words without the tag", coach.removePrefix(tag!!), r["caption"])
            assertFalse("\"$coach\": never explicit", never.containsMatchIn(coach))
        }
        assertEquals(rows.size, rows.map { it["id"] }.toSet().size)
    }

    /** One bag line for the writer: its bag, the id or key heat.json takes, the coach's words (when found), its heat now. */
    private data class BagLine(val bag: String, val id: String, val plain: String, val words: String?, val heat: Int, val forWho: String = "any")

    /** Every line drawn from a bag, with its heat as the app reads it now (its own, else heat.json's, else 2). */
    private fun bagLines(): List<BagLine> {
        val map = HeatMap.parse(File(root, "heat.json").readText())
        val play = CookPlay.content
        fun h(own: Int?, vararg ids: String) = own ?: ids.firstNotNullOfOrNull { map[it] } ?: Heat.DEFAULT
        // The coach's words: the play rows, the kitchen's rows, then (outside the repo, when there) what Liam's clips say.
        val words = HashMap<String, String>()
        for (f in listOf("src/afterdark/coach/coach_play.json", "src/afterdark/coach/coach_pace.json", "src/main/assets/cooking/coach_cooking.json"))
            for (r in (MiniJson.read(File(f).readText()) as List<*>).map { it as Map<*, *> }) if (r["for"] ?: "any" == "any")
                words.putIfAbsent(SpokenCatalog.key(r["orig"] as String), r["coach"] as String)
        File("D:/tts-liam/qwen_full/lines.json").takeIf(File::isFile)?.let { f ->
            for (r in (MiniJson.read(f.readText()) as List<*>).map { it as Map<*, *> }) words.putIfAbsent(r["file"] as String, r["coach"] as String)
        }
        fun line(bag: String, plain: String, own: Int? = null, id: String = SpokenCatalog.key(plain)) =
            BagLine(bag, id, plain, words[SpokenCatalog.key(plain)], h(own, id, SpokenCatalog.key(plain)))
        return buildList {
            for (l in CoachBank.parse(File(root, "male_us/lines.json").readText()).lines) add(BagLine("moment ${l.moment}", l.id, l.caption, l.caption, h(l.heat, l.id), l.forWho))
            for (b in PaceBag.entries) for (l in b.lines + play.bags[b.key].orEmpty()) add(line(b.key, l, play.heat[l]))
            for (w in play.waits) add(line("cook.wait", w.say, play.heat[w.id], w.id))
            for (w in play.waits.filter { it.kind == com.bigpapituna.sharpears.engine.cooking.WaitKind.TEASE })
                w.reacts.forEachIndexed { i, r -> r.forEach { add(line("cook.react.${w.id}.$i", it, play.heat[it])) } }
            for (l in play.yesChef) add(line("cook.chef", l, play.heat[l]))
            // cook-two: the lines for two, each carrying its heat (docs/cook-two-content.md).
            for (l in play.two.toYou) add(line(com.bigpapituna.sharpears.engine.cooking.CookTwo.TO_YOU_BAG, l, play.heat[l]))
            for (l in play.two.toDate) add(line(com.bigpapituna.sharpears.engine.cooking.CookTwo.TO_DATE_BAG, l, play.heat[l]))
            for (w in play.two.waits) add(line(com.bigpapituna.sharpears.engine.cooking.CookTwo.WAIT_BAG, w.say, play.heat[w.id], w.id))
            for (l in play.two.start) add(line(com.bigpapituna.sharpears.engine.cooking.CookTwo.START_BAG, l, play.heat[l]))
            for (l in play.two.finish) add(line(com.bigpapituna.sharpears.engine.cooking.CookTwo.FINISH_BAG, l, play.heat[l]))
            for (m in (MiniJson.read(File(root, "notes.json").readText()) as List<*>).map { it as Map<*, *> })
                add(BagLine("notes", m["key"] as String, m["caption"] as String, m["caption"] as String, h(Heat.field(m["heat"]) { error(it) }, m["key"] as String)))
            for (n in CookNotes.parse(File(root, "cook_notes.json").readText()).filter { it.trigger == CookNotes.SEQ })
                add(BagLine("cook notes", n.key, n.captions["any"] ?: n.captions.getValue("w"), n.captions["any"] ?: n.captions.getValue("w"), h(n.heat, n.key)))
        }
    }

    /**
     * What docs/heat-content.md asks the writer for, printed (not failed) until it is done: each bag's heat-1, 2 and 3 lines and
     * what it lacks. With HEAT_LINES_OUT set (a file), every bag line as [{bag, id, plain, words, heat, for}], the sheet to read.
     */
    @Test fun theWritersTargets() {
        val all = bagLines()
        System.getenv("HEAT_LINES_OUT")?.takeIf { it.isNotBlank() }?.let { out ->
            File(out).writeText(MiniJson.write(all.map { mapOf("bag" to it.bag, "id" to it.id, "plain" to it.plain, "words" to it.words, "heat" to it.heat, "for" to it.forWho) }))
            println("heat: ${all.size} bag lines exported to $out")
        }
        val bags = all.groupBy { it.bag }
        println("heat: ${all.size} bag lines; heat 1: ${all.count { it.heat == 1 }}, 2: ${all.count { it.heat == 2 }}, 3: ${all.count { it.heat == 3 }}")
        val thin = bags.filterKeys { !it.startsWith("cook.react.") }.mapValues { (_, l) -> l.count { it.heat == 1 && it.forWho == "any" } }.filterValues { it < 4 }
        println("heat: ${thin.size} bags with fewer than 4 sweet lines for anyone (want 4 each): ${thin.entries.joinToString { "${it.key} ${it.value}" }}")
        val moments = all.filter { it.bag.startsWith("moment ") && it.heat == 3 }.size
        println("heat: spicy praise moment lines $moments (about 60 new wanted)")
        for (b in PaceBag.entries) println("heat: ${b.key} spicy ${bags[b.key].orEmpty().count { it.heat == 3 }} of 4 wanted")
        println("heat: yes chef spicy ${bags["cook.chef"].orEmpty().count { it.heat == 3 }} of 12 wanted (4 for anyone, 4 with a woman's and a man's take, counted by their lines)")
        val teases = CookPlay.content.waits.filter { it.kind == com.bigpapituna.sharpears.engine.cooking.WaitKind.TEASE }
        println("heat: teases with a spicy reaction ${teases.count { w -> w.reacts.flatten().any { r -> all.any { it.plain == r && it.heat == 3 } } }} of ${teases.size}")
        println("heat: kitchen voice notes spicy ${bags["cook notes"].orEmpty().count { it.heat == 3 }} (12 new wanted)")
        val spicy = (MiniJson.read(File("src/afterdark/coach/coach_spicy.json").readText()) as List<*>).size
        println("heat: spicy takes of fixed lines $spicy (wanted 29: the 12 rescue fixes' first, the taste card's question and its 16 lines)")
        println("heat: ${all.count { it.words == null }} bag lines with no coach words found here")
        assertTrue(all.isNotEmpty() && all.all { it.heat in Heat.RANGE })
    }
}
