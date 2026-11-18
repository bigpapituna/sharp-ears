package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.COOK_ALONG
import com.bigpapituna.sharpears.engine.cooking.CookLines
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.Talks
import com.bigpapituna.sharpears.engine.cooking.TrendingManifest
import com.bigpapituna.sharpears.engine.family.AgeBand
import com.bigpapituna.sharpears.engine.family.Profile
import com.bigpapituna.sharpears.engine.praise.Heat
import com.bigpapituna.sharpears.ui.cooking.PREP_LINE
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
 * cook-audio (2.33.0): Liam's takes of the recipes' own lines live on the media host (hosted/coach/male_us in the repo, staged by
 * scripts/stage_coach_audio.py) and come to the phone a recipe at a time (CookAudio.kt, CookAudioHost.kt). The manifest, the
 * take picked at each heat and for each player, the lookup order (bundled, then downloaded, then the line is shown), the wall
 * (no download for a kid or with the coach off), the store's whole-file writes, and the split: nothing a recipe says itself is
 * bundled, every one of them is hosted (or waits in the render list), the session's fixed lines stay in the APK.
 */
class CookAudioTest {
    @get:Rule val tmp = TemporaryFolder()

    private val bundledDir = File("src/afterdark/assets/coach/male_us/course")
    private val hostedDir = File("../hosted/coach/male_us/course")
    private val bundledNames = bundledDir.list()!!.filter { it.endsWith(".ogg") }.toSet()
    private val hostedNames = hostedDir.list()!!.filter { it.endsWith(".ogg") }.toSet()
    private val staged by lazy { AudioManifest.parse(File("../hosted/coach/male_us/audio.json").readText(), "male_us")!! }

    private fun take(bytes: ByteArray) = AudioManifest.Take(bytes.size.toLong(), AudioStore.sha8(bytes))

    /** The lines [r] says itself that the host has, as stage_coach_audio.py --sort moved them (a long recipe's timer lines stay). */
    private fun recipeKeys(r: Recipe, talk: com.bigpapituna.sharpears.engine.cooking.RecipeTalk = Talks.of(r)) =
        CookLines.of(r, talk).filterNot { it.startsWith("Time's up on step") }.map(SpokenCatalog::key).toSet() - CookAudio.fixedKeys - SpokenCatalog.key(PREP_LINE)

    private val gap by lazy {
        Regex("\"key\": \"([0-9a-f]{16})\"").findAll(File("../scripts/liam_cooking_gap.json").readText()).map { it.groupValues[1] }.toSet()
    }

    @Test fun theManifestIsReadStrictlyAndBadTakesAreDropped() {
        val json = """{"version": "abc12345", "path": "coach/male_us/course/", "files": {
            "0123456789abcdef": [100, "0a1b2c3d"], "0123456789abcdef_s": [5, "ffffffff"],
            "../../evil": [10, "0a1b2c3d"], "0123456789abcdef_x": [10, "0a1b2c3d"], "1123456789abcdef": [0, "0a1b2c3d"],
            "2123456789abcdef": [99999999, "0a1b2c3d"], "3123456789abcdef": [10, "XYZ"], "4123456789abcdef": "no"}}"""
        val m = AudioManifest.parse(json, "male_us")!!
        assertEquals("abc12345", m.version)
        assertEquals(setOf("0123456789abcdef", "0123456789abcdef_s"), m.files.keys)
        assertEquals(AudioManifest.Take(100, "0a1b2c3d"), m.files["0123456789abcdef"])
        assertEquals(setOf("0123456789abcdef.ogg", "0123456789abcdef_s.ogg"), m.names)
        assertEquals("coach/male_us/course/0123456789abcdef_s.ffffffff.ogg", m.remote("0123456789abcdef_s"))
        assertTrue(Recipes.safePath(m.remote("0123456789abcdef")))
        // Not one: the kept copy stands.
        assertNull("another voice's", AudioManifest.parse(json, "female_us"))
        assertNull("not JSON", AudioManifest.parse("<html>404</html>", "male_us"))
        assertNull("no version", AudioManifest.parse("""{"path": "coach/male_us/course/", "files": {}}""", "male_us"))
        assertNull("a path out of the course", AudioManifest.parse("""{"version": "1", "path": "../", "files": {}}""", "male_us"))
        assertNull("files not an object", AudioManifest.parse("""{"version": "1", "path": "coach/male_us/course/", "files": []}""", "male_us"))
    }

