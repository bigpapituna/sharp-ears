package com.bigpapituna.sharpears.engine.voice

import com.bigpapituna.sharpears.engine.SpokenCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.18: the speaking policy through its interface, with fake speakers and a fake world (no Android). */
class VoicePolicyTest {
    private var now = 0L

    private inner class FakeSpeaker(val name: String) : Speaker {
        val said = ArrayList<Utterance>()
        var ends: ((Boolean) -> Unit)? = null
        var starts: ((Long?) -> Unit)? = null
        var stops = 0
        override fun say(u: Utterance, started: (Long?) -> Unit, ended: (Boolean) -> Unit) { said += u; ends = ended; starts = started; order += "$name:${u.text}" }
        override fun stop() { stops++; ends?.invoke(false); ends = null }
        fun finish() { val e = ends; ends = null; e?.invoke(true) }
    }

    private val order = ArrayList<String>()
    private val system = FakeSpeaker("system")
    private val clip = FakeSpeaker("clip")
    private val model = FakeSpeaker("model")

    private inner class World : SpeakingPolicy.World {
        override var enabled = true
        override var plain = false
        override var natural = true
        override var kid = false
        override var speed = 1f
        override var listening = false
        override var headphones = false
        override var systemReady = true
        var warmed = 0
        override fun warmSystem() { warmed++ }
        val narrated = HashMap<String, String>()
        val recorded = HashSet<String>()
        override fun narration(key: String) = narrated[key]
        override fun recording(key: String) = if (key in recorded) "voice/$key.ogg" else null
        override var modelReady = false
        override var narratedOnly = false
        val deaf = ArrayList<String>()
        override fun lineStarts(owner: Any, lengthMs: Long?) { deaf += "start ${(owner as Utterance).text}" }
        override fun lineLength(owner: Any, lengthMs: Long) { deaf += "length ${(owner as Utterance).text} $lengthMs" }
        override fun lineEnds(owner: Any, tailMs: Long) { deaf += "end ${(owner as Utterance).text} $tailMs" }
        var speakingNow = false
        override fun changed(speaking: Boolean) { speakingNow = speaking }
    }

    private val world = World()
    private val policy = SpeakingPolicy(world, { s -> when (s) { Source.SYSTEM -> system; Source.MODEL -> model; else -> clip } }, { now })

    private fun record(vararg lines: String) = lines.forEach { world.recorded += SpokenCatalog.key(it) }

    @Test fun linesQueueOneAtATimeInOrderWhicheverSpeakerSaysThem() {
        record("Clean.")
        policy.speak("Clean.")
        policy.speak("Something nobody recorded.")
        assertEquals(listOf("clip:Clean."), order)                    // the phone's voice waits its turn (before 2.18 they overlapped)
        assertTrue(policy.speaking && world.speakingNow)
        clip.finish()
        assertEquals(listOf("clip:Clean.", "system:Something nobody recorded."), order)
        system.finish()
        assertFalse(policy.speaking); assertFalse(world.speakingNow)
    }

    /** 2.27.2 (Roy: "make sure that Liam's voice is the only one playing"): in the kitchen with the coach on, only his lines are said. */
    @Test fun aCookingLessonWithTheCoachOnSaysOnlyHisLines() {
        world.narratedOnly = true; world.modelReady = true
        world.narrated[SpokenCatalog.key("Dice the onion.")] = "coach/male_us/course/onion.ogg"
        record("Time's up on step 3.")
        policy.speak("Dice the onion."); policy.speak("Time's up on step 3."); policy.speak("About 7 minutes left on the timer.")
        clip.finish()
        assertEquals("no pup recording, no model, no phone voice", listOf("clip:Dice the onion."), order)
        assertFalse(policy.speaking); assertFalse(world.speakingNow)
        policy.speak("Something nobody recorded.", interrupt = true)
        assertTrue(order.size == 1 && !policy.speaking)
        // A kid, or anywhere else (narratedOnly false): as before.
        world.kid = true; policy.speak("Time's up on step 3.")
        assertEquals("clip:Time's up on step 3.", order.last())
        clip.finish(); world.kid = false; world.narratedOnly = false
        policy.speak("About 7 minutes left on the timer.")
        assertEquals("model:About 7 minutes left on the timer.", order.last())
    }

