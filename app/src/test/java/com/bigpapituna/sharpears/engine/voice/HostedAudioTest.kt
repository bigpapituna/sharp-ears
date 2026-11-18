package com.bigpapituna.sharpears.engine.voice

import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.playground.PLAYGROUND_LEVELS
import com.bigpapituna.sharpears.engine.subject.Courses
import com.bigpapituna.sharpears.engine.theory.THEORY_LESSONS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * 2.33.0 (hosted narration), in both builds: the manifest, the store's whole and checked writes, the take fetched and the
 * lookup order, and the plain narrator's split (assets/voice keeps the starter set, hosted/voice the rest, each line either
 * bundled or fetched by a lesson, a Theory lesson or a pack the app asks for). The wall: the app's own code never names a coach
 * folder and registers no host but the plain narrator's.
 */
class HostedAudioTest {
    @get:Rule val tmp = TemporaryFolder()

    private val bundledDir = File("src/main/assets/voice")
    private val hostedDir = File("../hosted/voice")
    private val bundled = bundledDir.list()!!.filter { it.endsWith(".ogg") }.toSet()
    private val hosted = hostedDir.list()!!.filter { it.endsWith(".ogg") }.toSet()
    private val staged by lazy { AudioManifest.parse(File(hostedDir, "audio.json").readText(), "voice/")!! }

    private fun take(bytes: ByteArray) = AudioManifest.Take(bytes.size.toLong(), AudioStore.sha8(bytes))

    @Test fun theManifestIsReadStrictlyAndBadEntriesAreDropped() {
        val json = """{"version": "abc12345", "path": "voice/", "files": {
            "0123456789abcdef": [100, "0a1b2c3d"], "0123456789abcdef_s": [5, "ffffffff"],
            "../../evil": [10, "0a1b2c3d"], "0123456789abcdef_x": [10, "0a1b2c3d"], "1123456789abcdef": [0, "0a1b2c3d"],
            "2123456789abcdef": [99999999, "0a1b2c3d"], "3123456789abcdef": [10, "XYZ"], "4123456789abcdef": "no"},
            "packs": {"games": ["0123456789abcdef", "../x", 5], "kid": []}}"""
        val m = AudioManifest.parse(json, "voice/")!!
        assertEquals("abc12345", m.version)
        assertEquals(setOf("0123456789abcdef", "0123456789abcdef_s"), m.files.keys)
        assertEquals(mapOf("games" to listOf("0123456789abcdef"), "kid" to emptyList()), m.packs)
        assertEquals("voice/0123456789abcdef_s.ffffffff.ogg", m.remote("0123456789abcdef_s"))
        assertTrue(Recipes.safePath(m.remote("0123456789abcdef")))
        assertNull("another folder's", AudioManifest.parse(json, "other/"))
        assertNull("not JSON", AudioManifest.parse("<html>404</html>", "voice/"))
        assertNull("no version", AudioManifest.parse("""{"path": "voice/", "files": {}}""", "voice/"))
        assertNull("files not an object", AudioManifest.parse("""{"version": "1", "path": "voice/", "files": []}""", "voice/"))
        assertEquals("no packs: none", emptyMap<String, List<String>>(), AudioManifest.parse("""{"version": "1", "path": "voice/", "files": {}}""", "voice/")!!.packs)
    }

    @Test fun theFetchIsTheTakeThatWouldPlayAndTheLookupIsBundledFirst() {
        val m = AudioManifest("v", "voice/", listOf("aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb", "cccccccccccccccc").associateWith { AudioManifest.Take(10, "0a1b2c3d") })
        val apk = setOf("dddddddddddddddd.ogg")
        val keys = listOf("aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb", "dddddddddddddddd", "eeeeeeeeeeeeeeee")
        val plain = { k: String, names: Set<String> -> "$k.ogg".takeIf { it in names } }
        assertEquals("not bundled, not unknown", listOf("aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb"), HostedAudio.wanted(keys, m, apk, { _, _ -> false }, plain))
        assertEquals("what is here is not asked", listOf("bbbbbbbbbbbbbbbb"), HostedAudio.wanted(keys, m, apk, { s, _ -> s == "aaaaaaaaaaaaaaaa" }, plain))
        assertEquals(20L, HostedAudio.bytes(listOf("aaaaaaaaaaaaaaaa", "bbbbbbbbbbbbbbbb"), m))
        val both = setOf("dddddddddddddddd.ogg", "aaaaaaaaaaaaaaaa.ogg")
        assertEquals("dddddddddddddddd.ogg" to true, HostedAudio.find(apk, both) { "dddddddddddddddd.ogg".takeIf { n -> n in it } })
        assertEquals("aaaaaaaaaaaaaaaa.ogg" to false, HostedAudio.find(apk, both) { "aaaaaaaaaaaaaaaa.ogg".takeIf { n -> n in it } })
        assertNull("neither: the line falls back", HostedAudio.find(apk, both) { "zzzzzzzzzzzzzzzz.ogg".takeIf { n -> n in it } })
    }

