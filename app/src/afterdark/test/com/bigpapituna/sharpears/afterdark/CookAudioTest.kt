package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.COOK_ALONG
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.RecipeTalk
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.Talks
import com.bigpapituna.sharpears.engine.cooking.TrendingManifest
import com.bigpapituna.sharpears.engine.family.AgeBand
import com.bigpapituna.sharpears.engine.family.Profile
import com.bigpapituna.sharpears.engine.playground.PLAYGROUND_LEVELS
import com.bigpapituna.sharpears.engine.praise.Heat
import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.theory.THEORY_LESSONS
import com.bigpapituna.sharpears.engine.voice.AudioManifest
import com.bigpapituna.sharpears.engine.voice.AudioStore
import com.bigpapituna.sharpears.engine.voice.HostedAudio
import com.bigpapituna.sharpears.engine.voice.SpokenGroups
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * cook-audio (2.33.0): the coach's course on the media host (hosted/coach/male_us/course in the repo, staged by
 * scripts/stage_coach_audio.py), fetched through the app's narration queue (CoachAudio). The split (a starter set bundled,
 * nothing hosted also packaged, every hosted line asked for by a lesson, a recipe or a pack), the take per heat and player, the
 * lookup order, the wall (no download for a kid or with the coach off) and the APK's narration budget.
 */
class CookAudioTest {
    @get:Rule val tmp = TemporaryFolder()

    private val bundledDir = File("src/afterdark/assets/coach/male_us/course")
    private val hostedDir = File("../hosted/coach/male_us/course")
    private val bundledNames = bundledDir.list()!!.filter { it.endsWith(".ogg") }.toSet()
    private val hostedNames = hostedDir.list()!!.filter { it.endsWith(".ogg") }.toSet()
    private val staged by lazy { AudioManifest.parse(File(hostedDir, "audio.json").readText(), CookAudio.folder("male_us"))!! }
    private fun keysOf(names: Set<String>) = names.map { it.removeSuffix(".ogg").substringBefore('_') }.toSet()
    private val gap by lazy {
        Regex("\"key\": \"([0-9a-f]{16})\"").findAll(File("../scripts/liam_cooking_gap.json").readText()).map { it.groupValues[1] }.toSet()
    }

    @Test fun theStagedManifestIsTheHostedFolderAndNothingHostedIsPackaged() {
        assertTrue("both: ${(hostedNames intersect bundledNames).take(3)}", (hostedNames intersect bundledNames).isEmpty())
        assertEquals(hostedNames.map { it.removeSuffix(".ogg") }.toSet(), staged.files.keys)
        for (n in hostedNames) assertEquals(n, File(hostedDir, n).length(), staged.files.getValue(n.removeSuffix(".ogg")).bytes)
        for (n in hostedNames.sorted().filterIndexed { i, _ -> i % 211 == 0 })
            assertEquals(n, AudioStore.sha8(File(hostedDir, n).readBytes()), staged.files.getValue(n.removeSuffix(".ogg")).hash)
        assertEquals(setOf("common", "games", "kitchen"), staged.packs.keys)
        assertFalse(Regex("""srcDir\([^)]*hosted""").containsMatchIn(File("build.gradle.kts").readText()))
    }

    /** What a lesson, a Theory lesson or a recipe asks for (Narration.lesson / theory / recipe), with the packs. */
    @Test fun everyHostedLineIsAskedForByALessonARecipeOrAPack() {
        val asked = (Courses.lessons() + PLAYGROUND_LEVELS.flatMap { it.lessons }).flatMap { SpokenGroups.keys(SpokenGroups.lesson(it)) } +
            THEORY_LESSONS.flatMap { SpokenGroups.keys(SpokenGroups.theory(it.second)) } +
            Recipes.all.flatMap { SpokenGroups.keys(CookLines.of(it)) } + staged.packs.values.flatten() +
            // The library's and Trending's lines come with their recipe (CookLines.of of the remote recipe; their rows are here).
            Regex("\"key\": \"([0-9a-f]{16})\"").findAll(File("src/main/assets/cooking/coach_cooking.json").readText()).map { it.groupValues[1] }
        val lost = keysOf(hostedNames) - asked.toSet()
        assertTrue("${lost.size} hosted lines nothing asks for: ${lost.take(5)}", lost.isEmpty())
        // The kitchen's shared lines are its pack, the voice notes too.
        val notes = CookNotes.parse(File("src/afterdark/assets/coach/cook_notes.json").readText()).map { it.key }.toSet()
        val kitchen = staged.packs.getValue("kitchen").toSet()
        assertTrue((CookLines.fixed().map(SpokenCatalog::key).toSet() intersect keysOf(hostedNames)).all { it in kitchen })
        assertTrue((notes intersect keysOf(hostedNames)).all { it in kitchen })
    }

