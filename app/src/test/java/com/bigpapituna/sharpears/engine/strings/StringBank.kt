package com.bigpapituna.sharpears.engine.strings

import com.bigpapituna.sharpears.engine.Wav
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * One plucked string in a [StringBank.render]: its note, when, how loud against the sample (dB), and [softMs], a fade-in over
 * the attack (a thumb's flesh strum on nylon, softer than FluidR3's pick).
 */
data class Pluck(val midi: Int, val startMs: Double, val gainDb: Double = 0.0, val softMs: Double = 0.0)

/**
 * The strings' synthetic fixtures: every note of an instrument as the app plays it (scripts/gen_string_samples.py decodes
 * its own Opus samples back into src/test/resources/fixtures-strings/<uke|guitar>-bank.wav, 0.8 s a note, 24 kHz), mixed
 * here into phrases the way PianoSynth renders the piano's, at the matcher's 48 kHz.
 * ponytail: FluidR3's nylon and steel guitar, dry; real-uke fixtures when Roy records some.
 */
object StringBank {
    const val RATE = 48_000
    private const val NOTE_S = 0.8
    private val banks = HashMap<Instrument, Map<Int, FloatArray>>()

    fun notes(inst: Instrument): Map<Int, FloatArray> = synchronized(banks) {
        banks.getOrPut(inst) {
            val name = if (inst == Instrument.UKULELE) "uke" else "guitar"
            val bank = Wav.read(File("src/test/resources/fixtures-strings/$name-bank.wav"))
            require(bank.sampleRate == 24_000) { "$name-bank.wav: expected 24 kHz" }
            val up = upsample2(bank.samples)
            val n = (NOTE_S * RATE).toInt()
            inst.range.withIndex().associate { (i, midi) -> midi to up.copyOfRange(i * n, (i + 1) * n) }
        }
    }

    /**
     * [plucks] mixed over [totalMs], with room noise at [noiseDb] (Gaussian, seeded). A note plucked again stops the one still
     * ringing (10 ms): it is the same string, which a new pluck takes over rather than adds to.
     */
    fun render(inst: Instrument, plucks: List<Pluck>, totalMs: Double, noiseDb: Double = -65.0, seed: Long = 1): FloatArray {
        val out = FloatArray((totalMs * RATE / 1000).toInt())
        val bank = notes(inst)
        val sorted = plucks.sortedBy { it.startMs }
        val damp = RATE / 100
        for ((k, p) in sorted.withIndex()) {
            val x = bank[p.midi] ?: error("${inst.title} has no sample for ${p.midi}")
            val g = 10.0.pow(p.gainDb / 20).toFloat()
            val at = (p.startMs * RATE / 1000).toInt()
            val until = sorted.drop(k + 1).firstOrNull { it.midi == p.midi }?.let { (it.startMs * RATE / 1000).toInt() - at } ?: x.size
            for (i in x.indices) {
                if (at + i !in out.indices || i >= until + damp) continue
                val fade = if (i < until) 1f else 1f - (i - until).toFloat() / damp
                val soft = if (p.softMs > 0) minOf(1f, i / (p.softMs.toFloat() * RATE / 1000)) else 1f
                out[at + i] += g * fade * soft * x[i]
            }
        }
        val rnd = java.util.Random(seed)
        val a = 10.0.pow(noiseDb / 20)
        for (i in out.indices) out[i] += (rnd.nextGaussian() * a).toFloat()
        return out
    }

    /** A downstroke: [midis] in string order, [spreadMs] apart (a strum takes 30 to 60 ms across four or six strings). */
    fun strum(shape: List<Int>, atMs: Double, spreadMs: Double = 12.0, gainDb: Double = 0.0, softMs: Double = 0.0): List<Pluck> =
        shape.mapIndexed { i, m -> Pluck(m, atMs + i * spreadMs, gainDb, softMs) }

    /** 24 kHz to 48: zeros between the samples, then a windowed-sinc low-pass at 11 kHz (gain 2 for the zeros). */
    private fun upsample2(x: FloatArray): FloatArray {
        val taps = 63
        val fc = 11_000.0 / RATE
        val h = DoubleArray(taps) { j ->
            val k = j - (taps - 1) / 2.0
            val sinc = if (k == 0.0) 2 * fc else sin(2 * PI * fc * k) / (PI * k)
            sinc * (0.42 - 0.5 * cos(2 * PI * j / (taps - 1)) + 0.08 * cos(4 * PI * j / (taps - 1)))
        }
        val norm = 2.0 / h.sum()
        val y = FloatArray(x.size * 2)
        for (n in y.indices) {
            var acc = 0.0
            for (j in 0 until taps) {
                val m = n - j + (taps - 1) / 2
                if (m >= 0 && m < y.size && m % 2 == 0) acc += h[j] * x[m / 2]
            }
            y[n] = (acc * norm).toFloat()
        }
        return y
    }
}