    /**
     * 2.32.0 walk fix: the log said "shown, not said" and nothing showed. [SpeakingPolicy.silent] tells the cook session which
     * lines to show, and a silent line never makes the voice speak, so the listener does not pause for it.
     */
    @Test fun aLineTheCoachHasNotRecordedIsSilentAndNeverHoldsTheMic() {
        world.narratedOnly = true
        world.narrated[SpokenCatalog.key("Dice the onion.")] = "coach/male_us/course/onion.ogg"
        val handoff = "Hand the spoon over. It's your date's turn."
        assertTrue(policy.silent(handoff))
        assertFalse(policy.silent("Dice the onion."))
        val changes = ArrayList<Boolean>()
        val watched = object : SpeakingPolicy.World by world { override fun changed(speaking: Boolean) { changes += speaking } }
        val p = SpeakingPolicy(watched, { clip }, { now })
        p.speak(handoff)
        assertFalse(p.speaking); assertFalse(p.holdsMic)
        assertTrue("never told it speaks", true !in changes)
        assertTrue(order.isEmpty())
        // Off the kitchen, or for a kid, nothing is silent this way (they hear the pup or the phone's voice).
        world.narratedOnly = false; assertFalse(policy.silent(handoff))
        world.narratedOnly = true; world.kid = true; assertFalse(policy.silent(handoff))
    }

    /**
     * 2.39.0 (Roy: "it's a generic robot voice that says it, not Liam"): in any lesson the coach narrates, a step's feedback is
     * his recording (its spoken form is a fixed sentence, so it has a key he can record), and a line he has not recorded is
     * shown, never said in the pup's, the model's or the phone's voice. Nothing waits on it: the voice never says it speaks.
     */
    @Test fun aLessonTheCoachNarratesSaysOnlyHisLinesAndNothingWaitsOnTheRest() {
        world.narratedOnly = true; world.modelReady = true
        val late = com.bigpapituna.sharpears.engine.feedbackLine(com.bigpapituna.sharpears.engine.Report(emptyList(), 0, 0,
            com.bigpapituna.sharpears.engine.Recap(10, 0, 0, 151, 10)), perform = true)
        assertEquals("A little late: you were behind the beat.", late.spoken)
        world.narrated[SpokenCatalog.key(late.spoken)] = "coach/male_us/course/late.ogg"
        record("Lesson complete.")
        policy.speak(late.spoken)
        assertEquals(listOf("clip:${late.spoken}"), order)
        clip.finish()
        assertFalse(policy.speaking)
        // Not recorded by him (the pup has it, the model could make it): shown, not said, and never "speaking".
        val changes = ArrayList<Boolean>()
        val watched = object : SpeakingPolicy.World by world { override fun changed(speaking: Boolean) { changes += speaking } }
        val p = SpeakingPolicy(watched, { s -> if (s == Source.NARRATION) clip else system }, { now })
        assertTrue(p.silent("Lesson complete.")); assertTrue(p.silent("Something nobody recorded."))
        p.speak("Lesson complete."); p.speak("Something nobody recorded.", interrupt = true); p.speakOverMic("Your turn.")
        assertFalse(p.speaking); assertFalse(p.holdsMic); assertFalse(p.talkingOrAboutTo)
        assertTrue("never told it speaks", true !in changes)
        assertEquals(1, order.size)
        // A kid hears the pup as before (the coach never narrates for a kid).
        world.kid = true
        assertFalse(policy.silent("Lesson complete."))
        policy.speak("Lesson complete.")
        assertEquals("clip:Lesson complete.", order.last())
    }

    /** 2.39.0: the rule's wiring: every lesson and theory lesson hands its own lines (Voice.narrateOnly), not only a dish. */
    @Test fun everyLessonAndTheoryLessonAsksWhetherTheCoachNarratesIt() {
        fun src(p: String) = java.io.File("src/main/java/com/bigpapituna/sharpears/$p").readText()
        val voice = src("audio/Voice.kt")
        assertTrue("override val narratedOnly get() = coachNarratesHere()" in voice)
        assertTrue("Extras.narration(com.bigpapituna.sharpears.engine.SpokenCatalog.key(it)) != null" in voice)
        val lesson = src("ui/LessonScreen.kt")
        assertTrue("val release = voice.narrateOnly(if (cooking) listOf(com.bigpapituna.sharpears.engine.cooking.COOK_ALONG)" in lesson)
        assertTrue("else com.bigpapituna.sharpears.engine.voice.SpokenGroups.probes(lesson))" in lesson)
        assertTrue("voice.narrateOnly(com.bigpapituna.sharpears.engine.voice.SpokenGroups.probes(l))" in src("ui/theory/TheoryScreen.kt"))
        // A scene whose line is shown, not said, still leaves time to read it before the next.
        assertTrue("!voice.silent(com.bigpapituna.sharpears.engine.theory.spokenTheory(scene.say))" in src("ui/theory/Explainer.kt"))
        val probes = SpokenGroups.probes(com.bigpapituna.sharpears.engine.subject.Courses.lessons().first())
        assertTrue(probes.size in 1..SpokenGroups.PROBES)
    }

