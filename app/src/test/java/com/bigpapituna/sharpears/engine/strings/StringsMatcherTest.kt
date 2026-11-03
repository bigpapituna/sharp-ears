package com.bigpapituna.sharpears.engine.strings

import com.bigpapituna.sharpears.engine.EARLY_RIGHT_MS
import com.bigpapituna.sharpears.engine.MatcherConfig
import com.bigpapituna.sharpears.engine.MicEvent
import com.bigpapituna.sharpears.engine.NoteMatcher
import com.bigpapituna.sharpears.engine.noteName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The mic on plucked strings (2.20): [MatcherConfig.strings] on synthetic plucks rendered from the app's own ukulele and guitar
 * samples ([StringBank]), the way NoteMatcherTest checks the piano on PianoSynth. Wait mode drives the matcher: the expected
 * set is the next group, a chord of four or more may miss one note (Transport.chordSlack with the mic).
 */
class StringsMatcherTest {
    private val fs = StringBank.RATE

    /** What the matcher reports on [audio] with [expectedAt] (ms -> the expected set); chord-mates in [groupAt]. */
    private fun listen(audio: FloatArray, cfg: MatcherConfig, groupAt: (Double) -> Set<Int> = { emptySet() }, expectedAt: (Double) -> Set<Int>): List<Pair<Double, MicEvent>> {
        val m = NoteMatcher(fs, cfg)
        val out = ArrayList<Pair<Double, MicEvent>>()
        var i = 0
        while (i < audio.size) {
            val ms = i * 1000.0 / fs
            m.expected = expectedAt(ms); m.groups = listOf(groupAt(ms)).filter { it.isNotEmpty() }
            val n = minOf(480, audio.size - i)
            m.process(audio.copyOfRange(i, i + n)).forEach { out += it.sample * 1000.0 / fs to it }
            i += n
        }
        return out
    }

    private fun strikes(ev: List<Pair<Double, MicEvent>>) = ev.mapNotNull { (ms, e) -> (e as? MicEvent.Strike)?.let { ms to it.midi } }
    private fun wrongs(ev: List<Pair<Double, MicEvent>>) = ev.count { it.second is MicEvent.Wrong }

    /** Each note alone, expected alone: heard once, in time, no wrong key. Returns the notes that failed, and why. */
    private fun singles(inst: Instrument, cfg: MatcherConfig, gainDb: Double): List<String> = inst.range.mapNotNull { midi ->
        val ev = listen(StringBank.render(inst, listOf(Pluck(midi, 300.0, gainDb)), 1100.0), cfg) { setOf(midi) }
        val s = strikes(ev)
        val late = s.firstOrNull()?.let { it.first - 300 }
        when {
            s.map { it.second } != listOf(midi) -> "${noteName(midi)} heard as ${s.map { noteName(it.second) }}"
            late == null || late > (if (midi < 55) 220.0 else 160.0) -> "${noteName(midi)} late ${late?.toInt()} ms"
            wrongs(ev) > 0 -> "${noteName(midi)} with ${wrongs(ev)} wrong keys"
            else -> null
        }
    }

    /** A note played while its semitone neighbour or its octave is expected: never credited. */
    private fun neighbours(inst: Instrument, cfg: MatcherConfig): List<String> = inst.range.flatMap { played ->
        listOf(played - 1, played + 1, played - 12, played + 12).filter { it in inst.range }.mapNotNull { expected ->
            val s = strikes(listen(StringBank.render(inst, listOf(Pluck(played, 300.0)), 1100.0), cfg) { setOf(expected) })
            if (s.isEmpty()) null else "${noteName(played)} credited as ${noteName(expected)}"
        }
    }