    @Test fun aTakeIsKeptOnlyWholeAndChecked() {
        val dir = File(tmp.root, "voice")
        val store = AudioStore(dir)
        val good = "the take".toByteArray()
        val t = take(good)
        val stem = "aaaaaaaaaaaaaaaa"
        assertFalse("the host failed", store.fetch(stem, t, "p") { null })
        assertFalse("another size", store.fetch(stem, t, "p") { "the take, longer".toByteArray() })
        assertFalse("the same size, other bytes", store.fetch(stem, t, "p") { "THE TAKE".toByteArray() })
        assertTrue(store.index().isEmpty())
        assertTrue(store.fetch(stem, t, "p") { good })
        assertTrue(store.has(stem, t))
        val f = File(dir, "$stem.${t.hash}.ogg")
        assertEquals(f, store.index()["$stem.ogg"])
        assertTrue("no temporary file left", dir.list()!!.none { it.endsWith(".part") })
        val again = "a new take".toByteArray()
        assertTrue("a re-recorded take replaces the old", store.fetch(stem, take(again), "p") { again })
        assertFalse(f.exists())
        File(dir, "bbbbbbbbbbbbbbbb.0a1b2c3d.ogg.123.part").writeText("half")
        File(dir, "notes.txt").writeText("x")
        val reopened = AudioStore(dir)
        assertEquals("a half-written file is never listed", setOf("$stem.ogg"), reopened.index().keys)
        assertTrue("and is swept", dir.list()!!.none { it.endsWith(".part") })
        assertEquals(again.size.toLong(), reopened.bytes())
        reopened.clear()
        assertTrue(reopened.index().isEmpty())
    }

    @Test fun anInterruptedFetchResumesWithWhatIsLeft() {
        val store = AudioStore(File(tmp.root, "c"))
        val takes = (0 until 5).associate { i -> "$i".repeat(16) to "take $i".toByteArray() }
        val m = AudioManifest("v", "voice/", takes.mapValues { take(it.value) })
        val keys = takes.keys.toList()
        val plain = { k: String, names: Set<String> -> "$k.ogg".takeIf { it in names } }
        fun get(down: String) = { path: String -> if (down in path) null else takes.getValue(path.substringAfterLast('/').substringBefore('.')) }
        for (s in HostedAudio.wanted(keys, m, emptySet(), store::has, plain)) store.fetch(s, m.files.getValue(s), m.remote(s), get("3333333333333333"))
        assertEquals(listOf("3333333333333333"), HostedAudio.wanted(keys, m, emptySet(), store::has, plain))
        for (s in HostedAudio.wanted(keys, m, emptySet(), store::has, plain)) assertTrue(store.fetch(s, m.files.getValue(s), m.remote(s), get("none")))
        assertTrue(HostedAudio.wanted(keys, m, emptySet(), store::has, plain).isEmpty())
    }

