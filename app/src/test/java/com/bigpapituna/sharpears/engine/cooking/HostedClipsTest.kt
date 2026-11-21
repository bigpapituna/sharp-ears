package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.MiniJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * cook-hosted: the built-in recipes' clip map from the media host (cooking/clips.json, staged by scripts/stage_builtin_clips.py;
 * a staged copy in test resources): parse, unknown ids and steps ignored, a bad path dropped alone, the kept copy offline, a
 * changed manifest taken. With SHARP_EARS_MEDIA set to the staging folder, the staged map reads and every clip it names is there.
 */
class HostedClipsTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    @get:Rule val tmp = TemporaryFolder()

    @Test fun theStagedManifestReads() {
        val text = File("src/test/resources/clips/clips.json").readText()
        val m = ClipManifest.parse(text)!!
        assertTrue("a version: ${m.version}", m.version.matches(Regex("[0-9a-f]{8}")))
        assertTrue("built-in recipes only", m.clips.keys.all { it in Recipes.BUNDLED })
        for ((id, steps) in m.clips) for ((i, p) in steps) {
            assertTrue("$id step $i", i in Recipes.of(id).steps.indices)
            assertTrue("$id step $i: $p", Regex("""cooking/clips/$id/clip-$i-[0-9a-f]{8}\.mp4""").matches(p))
        }
        val raw = (MiniJson.read(text) as Map<*, *>)["clips"] as Map<*, *>
        assertEquals("no staged clip left out", raw.values.sumOf { (it as Map<*, *>).size }, m.clips.values.sumOf { it.size })
    }

    @Test fun unknownIdsAndStepsAreIgnoredAndABadPathDropsOnlyItsClip() {
        val m = ClipManifest.parse("""{"version":"a1","clips":{
            "shakshuka":{"0":"cooking/clips/shakshuka/clip-0.mp4","1":"../escape.mp4","2":"/abs.mp4","999":"cooking/clips/shakshuka/clip-999.mp4","x":"cooking/a.mp4","3":7},
            "a-recipe-from-next-year":{"0":"cooking/clips/a-recipe-from-next-year/clip-0.mp4"},
            "miso-salmon-greens":{"0":"cooking/clips/miso-salmon-greens/clip-0.mp4"},
            "rice":{"0":"Bad Path.mp4"},
            "searing":"not an object"},
            "newField":true}""")!!
        assertEquals("a1", m.version)
        assertEquals(mapOf("shakshuka" to mapOf(0 to "cooking/clips/shakshuka/clip-0.mp4")), m.clips)
    }

    @Test fun aBadManifestIsNone() {
        for (bad in listOf("", "<html>error</html>", "[]", """{"clips":{}}""", """{"version":"  ","clips":{}}""", """{"version":"v","clips":[]}"""))
            assertNull(bad, ClipManifest.parse(bad))
        assertEquals("an empty map is a manifest", emptyMap<String, Map<Int, String>>(), ClipManifest.parse("""{"version":"v","clips":{}}""")!!.clips)
    }

    /** A host that serves [files] (path to text) and counts the asks; [down] makes every ask fail. */
    private class Host(val files: MutableMap<String, String>) {
        val asks = mutableListOf<String>()
        var down = false
        fun fetch(path: String): ByteArray? { asks += path; return if (down) null else files[path]?.toByteArray() }
    }

    @Test fun theKeptCopyStandsOfflineAndAChangedManifestIsTaken() {
        val v1 = """{"version":"v1","clips":{"shakshuka":{"0":"cooking/clips/shakshuka/clip-0-aaaaaaaa.mp4"}}}"""
        val host = Host(mutableMapOf(ClipManifest.PATH to v1))
        val dir = tmp.newFolder("media")
        File(dir, "cooking/steps").mkdirs()
        File(dir, "cooking/steps/step-x-0.webp").writeText("a step photo kept beside it")
        val cache = HostedClips(dir, host::fetch)
        assertNull("nothing kept yet", cache.load())
        assertEquals("v1", cache.refresh()!!.version)
        assertTrue(cache.fetched && cache.changed)
        assertTrue("kept at the host's path", File(dir, ClipManifest.PATH).isFile)
        assertTrue("nothing beside it pruned", File(dir, "cooking/steps/step-x-0.webp").isFile)

        // The next start: the same manifest, not changed; then the host is down or sends junk: the kept copy stands.
        val next = HostedClips(dir, host::fetch)
        assertEquals("v1", next.load()!!.version)
        assertEquals("v1", next.refresh()!!.version)
        assertTrue(next.fetched && !next.changed)
        host.down = true
        assertEquals("offline: the kept copy", "v1", next.refresh()!!.version)
        assertTrue(!next.fetched && !next.changed)
        host.down = false
        host.files[ClipManifest.PATH] = "<html>502</html>"
        assertEquals("a bad one: the kept copy", "v1", next.refresh()!!.version)
        assertEquals("v1", HostedClips(dir, host::fetch).load()!!.version)

        // New clips uploaded: the changed manifest is taken and kept.
        host.files[ClipManifest.PATH] = """{"version":"v2","clips":{"shakshuka":{"0":"cooking/clips/shakshuka/clip-0-bbbbbbbb.mp4","8":"cooking/clips/shakshuka/clip-8-cccccccc.mp4"}}}"""
        val m = next.refresh()!!
        assertTrue(next.fetched && next.changed)
        assertEquals(mapOf(0 to "cooking/clips/shakshuka/clip-0-bbbbbbbb.mp4", 8 to "cooking/clips/shakshuka/clip-8-cccccccc.mp4"), m.clips["shakshuka"])
        assertEquals(m, HostedClips(dir, host::fetch).load())
        assertEquals("one ask per refresh, only the manifest", setOf(ClipManifest.PATH), host.asks.toSet())
    }

    /**
     * 2.30.0 (cook-fun): the eight basics lessons are built-in recipes like the others, so a map naming their steps brings their
     * clips in (staging finds them by their assets file): every step they have is taken, one past the last is not.
     */
    @Test fun theBasicsLessonsTakeTheirClipsFromTheMap() {
        val ids = BasicsTest.IDS + BasicsTest.IDS2 + BasicsTest.IDS3   // 2.32.0: and cook-basics2's 24; cook-basics3's 30
        val body = ids.joinToString(",") { id ->
            val n = Recipes.of(id).steps.size
            "\"$id\":{\"0\":\"cooking/clips/$id/clip-0-0000abcd.mp4\",\"${n - 1}\":\"cooking/clips/$id/clip-${n - 1}-0000abcd.mp4\",\"$n\":\"cooking/clips/$id/clip-$n-0000abcd.mp4\"}"
        }
        val m = ClipManifest.parse("""{"version":"b1","clips":{$body}}""")!!
        assertEquals(ids.toSet(), m.clips.keys)
        for (id in ids) assertEquals(id, setOf(0, Recipes.of(id).steps.lastIndex), m.clips[id]!!.keys)
        val was = Recipes.clips
        try {
            Recipes.clips = m.clips
            assertEquals("https://host/cooking/clips/broth/clip-0-0000abcd.mp4", Recipes.clipUrl("https://host/", "broth", 0))
            assertNull(Recipes.clipUrl("https://host/", "broth", 1))
        } finally { Recipes.clips = was }
    }

    @Test fun aKeptManifestReadsAgainstThisAppsRecipes() {
        // Kept by an older app, read by this one: the ids are checked each time it is read, not when it was kept.
        val dir = tmp.newFolder("media")
        val text = """{"version":"v1","clips":{"shakshuka":{"0":"cooking/clips/shakshuka/clip-0.mp4"},"new-skill":{"2":"cooking/clips/new-skill/clip-2.mp4"}}}"""
        HostedClips(dir, { text.toByteArray() }, steps = { id -> if (id == "shakshuka") 12 else null }).refresh()
        assertEquals(setOf("shakshuka"), HostedClips(dir, { null }, steps = { id -> if (id == "shakshuka") 12 else null }).load()!!.clips.keys)
        assertEquals(setOf("shakshuka", "new-skill"), HostedClips(dir, { null }, steps = { 12 }).load()!!.clips.keys)
    }

    @Test fun theStagedFolderHasEveryClipItNames() {
        val root = System.getenv("SHARP_EARS_MEDIA") ?: return
        val m = ClipManifest.parse(File(root, ClipManifest.PATH).readText())!!
        for (p in m.clips.values.flatMap { it.values }) assertTrue("$p is staged", File(root, p).isFile)
        println("clips: ${m.clips.values.sumOf { it.size }} built-in steps with a clip in ${m.clips.size} recipes, every one staged")
    }
}
