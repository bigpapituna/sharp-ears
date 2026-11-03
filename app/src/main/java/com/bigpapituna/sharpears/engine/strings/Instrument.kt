package com.bigpapituna.sharpears.engine.strings

/**
 * A string instrument (2.20, docs/PACKS-PLAN.md "Ukulele and guitar"): a map from (string, fret) to midi. Strings are
 * numbered as [open] lists them, the way chord charts read them (the ukulele G C E A, the guitar low E to high E), not by
 * pitch: the ukulele's G string is re-entrant, above its C. Lessons write notes in midi names as on the piano; the
 * instrument only says where on the neck each one is played and which samples sound it ([sampleDir], one per midi in
 * [range], scripts/gen_string_samples.py).
 */
enum class Instrument(val title: String, val open: List<Int>, val frets: Int, val sampleDir: String) {
    UKULELE("Ukulele", listOf(67, 60, 64, 69), 12, "samples-uke"),      // G4 C4 E4 A4, re-entrant
    GUITAR("Guitar", listOf(40, 45, 50, 55, 59, 64), 15, "samples-guitar"); // E2 A2 D3 G3 B3 E4

    val strings get() = open.size

    /** The note sounded on [string] (an index into [open]) at [fret] (0: the open string). */
    fun midi(string: Int, fret: Int) = open[string] + fret

    /**
     * Every (string, fret) that sounds [midi], lowest fret first (ties: the lower string first). The course plays the first
     * unless a chord shape says otherwise ([Shapes]).
     */
    fun positions(midi: Int): List<Pair<Int, Int>> =
        open.indices.mapNotNull { s -> (midi - open[s]).takeIf { it in 0..frets }?.let { s to it } }.sortedBy { it.second }

    /** The notes the course and the samples cover: the ukulele C4..A5 (the 12th fret of its A string), the guitar E2..G5. */
    val range: IntRange get() = when (this) { UKULELE -> 60..81; GUITAR -> 40..79 }

    /** The short name of each string, for the lane's notes ("G", "C", "E", "A"; the guitar's two Es are "E" and "e"). */
    fun stringName(string: Int): String = when (this) {
        UKULELE -> listOf("G", "C", "E", "A")[string]
        GUITAR -> listOf("E", "A", "D", "G", "B", "e")[string]
    }

    companion object {
        /**
         * The instrument a lesson is played on, from its id's subject prefix (Subject.UKULELE "uke-", Subject.GUITAR "gtr-");
         * null: the piano. ponytail: the prefixes are written here too until core's Subject lands; then `Subject.of(id)`.
         */
        fun ofLesson(lessonId: String): Instrument? = when {
            lessonId.startsWith("uke-") -> UKULELE
            lessonId.startsWith("gtr-") -> GUITAR
            else -> null
        }
    }
}
