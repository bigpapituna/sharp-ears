package com.bigpapituna.sharpears.engine

import kotlin.math.abs

/**
 * Mistakes during one run of the transport: each wrong key is charged to the expected note nearest in pitch
 * (the one the player was reaching for), and a group that needed more than one try counts as a retry.
 */
class RunLog {
    /** Expected note (midi) -> how many wrong keys were played instead of it. */
    val missed = mutableMapOf<Int, Int>()
    var wrongKeys = 0; private set
    var retries = 0; private set
    /** Groups finished in wait mode. */
    var groups = 0; private set
    private var wrongThisGroup = false

    fun wrong(played: Int, expected: Collection<Int>) {
        wrongKeys++
        expected.minByOrNull { abs(it - played) }?.let { missed[it] = (missed[it] ?: 0) + 1 }
        if (!wrongThisGroup) { wrongThisGroup = true; retries++ }
    }

    fun groupDone() { wrongThisGroup = false; groups++ }

    fun reset() { missed.clear(); wrongKeys = 0; retries = 0; groups = 0; wrongThisGroup = false }

    fun report(recap: Recap?) = Report(missed.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { it.key to it.value },
        retries, wrongKeys, recap, groups)
}

/** What a run looked like: notes missed most first (midi to count), retries, and the Perform recap if any. */
data class Report(val missed: List<Pair<Int, Int>>, val retries: Int, val wrongKeys: Int, val recap: Recap?, val groups: Int = 0,
                  /** A step's own score in percent (pedal changes, loudness), when it has one. */
                  val extraScore: Int? = null,
                  /** Real ms from the run's first group to its end (holds included). */
                  val realMs: Double = 0.0,
                  /** A Playground stage's rounds let go after three tries, and how many rounds it had (0 outside the stages). */
                  val letGoRounds: Int = 0, val rounds: Int = 0) {
    val clean get() = wrongKeys == 0 && (recap == null || recap.miss == 0)
    /** Nothing in it was played: no group passed (Wait) and no note graded (Perform), as when Play is pressed at the end. */
    val empty get() = groups == 0 && (recap?.total ?: 0) == 0
}

/** A line to show and the same line as the voice should say it. */
data class Feedback(val text: String, val spoken: String)

private val SPOKEN_PC = listOf("C", "C sharp", "D", "E flat", "E", "F", "F sharp", "G", "A flat", "A", "B flat", "B")
private val SPOKEN_FLATS = listOf("C", "D flat", "D", "E flat", "E", "F", "G flat", "G", "A flat", "A", "B flat", "B")
private val WORDS = listOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")

/**
 * A note as words: "F sharp", "B flat"; a C carries its octave, as on the falling notes: "C four". With [flats]
 * (a flat key) every black key is a flat: "D flat", "G flat".
 */
fun spokenNote(midi: Int, flats: Boolean = false): String =
    (if (flats) SPOKEN_FLATS else SPOKEN_PC)[midi % 12] + if (midi % 12 == 0) " " + WORDS[(midi / 12 - 1).coerceIn(0, 10)] else ""

/**
 * A note as the feedback line says it (2.19.0, QA B-04: "You missed C three three times" ran the octave into the count): a
 * black or white key by its name alone ("F sharp"), and a C by where it sits: "middle C", "the C below middle C", "the C
 * above middle C", else plain "C". The screen keeps [writtenNote] ("C3").
 */
fun spokenFeedbackNote(midi: Int, flats: Boolean = false): String = when (midi) {
    60 -> "middle C"
    48 -> "the C below middle C"
    72 -> "the C above middle C"
    else -> (if (flats) SPOKEN_FLATS else SPOKEN_PC)[midi % 12]
}

/** A key's name for TalkBack, as the keys and notes write it with the sharp as a word: "D sharp 4", "C4" ("D#4" was read "D number 4"). */
fun spokenKey(midi: Int): String = noteName(midi).replace("#", " sharp ")

/** A pitch class as words, no octave: "E flat". */
fun spokenPitch(pc: Int): String = SPOKEN_PC[((pc % 12) + 12) % 12]

fun times(n: Int) = when (n) { 1 -> "once"; 2 -> "twice"; in 3..10 -> "${WORDS[n]} times"; else -> "$n times" }

/** "1 day", "3 days": a count and its noun, singular for one. */
fun plural(n: Int, one: String, many: String = one + "s") = "$n " + if (kotlin.math.abs(n) == 1) one else many

/**
 * A note as it is written on screen (2.14, Dana: "You missed C three five times" read like a typo): the name as the keys and
 * the falling notes write it, a C with its octave ("C3") and a black key with its sharp or flat ("F#", "Bb"). The voice keeps
 * [spokenNote] ("C three", "F sharp"), which sounds right aloud; [Feedback.text] gets this one.
 */
