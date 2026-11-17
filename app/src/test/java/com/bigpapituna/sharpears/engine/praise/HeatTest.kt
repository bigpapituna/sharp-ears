package com.bigpapituna.sharpears.engine.praise

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Random

/**
 * heat-dial (engine/praise/Heat.kt, PraiseBags.heated): what each dial draws, the nearest heat when a bag has none allowed,
 * Sweet and Flirty one round across their heats, Spicy reaching for its 3s, and the rounds kept across a change of dial and a
 * restart. Android-free.
 */
class HeatTest {
    private val sweet = List(4) { "sweet $it" }
    private val flirty = List(11) { "flirty $it" }
    private val spicy = List(4) { "spicy $it" }
    private val pool = sweet + flirty + spicy
    private fun heat(l: String) = when { l.startsWith("sweet") -> 1; l.startsWith("spicy") -> 3; else -> 2 }

    @Test fun eachDialDrawsItsHeatsAndTheNearestWhenABagHasNone() {
        assertEquals(setOf(1), Heat.allowed(Heat.SWEET))
        assertEquals(setOf(1, 2), Heat.allowed(Heat.FLIRTY))
        assertEquals(setOf(2, 3), Heat.allowed(Heat.SPICY))
        val all = setOf(1, 2, 3)
        assertEquals(setOf(1), Heat.levels(Heat.SWEET, all))
        assertEquals(setOf(1, 2), Heat.levels(Heat.FLIRTY, all))
        assertEquals(setOf(2, 3), Heat.levels(Heat.SPICY, all))
        // Nothing allowed: the nearest heat the bag has, never silence.
        assertEquals(setOf(2), Heat.levels(Heat.SWEET, setOf(2, 3)))
        assertEquals(setOf(3), Heat.levels(Heat.SWEET, setOf(3)))
        assertEquals(setOf(3), Heat.levels(Heat.FLIRTY, setOf(3)))
        assertEquals(setOf(1), Heat.levels(Heat.SPICY, setOf(1)))
        assertEquals(setOf(3), Heat.levels(Heat.SPICY, setOf(1, 3)))
        assertEquals(emptySet<Int>(), Heat.levels(Heat.SWEET, emptySet()))
        // A heat-2 line rotates in the bag itself (its history from before the dial), the others beside it.
        assertEquals("pace.on_time", Heat.bag("pace.on_time", 2))
        assertEquals("pace.on_time.h1", Heat.bag("pace.on_time", 1))
        assertEquals("pace.on_time.h3", Heat.bag("pace.on_time", 3))
    }

    @Test fun aContentFilesHeatIsOneTwoOrThree() {
        val bad: (String) -> Nothing = { throw IllegalArgumentException(it) }
        assertNull(Heat.field(null, bad))
        for (h in 1..3) { assertEquals(h, Heat.field(h, bad)); assertEquals(h, Heat.field(h.toLong(), bad)); assertEquals(h, Heat.field(h.toDouble(), bad)) }
        for (v in listOf<Any>(0, 4, -1, 2.5, "3", "spicy", true, listOf(1))) {
            try { Heat.field(v, bad); fail("$v was taken") } catch (e: IllegalArgumentException) { assertTrue(e.message!!, "1, 2 or 3" in e.message!!) }
        }
    }

    @Test fun noDialDrawsExactlyAsBefore() {
        val a = PraiseBags(Random(7)); val b = PraiseBags(Random(7))
        assertEquals(List(50) { a.next("k", pool) }, List(50) { b.heated("k", pool, null, ::heat) })
        // And at Flirty with every line of one heat (today's bags, nothing written down): the same lines, the same bag.
        val c = PraiseBags(Random(7)); val d = PraiseBags(Random(7))
        assertEquals(List(50) { c.next("k", flirty) }, List(50) { d.heated("k", flirty, Heat.FLIRTY) { 2 } })
    }

    @Test fun sweetDrawsOnlyItsOwnAndFlirtyHearsEveryLineBeforeAnyRepeats() {
        for (seed in 0L until 30L) {
            val b = PraiseBags(Random(seed))
            val s = List(40) { b.heated("k", pool, Heat.SWEET, ::heat) }
            assertTrue("seed $seed: $s", s.all { heat(it) == 1 })
            for (round in s.chunked(sweet.size)) assertEquals(sweet.toSet(), round.toSet())
            val f = PraiseBags(Random(seed))
            val got = List(15 * 6) { f.heated("k", pool, Heat.FLIRTY, ::heat) }
            val flirtyPool = sweet + flirty
            for (round in got.chunked(flirtyPool.size)) assertEquals("seed $seed", flirtyPool.toSet(), round.toSet())
            assertFalse("seed $seed: never twice in a row", (1 until got.size).any { got[it] == got[it - 1] })
        }
    }