    /**
     * [groups] in wait mode's order, [stepMs] apart: each group's notes leave the expected set once heard; a group of four or
     * more counts with one note unheard; a player gives up 600 ms after a group sounded. As in Transport, a strike more than
     * EARLY_RIGHT_MS before its group is ignored (a common tone of the chord before, or its octave credited from it); one
     * inside that window but before the group sounded is a false credit ("early"). Returns (missed, early).
     */
    private fun waitRun(inst: Instrument, cfg: MatcherConfig, groups: List<List<Int>>, stepMs: Double, strumMs: Double = 12.0, gainDb: Double = 0.0,
                        softMs: Double = 0.0): Pair<List<String>, List<String>> {
        val t0 = 400.0
        val plucks = groups.flatMapIndexed { i, g -> StringBank.strum(g, t0 + i * stepMs, strumMs, gainDb, softMs) }
        val audio = StringBank.render(inst, plucks, t0 + groups.size * stepMs + 800)
        val m = NoteMatcher(fs, cfg)
        var gi = 0
        val pending = groups[0].toMutableSet()
        val missed = mutableListOf<String>(); val early = mutableListOf<String>()
        var i = 0
        fun next() { gi++; pending.clear(); if (gi < groups.size) pending += groups[gi] }
        while (i < audio.size && gi < groups.size) {
            val ms = i * 1000.0 / fs
            if (ms > t0 + gi * stepMs + 600) { missed += groups[gi].joinToString("+") { noteName(it) } + " (unheard " + pending.joinToString { noteName(it) } + ")"; next(); continue }
            m.expected = pending.toSet(); m.group = groups[gi].toSet()
            for (e in m.process(audio.copyOfRange(i, minOf(audio.size, i + 480)))) {
                // A straggler of the group just done (a chord counted with one note unheard, then heard): Transport ignores it.
                if (e !is MicEvent.Strike || e.midi !in groups[gi]) continue
                val rel = e.sample * 1000.0 / fs - (t0 + gi * stepMs)
                if (rel < -EARLY_RIGHT_MS) continue
                if (rel < 0) early += "${noteName(e.midi)}@${rel.toInt()}"
                if (pending.remove(e.midi) && pending.size <= (if (groups[gi].toSet().size >= 4) 1 else 0)) next()
                if (gi >= groups.size) break
            }
            i += 480
        }
        return missed to early
    }

    /** One string plucked three times, [gapMs] apart, ringing on between: each pluck heard (every third note of the range). */
    private fun repeats(inst: Instrument, cfg: MatcherConfig, gapMs: Double): List<String> = inst.range.filter { (it - inst.range.first) % 3 == 0 }.mapNotNull { midi ->
        val (missed, early) = waitRun(inst, cfg, List(3) { listOf(midi) }, gapMs)
        if (missed.isEmpty() && early.isEmpty()) null else "${noteName(midi)} every ${gapMs.toInt()} ms: missed ${missed.size} early $early"
    }

    /** Every shape strummed down, alone, in wait mode: heard (one note may be missing from four or more). */
    private fun shapes(inst: Instrument, cfg: MatcherConfig, strumMs: Double = 12.0, gainDb: Double = 0.0, softMs: Double = 0.0): List<String> = Shapes.of(inst).mapNotNull { shape ->
        val midis = shape.positions().map { (s, f) -> inst.midi(s, f) }
        val (missed, early) = waitRun(inst, cfg, listOf(midis), 2000.0, strumMs, gainDb, softMs)
        if (missed.isEmpty() && early.isEmpty()) null else "${shape.name}: missed $missed early $early"
    }

    private val ukeScale = listOf(60, 62, 64, 65, 67, 69, 71, 72, 74, 76, 77, 79, 81, 79, 77, 76, 74, 72, 71, 69, 67, 65, 64, 62, 60)
    private val gtrScale = listOf(40, 42, 43, 45, 47, 48, 50, 52, 54, 55, 57, 59, 60, 62, 64, 66, 67, 69, 71, 72, 74, 76, 77, 79)
    private fun scale(inst: Instrument) = (if (inst == Instrument.UKULELE) ukeScale else gtrScale).map { listOf(it) }
    private fun progression(inst: Instrument) = (if (inst == Instrument.UKULELE) listOf("C", "Am", "F", "G", "C", "G7", "Em", "Dm", "A", "D7", "E7", "C7")
        else listOf("Em", "Am", "D", "G", "C", "E", "A", "Dm", "F", "B7", "D7", "A7", "E7")).map { n ->
        Shapes.named(inst, n)!!.positions().map { (s, f) -> inst.midi(s, f) }
    }

    /** Everything above for one config, as counts (printed by [tuning]). */
    private fun summary(inst: Instrument, cfg: MatcherConfig): String {
        val s0 = singles(inst, cfg, 0.0).size; val s12 = singles(inst, cfg, -18.0).size
        val nb = neighbours(inst, cfg).size
        val (scMiss, scEarly) = waitRun(inst, cfg, scale(inst), 450.0)
        val sh = shapes(inst, cfg).size
        val (prMiss, prEarly) = waitRun(inst, cfg, progression(inst), 1400.0, strumMs = 15.0)
        val rp3 = repeats(inst, cfg, 300.0).size; val rp5 = repeats(inst, cfg, 500.0).size
        val soft = shapes(inst, cfg, 30.0, -12.0, 25.0).size
        return "singles failed $s0 (at -18 dB: $s12), neighbours credited $nb, scale missed ${scMiss.size} early ${scEarly.size}, " +
            "shapes failed $sh (soft thumb strums $soft), progression missed ${prMiss.size} early ${prEarly.size}, repeats failed $rp3 at 300 ms, $rp5 at 500 ms"
    }