    @Test fun thePlainNarratorsSplit() {
        assertTrue("nothing hosted is also packaged: ${(hosted intersect bundled).take(3)}", (hosted intersect bundled).isEmpty())
        assertEquals(hosted.map { it.removeSuffix(".ogg") }.toSet(), staged.files.keys)
        for (n in hosted) assertEquals(n, File(hostedDir, n).length(), staged.files.getValue(n.removeSuffix(".ogg")).bytes)
        for (n in hosted.sorted().filterIndexed { i, _ -> i % 53 == 0 })
            assertEquals(n, AudioStore.sha8(File(hostedDir, n).readBytes()), staged.files.getValue(n.removeSuffix(".ogg")).hash)
        assertFalse("never packaged", Regex("""srcDir\([^)]*hosted""").containsMatchIn(File("build.gradle.kts").readText()))
        // Every hosted line is fetched some way: with its lesson (the app works it out), or in a pack the app asks for.
        val packs = staged.packs
        assertEquals(setOf("common", "games", "kid"), packs.keys)
        val units = (Courses.lessons() + PLAYGROUND_LEVELS.flatMap { it.lessons }).flatMap { SpokenGroups.keys(SpokenGroups.lesson(it)) } +
            THEORY_LESSONS.flatMap { SpokenGroups.keys(SpokenGroups.theory(it.second)) }
        val fetched = units.toSet() + packs.values.flatten()
        val lost = hosted.map { it.removeSuffix(".ogg") }.filter { it !in fetched }
        assertTrue("${lost.size} hosted lines nothing asks for: ${lost.take(5)}", lost.isEmpty())
        // The starter set: a fresh install's first grown-up lesson, the first Playground lesson and the outcomes speak offline.
        val first = SpokenGroups.lesson(Courses.lesson(com.bigpapituna.sharpears.engine.nav.FirstRun.FIRST_LESSON)!!) +
            SpokenGroups.lesson(PLAYGROUND_LEVELS.first().lessons.first()) + SpokenCatalog.OUTCOMES
        val recorded = (bundled + hosted).map { it.removeSuffix(".ogg") }.toSet()
        for (l in first) if (SpokenCatalog.key(l) in recorded) assertTrue(l, SpokenCatalog.key(l) + ".ogg" in bundled)
        val mb = bundled.sumOf { File(bundledDir, it).length() } / 1e6
        println("narration: voice/ ${bundled.size} bundled (%.1f MB), ${hosted.size} hosted (%.1f MB)".format(mb, staged.files.values.sumOf { it.bytes } / 1e6))
        assertTrue("the plain narrator's starter set is small: $mb MB", mb < 4)
    }

    @Test fun theAppsOwnCodeNamesNoCoachFolderAndHostsOnlyThePlainNarrator() {
        val main = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("a coach path in the app's own code", main.none { Regex("\"coach/").containsMatchIn(it.readText()) })
        val hosts = (main + File("src/noafterdark/java").walkTopDown().filter { it.extension == "kt" })
            .filter { Regex(""":\s*AudioHost\(""").containsMatchIn(it.readText()) }.map { it.name }
        assertEquals("the app's own hosts", listOf("Narration.kt"), hosts)
        val narration = File("src/main/java/com/bigpapituna/sharpears/audio/Narration.kt").readText()
        assertTrue("object PlainVoice : AudioHost(\"voice\")" in narration)
        // Every host is asked for its wall first, before a unit and before each take.
        assertTrue("if (s.token() == null) continue" in File("src/main/java/com/bigpapituna/sharpears/engine/voice/NarrationQueue.kt").readText())
        assertTrue("val ok = token() == token && store.fetch(" in narration)
        // The gates: a lesson and a Theory lesson wait a few seconds for their lines; the recipe page and the session ask.
        assertTrue("if (!com.bigpapituna.sharpears.ui.narrationReady(remember(lessonIn.id) { com.bigpapituna.sharpears.audio.Narration.lesson(lessonIn) })) return" in
            File("src/main/java/com/bigpapituna/sharpears/ui/LessonScreen.kt").readText())
        assertTrue("Narration.theory(lesson)" in File("src/main/java/com/bigpapituna/sharpears/ui/theory/TheoryScreen.kt").readText())
        assertTrue("Narration.recipe(r)" in File("src/main/java/com/bigpapituna/sharpears/ui/cooking/RecipePage.kt").readText())
        assertTrue("Narration.recipe(recipe)" in File("src/main/java/com/bigpapituna/sharpears/ui/cooking/CookSession.kt").readText())
        val activity = File("src/main/java/com/bigpapituna/sharpears/MainActivity.kt").readText()
        assertTrue(activity.indexOf("Extras.open(this, { profiles.current }, prefs, mic, voice)") < activity.indexOf("Narration.open(kid = profile.isKid)"))
        // A kid hears what a kid always heard: the recording or nothing (the pup reads), never the coach (RecordingChoice).
        assertEquals(com.bigpapituna.sharpears.engine.voice.Source.RECORDING to "voice/x.ogg",
            RecordingChoice.pick(natural = true, kid = true, narration = "coach.ogg", recording = "voice/x.ogg", model = true))
    }
}
