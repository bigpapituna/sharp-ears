package com.bigpapituna.sharpears.engine.family

import com.bigpapituna.sharpears.engine.family.NewProfileAsk.Missing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-hello: the new-profile screens say what they still need (engine/family/NewProfileAsk.kt), and the first-run cards let a
 * grown-up who came to cook skip the piano questions.
 */
class NewProfileAskTest {
    private val bands = listOf(null) + AgeBand.entries
    private val kinds = listOf(null) + ProfileKind.entries
    private val flags = listOf(null, true, false)

    /** Go is live exactly when it was before (ProfilePicker's old rule), and when it is dim the reason is the first gap. */
    @Test fun goWaitsForTheSameAnswersAsBefore() {
        for (named in listOf(true, false)) for (kind in kinds) for (band in bands) for (reader in flags) for (level in listOf(true, false)) {
            val old = named && kind != null && (kind == ProfileKind.ADULT || (band != null && reader != null && level))
            val m = NewProfileAsk.missing(named, kind, band, reader, level)
            assertEquals("$named $kind $band $reader $level", old, m == null)
        }
        assertEquals(Missing.NAME, NewProfileAsk.missing(false, ProfileKind.KID, null, null, false))
        assertEquals(Missing.WHO, NewProfileAsk.missing(true, null, null, null, false))
        assertEquals(Missing.AGE, NewProfileAsk.missing(true, ProfileKind.KID, null, true, true))
        assertEquals(Missing.READ, NewProfileAsk.missing(true, ProfileKind.KID, AgeBand.BIG, null, false))
        assertEquals(Missing.PIANO, NewProfileAsk.missing(true, ProfileKind.KID, AgeBand.LITTLE, true, false))
        // A grown-up is never asked about piano here.
        assertNull(NewProfileAsk.missing(true, ProfileKind.ADULT, null, null, false))
    }

    @Test fun theHintNamesTheQuestionInTheFormsWords() {
        assertEquals("One more answer: has Leo had piano lessons?", NewProfileAsk.hint(Missing.PIANO, "Leo"))
        assertEquals("One more answer: how old is Leo?", NewProfileAsk.hint(Missing.AGE, "Leo"))
        assertEquals("One more answer: can Leo read yet?", NewProfileAsk.hint(Missing.READ, "Leo"))
        assertEquals("One more answer: who is this for?", NewProfileAsk.hint(Missing.WHO, "Leo"))
        assertEquals("One more answer: can they read yet?", NewProfileAsk.hint(Missing.READ, ""))
        for (m in Missing.entries) assertFalse(NewProfileAsk.hint(m, "Leo").contains("!") || NewProfileAsk.hint(m, "Leo").contains("—"))
    }

    @Test fun onlyAGrownUpIsOfferedTheKitchenOnTheFirstCards() {
        assertTrue(NewProfileAsk.offersCooking(Audience.GROWN_UP))
        assertFalse(NewProfileAsk.offersCooking(Audience.BIG_KID))
        assertFalse(NewProfileAsk.offersCooking(Audience.LITTLE_KID))
    }

    @Test fun theExperienceCardGoesOnWithALevelOrTheKitchen() {
        assertFalse(NewProfileAsk.continues(1, -1, cook = false))
        assertTrue(NewProfileAsk.continues(1, -1, cook = true))
        assertTrue(NewProfileAsk.continues(1, Level.SOME.ordinal, cook = false))
        assertTrue(NewProfileAsk.continues(0, -1, cook = false))
        assertTrue(NewProfileAsk.continues(2, -1, cook = false))
        assertEquals("COOK", NewProfileAsk.levelAnswer(-1, cook = true))
        assertEquals("SOME", NewProfileAsk.levelAnswer(Level.SOME.ordinal, cook = false))
        assertNull(NewProfileAsk.levelAnswer(-1, cook = false))
    }

    @Test fun theScreensAskTheseRules() {
        val ui = File("src/main/java/com/bigpapituna/sharpears/ui")
        val picker = File(ui, "family/ProfilePicker.kt").readText()
        assertTrue("val ready = missing == null" in picker && "}, enabled = ready," in picker)
        assertTrue("NewProfileAsk.hint(m, clean)" in picker)
        val ob = File(ui, "onboarding/OnboardingScreen.kt").readText()
        assertTrue("val cooks = NewProfileAsk.offersCooking(com.bigpapituna.sharpears.ui.family.LocalProfile.current.audience)" in ob)
        assertTrue("ExperienceStep(experience, if (cooks) cook else null" in ob)
        assertTrue("prefs.subject = com.bigpapituna.sharpears.engine.subject.Subject.COOKING" in ob)
    }
}