    @Test fun anInterruptCutsOffWhatIsSaidAndWhatWaits() {
        policy.speak("One."); policy.speak("Two.")
        policy.speak("Three.", interrupt = true)
        assertEquals(1, system.stops)
        assertEquals(listOf("system:One.", "system:Three."), order)
        system.finish(); assertFalse(policy.speaking)
    }

    @Test fun whileTheMicListensOnTheSpeakerLinesWaitAndComeWhenItStops() {
        world.listening = true
        policy.speak("Play it again.")
        policy.speak("F sharp.", deferrable = false)                  // only good now: dropped
        assertTrue(order.isEmpty()); assertEquals(1, policy.held)
        assertFalse(policy.speaking)
        world.listening = false
        policy.micStopped()
        assertEquals(listOf("system:Play it again."), order)
        // Held lines go stale after 30 s.
        world.listening = true
        policy.speak("Old line."); now += 31_000
        world.listening = false; system.finish(); policy.micStopped()
        assertEquals(1, order.size)
        // Headphones: nothing comes out next to the mic, so lines are said at once.
        world.listening = true; world.headphones = true
        policy.speak("With headphones.")
        assertEquals("system:With headphones.", order.last())
    }

    @Test fun aLineOverTheMicKeepsItDeafExactlyForItsLengthAndNeverHoldsIt() {
        record("Good try, let's keep going.")
        world.listening = true
        policy.speakOverMic("Good try, let's keep going.")
        assertEquals(listOf("start Good try, let's keep going."), world.deaf)
        assertTrue(policy.speaking); assertFalse("a line over the mic never holds it", policy.holdsMic)
        clip.starts!!.invoke(2_400)
        assertEquals("length Good try, let's keep going. 2400", world.deaf.last())
        clip.finish()
        assertEquals("end Good try, let's keep going. ${SpeakingPolicy.VOICE_TAIL_MS}", world.deaf.last())
        // A clip that errors ends its window the same way; stop() ends it at once, no tail.
        policy.speakOverMic("Good try, let's keep going.")
        clip.ends!!.invoke(false)
        assertEquals("end Good try, let's keep going. ${SpeakingPolicy.VOICE_TAIL_MS}", world.deaf.last())
        policy.speakOverMic("Good try, let's keep going.")
        policy.stop()
        assertEquals("end Good try, let's keep going. 0", world.deaf.last())
        assertEquals(3, world.deaf.count { it.startsWith("start") })
        assertEquals(3, world.deaf.count { it.startsWith("end") })
        assertFalse(policy.speaking)
    }

    @Test fun aLineInThePhonesVoiceOverTheMicMustStartNowOrNever() {
        world.listening = true; world.systemReady = false
        policy.speakOverMic("Nobody recorded this.")
        assertTrue(order.isEmpty()); assertEquals(1, world.warmed)
        world.listening = false
        policy.speakOverMic("Nobody recorded this.")                 // mic off: an ordinary line, which waits for the engine
        assertEquals(listOf("system:Nobody recorded this."), order)
    }

    @Test fun theRecordingChoiceNarrationRecordingModelPhone() {
        val line = "Lesson complete."
        val key = SpokenCatalog.key(line)
        assertEquals(Source.SYSTEM to null, policy.choose(line))
        world.modelReady = true
        assertEquals(Source.MODEL, policy.choose(line).first)
        record(line)
        assertEquals(Source.RECORDING to "voice/$key.ogg", policy.choose(line))
        world.narrated[key] = "coach/male_us/course/${key}_w.ogg"
        assertEquals(Source.NARRATION to "coach/male_us/course/${key}_w.ogg", policy.choose(line))
        // The Natural voice off: the phone's voice, narration included (2.16.2).
        world.natural = false
        assertEquals(Source.SYSTEM to null, policy.choose(line))
    }

    @Test fun aKidNeverHearsTheCoachsNarrationWhateverTheDoorSays() {
        val line = "Lesson complete."
        val key = SpokenCatalog.key(line)
        record(line)
        world.narrated[key] = "coach/male_us/course/$key.ogg"
        world.kid = true
        assertEquals(Source.RECORDING, policy.choose(line).first)
        policy.speak(line)
        assertEquals("voice/$key.ogg", clip.said.single().asset)
        assertEquals(RecordingChoice.pick(natural = true, kid = true, narration = "x", recording = null, model = false), Source.SYSTEM to null)
    }