    @Test fun theStagedManifestIsTheHostedFolder() {
        assertEquals(hostedNames.map { it.removeSuffix(".ogg") }.toSet(), staged.files.keys)
        for (n in hostedNames) assertEquals(n, File(hostedDir, n).length(), staged.files.getValue(n.removeSuffix(".ogg")).bytes)
        // The content hash of every 97th take (all of them: python scripts/stage_coach_audio.py rewrites it).
        for (n in hostedNames.sorted().filterIndexed { i, _ -> i % 97 == 0 })
            assertEquals(n, AudioStore.sha8(File(hostedDir, n).readBytes()), staged.files.getValue(n.removeSuffix(".ogg")).hash)
        // Never packaged: the build takes src/afterdark/assets and nothing under hosted/.
        assertFalse(Regex("""srcDir\([^)]*hosted""").containsMatchIn(File("build.gradle.kts").readText()))
        println("cook-audio: ${staged.files.size} takes hosted, ${staged.files.values.sumOf { it.bytes } / 1_000_000} MB; " +
            "${bundledNames.size} bundled, ${bundledNames.sumOf { File(bundledDir, it).length() } / 1_000_000} MB")
    }

    @Test fun noLineARecipeSaysItselfIsBundledAndEachIsHosted() {
        val bundledKeys = bundledNames.map { it.substringBefore('_').removeSuffix(".ogg") }.toSet()
        val hostedKeys = hostedNames.map { it.substringBefore('_').removeSuffix(".ogg") }.toSet()
        val sizes = ArrayList<Long>()
        for (r in Recipes.all) {
            val keys = recipeKeys(r)
            assertTrue("${r.id}: bundled ${(keys intersect bundledKeys).take(5)}", (keys intersect bundledKeys).isEmpty())
            val missing = keys - hostedKeys - gap
            assertTrue("${r.id}: ${missing.size} lines neither hosted nor in scripts/liam_cooking_gap.json: ${missing.take(5)}", missing.isEmpty())
            // At every heat, for a woman and a man, each hosted line has the take the phone would play in the manifest.
            for (heat in Heat.RANGE) for (w in listOf("w", "m")) for (k in keys intersect hostedKeys)
                assertNotNull("${r.id}: $k at $heat for $w", CoachGate.narrationOf(k, w, staged.names, heat))
            val f = AudioFor("male_us", "w", Heat.DEFAULT)
            sizes += CookAudio.bytes(CookAudio.wanted(CookAudio.keys(CookLines.of(r)), f, staged, bundledNames) { _, _ -> false }, staged)
        }
        println("cook-audio: a bundled recipe at Flirty for a woman: ${sizes.size} recipes, ${sizes.average().toLong() / 1000} kB on average, " +
            "${sizes.max() / 1000} kB at most, ${sizes.sum() / 1_000_000} MB in all")
        // With SHARP_EARS_MEDIA (the staging folder): the library's recipes too, with their talk files.
        System.getenv("SHARP_EARS_MEDIA")?.let { root ->
            val lib = TrendingManifest.parse(File(root, TrendingManifest.LIBRARY).readText())!!
            for (e in lib.entries) {
                val r = Recipes.parse(e.json, File(root, e.json).readText(), remote = true, id = e.id)
                val talk = e.talk?.let { Talks.parse(it, File(root, it).readText(), r) } ?: com.bigpapituna.sharpears.engine.cooking.RecipeTalk.NONE
                val keys = recipeKeys(r, talk)
                assertTrue("${r.id}: bundled", (keys intersect bundledKeys).isEmpty())
                assertTrue("${r.id}: not hosted ${(keys - hostedKeys - gap).take(5)}", (keys - hostedKeys - gap).isEmpty())
            }
        }
    }

    @Test fun theSessionsOwnLinesStayBundled() {
        // narratesCooking() asks the cooking lesson's own line: it must be in the APK, or Liam's kitchen would look unrecorded.
        assertTrue(SpokenCatalog.key(COOK_ALONG) + ".ogg" in bundledNames)
        assertTrue(SpokenCatalog.key(PREP_LINE) + ".ogg" in bundledNames)
        val hostedKeys = hostedNames.map { it.substringBefore('_').removeSuffix(".ogg") }.toSet()
        assertTrue("fixed lines hosted: ${(CookAudio.fixedKeys intersect hostedKeys).take(5)}", (CookAudio.fixedKeys intersect hostedKeys).isEmpty())
        val notes = CookNotes.parse(File("src/afterdark/assets/coach/cook_notes.json").readText()).map { it.key }.toSet()
        assertTrue("voice notes hosted", (notes intersect hostedKeys).isEmpty())
    }

