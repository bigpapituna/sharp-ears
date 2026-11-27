package com.bigpapituna.sharpears.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SpokenCatalogTest {
    @Test fun keysIgnoreSpacingAndAreStable() {
        assertEquals(SpokenCatalog.key("Lesson complete."), SpokenCatalog.key("  Lesson   complete. "))
        assertEquals(16, SpokenCatalog.key("x").length)
        assertTrue(SpokenCatalog.key("Lesson complete.") != SpokenCatalog.key("Lesson complete!"))
    }

    /** The bundled songs' titles, which Practice today names before a song part. */
    private fun library(): List<String> = Regex("\"title\": \"([^\"]+)\",\\s*\"composer\"").findAll(File("src/main/assets/songs/index.json").readText())
        .map { it.groupValues[1] }.toList()

    /** Also writes build/voice-lines.txt, the list scripts/render_voice.py records: key, text and speed (kid lines slower). */
    @Test fun catalogIsSpeakableAndWritten() {
        val lines = SpokenCatalog.all(library())
        assertTrue("lesson steps and prompts: ${lines.size}", lines.size > 300)
        lines.forEach { assertTrue("speakable: $it", it.isNotBlank() && it.none { c -> c in "—–·#&/" }) }
        assertEquals("keys are unique", lines.size, lines.map(SpokenCatalog::key).toSet().size)
        val kid = SpokenCatalog.kidLines().toSet()
        assertTrue("every kid line is in the catalog", lines.containsAll(kid))
        File("build/voice-lines.txt").writeText(lines.joinToString("\n") {
            "${SpokenCatalog.key(it)}\t$it\t${if (it in kid) SpokenCatalog.KID_SPEED else 1.0}"
        } + "\n")
    }

    /**
     * 2.2.1 QA: a fixed line a screen speaks is in the catalog, so it is recorded and plays at once in the pup's voice. The
     * octave hint, the noisy-room offer and the kid home's treat jar were missing (made on the phone, or by the platform
     * voice where the model is not installed); a source scan catches a new plain line handed to the voice.
     */
    @Test fun everyFixedLineAScreenSpeaksIsRecorded() {
        val all = SpokenCatalog.all().toSet()
        val kid = SpokenCatalog.kidLines().toSet()
        for (l in com.bigpapituna.sharpears.engine.hints.OctaveHint.LINES) assertTrue(l, l in all)
        assertTrue(com.bigpapituna.sharpears.engine.hints.NoiseWatch.LINE_KID in kid)
        for (l in com.bigpapituna.sharpears.engine.world.TreatJar.KID_LINES) assertTrue(l, l in kid)
        val literal = Regex("""\b(?:speak|speakOverMic|say)\("((?:[^"\\$]|\\.)+)"\s*[,)]""")
        val spoken = File("src/main/java").walkTopDown().filter { it.extension == "kt" && "Demo" !in it.name }
            .flatMap { f -> literal.findAll(f.readText()).map { f.name to it.groupValues[1] } }.toList()
        assertTrue("found the plain lines: ${spoken.size}", spoken.isNotEmpty())
        for ((file, line) in spoken) assertTrue("$file says \"$line\", which is not recorded", SpokenCatalog.normalize(line) in all)
    }

    /**
     * QA 2.8.3: Pup says opened on "Listen, then copy me.", which no recording has (the catalog had "Listen first, then copy
     * me."), so a pre-reader's first words came in the phone's voice after a four second wait. The screen and the game now
     * say the one constant, which is recorded; a plain line handed to the screen's opening state is caught here too.
     */
    /**
     * 2.33.0: the plain narrator's recordings, the starter set in assets/voice and the rest in hosted/voice (on the media host,
     * fetched a lesson at a time: audio/Narration.kt), by key; never in both (HostedAudioTest).
     */
    private fun recordings(): Set<String> = listOf(File("src/main/assets/voice"), File("../hosted/voice"))
        .flatMap { it.listFiles { f -> f.extension == "ogg" }!!.toList() }.map { it.nameWithoutExtension }.toSet()

    @Test fun pupSaysOpensOnARecordedLine() {
        val all = SpokenCatalog.all().toSet()
        assertTrue(com.bigpapituna.sharpears.engine.play.PlayLines.LISTEN_FIRST in all)
        val dir = File("src/main/assets/voice")
        assertTrue("recorded", SpokenCatalog.key(com.bigpapituna.sharpears.engine.play.PlayLines.LISTEN_FIRST) in recordings())
        val screen = File("src/main/java/com/bigpapituna/sharpears/ui/play/PupSaysScreen.kt").readText()
        val opening = Regex("""var line by remember \{ mutableStateOf\((.*)\) \}""").find(screen)!!.groupValues[1]
        assertTrue(opening, "PlayLines.LISTEN_FIRST" in opening)
        // Whatever plain sentence the opening state holds is recorded (a fragment after a name is made on the phone).
        for (m in Regex("\"([A-Z][^\"$]*[.!?])\"").findAll(opening)) assertTrue(m.value, SpokenCatalog.normalize(m.groupValues[1]) in all)
    }

    /** 2.1: the kid skin, the Playground's stages and the play corner are in, and nothing with a name is recorded. */
    /**
     * 2.2.1 QA: the voice reads words, not symbols. Theory quiz lines went to the voice as "V7 to I" and "the vii chord"
     * (the scenes say "five to one"); the scale-degree game said "Bb is not in Bb major" as written; the chord game's
     * seventh level said "maj7".
     */
    @Test fun theVoiceReadsNotesAndNumeralsAsWords() {
        val symbols = Regex("[♯♭]|\\b[A-G][b#]\\b|maj7|\\b(II|III|IV|VI|VII|ii|iii|iv|vi|vii|V7|V)\\b")
        // A reading step is said scene by scene (each scene's own words); its whole written text is listed but never said.
        val written = COURSE.flatMap { it.lessons }.flatMap { it.steps }.filter { it.scenes.isNotEmpty() }.map { SpokenCatalog.normalize(it.text.replace("\n\n", " ")) }.toSet()
        for (l in SpokenCatalog.all() - written) assertTrue("read as words: \"$l\"", !symbols.containsMatchIn(l))
        // Lines made while playing: a key outside the scale-degree game's key, a wrong shape in the seventh game.
        var outside = 0
        for (seed in 1L..40L) for (midi in 55..79) {
            val g = com.bigpapituna.sharpears.engine.ear.ScaleDegreeGame(2, seed = seed)
            val line = g.input(midi).line ?: continue
            if ("is not in" !in line.text) continue
            outside++
            assertTrue(line.spoken, !symbols.containsMatchIn(line.spoken) && "#" !in line.spoken)
        }
        assertTrue(outside > 20)
        val sevens = ChordGame(GameKind.MAJOR_MINOR, 1, seed = 9)
        val wrong = listOf(60, 63, 66, 69).map { sevens.input(it, 0) }.last().line!!
        assertEquals("Those notes are not a seven or major seven chord. Try again.", wrong.spoken)
    }

    @Test fun kidLinesAreListed() {
        val kid = SpokenCatalog.kidLines()
        assertTrue(kid.containsAll(com.bigpapituna.sharpears.engine.skin.SkinLines.fixed()))
        assertTrue(kid.containsAll(com.bigpapituna.sharpears.engine.playground.PlaygroundLines.CALL_OUTS))
        assertTrue("Find a fence!" in kid && "You did it!" in kid)
        // 2.2: the pond's and the concert hall's steps, scenes and call-outs, at kid speed too.
        assertTrue(kid.containsAll(com.bigpapituna.sharpears.engine.playground.PageLines.ALL))
        assertTrue("Your turn: row, row, row your boat." in kid && "Find every D. D is the orange dog, inside the dog house." in kid)
        assertTrue(com.bigpapituna.sharpears.engine.playground.HALL.lessons.flatMap { it.steps }.flatMap { s -> s.scenes.map { it.say } }.all { it in kid })
        // 2.3: the workshop's and the fair's steps, scenes and stage lines.
        assertTrue(kid.containsAll(com.bigpapituna.sharpears.engine.playground.WorkshopLines.ALL))
        assertTrue(kid.containsAll(com.bigpapituna.sharpears.engine.playground.FairLines.ALL))
        for (level in listOf(com.bigpapituna.sharpears.engine.playground.WORKSHOP, com.bigpapituna.sharpears.engine.playground.FAIR))
            assertTrue(level.id, level.lessons.flatMap { it.steps }.all { s -> SpokenCatalog.normalize(s.text) in kid && s.scenes.all { SpokenCatalog.normalize(it.say) in kid } })
        assertTrue("Finger three!" in kid && "Pop the red balloon!" in kid && "Next stop, the fair!" in kid)
        assertTrue("no names", kid.none { "Mia" in it || "{name}" in it })
    }

    /**
     * Audit: the chord games and the scale-degree game said lines no recording had (every prompt of Hear it, Major or
     * minor, Intervals and Play it back, the 96 Major or minor verdicts, the wrong keys), and Practice today named its
     * song in a line nobody recorded, so the phone's own voice said them mid-game. Every line these games say is
     * recorded, except the ones that name notes on purpose: Build it's wrong keys and an interval's two notes.
     */
    @Test fun theGamesAndPracticeTodaySayRecordedLines() {
        val all = SpokenCatalog.all(library()).toSet()
        val said = mutableSetOf<String>()
        fun say(line: GameLine?) { line?.let { said += SpokenCatalog.normalize(it.spoken) } }
        // The screens say a wrong key's line and a round's end; a key found on the way is only shown.
        fun say(a: ChordGame.Answer) { if (a.outcome == ChordGame.Outcome.WRONG || a.outcome == ChordGame.Outcome.DONE) say(a.line) }
        for (seed in 1L..30L) {
            for (kind in listOf(GameKind.BUILD, GameKind.HEAR, GameKind.MAJOR_MINOR)) for (level in kind.levels.indices) {
                val g = ChordGame(kind, level, seed = seed)
                while (!g.finished) {
                    say(g.prompt())
                    for (m in 48..72) g.input(m, m * 100L).let { a -> if (!(kind == GameKind.BUILD && a.outcome == ChordGame.Outcome.WRONG)) say(a) }
                    if (kind == GameKind.MAJOR_MINOR) for (t in g.answerTypes) Chord(g.target.root, t).voicing(0, 60).forEach { say(g.input(it, 10_000)) }
                    g.skip()
                }
            }
            for (level in 0..2) {
                val i = IntervalGame(level, seed = seed)
                while (!i.finished) { say(i.prompt()); for (m in 48..84) i.input(m).let { a -> if (a.outcome != ChordGame.Outcome.DONE) say(a) }; i.skip() }
                val p = PlaybackGame(level, seed = seed)
                while (!p.finished) { say(p.prompt()); repeat(3) { say(p.input(p.melody.first() + 1)) }; p.melody.forEach { say(p.input(it)) }; p.skip() }
                val d = com.bigpapituna.sharpears.engine.ear.ScaleDegreeGame(level, seed = seed)
                while (!d.finished) { say(d.prompt()); for (m in 55..79) say(d.input(m)); d.skip() }
            }
        }
        for (title in library()) said += SessionPart.Song("id", title, 3.0, 3.0).next
        val missing = said - all
        assertTrue("${missing.size} unrecorded, e.g. ${missing.take(8)}", missing.isEmpty())
        assertTrue(said.size > 300)
    }

    /**
     * Audit: nothing checked that a catalog line has its recording. Every line has assets/voice/<key>.ogg, recorded by
     * the voice the folder names, and no file is left from a line that is gone (scripts/render_voice.py --check).
     */
    /**
     * 2.39.0: the feedback's fixed sentences (SpokenCatalog.feedback) are new and the coach records them first
     * (build-notes/feedback_lines.json); the pup's takes come with the next scripts/render_voice.py run. Until then a grown-up
     * without the coach hears them from the on-phone model, as every feedback line was said before 2.39.0. Only those wait.
     */
    private fun pupPending(): Set<String> = SpokenCatalog.feedback().map(SpokenCatalog::key).toSet() - recordings()

    @Test fun everyLineIsRecordedAndNoRecordingIsLeftOver() {
        val dir = File("src/main/assets/voice")
        val files = recordings()
        // 2.20: the lessons recorded so far (piano's; Courses.recorded() says why and when that ends).
        val keys = SpokenCatalog.all(library(), com.bigpapituna.sharpears.engine.subject.Courses.recorded()).map(SpokenCatalog::key).toSet()
        assertEquals("3", File(dir, "speaker.txt").readText().trim())
        assertTrue("unrecorded: ${(keys - files - pupPending()).take(10)}", (keys - files - pupPending()).isEmpty())
        assertTrue("left over: ${(files - keys).take(10)}", (files - keys).isEmpty())
    }

    /**
     * 2.18, bug 2: the voice switched mid-lesson from the natural voice to the phone's own on a line nobody recorded. The phone's
     * voice stays the fallback, but a gap is caught here at build time: every catalogued grown-up line and every kid line has
     * its natural recording, and the speaking policy picks it over the model and the phone (engine/voice RecordingChoice).
     * The Plain look calms some words (PlainLook.calm), which makes lines the catalog does not have: those are pinned here
     * (CLAUDE.md "2.18 Stage sound and voice" lists them), so a new one fails.
     */
    @Test fun everyGrownUpAndKidLineHasItsNaturalRecording() {
        val files = recordings()
        val all = SpokenCatalog.all(library(), com.bigpapituna.sharpears.engine.subject.Courses.recorded())      // 2.20: Courses.recorded()
        val kid = SpokenCatalog.kidLines().map(SpokenCatalog::normalize).toSet()
        val grown = all.filter { it !in kid }
        assertTrue("both halves: ${grown.size} grown-up, ${kid.size} kid", grown.size > 2_000 && kid.size > 1_000)
        val grownMissing = grown.filter { SpokenCatalog.key(it) !in files && SpokenCatalog.key(it) !in pupPending() }
        val kidMissing = kid.filter { SpokenCatalog.key(it) !in files }
        assertTrue("grown-up lines with no recording, said in the phone's voice: ${grownMissing.take(10)}", grownMissing.isEmpty())
        assertTrue("kid lines with no recording, said in the phone's voice: ${kidMissing.take(10)}", kidMissing.isEmpty())
        // A recorded line plays its recording, never the phone's voice, whatever else is there.
        val pick = com.bigpapituna.sharpears.engine.voice.RecordingChoice.pick(natural = true, kid = false, narration = null, recording = "voice/x.ogg", model = false)
        assertEquals(com.bigpapituna.sharpears.engine.voice.Source.RECORDING, pick.first)
        // The Plain look's own words.
        val catalog = all.toSet()
        fun calmGaps(lines: Collection<String>) = lines.map { SpokenCatalog.normalize(com.bigpapituna.sharpears.engine.family.PlainLook.calm(it, spoken = true)) }
            .filter { it !in catalog }.toSet()
        assertEquals("the Plain look's grown-up words nobody recorded", setOf("You stuck with it.", "Step passed.", "Well played.", "Nicely done."), calmGaps(grown))
        val kidGaps = calmGaps(kid)
        assertTrue("kid lines the Plain look rewords into unrecorded words: ${kidGaps.size} (a big kid with the Plain look and the voice on)", kidGaps.size <= KID_PLAIN_GAPS)
    }

    /** 2.18: kid lines whose Plain look wording nobody recorded (calmed exclamations, the pup's own words cut). Never more. */
    private val KID_PLAIN_GAPS = 654
}