fun writtenNote(midi: Int, flats: Boolean = false): String =
    (if (flats) SPOKEN_FLATS else SPOKEN_PC)[midi % 12] + if (midi % 12 == 0) (midi / 12 - 1).toString() else ""

/**
 * The one feedback line after a Play or Perform run. [perform]: the step was scored against [pass] (percent).
 * [next]: another step follows, so a clean run says so. Order of concerns: failing the pass mark, a note
 * missed again and again, timing, then a few one-off slips. The text shows notes as they are written ([writtenNote]) and
 * the exact numbers (percent, ms, counts).
 *
 * 2.39.0 (Roy: "you hit the key too slowly within 151 ms" came in a robot voice, not Liam's): the spoken form carries no live
 * number, so it is always one of [FeedbackWords.spokenLines] (SpokenCatalog lists them) and the coach can record it. Timing
 * is "ahead of the beat" or "behind the beat"; a fail is "Not quite there yet." with the reason and "Play it again."; a note
 * missed again and again is "You keep missing middle C."; a pass with a percent is "Passed." Notes are named by
 * [spokenFeedbackNote] (17 names in all).
 */
fun feedbackLine(r: Report, perform: Boolean, pass: Int = 80, next: Boolean = true, flats: Boolean = false): Feedback =
    verdict(r, perform, pass, next).let { v -> Feedback(FeedbackWords.text(v, flats), FeedbackWords.spoken(v, flats)) }

/** What a run's line says, decided once; [FeedbackWords] writes it for the screen and for the voice. */
internal sealed class Verdict {
    data class Clean(val onward: Boolean) : Verdict()
    /** A note missed [count] times (two or more): "Try that bar slowly." */
    data class Missed(val note: Int, val count: Int) : Verdict()
    /** A Perform run on average early (negative [biasMs]) or late. */
    data class Timing(val biasMs: Int) : Verdict()
    data class Passed(val accuracy: Int, val onward: Boolean) : Verdict()
    data class Slip(val note: Int, val onward: Boolean) : Verdict()
    data class Retries(val retries: Int, val onward: Boolean) : Verdict()
    /** Below the pass mark, for [why]: a [Missed], a [Timing], [NothingHeard] or [Late]. */
    data class Failed(val accuracy: Int, val pass: Int, val why: Verdict) : Verdict()
    object NothingHeard : Verdict()
    data class Late(val miss: Int) : Verdict()
}

internal fun verdict(r: Report, perform: Boolean, pass: Int, next: Boolean): Verdict {
    val (worst, count) = r.missed.firstOrNull() ?: (0 to 0)
    val missed = if (count >= 2) Verdict.Missed(worst, count) else null
    val recap = r.recap
    if (perform && recap != null) {
        val bias = recap.biasMs
        val timing = if (recap.good + recap.ok == 0 || (bias > -40 && bias < 40)) null else Verdict.Timing(bias)
        if (recap.accuracy < pass) return Verdict.Failed(recap.accuracy, pass,
            missed ?: timing ?: if (recap.good + recap.ok == 0) Verdict.NothingHeard else Verdict.Late(recap.miss))
        if (missed != null) return missed
        if (timing != null) return timing
        return if (r.clean) Verdict.Clean(next) else Verdict.Passed(recap.accuracy, next)
    }
    return when {
        r.wrongKeys == 0 -> Verdict.Clean(next)
        missed != null -> missed
        r.retries == 1 && r.missed.isNotEmpty() -> Verdict.Slip(worst, next)
        else -> Verdict.Retries(r.retries, next)
    }
}

/**
 * 2.39.0: the words of a [Verdict], for the screen ([text], the numbers as they are) and for the voice ([spoken], a fixed
 * sentence), and every sentence the voice can say ([spokenLines]), which SpokenCatalog.feedback lists for the coach to record.
 */
object FeedbackWords {
    const val ONWARD = " On to the next step."
    const val NOT_YET = "Not quite there yet."
    const val AGAIN = "Play it again."
    const val RUSHED = "A little rushed: you were ahead of the beat."
    const val DRAGGED = "A little late: you were behind the beat."
    const val NOTHING_HEARD = "No notes were heard in time."

    private fun onward(on: Boolean) = if (on) ONWARD else ""