    @Test fun theTakeFetchedIsTheOneThatWouldPlay() {
        val m = AudioManifest("v", "coach/male_us/course/", listOf("aaaaaaaaaaaaaaaa", "aaaaaaaaaaaaaaaa_s", "aaaaaaaaaaaaaaaa_h",
            "bbbbbbbbbbbbbbbb_w", "bbbbbbbbbbbbbbbb_m", "cccccccccccccccc").associateWith { AudioManifest.Take(10, "0a1b2c3d") })
        val keys = listOf("aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb", "cccccccccccccccc", "dddddddddddddddd", "eeeeeeeeeeeeeeee")
        val bundled = setOf("dddddddddddddddd.ogg")
        fun wanted(heat: Int, forWho: String?, has: Set<String> = emptySet()) =
            CookAudio.wanted(keys, AudioFor("male_us", forWho, heat), m, bundled) { s, _ -> s in has }
        assertEquals(listOf("aaaaaaaaaaaaaaaa_s", "bbbbbbbbbbbbbbbb_w", "cccccccccccccccc"), wanted(Heat.SWEET, "w"))
        assertEquals(listOf("aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb_m", "cccccccccccccccc"), wanted(Heat.DEFAULT, "m"))
        assertEquals(listOf("aaaaaaaaaaaaaaaa_h", "bbbbbbbbbbbbbbbb_w", "cccccccccccccccc"), wanted(Heat.SPICY, "w"))
        assertEquals("by name: no gendered take", listOf("aaaaaaaaaaaaaaaa", "cccccccccccccccc"), wanted(Heat.DEFAULT, null))
        assertEquals("what is here is not asked", listOf("cccccccccccccccc"), wanted(Heat.DEFAULT, null, setOf("aaaaaaaaaaaaaaaa")))
        assertEquals(30L, CookAudio.bytes(wanted(Heat.SWEET, "w"), m))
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
        assertNull("not here yet: the caller shows the line", at("dddddddddddddddd"))
        // Nothing downloaded: exactly as before.
        assertEquals("coach/male_us/course/aaaaaaaaaaaaaaaa.ogg", VoicePacks.narration(null, "aaaaaaaaaaaaaaaa", null, "male_us", bundled))
        // The heat's take wherever it is: a sweet take downloaded beside a plain one bundled.
        val sweet = File(tmp.root, "aaaaaaaaaaaaaaaa_s.0a1b2c3d.ogg").apply { writeText("x") }
        assertEquals(sweet.path, VoicePacks.narration(null, "aaaaaaaaaaaaaaaa", null, "male_us", bundled, heat = Heat.SWEET, local = mapOf("aaaaaaaaaaaaaaaa_s.ogg" to sweet)))
        assertEquals("aaaaaaaaaaaaaaaa.ogg" to true, CookAudio.pick("aaaaaaaaaaaaaaaa", null, Heat.DEFAULT, bundled, emptySet()))
    }

    @Test fun noDownloadForAKidOrWithTheCoachOff() {
        val owner = Profile.owner()
        val little = Profile.kid("Mia", 1, reader = false, id = "p1")
        val big = Profile.kid("Leo", 2, reader = true, id = "p2", band = AgeBand.BIG)
        assertTrue(CookAudio.mayFetch(owner, "male_us", plain = false))
        assertFalse("Off", CookAudio.mayFetch(owner, null, plain = false))
        assertFalse("the Plain look", CookAudio.mayFetch(owner, "male_us", plain = true))
        for (kid in listOf(little, big)) assertFalse(kid.name, CookAudio.mayFetch(kid, "male_us", plain = false))
        // By the sources: the host asks the wall before anything and before each take, and nothing else fetches a take.
        val host = File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CookAudioHost.kt").readText()
        val coach = File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CoachHost.kt").readText()
        assertTrue(Regex("""fun want\(r: Recipe\) \{\s+val f = CoachHost\.fetchFor\(\) \?: return""").containsMatchIn(host))
        assertTrue("val ok = CoachHost.fetchFor() == f && store.fetch(" in host)
        assertTrue("if (v == null || !CookAudio.mayFetch(p, v, PlainLook.on(p.audience, pr.plainLook))) return null" in coach)
        val sources = File("src/afterdark/java").walkTopDown().filter { it.extension == "kt" }.toList()
        assertEquals("only CookAudioHost fetches from the media host", listOf("CookAudioHost.kt"),
            sources.filter { "MediaHost::fetch" in it.readText() || "MediaHost.fetch" in it.readText() }.map { it.name })
        // The store is reached for a narration only through course(), behind CoachGate.narrates (a kid's lookup never sees it).
        assertEquals(1, Regex("""CookAudioHost\.local\(""").findAll(coach).count())
        assertTrue(coach.indexOf("if (!CoachGate.narrates(p, v, PlainLook.on(p.audience, pr.plainLook)) || (!evenHushed && speakerHushed(pr))) return null") <
            coach.indexOf("CookAudioHost.local(v)"))
        // The build without the extra: its door does nothing for a recipe.
        val empty = File("src/noafterdark/java/com/bigpapituna/sharpears/extras/Extras.kt").readText()
        assertTrue("fun cooking(recipe: com.bigpapituna.sharpears.engine.cooking.Recipe) {}" in empty)
        assertFalse(Regex("audio\\.json|MediaHost").containsMatchIn(empty))
    }