    @Test fun thePupOnlyRuleAndGuidanceOff() {
        world.listening = true
        assertFalse("no recording: shown, not said", policy.sayInPupVoice("Mia, play the red key."))
        assertTrue(order.isEmpty())
        world.modelReady = true
        assertTrue(policy.sayInPupVoice("Mia, play the red key."))
        assertEquals("model:Mia, play the red key.", order.single())
        assertEquals(1f, model.said.single().speed)
        model.finish()
        world.enabled = false
        policy.speak("Anything."); policy.speakOverMic("Anything.")
        assertEquals(1, order.size)
    }

    @Test fun linesHeldForTheMicCountAsAboutToTalk() {
        // A lesson's finish: "Clean." and "Lesson complete." are held for the moment the mic takes to stop; the coach's stars
        // line must wait for them, not slip into the gap and play over them.
        world.listening = true
        policy.speak("Clean."); policy.speak("Lesson complete.")
        assertFalse(policy.speaking)
        assertTrue(policy.talkingOrAboutTo)
        world.listening = false; policy.micStopped()
        assertTrue(policy.talkingOrAboutTo)
        system.finish(); system.finish()
        assertFalse(policy.talkingOrAboutTo)
    }

    @Test fun headphonesOrAQuietMicNeverHoldTheVoiceWhenItIsQuiet() {
        policy.speak("One.")
        assertTrue(policy.holdsMic)
        world.headphones = true
        assertFalse(policy.holdsMic)
        system.finish()
        assertNull(system.ends)
    }

    /**
     * Bug 1 (2.18): the coach's 3-star or 2-star line at a lesson's finish waited at most 8 s for the voice, and Liam's narrated
     * "Clean." and "Lesson complete... good girl" fill more than that, so it was dropped. Now a line with no bubble of its own
     * waits the voice out (bounded by ExtraTurn.MAX_MS), then plays.
     */
    @Test fun theStarsLineWaitsOutALongNarrationThenPlays() {
        val turn = ExtraTurn(startAt = 0, waitMs = 8_000, outlastsTheVoice = true)
        var t = 0L
        while (t < 12_000) { assertEquals(ExtraTurn.Next.WAIT, turn.next(t, voiceTalking = true, blocked = false)); t += 50 }
        assertEquals(ExtraTurn.Next.GO, turn.next(t, voiceTalking = false, blocked = false))
        // The 2.17 rule (the deadline counted the narration): dropped.
        val old = ExtraTurn(startAt = 0, waitMs = 8_000, outlastsTheVoice = false)
        t = 0L
        var verdict = ExtraTurn.Next.WAIT
        while (t <= 12_000 && verdict == ExtraTurn.Next.WAIT) { verdict = old.next(t, voiceTalking = t < 12_000, blocked = false); t += 50 }
        assertEquals(ExtraTurn.Next.DROP, verdict)
    }

    @Test fun anExtraLineStillDropsWhenSomethingElseHoldsItOrItGrowsStale() {
        // The chime or a line of its own: those still count toward its wait.
        val blocked = ExtraTurn(startAt = 0, waitMs = 8_000, outlastsTheVoice = true)
        assertEquals(ExtraTurn.Next.WAIT, blocked.next(4_000, voiceTalking = false, blocked = true))
        assertEquals(ExtraTurn.Next.DROP, blocked.next(8_100, voiceTalking = false, blocked = true))
        // However long the voice talks, never more than MAX_MS after it was asked for.
        val stale = ExtraTurn(startAt = 0, waitMs = 8_000, outlastsTheVoice = true)
        assertEquals(ExtraTurn.Next.DROP, stale.next(ExtraTurn.MAX_MS + 1, voiceTalking = true, blocked = false))
        // A line whose words a bubble shows keeps its short wait, voice or not (its words would be gone).
        val shown = ExtraTurn(startAt = 500, waitMs = 1_200, outlastsTheVoice = false)
        assertEquals(ExtraTurn.Next.WAIT, shown.next(100, voiceTalking = false, blocked = false))
        assertEquals(ExtraTurn.Next.WAIT, shown.next(1_000, voiceTalking = true, blocked = false))
        assertEquals(ExtraTurn.Next.DROP, shown.next(1_800, voiceTalking = true, blocked = false))
    }
}
