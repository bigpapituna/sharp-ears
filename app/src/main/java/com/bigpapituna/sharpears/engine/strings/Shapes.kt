package com.bigpapituna.sharpears.engine.strings

/**
 * A chord shape: the fret on each string, in [Instrument.open]'s order (the chart's, low to high), -1 for a string not
 * played. The ukulele's G shape plays G4 twice (the open G string and the E string's 3rd fret); a shape is matched by the
 * notes it sounds, each once.
 */
data class Shape(val name: String, val frets: List<Int>) {
    /** (string, fret) of every string played. */
    fun positions(): List<Pair<Int, Int>> = frets.withIndex().filter { it.value >= 0 }.map { it.index to it.value }
    /** The notes it sounds on [inst], each once. */
    fun midis(inst: Instrument): Set<Int> = positions().map { (s, f) -> inst.midi(s, f) }.toSet()
}

/**
 * The shapes the strings courses use (docs/PACKS-PLAN.md), the first position of each as most beginners' books teach it,
 * and where a lesson's notes are played: a chord token whose notes are a shape's ("C4+E4+G4+C5:2" on the ukulele is C,
 * 0003) is drawn and placed as that shape; anything else note by note at its lowest fret.
 */
object Shapes {
    private fun s(name: String, frets: String) = Shape(name, frets.split(' ').map { if (it == "x") -1 else it.toInt() })

    /** G C E A. */
    val UKULELE = listOf(
        s("C", "0 0 0 3"), s("G", "0 2 3 2"), s("Am", "2 0 0 0"), s("F", "2 0 1 0"), s("D7", "2 2 2 3"), s("G7", "0 2 1 2"),
        s("Em", "0 4 3 2"), s("A", "2 1 0 0"), s("Dm", "2 2 1 0"), s("E7", "1 2 0 2"), s("C7", "0 0 0 1"),
    )

    /** E A D G B E. F is the easy one (the top four strings, no barre). 2.20 merge: the course's two power chords, E5 and A5. */
    val GUITAR = listOf(
        s("Em", "0 2 2 0 0 0"), s("Am", "x 0 2 2 1 0"), s("E", "0 2 2 1 0 0"), s("A", "x 0 2 2 2 0"), s("D", "x x 0 2 3 2"),
        s("G", "3 2 0 0 0 3"), s("C", "x 3 2 0 1 0"), s("Dm", "x x 0 2 3 1"), s("F", "x x 3 2 1 1"), s("B7", "x 2 1 2 0 2"),
        s("D7", "x x 0 2 1 2"), s("A7", "x 0 2 0 2 0"), s("E7", "0 2 0 1 0 0"), s("E5", "0 2 2 x x x"), s("A5", "x 0 2 2 x x"),
    )

    fun of(inst: Instrument): List<Shape> = when (inst) { Instrument.UKULELE -> UKULELE; Instrument.GUITAR -> GUITAR }

    fun named(inst: Instrument, name: String): Shape? = of(inst).firstOrNull { it.name == name }

    /** The shape that sounds exactly [midis] (each note once, nothing more), or null. */
    fun match(inst: Instrument, midis: Set<Int>): Shape? = if (midis.size < 2) null else of(inst).firstOrNull { it.midis(inst) == midis }

    /**
     * Where the notes of one group (struck together) are played, midi to its (string, fret) dots: a shape's positions when the
     * group is one (a unison note has two dots), else each note at its lowest fret on a string the group has not used yet,
     * lowest note first. A note the instrument cannot play has none.
     * ponytail: lowest fret, greedy; a position solver (stay near the last hand position) when a course climbs the neck.
     */
    fun place(inst: Instrument, midis: Set<Int>): Map<Int, List<Pair<Int, Int>>> {
        match(inst, midis)?.let { shape -> return shape.positions().groupBy { (s, f) -> inst.midi(s, f) } }
        val used = HashSet<Int>()
        return midis.sorted().associateWith { m ->
            val p = inst.positions(m).firstOrNull { it.first !in used } ?: inst.positions(m).firstOrNull()
            if (p == null) emptyList() else { used += p.first; listOf(p) }
        }
    }
}