    @Test fun spicyDrawsTwosAndThreesAndReachesForTheThrees() {
        val b = PraiseBags(Random(11))
        val got = List(3_000) { b.heated("k", pool, Heat.SPICY, ::heat) }
        assertTrue(got.none { heat(it) == 1 })
        val share = got.count { heat(it) == 3 } / got.size.toDouble()
        val chance = spicy.size / (spicy.size + flirty.size).toDouble()
        assertTrue("3s are ${"%.2f".format(share)} of the draws, chance ${"%.2f".format(chance)}", share > chance * 1.4)
        // Each heat keeps its own round: every 3 before a 3 repeats, every 2 before a 2 repeats.
        for ((lines, h) in listOf(spicy to 3, flirty to 2)) {
            val run = got.filter { heat(it) == h }
            for (round in run.chunked(lines.size).dropLast(1)) assertEquals(lines.toSet(), round.toSet())
        }
        // A Spicy bag with no 3s is its 2s; one with only sweet lines falls back to them.
        val c = PraiseBags(Random(2))
        assertTrue(List(30) { c.heated("j", sweet + flirty, Heat.SPICY, ::heat) }.all { heat(it) == 2 })
        assertTrue(List(30) { c.heated("i", sweet, Heat.SPICY, ::heat) }.all { heat(it) == 1 })
    }

    @Test fun aBagWithNothingAllowedFallsBackToTheNearestHeat() {
        val b = PraiseBags(Random(5))
        val noSweet = flirty + spicy
        val got = List(22) { b.heated("k", noSweet, Heat.SWEET, ::heat) }
        assertTrue("Sweet with no heat-1 line draws the 2s: $got", got.all { heat(it) == 2 })
        for (round in got.chunked(flirty.size)) assertEquals(flirty.toSet(), round.toSet())
        assertTrue(List(8) { b.heated("o", spicy, Heat.FLIRTY, ::heat) }.all { heat(it) == 3 })
        assertTrue(List(8) { b.heated("p", spicy, Heat.SWEET, ::heat) }.all { heat(it) == 3 })
    }

    /**
     * The rounds outlive a change of dial and a restart (the profile's store): Sweet's 1s, Flirty's 1s and 2s and Spicy's 2s
     * and 3s share their heats' rounds, so whatever the dial does, no line of a heat comes twice before all of that heat came.
     */
    @Test fun theRotationSurvivesAChangeOfDialAndARestart() {
        for (seed in 0L until 20L) {
            val store = MapStore()
            val r = Random(seed)
            val dials = List(160) { listOf(Heat.SWEET, Heat.FLIRTY, Heat.SPICY)[(it / 7 + r.nextInt(2)) % 3] }
            // A fresh bag on every pick: each is a new app run with the profile's history.
            val got = dials.mapIndexed { i, d -> PraiseBags(Random(seed * 1000 + i), store).heated("k", pool, d, ::heat) }
            for ((lines, h) in listOf(sweet to 1, flirty to 2, spicy to 3)) {
                val run = got.filter { heat(it) == h }
                for (round in run.chunked(lines.size).dropLast(1)) assertEquals("seed $seed heat $h", lines.toSet(), round.toSet())
            }
            got.forEachIndexed { i, l -> assertTrue("seed $seed: $l at ${dials[i]}", heat(l) in Heat.allowed(dials[i])) }
        }
    }

    /**
     * 2.31.0 gate: a note tied to a count or a milestone is never hotter than the dial reaches, and a bag drawn with no dial (no
     * coach, or the coach hushed and the normal voice on the speaker) leaves out its spicy lines while it has others.
     */
    @Test fun aFixedNoteIsNeverHotterThanTheDialAndNoDialDrawsNothingSpicy() {
        assertTrue(Heat.fits(Heat.SWEET, 1))
        assertFalse(Heat.fits(Heat.SWEET, 2))
        assertTrue(Heat.fits(Heat.FLIRTY, 2))
        assertFalse(Heat.fits(Heat.FLIRTY, 3))
        assertTrue("Spicy takes a warm one too", Heat.fits(Heat.SPICY, 1) && Heat.fits(Heat.SPICY, 3))
        assertTrue("no dial: as before", Heat.fits(null, 3))
        assertEquals(sweet + flirty, Heat.unspiced(pool, ::heat))
        assertEquals("only spicy lines: still never silent", spicy, Heat.unspiced(spicy, ::heat))
        for (seed in 0L until 10L) {
            val bags = PraiseBags(Random(seed))
            assertTrue(List(60) { bags.next("k", Heat.unspiced(pool, ::heat)) }.none { heat(it) == 3 })
        }
    }
}