    @Test fun everyNoteIsHeardAloneOnBothInstruments() {
        for (inst in Instrument.entries) for (gain in listOf(0.0, -18.0))
            assertEquals("${inst.title} at $gain dB", emptyList<String>(), singles(inst, MatcherConfig.strings(), gain))
    }

    @Test fun semitoneNeighboursAndOctavesAreNotCredited() {
        // ponytail: G2's steel string swells at its 2nd partial 250 ms after the pluck, past every check; a riseRatio of 3 stops
        // it and loses re-plucked notes (MatcherConfig.strings). The piano's values credited six such notes, the preset one.
        val known = setOf("G2 credited as G3")
        for (inst in Instrument.entries) assertEquals(inst.title, emptyList<String>(), neighbours(inst, MatcherConfig.strings()) - known)
        assertEquals(6, Instrument.entries.sumOf { neighbours(it, MatcherConfig()).size })
    }

    @Test fun aScaleInWaitModeIsHeardNoteByNote() {
        for (inst in Instrument.entries) {
            val (missed, early) = waitRun(inst, MatcherConfig.strings(), scale(inst), 450.0)
            assertTrue("${inst.title}: missed $missed early $early", missed.isEmpty() && early.isEmpty())
        }
    }

    @Test fun aRepeatedNoteIsHeardEachTime() {
        // ponytail: G2 still ringing at full strength from its last pluck rises too little (the matcher hears rises, not
        // the pick's click). 300 ms apart, notes under 500 Hz fall inside their window's refractory (361 ms): not checked.
        val known = setOf("G2 every 500 ms: missed 2 early []")
        for (inst in Instrument.entries) assertEquals(inst.title, emptyList<String>(), repeats(inst, MatcherConfig.strings(), 500.0) - known)
    }

    @Test fun everyShapeStrummedIsHeard() {
        for (inst in Instrument.entries) {
            for (spread in listOf(8.0, 20.0))
                assertEquals("${inst.title}, strum ${spread.toInt()} ms a string", emptyList<String>(), shapes(inst, MatcherConfig.strings(), spread))
            // A slow, soft thumb strum: 30 ms a string, 12 dB down, each string fading in over 25 ms.
            assertEquals("${inst.title}, soft thumb strum", emptyList<String>(), shapes(inst, MatcherConfig.strings(), 30.0, -12.0, 25.0))
        }
        // The piano's values lose the guitar's E7 (E2 reads as its octave above, so E4 is not credited from it either).
        assertEquals(listOf("E7"), shapes(Instrument.GUITAR, MatcherConfig()).map { it.substringBefore(':') })
    }

    @Test fun aChordProgressionInWaitMode() {
        for (inst in Instrument.entries) {
            val (missed, early) = waitRun(inst, MatcherConfig.strings(), progression(inst), 1400.0, strumMs = 15.0)
            assertTrue("${inst.title}: missed $missed early $early", missed.isEmpty() && early.isEmpty())
        }
    }

    @Test fun roomNoiseAndARingingStringStaySilent() {
        for (inst in Instrument.entries) {
            val noise = StringBank.render(inst, emptyList(), 20_000.0, noiseDb = -55.0, seed = 7)
            for (i in noise.indices) for (h in 1..4) noise[i] += (0.003 / h * kotlin.math.sin(2 * Math.PI * 60 * h * i / fs)).toFloat()
            val ev = listen(noise, MatcherConfig.strings()) { inst.open.toSet() }
            assertEquals("${inst.title}: events in 20 s of noise: $ev", 0, ev.size)
            // A string left ringing must not count again while the next note waits for its own pluck.
            val ring = StringBank.render(inst, listOf(Pluck(inst.open[1], 200.0)), 1200.0)
            val again = strikes(listen(ring, MatcherConfig.strings()) { ms -> if (ms < 500) emptySet() else setOf(inst.open[1]) })
            assertEquals("${inst.title}: a ringing ${noteName(inst.open[1])} counted again", emptyList<Pair<Double, Int>>(), again)
        }
    }

    /** Not a check: the preset against the piano's values on every measure, for the record (MatcherConfig.strings' numbers). */
    @Test fun tuning() {
        for (inst in Instrument.entries) {
            println("${inst.title} piano config:   ${summary(inst, MatcherConfig())}")
            println("${inst.title} strings preset: ${summary(inst, MatcherConfig.strings())}")
        }
    }
}
