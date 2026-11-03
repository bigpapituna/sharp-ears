package com.bigpapituna.sharpears

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.22.1, the strings QA round (QA-2.21-strings, REVIEW-2.21-code): the fixes that live in Android code the JVM cannot run
 * (the Stage's SoundPools, the player's overlays), held by reading the source as StageWiringTest does.
 */
class StringsFixWiringTest {
    private val main = File("src/main/java/com/bigpapituna/sharpears")
    private fun read(p: String) = File(main, p).readText().replace("\r\n", "\n")
    private fun body(code: String, start: String): String = code.substring(code.indexOf(start)).let { it.substring(0, it.indexOf("\n    }\n")) }

    /** R-03: a ukulele set's sample ids never outlive the pool they were loaded into (piano notes in its range went silent). */
    @Test fun theStringsSetIsClearedWithItsPool() {
        val stage = read("audio/Stage.kt")
        val instrument = body(stage, "fun instrument(")
        assertTrue("instrument(null) goes back to the piano before the pools check",
            instrument.indexOf("if (inst == null) { core.strings(emptyMap()); return }") in 0 until instrument.indexOf("pools ?: return"))
        assertTrue("release() clears the strings' set", "core.strings(emptyMap())" in body(stage, "fun release()"))
    }
}
