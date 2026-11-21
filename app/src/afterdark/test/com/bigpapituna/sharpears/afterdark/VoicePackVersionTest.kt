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

/**
 * 2.36.0: voice packs carry a version (the host's voices/packs.json, scripts/voice_packs.py), so a pack downloaded before a
 * re-render (the breath fix) is fetched again; a host or an app from before keeps working as it did.
 */
class VoicePackVersionTest {
    private fun zip(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { b ->
        ZipOutputStream(b).use { z -> for ((name, text) in entries) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() } }
    }.toByteArray()

    private fun tmp(): File = Files.createTempDirectory("packver").toFile().also { it.deleteOnExit() }

    @Test fun theManifestIsReadStrictlyAndTheZipNamesFollowIt() {
        assertEquals(mapOf("female_us" to "0a1b2c3d", "male_irish" to "ffffffff"),
            VoicePacks.parseManifest("""{"packs": {"female_us": "0a1b2c3d", "male_irish": "ffffffff", "../x": "00000000", "female_au": "nothex!!"}}"""))
        assertNull(VoicePacks.parseManifest("<html>404</html>"))
        assertNull(VoicePacks.parseManifest("""{"versions": {}}"""))
        assertEquals("female_us.0a1b2c3d.zip", VoicePacks.zipName("female_us", "0a1b2c3d"))
        // No manifest (a host from before 2.36.0): the name every app version downloads, which the script keeps writing too.
        assertEquals("female_us.zip", VoicePacks.zipName("female_us", null))
    }

    @Test fun aPackFromBeforeIsStaleAndOneOfTheHostsVersionIsNot() {
        val root = tmp()
        val hosted = mapOf("female_us" to "11111111")
        assertFalse("no pack on the phone: nothing to update", VoicePacks.stale(root, "female_us", hosted))
        // A pack unzipped by 2.20 to 2.35 (marker, no version).
        VoicePacks.extract(ByteArrayInputStream(zip("course/a.ogg" to "old")), File(root, "coach/female_us"))
        assertNull(VoicePacks.installed(root, "female_us"))
        assertTrue(VoicePacks.stale(root, "female_us", hosted))
        assertFalse("a voice the host does not list is left alone", VoicePacks.stale(root, "female_us", emptyMap()))
        VoicePacks.install(ByteArrayInputStream(zip("course/a.ogg" to "new")), root, "female_us", "11111111")
        assertEquals("11111111", VoicePacks.installed(root, "female_us"))
        assertFalse(VoicePacks.stale(root, "female_us", hosted))
        assertTrue("a newer host version", VoicePacks.stale(root, "female_us", mapOf("female_us" to "22222222")))
    }

    @Test fun anUpdateSwapsInWholeAndABadOneKeepsTheOldPack() {
        val root = tmp()
        VoicePacks.install(ByteArrayInputStream(zip("course/a.ogg" to "old", "course/gone.ogg" to "x")), root, "female_au", "11111111")
        // A cut or wrong download: the old pack still talks, its version unchanged, nothing left beside it.
        assertTrue(runCatching { VoicePacks.install(ByteArrayInputStream("<html>".toByteArray()), root, "female_au", "22222222") }.isFailure)
        assertTrue(VoicePacks.ready(root, "female_au"))
        assertEquals("old", File(root, "coach/female_au/course/a.ogg").readText())
        assertEquals("11111111", VoicePacks.installed(root, "female_au"))
        assertFalse(File(root, "coach/female_au.part").exists())
        // A whole one replaces every file (one the new pack lacks is gone) and keeps its version.
        assertEquals(1, VoicePacks.install(ByteArrayInputStream(zip("course/a.ogg" to "new")), root, "female_au", "22222222"))
        assertEquals("new", File(root, "coach/female_au/course/a.ogg").readText())
        assertFalse(File(root, "coach/female_au/course/gone.ogg").exists())
        assertEquals("22222222", VoicePacks.installed(root, "female_au"))
        assertFalse(File(root, "coach/female_au.old").exists())
    }

    @Test fun aSwapCutShortPutsTheOldPackBack() {
        val root = tmp()
        VoicePacks.install(ByteArrayInputStream(zip("course/a.ogg" to "old")), root, "male_irish", "11111111")
        assertTrue(File(root, "coach/male_irish").renameTo(File(root, "coach/male_irish.old")))
        assertFalse(VoicePacks.ready(root, "male_irish"))
        VoicePacks.recover(root, "male_irish")
        assertTrue(VoicePacks.ready(root, "male_irish"))
        assertEquals("11111111", VoicePacks.installed(root, "male_irish"))
    }
}
