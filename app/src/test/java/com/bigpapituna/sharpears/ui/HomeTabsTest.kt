package com.bigpapituna.sharpears.ui

import com.bigpapituna.sharpears.engine.subject.Subject
import org.junit.Assert.assertEquals
import org.junit.Test

/** 2.24: each subject has only its own tabs: cooking none (its Learn alone), chess no Songs or Practice, instruments all five. */
class HomeTabsTest {
    @Test fun eachSubjectHasItsOwnTabs() {
        assertEquals(listOf(HomeTab.LEARN), homeTabs(Subject.COOKING))
        assertEquals(listOf(HomeTab.TODAY, HomeTab.LEARN, HomeTab.YOU), homeTabs(Subject.CHESS))
        for (s in listOf(Subject.PIANO, Subject.UKULELE, Subject.GUITAR)) assertEquals(s.title, HomeTab.entries, homeTabs(s))
    }
}
