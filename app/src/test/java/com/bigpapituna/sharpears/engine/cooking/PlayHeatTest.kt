package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.praise.PaceBag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * heat-dial: play.json's heat (CookPlay.parse): a wait moment's "heat", a bag line as {"say", "heat"}, a tease's reactions to
 * one answer as a list, "bags" for the pace and kitchen bags; an unknown heat, bag or field fails, naming it. Android-free.
 */
class PlayHeatTest {
    private val good = """{"wait":[
        {"id":"t","kind":"tease","heat":3,"say":"Music or quiet?","answers":["Music","Quiet"],"react":[["Good.",{"say":"Slow, I hope.","heat":3}],"Nice."]},
        {"id":"d","kind":"dare","heat":1,"say":"Drink some water.","done":"Lovely."}],
        "rescue":[{"id":"too-salty","problem":"Too salty","fix":["One.","Two."]}],
        "taste":{"salt":["S."],"sharp":["A."],"heat":["H."],"nothing":["N."]},
        "yesChef":["Lovely work.",{"say":"Say it once more.","heat":3}],
        "bags":{"pace.on_time":[{"say":"Right on cue.","heat":3},"Bang on the clock."]}}"""

    private fun bad(json: String, field: String, why: String = "") = try { CookPlay.parse(json); fail("no error for $field") } catch (e: IllegalArgumentException) {
        assertTrue("${e.message} names $field", e.message!!.startsWith("cooking/play/play.json: $field"))
        assertTrue("${e.message} says $why", why in e.message!!)
    }

    @Test fun theHeatsAreReadWhereTheyAreWritten() {
        val p = CookPlay.parse(good)
        assertEquals(mapOf("t" to 3, "Slow, I hope." to 3, "d" to 1, "Say it once more." to 3, "Right on cue." to 3), p.heat)
        val t = p.wait("t")!!
        assertEquals(listOf("Good.", "Nice."), t.react)
        assertEquals(listOf(listOf("Good.", "Slow, I hope."), listOf("Nice.")), t.reacts)
        assertEquals(listOf("Lovely work.", "Say it once more."), p.yesChef)
        assertEquals(mapOf("pace.on_time" to listOf("Right on cue.", "Bang on the clock.")), p.bags)
        // Every line is said (so recorded); the bag lines are drawn, the fixes and taste lines are fixed.
        for (l in listOf("Slow, I hope.", "Right on cue.", "Bang on the clock.", "Say it once more.")) { assertTrue(l, l in p.lines()); assertTrue(l, l in p.bagLines()) }
        for (l in listOf("One.", "Two.", "S.", "N.")) { assertTrue(l, l in p.lines()); assertFalse(l, l in p.bagLines()) }
        // No heat written: none in the map (the extra's heat.json, else 2). "bags" may be left out.
        val plain = CookPlay.parse(good.replace("\"heat\":3,", "").replace(",\"heat\":3", "").replace(",\"heat\":1", "").replace("\"heat\":1,", ""))
        assertEquals(emptyMap<String, Int>(), plain.heat)
        assertEquals(emptyMap<String, List<String>>(), CookPlay.parse(good.replace(Regex(""",\s*"bags":\{.*\]\}"""), "")).bags)
    }

    @Test fun anUnknownHeatBagOrFieldFails() {
        bad(good.replace("\"heat\":3,\"say\":\"Music", "\"heat\":4,\"say\":\"Music"), "wait[0].heat", "not 1, 2 or 3")
        bad(good.replace("\"heat\":1,", "\"heat\":\"sweet\","), "wait[1].heat", "not 1, 2 or 3")
        bad(good.replace("{\"say\":\"Slow, I hope.\",\"heat\":3}", "{\"say\":\"Slow, I hope.\",\"heat\":0}"), "wait[0].react[0][1].heat")
        bad(good.replace("{\"say\":\"Say it once more.\",\"heat\":3}", "{\"say\":\"Say it once more.\",\"heat\":2.5}"), "yesChef[1].heat")
        bad(good.replace("{\"say\":\"Right on cue.\",\"heat\":3}", "{\"say\":\"Right on cue.\",\"hot\":3}"), "bags.pace.on_time[0].hot", "unknown field")
        bad(good.replace("\"pace.on_time\"", "\"pace.sometimes\""), "bags.pace.sometimes", "not a bag")
        bad(good.replace("\"Bang on the clock.\"", "\"${PaceBag.PACE_ON_TIME.lines.first()}\""), "bags.pace.on_time", "in the bag already")
        bad(good.replace("\"Bang on the clock.\"", "\"Lovely work.\""), "(file)", "written twice")
        bad(good.replace("{\"say\":\"Slow, I hope.\",\"heat\":3}", "{\"heat\":3}"), "wait[0].react[0][1].say", "missing")
        bad(good.replace("\"react\":[[\"Good.\",{\"say\":\"Slow, I hope.\",\"heat\":3}],\"Nice.\"]", "\"react\":[[],\"Nice.\"]"), "wait[0].react[0]", "empty")
        bad(good.replace("\"Slow, I hope.\"", "\"Slow, then next.\""), "wait[0].react[0][1].say", "spoken command")
    }

    /** The app's file has the samples docs/heat-content.md points at, and their takes. */
    @Test fun theAppsFileHasTheSamples() {
        val p = CookPlay.parse(File("src/main/assets/cooking/${CookPlay.FILE}").readText())
        assertTrue("3 teases with a spicy reaction", p.waits.count { w -> w.kind == WaitKind.TEASE && w.reacts.flatten().any { p.heat[it] == 3 } } >= 3)
        assertTrue("3 wait moments with a heat", p.waits.count { it.id in p.heat } >= 3)
        assertTrue("3 yes chef lines with a heat", p.yesChef.count { it in p.heat } >= 3)
        assertTrue("3 bag lines with a heat", p.bags.values.flatten().count { it in p.heat } >= 3)
        // Every bag the file adds to is a real one, and its lines are new to it.
        for ((k, lines) in p.bags) { val b = PaceBag.entries.first { it.key == k }; assertTrue(lines.none { it in b.lines }) }
        // A line's heat is written once, as 1, 2 or 3.
        assertTrue(p.heat.values.all { it in 1..3 })
        // CookLines has them all (the recording list): the reactions, the yes chef lines and the bags' lines.
        val all = CookLines.play().toSet()
        assertTrue(p.lines().all { com.bigpapituna.sharpears.engine.SpokenCatalog.normalize(it) in all })
    }
}
