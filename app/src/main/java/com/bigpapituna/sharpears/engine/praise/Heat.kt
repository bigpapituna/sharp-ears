package com.bigpapituna.sharpears.engine.praise

import kotlin.math.abs

/**
 * heat-dial (CLAUDE.md "heat-dial"): how forward a line is, as a plain number: 1 sweet (warm, kind), 2 the middle (a line's
 * heat when nothing says otherwise), 3 the boldest. A dial picks which a bag draws from ([allowed]); the build's extra sets
 * the dial and knows its own lines' heat (Extras.dial, Extras.heat). Without it the dial is null and every bag draws as
 * before ([PraiseBags.heated]). Android-free.
 */
object Heat {
    const val SWEET = 1
    const val FLIRTY = 2
    const val SPICY = 3
    /** A line whose heat is not written down. */
    const val DEFAULT = FLIRTY
    /** At [SPICY] a heat-3 line weighs this many times a heat-2 one, so a bag with some reaches for them more than chance. */
    const val REACH = 2
    val RANGE = SWEET..SPICY

    /** The heats [dial] draws: Sweet 1, Flirty 1 and 2, Spicy 2 and 3. */
    fun allowed(dial: Int): Set<Int> = when (dial) {
        SWEET -> setOf(SWEET)
        SPICY -> setOf(FLIRTY, SPICY)
        else -> setOf(SWEET, FLIRTY)
    }

    /**
     * The heats [dial] draws from a bag whose lines have [present] heats: the allowed ones it has, else the nearest it has
     * (a Sweet bag with no heat-1 line draws its 2s, a Spicy one with only 1s its 1s), so a bag never goes silent.
     */
    fun levels(dial: Int, present: Set<Int>): Set<Int> {
        val ok = allowed(dial)
        (present intersect ok).takeIf { it.isNotEmpty() }?.let { return it }
        val off = present.associateWith { h -> ok.minOf { abs(h - it) } }
        val near = off.values.minOrNull() ?: return emptySet()
        return off.filterValues { it == near }.keys
    }

    /** [heat] is drawn at [dial] from a bag whose lines have [present] heats. */
    fun drawn(dial: Int, heat: Int, present: Set<Int>): Boolean = heat in levels(dial, present)

    /**
     * 2.31.0 gate: a line tied to its moment rather than drawn from a bag (a voice note that names a count, a milestone's note)
     * plays at [dial] only when it is no hotter than the dial reaches: Sweet only 1s, Flirty up to 2, Spicy all. No dial: always.
     */
    fun fits(dial: Int?, heat: Int): Boolean = dial == null || heat <= allowed(dial).max()

    /**
     * 2.31.0 gate: a bag drawn with no dial (no coach for the profile, a build without it, or the coach hushed by Only with
     * headphones, when the normal voice says the line on the speaker) leaves out its spicy lines, unless that leaves none: their
     * plain words were written for the coach's spicy take, and some carry the heat themselves (Cooking together's kiss).
     */
    fun unspiced(pool: List<String>, heatOf: (String) -> Int): List<String> = pool.filter { heatOf(it) < SPICY }.ifEmpty { pool }

    /**
     * The bag a line of [heat] rotates in: a heat-2 line in [bag] itself (so the history kept before the dial still counts),
     * the others in "<bag>.h1" and "<bag>.h3". Each heat keeps its own round, so changing the dial never loses one.
     */
    fun bag(bag: String, heat: Int): String = if (heat == DEFAULT) bag else "$bag.h$heat"

    /** A content file's "heat" field: absent is null (the line is [DEFAULT]); 1, 2 or 3; anything else is [fail]ed. */
    fun field(v: Any?, fail: (String) -> Nothing): Int? = when (v) {
        null -> null
        is Number -> v.toDouble().takeIf { it == Math.floor(it) && it.toInt() in RANGE }?.toInt() ?: fail("heat is $v, not 1, 2 or 3")
        else -> fail("heat is \"$v\", not 1, 2 or 3")
    }
}
