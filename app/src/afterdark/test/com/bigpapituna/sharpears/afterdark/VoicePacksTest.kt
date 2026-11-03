package com.bigpapituna.sharpears.afterdark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 2.20 voice packs (docs/PACKS-PLAN.md "Voice packs"): the unzip, the lookup order (pack first, then the APK), the picker's preview. */
class VoicePacksTest {
    private fun zip(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { b ->
        ZipOutputStream(b).use { z -> for ((name, text) in entries) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() } }
    }.toByteArray()

    private fun tmp(): File = Files.createTempDirectory("packs").toFile().also { it.deleteOnExit() }

    @Test fun aPackUnzipsIntoTheVoicesFolderWithTheMarkerLast() {
        val root = tmp()
        val into = File(root, "coach/female_us")
        File(into, "course").mkdirs(); File(into, "course/stale.ogg").writeText("old")       // a broken earlier try is cleared
        val bytes = zip("course/" to "", "course/abc.ogg" to "ogg", "course/abc_w.ogg" to "w", "lines.json" to "[]", "start_01.ogg" to "s")
        val seen = ArrayList<Long>()
        assertEquals(4, VoicePacks.extract(ByteArrayInputStream(bytes), into) { seen += it })
        assertEquals("ogg", File(into, "course/abc.ogg").readText())
        assertTrue(File(into, "lines.json").isFile && File(into, "start_01.ogg").isFile)
        assertFalse(File(into, "course/stale.ogg").exists())
        assertTrue(VoicePacks.ready(root, "female_us"))
        assertTrue(seen.isNotEmpty() && seen.zipWithNext().all { (a, b) -> b >= a } && seen.last() <= bytes.size)
    }

    @Test fun aBadPackLeavesNoMarker() {
        val root = tmp()
        val into = File(root, "coach/female_au")
        // An entry outside the folder, a zip with no course file, and something that is not a zip at all (an error page).
        for (bytes in listOf(zip("course/a.ogg" to "a", "../../evil.txt" to "x"), zip("lines.json" to "[]"), "<html>404</html>".toByteArray())) {
            assertTrue(runCatching { VoicePacks.extract(ByteArrayInputStream(bytes), into) }.isFailure)
            assertFalse(VoicePacks.ready(root, "female_au"))
        }
        assertFalse(File(root, "evil.txt").exists())
    }

    @Test fun lookupsAskTheCompletePackFirstThenTheApk() {
        val root = tmp()
        val assets = setOf("k1.ogg", "k2_w.ogg", "k3.ogg")
        // No pack: the APK's files, the player's variant first.
        assertEquals("coach/female_us/course/k2_w.ogg", VoicePacks.narration(root, "k2", "w", "female_us", assets))
        assertNull(VoicePacks.file(root, "coach/female_us/start_01.ogg"))
        // A pack without its marker (a download cut short) is not used.
        val dir = File(root, "coach/female_us/course").also { it.mkdirs() }
        File(dir, "k1.ogg").writeText("p"); File(dir, "k2.ogg").writeText("p"); File(dir, "k2_w.ogg").writeText("p")
        File(root, "coach/female_us/start_01.ogg").writeText("p")
        assertEquals("coach/female_us/course/k1.ogg", VoicePacks.narration(root, "k1", null, "female_us", assets))
        assertNull(VoicePacks.file(root, "coach/female_us/start_01.ogg"))
        // Complete: the pack's file wins, variant first, then plain; a line the pack lacks falls back to the APK.
        File(root, "coach/female_us/${VoicePacks.OK}").writeText("")
        assertEquals(File(dir, "k2_w.ogg").path, VoicePacks.narration(root, "k2", "w", "female_us", assets))
        assertEquals(File(dir, "k2.ogg").path, VoicePacks.narration(root, "k2", "m", "female_us", assets))
        assertEquals(File(dir, "k1.ogg").path, VoicePacks.narration(root, "k1", null, "female_us", assets))
        assertEquals("coach/female_us/course/k3.ogg", VoicePacks.narration(root, "k3", null, "female_us", assets))
        assertNull(VoicePacks.narration(root, "k4", null, "female_us", assets))
        // The bank: the pack's copy when it has it, else the asset; another voice's pack is not this voice's.
        assertEquals(File(root, "coach/female_us/start_01.ogg"), VoicePacks.file(root, "coach/female_us/start_01.ogg"))
        assertNull(VoicePacks.file(root, "coach/female_us/start_02.ogg"))
        assertNull(VoicePacks.file(root, "coach/male_irish/start_01.ogg"))
        assertEquals("coach/male_irish/course/k1.ogg", VoicePacks.narration(root, "k1", null, "male_irish", assets))
        assertNull(VoicePacks.narration(null, "k9", null, "female_us", assets))
    }

    @Test fun everyVoiceHasAPreviewOfFiveSecondsAtMost() {
        val voices = File("src/afterdark/assets/coach").listFiles { f -> f.isDirectory }!!
        assertEquals(4, voices.size)
        for (dir in voices) {
            val p = CoachBank.parse(File(dir, "lines.json").readText()).preview()!!
            assertTrue("${dir.name} ${p.id}", p.moment == "start" && p.forWho == CoachBank.ANY && p.ms <= CoachBank.PREVIEW_MS)
            assertTrue(File(dir, "${p.id}.ogg").isFile)
        }
    }

    @Test fun theBuildAndTheScriptNameTheSamePacksAndLiamShips() {
        val gradle = File("build.gradle.kts").readText()
        val script = File("../scripts/voice_packs.py").readText()
        val inGradle = Regex("""val packs = listOf\(([^)]*)\)""").find(gradle)!!.groupValues[1]
        val inScript = Regex("""PACKS = \[([^]]*)]""").find(script)!!.groupValues[1]
        val names = { s: String -> Regex("\"(\\w+)\"").findAll(s).map { it.groupValues[1] }.toList() }
        assertEquals(listOf("female_us", "female_au", "male_irish"), names(inGradle))
        assertEquals(names(inGradle), names(inScript))
        assertTrue(".filter { it.name == \"course\" || it.extension == \"ogg\" && !it.name.startsWith(\"start_\") }.forEach { it.deleteRecursively() }" in gradle)
        assertTrue("buildConfigField(\"String\", \"VOICE_PACK_URL\"" in gradle)
        assertTrue("https://github.com/bigpapituna/sharp-ears/releases/download/voices-1/" in gradle)
    }
}