    @Test fun eachRecipeLineIsBundledOrHostedAtEveryHeat() {
        val have = keysOf(bundledNames) + keysOf(hostedNames)
        val names = HostedAudio.Union(bundledNames, staged.names)
        fun check(r: Recipe, talk: RecipeTalk) {
            val keys = SpokenGroups.keys(CookLines.of(r, talk))
            val missing = keys.filter { it !in have && it !in gap }
            assertTrue("${r.id}: ${missing.size} lines neither bundled, hosted nor in the render list: ${missing.take(5)}", missing.isEmpty())
            for (heat in Heat.RANGE) for (w in listOf("w", "m")) for (k in keys.filter { it in have })
                assertNotNull("${r.id}: $k at $heat for $w", CookAudio.pick(k, AudioFor("male_us", w, heat), names))
        }
        for (r in Recipes.all) check(r, Talks.of(r))
        System.getenv("SHARP_EARS_MEDIA")?.let { root ->
            for (e in TrendingManifest.parse(File(root, TrendingManifest.LIBRARY).readText())!!.entries) {
                val r = Recipes.parse(e.json, File(root, e.json).readText(), remote = true, id = e.id)
                check(r, e.talk?.let { Talks.parse(it, File(root, it).readText(), r) } ?: RecipeTalk.NONE)
            }
        }
    }

    @Test fun theKitchenIsLiamsBeforeAnythingIsDownloaded() {
        // narratesCooking() asks the cooking lesson's own line: bundled, so the decision (and "shown, not said") holds offline.
        assertTrue(SpokenCatalog.key(COOK_ALONG) + ".ogg" in bundledNames)
        val host = File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CoachHost.kt").readText()
        assertTrue("narration(com.bigpapituna.sharpears.engine.SpokenCatalog.key(com.bigpapituna.sharpears.engine.cooking.COOK_ALONG)) != null" in host)
        // The first skill on the road speaks offline, at Flirty for a woman and a man.
        val first = Recipes.of(com.bigpapituna.sharpears.engine.cooking.SKILL_GROUPS.first().ids.first())
        for (w in listOf("w", "m")) for (k in SpokenGroups.keys(CookLines.of(first)).filter { it in keysOf(bundledNames) + keysOf(hostedNames) })
            assertTrue("$k for $w", CookAudio.pick(k, AudioFor("male_us", w, Heat.DEFAULT), bundledNames) != null)
    }

    @Test fun theTakeFetchedIsTheOneThatWouldPlay() {
        val m = AudioManifest("v", CookAudio.folder("male_us"), listOf("aaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaa_s", "aaaaaaaaaaaaaaaa_h",
            "bbbbbbbbbbbbbbbb_w", "bbbbbbbbbbbbbbbb_m", "cccccccccccccccc").associateWith { AudioManifest.Take(10, "0a1b2c3d") })
        val keys = listOf("aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb", "cccccccccccccccc", "dddddddddddddddd", "eeeeeeeeeeeeeeee")
        val bundled = setOf("dddddddddddddddd.ogg")
        fun wanted(heat: Int, forWho: String?) = HostedAudio.wanted(keys, m, bundled, { _, _ -> false }) { k, n -> CookAudio.pick(k, AudioFor("male_us", forWho, heat), n) }
        assertEquals(listOf("aaaaaaaaaaaaaaaa_s", "bbbbbbbbbbbbbbbb_w", "cccccccccccccccc"), wanted(Heat.SWEET, "w"))
        assertEquals(listOf("aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb_m", "cccccccccccccccc"), wanted(Heat.DEFAULT, "m"))
        assertEquals(listOf("aaaaaaaaaaaaaaaa_h", "bbbbbbbbbbbbbbbb_w", "cccccccccccccccc"), wanted(Heat.SPICY, "w"))
        assertEquals("by name: no gendered take", listOf("aaaaaaaaaaaaaaaa", "cccccccccccccccc"), wanted(Heat.DEFAULT, null))
    }