    @Test fun aTakeIsKeptOnlyWholeAndChecked() {
        val dir = File(tmp.root, "coach/male_us/course")
        val store = AudioStore(dir)
        val good = "the take".toByteArray()
        val t = take(good)
        val stem = "aaaaaaaaaaaaaaaa"
        assertFalse("the host failed", store.fetch(stem, t, "p", { null }))
        assertFalse("another size", store.fetch(stem, t, "p", { "the take, longer".toByteArray() }))
        assertFalse("the same size, other bytes", store.fetch(stem, t, "p", { "THE TAKE".toByteArray() }))
        assertTrue(store.index().isEmpty())
        assertFalse(store.has(stem, t))
        assertTrue(store.fetch(stem, t, "p", { good }))
        assertTrue(store.has(stem, t))
        val f = File(dir, "$stem.${t.hash}.ogg")
        assertEquals(f, store.index()["$stem.ogg"])
        assertEquals("the take", f.readText())
        assertTrue("no temporary file left", dir.list()!!.none { it.endsWith(".part") })
        // A re-recorded take: the new one replaces the old.
        val again = "a new take".toByteArray()
        assertTrue(store.fetch(stem, take(again), "p", { again }))
        assertFalse(f.exists())
        assertEquals(1, dir.list()!!.size)
        // A fresh start lists what is there; a half-written leftover is swept, never listed.
        File(dir, "bbbbbbbbbbbbbbbb.0a1b2c3d.ogg.123.part").writeText("half")
        File(dir, "notes.txt").writeText("x")
        val reopened = AudioStore(dir)
        assertEquals(setOf("$stem.ogg"), reopened.index().keys)
        assertTrue(dir.list()!!.none { it.endsWith(".part") })
        assertEquals(again.size.toLong(), reopened.bytes())
        reopened.clear()
        assertTrue(reopened.index().isEmpty())
        assertFalse(dir.exists())
    }

    @Test fun anInterruptedRecipeResumesWithWhatIsLeft() {
        val store = AudioStore(File(tmp.root, "c"))
        val takes = (0 until 5).associate { i -> "${"$i".repeat(16)}" to "take $i".toByteArray() }
        val m = AudioManifest("v", "coach/male_us/course/", takes.mapValues { take(it.value) })
        val keys = takes.keys.toList()
        val f = AudioFor("male_us", null, Heat.DEFAULT)
        var down = "3333333333333333"
        for (s in CookAudio.wanted(keys, f, m, emptySet(), store::has))
            store.fetch(s, m.files.getValue(s), m.remote(s)) { path -> if (down in path) null else takes.getValue(path.substringAfterLast('/').substringBefore('.')) }
        assertEquals(listOf("3333333333333333"), CookAudio.wanted(keys, f, m, emptySet(), store::has))
        down = "none"
        for (s in CookAudio.wanted(keys, f, m, emptySet(), store::has))
            assertTrue(store.fetch(s, m.files.getValue(s), m.remote(s)) { path -> takes.getValue(path.substringAfterLast('/').substringBefore('.')) })
        assertTrue(CookAudio.wanted(keys, f, m, emptySet(), store::has).isEmpty())
    }

    @Test fun thePrefetchIsTheNextSkillOnTheRoad() {
        assertEquals("garlic-ginger-herbs", CookAudio.nextSkill("knife-cuts"))
        assertEquals("first move of the next level", "rice", CookAudio.nextSkill("caramelised-onions"))
        assertNull("the last skill", CookAudio.nextSkill("braise"))
        assertNull("a dinner", CookAudio.nextSkill(Recipes.all.first { !it.skill }.id))
        val host = File("src/afterdark/java/com/bigpapituna/sharpears/afterdark/CookAudioHost.kt").readText()
        assertTrue("only on an unmetered network", Regex("""private suspend fun prefetchAfter\(r: Recipe, f: AudioFor\) \{\s+if \(!unmetered\(\)\) return""").containsMatchIn(host))
        assertTrue("if (prefetch && !unmetered())" in host)
    }

    @Test fun theStagingScriptNamesWhatTheAppReads() {
        val script = File("../scripts/stage_coach_audio.py").readText()
        assertTrue("\"path\": f\"coach/{voice}/course/\"" in script)
        assertTrue("f\"{stem}.{h}.ogg\"" in script)
        assertEquals("coach/male_us/audio.json", AudioManifest.path("male_us"))
        assertTrue(MiniJson.read(File("../hosted/coach/male_us/audio.json").readText()) is Map<*, *>)
    }
}
