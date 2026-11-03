package com.bigpapituna.sharpears.engine.nav

import com.bigpapituna.sharpears.engine.nav.LearnTabs.Tab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 2.18.3: Learn in four tabs (Road, Theory, Ear training, Sight reading), shown to whoever had the side rows before. */
class LearnTabsTest {
    @Test fun fourTabsRoadFirst() {
        assertEquals(listOf("Road", "Theory", "Ear training", "Sight reading"), LearnTabs.PIANO.map { it.label })
        assertEquals(listOf("road", "theory", "ear", "sight"), LearnTabs.PIANO.map { it.wire })
    }

    @Test fun grownUpsHaveAllFourExceptInSimple() {
        assertEquals(LearnTabs.PIANO, LearnTabs.tabs(kid = false, reader = true, layout = Layout.FULL))
        assertEquals(LearnTabs.PIANO, LearnTabs.tabs(kid = false, reader = false, layout = Layout.ADVANCED))
        // Simple keeps the road; its "Show more" widens the layout (Simple.shown) and brings the rest.
        assertEquals(listOf(Tab.ROAD), LearnTabs.tabs(kid = false, reader = true, layout = Layout.SIMPLE))
        assertEquals(LearnTabs.PIANO, LearnTabs.tabs(kid = false, reader = true, layout = Simple.shown(Layout.SIMPLE, more = true)))
    }

    @Test fun aKidWhoCannotReadHasTheRoadAlone() {
        assertEquals(listOf(Tab.ROAD), LearnTabs.tabs(kid = true, reader = false, layout = Layout.FULL))
        assertEquals(LearnTabs.PIANO, LearnTabs.tabs(kid = true, reader = true, layout = Layout.FULL))
    }

    @Test fun theSameRuleAsTheOldSideRows() {
        for (kid in listOf(true, false)) for (reader in listOf(true, false)) for (l in Layout.entries)
            assertEquals("$kid $reader $l", (!kid || reader) && Simple.learnSideRows(l), LearnTabs.tabs(kid, reader, l).size == 4)
    }

    @Test fun pickKeepsTheLastTabWhenItIsShownElseTheRoad() {
        assertEquals(Tab.EAR, LearnTabs.pick(Tab.EAR, LearnTabs.PIANO))
        assertEquals(Tab.ROAD, LearnTabs.pick(Tab.EAR, listOf(Tab.ROAD)))
        assertEquals(Tab.ROAD, LearnTabs.pick(null, LearnTabs.PIANO))
    }

    /** 2.21: cooking is Tonight, Skills and Cookbook, Tonight first, in every layout (they are the subject, not extras). */
    @Test fun cookingHasItsThreeAreasTonightFirst() {
        val three = listOf(Tab.TONIGHT, Tab.SKILLS, Tab.COOKBOOK)
        assertEquals(listOf("Tonight", "Skills", "Cookbook"), three.map { it.label })
        for (l in Layout.entries) assertEquals("$l", three, LearnTabs.tabs(kid = false, reader = true, layout = l, subject = com.bigpapituna.sharpears.engine.subject.Subject.COOKING))
        assertEquals(Tab.TONIGHT, LearnTabs.pick(null, three))
        assertEquals("a piano tab kept is not cooking's", Tab.TONIGHT, LearnTabs.pick(Tab.ROAD, three))
        assertEquals(Tab.COOKBOOK, LearnTabs.pick(Tab.COOKBOOK, three))
        assertEquals("and cooking's is not piano's", Tab.ROAD, LearnTabs.pick(Tab.SKILLS, LearnTabs.PIANO))
        assertEquals(Tab.TONIGHT, LearnTabs.parse("tonight"))
        // Chess keeps its road alone.
        assertEquals(listOf(Tab.ROAD), LearnTabs.tabs(kid = false, reader = true, layout = Layout.FULL, subject = com.bigpapituna.sharpears.engine.subject.Subject.CHESS))
    }

    @Test fun parseReadsTheWireTheNameAndTheLabel() {
        assertEquals(Tab.SIGHT, LearnTabs.parse("sight"))
        assertEquals(Tab.SIGHT, LearnTabs.parse("Sight reading"))
        assertEquals(Tab.EAR, LearnTabs.parse(" EAR "))
        assertEquals(Tab.ROAD, LearnTabs.parse("road"))
        assertNull(LearnTabs.parse("chords"))
        assertNull(LearnTabs.parse(null))
    }
}