    internal fun text(v: Verdict, flats: Boolean): String = when (v) {
        is Verdict.Clean -> "Clean.${onward(v.onward)}"
        is Verdict.Missed -> "${missedText(v, flats)} Try that bar slowly."
        is Verdict.Timing -> timingText(v)
        is Verdict.Passed -> "${v.accuracy} percent. Passed.${onward(v.onward)}"
        is Verdict.Slip -> "Nearly clean: one slip, on ${writtenNote(v.note, flats)}.${onward(v.onward)}"
        is Verdict.Retries -> "Nearly clean: ${plural(v.retries, "note")} needed a second try.${onward(v.onward)}"
        is Verdict.Failed -> "${v.accuracy} percent, and you need ${v.pass}. ${whyText(v.why, flats)} $AGAIN"
        Verdict.NothingHeard -> NOTHING_HEARD
        is Verdict.Late -> "${plural(v.miss, "note")} came late or not at all."
    }

    internal fun spoken(v: Verdict, flats: Boolean): String = when (v) {
        is Verdict.Clean -> "Clean.${onward(v.onward)}"
        is Verdict.Missed -> "${keepMissing(v.note, flats)} Try that bar slowly."
        is Verdict.Timing -> if (v.biasMs < 0) RUSHED else DRAGGED
        is Verdict.Passed -> "Passed.${onward(v.onward)}"
        is Verdict.Slip -> "Nearly clean: one slip, on ${spokenFeedbackNote(v.note, flats)}.${onward(v.onward)}"
        is Verdict.Retries -> "Nearly clean: ${if (v.retries <= 1) "one note" else "a few notes"} needed a second try.${onward(v.onward)}"
        is Verdict.Failed -> "$NOT_YET ${if (v.why is Verdict.Missed) keepMissing(v.why.note, flats) else spoken(v.why, flats)} $AGAIN"
        Verdict.NothingHeard -> NOTHING_HEARD
        is Verdict.Late -> if (v.miss == 1) "One note came late or not at all." else "Some notes came late or not at all."
    }

    private fun missedText(v: Verdict.Missed, flats: Boolean) = "You missed ${writtenNote(v.note, flats)} ${times(v.count)}."
    private fun keepMissing(note: Int, flats: Boolean) = "You keep missing ${spokenFeedbackNote(note, flats)}."
    private fun timingText(v: Verdict.Timing) =
        if (v.biasMs < 0) "A little rushed: you were ${-v.biasMs} ms early on average." else "A little late: you were ${v.biasMs} ms behind on average."
    private fun whyText(v: Verdict, flats: Boolean) = when (v) {
        is Verdict.Missed -> missedText(v, flats)
        else -> text(v, flats)
    }

    /** Every name [spokenFeedbackNote] gives a key of the piano, sharps and flats: "middle C", "F sharp", "D flat" (17). */
    fun spokenNoteNames(): List<String> = (21..108).flatMap { listOf(spokenFeedbackNote(it), spokenFeedbackNote(it, flats = true)) }.distinct()

    /**
     * A MIDI-only step's line (the sustain pedal, soft and loud): the screen keeps the step's score in percent, the voice says
     * "Passed." or what to watch, with no number.
     */
    fun midiStep(pedal: Boolean, score: Int, pass: Int, passed: Boolean, last: Boolean): Feedback {
        val what = if (pedal) "Pedal changes in time" else "Notes at the right loudness"
        val text = "$what: $score percent. " + if (passed) (if (last) "Passed." else "Passed. On to the next step.") else "You need $pass. $AGAIN"
        return Feedback(text, midiSpoken(pedal, passed, last))
    }

    private fun midiSpoken(pedal: Boolean, passed: Boolean, last: Boolean) =
        if (passed) "Passed.${onward(!last)}" else "$NOT_YET ${if (pedal) "Watch the pedal changes." else "Watch how loud each note is."} $AGAIN"

    /** Every sentence [feedbackLine] and [midiStep] can say aloud: a finite set with no live numbers. */
    fun spokenLines(): List<String> = buildList {
        val names = spokenNoteNames()
        for (on in listOf(false, true)) {
            add("Clean.${onward(on)}"); add("Passed.${onward(on)}")
            for (n in names) add("Nearly clean: one slip, on $n.${onward(on)}")
            add("Nearly clean: one note needed a second try.${onward(on)}"); add("Nearly clean: a few notes needed a second try.${onward(on)}")
        }
        for (n in names) add("You keep missing $n. Try that bar slowly.")
        add(RUSHED); add(DRAGGED)
        val whys = names.map { "You keep missing $it." } + listOf(RUSHED, DRAGGED, NOTHING_HEARD,
            "One note came late or not at all.", "Some notes came late or not at all.")
        for (why in whys) add("$NOT_YET $why $AGAIN")
        for (pedal in listOf(true, false)) for (passed in listOf(true, false)) for (last in listOf(true, false)) add(midiSpoken(pedal, passed, last))
    }.distinct()
}