    @Test fun theLookupIsBundledThenDownloadedThenNone() {
        val bundled = setOf("aaaaaaaaaaaaaaaa.ogg", "cccccccccccccccc.ogg")
        val got = File(tmp.root, "bbbbbbbbbbbbbbbb.0a1b2c3d.ogg").apply { writeText("x") }
        val both = File(tmp.root, "cccccccccccccccc.0a1b2c3d.ogg").apply { writeText("x") }
        val local = mapOf("bbbbbbbbbbbbbbbb.ogg" to got, "cccccccccccccccc.ogg" to both)
        fun at(key: String, heat: Int = Heat.DEFAULT) = VoicePacks.narration(null, key, "w", "male_us", bundled, heat = heat, local = local)
        assertEquals("coach/male_us/course/aaaaaaaaaaaaaaaa.ogg", at("aaaaaaaaaaaaaaaa"))
        assertEquals(got.path, at("bbbbbbbbbbbbbbbb"))
        assertEquals("the APK's copy wins", "coach/male_us/course/cccccccccccccccc.ogg", at("cccccccccccccccc"))
        assertNull("not here yet: the line falls back", at("dddddddddddddddd"))
        val sweet = File(tmp.root, "aaaaaaaaaaaaaaaa_s.0a1b2c3d.ogg").apply { writeText("x") }
        assertEquals("the heat's take wherever it is", sweet.path,
            VoicePacks.narration(null, "aaaaaaaaaaaaaaaa", null, "male_us", bundled, heat = Heat.SWEET, local = mapOf("aaaaaaaaaaaaaaaa_s.ogg" to sweet)))
    }

    /** cook-audit item 12 (lines audit): CoachHost.open checked the voice packs for every profile, a kid's too. */
    @Test fun aKidsProfileNeverChecksTheVoicePacks() {
        val little = Profile.kid("Mia", 1, reader = false, id = "p1")
        val big = Profile.kid("Leo", 2, reader = true, id = "p2", band = AgeBand.BIG)
        for (kid in listOf(little, big)) assertFalse("${kid.name}: no pack check", CoachGate.offered(kid))
        assertTrue("the owner checks", CoachGate.offered(Profile.owner()))
        val coach = File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CoachHost.kt").readText()
        assertTrue("if (CoachGate.offered(who())) VoicePacks.checkForUpdates {" in coach)
        assertEquals("the only call", 1, Regex("""VoicePacks\.checkForUpdates""").findAll(coach).count())
    }

    @Test fun noDownloadForAKidOrWithTheCoachOff() {
        val owner = Profile.owner()
        val little = Profile.kid("Mia", 1, reader = false, id = "p1")
        val big = Profile.kid("Leo", 2, reader = true, id = "p2", band = AgeBand.BIG)
        assertTrue(CookAudio.mayFetch(owner, "male_us", plain = false))
        assertFalse("Off", CookAudio.mayFetch(owner, null, plain = false))
        assertFalse("the Plain look", CookAudio.mayFetch(owner, "male_us", plain = true))
        for (kid in listOf(little, big)) assertFalse(kid.name, CookAudio.mayFetch(kid, "male_us", plain = false))
        val audio = File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CookAudio.kt").readText()
        val coach = File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CoachHost.kt").readText()
        assertTrue("override fun token(): AudioFor? = CoachHost.fetchFor()" in audio)
        assertTrue("if (v == null || !CookAudio.mayFetch(p, v, PlainLook.on(p.audience, pr.plainLook))) return null" in coach)
        // Nothing of the coach's fetches by itself: the app's queue does, through the token.
        val sources = File("src/afterdark/java").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(sources.none { "MediaHost.fetch" in it.readText() || "MediaHost::fetch" in it.readText() })
        // The store is read for a narration only inside course(), behind CoachGate.narrates.
        assertEquals(1, Regex("""CoachAudio\.local\(""").findAll(coach).count())
        assertTrue(coach.indexOf("if (!CoachGate.narrates(p, v, PlainLook.on(p.audience, pr.plainLook)) || (!evenHushed && speakerHushed(pr))) return null") <
            coach.indexOf("CoachAudio.local("))
        assertTrue("com.bigpapituna.sharpears.audio.Narration.register(CoachAudio)" in coach)
    }

    /** The coach build's APK carries at most about 10 MB of narration: the starter sets, Liam's praise bank, the other voices' greetings. */
    @Test fun theApksNarrationIsSmall() {
        val coach = File("src/afterdark/assets/coach")
        val course = bundledNames.sumOf { File(bundledDir, it).length() }
        val bank = File(coach, "male_us").listFiles { f -> f.extension == "ogg" }!!.sumOf { it.length() }
        val greetings = coach.listFiles { f -> f.isDirectory && f.name != "male_us" }!!
            .flatMap { d -> d.listFiles { f -> f.name.startsWith("start_") && f.extension == "ogg" }!!.toList() }.sumOf { it.length() }
        val plain = File("src/main/assets/voice").listFiles { f -> f.extension == "ogg" }!!.sumOf { it.length() }
        val mb = (course + bank + greetings + plain) / 1e6
        println("narration in the coach APK: Liam's starter %.1f MB, his praise bank %.1f MB, the other voices' greetings %.1f MB, the plain starter %.1f MB: %.1f MB"
            .format(course / 1e6, bank / 1e6, greetings / 1e6, plain / 1e6, mb))
        assertTrue("$mb MB", mb <= 10.0)
    }
}
