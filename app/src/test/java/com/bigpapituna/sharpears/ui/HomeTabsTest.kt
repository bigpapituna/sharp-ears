package com.bigpapituna.sharpears.ui

import com.bigpapituna.sharpears.engine.subject.Subject
import org.junit.Assert.assertEquals
import org.junit.Test

/** 2.24: Songs and Practice only for a subject with an instrument. */
class HomeTabsTest {
    @Test fun cookingAndChessHaveNoSongsOrPractice() {
        for (s in Subject.entries) assertEquals(s.title,
            if (s.mic) HomeTab.entries else listOf(HomeTab.TODAY, HomeTab.LEARN, HomeTab.YOU), homeTabs(s.mic))
        assertEquals(listOf(Subject.CHESS, Subject.COOKING), Subject.entries.filter { !it.mic })
    }
}
