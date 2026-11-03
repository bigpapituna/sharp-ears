package com.bigpapituna.sharpears.afterdark

// 2.22.1: review 2.21 R-07 (REVIEW-2.21-code.md), both failed before VoicePacks.extract read the zip to its end and skipped a bundled marker.

import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class VoicePacksReviewTest {
    private fun zip(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { b ->
        ZipOutputStream(b).use { z -> for ((name, text) in entries) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() } }
    }.toByteArray()

    private fun tmp(): File = Files.createTempDirectory("packs-review").toFile().also { it.deleteOnExit() }

    /** The offset of the [n]th local file header (PK\3\4), counting from 0. */
    private fun localHeader(bytes: ByteArray, n: Int): Int {
        var seen = -1
        for (i in 0 until bytes.size - 3) if (bytes[i] == 0x50.toByte() && bytes[i + 1] == 0x4b.toByte() && bytes[i + 2] == 3.toByte() && bytes[i + 3] == 4.toByte()) {
            if (++seen == n) return i
        }
        error("no local header $n")
    }

    /**
     * A pack cut off exactly where its second entry starts (a short or stale upload; a proxy that closes at a boundary):
     * ZipInputStream.getNextEntry returns null at EOF there, extract() counts one course file, writes .ok, and the voice is
     * "ready" with lines.json and the rest missing. The picker then never offers the download again (it only does when !ready).
     */
    @Test fun aPackCutAtAnEntryBoundaryIsNotReady() {
        val root = tmp()
        val full = zip("course/a.ogg" to "a", "lines.json" to "[]", "start_01.ogg" to "s")
        val cut = full.copyOf(localHeader(full, 1))
        runCatching { VoicePacks.extract(ByteArrayInputStream(cut), File(root, "coach/female_us")) }
        assertFalse("a third of the pack was marked complete", VoicePacks.ready(root, "female_us"))
    }

    /** A zip that carries its own ".ok" (zipped from a phone's folder) is marked ready even when the unzip then fails. */
    @Test fun aMarkerInsideTheZipDoesNotMakeAFailedPackReady() {
        val root = tmp()
        val bad = zip(".ok" to "", "course/a.ogg" to "a", "../outside.ogg" to "x")
        runCatching { VoicePacks.extract(ByteArrayInputStream(bad), File(root, "coach/female_au")) }
        assertFalse("the zip's own .ok survived a failed extract", VoicePacks.ready(root, "female_au"))
    }
}
