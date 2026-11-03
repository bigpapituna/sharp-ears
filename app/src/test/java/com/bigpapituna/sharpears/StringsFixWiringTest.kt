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

    /** S-06: a strings lesson's playing step waits for its instrument's samples (it played its first notes as the piano). */
    @Test fun aStringsStepStartsOnceItsSamplesAreIn() {
        val lesson = read("ui/LessonScreen.kt")
        assertTrue("the lesson asks for its set", "val soundReady = deps.ready && stringsReady" in lesson &&
            "stringsSoundReady(lesson.id, deps.sampler)" in lesson)
        assertTrue("the step's player gets it", "voice, deps.prefs, soundReady," in lesson && "voice, deps.prefs, deps.ready," !in lesson)
        val strings = read("ui/strings/StringsLesson.kt")
        assertTrue("a piano lesson never waits", "Instrument.ofLesson(lessonId) ?: return true" in strings)
        assertTrue("nor a set that never answers", "waited || sampler.instrumentReady(inst)" in strings)
        // A sample that fails to load (Android 9) settles the set too, so the step is not held for the ceiling.
        val stage = read("audio/Stage.kt")
        assertTrue(stage.indexOf("if (stringLoaded(p, id, status == 0))") in 0 until stage.indexOf("if (status != 0) return@setOnLoadCompleteListener"))
    }

    /** S-07: the wait cue sits on its own pill: a falling strum's bar and its name printed through it. */
    @Test fun theWaitCueHasABackdrop() {
        val player = read("ui/PlayerScreen.kt")
        val cue = player.substring(player.indexOf("FirstRun.EARLY_HINT else com.bigpapituna.sharpears.engine.nav.FirstRun.WAIT_CUE")).substringBefore("noiseOffer?.let")
        assertTrue(cue, ".background(" in cue)
    }
}
