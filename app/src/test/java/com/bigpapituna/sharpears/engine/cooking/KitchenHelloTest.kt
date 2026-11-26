package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.cooking.KitchenHello.Card
import com.bigpapituna.sharpears.engine.family.Audience
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-hello: the kitchen's first-run card (engine/cooking/KitchenHello.kt): the intro for a grown-up with the voice narrating
 * the kitchen, once the host has the video, until it is watched or skipped; then the replay. Never for a kid.
 */
class KitchenHelloTest {
    private val grown = Audience.GROWN_UP

    // 2.38: Liam on by default: "Liam is on" shows only while unanswered, and never to a kid.
    @Test fun theDefaultOnNoticeWaitsForItsAnswerAndSkipsKids() {
        assertTrue(KitchenHello.notice(grown, KitchenHello.ON_DEFAULT))
        for (s in listOf(null, KitchenHello.KEPT, KitchenHello.NOT_NOW)) assertFalse(s.toString(), KitchenHello.notice(grown, s))
        for (kid in listOf(Audience.LITTLE_KID, Audience.BIG_KID)) assertFalse(KitchenHello.notice(kid, KitchenHello.ON_DEFAULT))
    }

    @Test fun theIntroShowsOnceForAGrownUpWithTheVoiceOn() {
        assertEquals(Card.INTRO, KitchenHello.card(grown, narrates = true, introThere = true, intro = null))
        assertEquals(Card.REPLAY, KitchenHello.card(grown, true, true, KitchenHello.WATCHED))
        assertEquals(Card.REPLAY, KitchenHello.card(grown, true, true, KitchenHello.SKIPPED))
        // Anything else stored (a later version's word, a typo) is not an answer: the card shows again.
        assertEquals(Card.INTRO, KitchenHello.card(grown, true, true, "maybe"))
    }

    @Test fun nothingWithoutTheVoiceOrTheVideo() {
        for (intro in listOf(null, KitchenHello.WATCHED)) {
            assertEquals(Card.NONE, KitchenHello.card(grown, narrates = false, introThere = true, intro = intro))
            // 404 on the host: nothing; not asked yet or could not ask: nothing either, until the host says it is there.
            assertEquals(Card.NONE, KitchenHello.card(grown, true, introThere = false, intro = intro))
            assertEquals(Card.NONE, KitchenHello.card(grown, true, introThere = null, intro = intro))
        }
    }

    @Test fun aKidNeverGetsACardWhateverIsStored() {
        for (kid in listOf(Audience.LITTLE_KID, Audience.BIG_KID)) {
            assertFalse(KitchenHello.cooks(kid))
            for (narrates in listOf(true, false)) for (there in listOf(true, false, null)) for (intro in listOf(null, KitchenHello.WATCHED, KitchenHello.SKIPPED))
                assertEquals("$kid $narrates $there $intro", Card.NONE, KitchenHello.card(kid, narrates, there, intro))
        }
        assertTrue(KitchenHello.cooks(grown))
    }

    @Test fun onlyAPlayToTheEndOrASkipAnswersIt() {
        assertTrue(KitchenHello.answered(KitchenHello.WATCHED))
        assertTrue(KitchenHello.answered(KitchenHello.SKIPPED))
        assertFalse(KitchenHello.answered(null))
        assertFalse(KitchenHello.answered(""))
    }

    /** The video is hosted, never bundled, and its words about Liam stay behind the afterdark wall (src/afterdark). */
    @Test fun theVideoIsHostedAndItsWordsAreTheExtras() {
        val main = File("src/main")
        assertTrue(main.walkTopDown().none { it.extension == "mp4" })
        val code = main.walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertFalse("liam-intro" in code)
        assertFalse("Meet Liam" in code)
        // Tonight asks the door for a row and draws it only when there is a card (no empty row and its gap otherwise).
        val tonight = File(main, "java/com/bigpapituna/sharpears/ui/cooking/Tonight.kt").readText()
        assertTrue("val hello = com.bigpapituna.sharpears.extras.Extras.helloShown(kitchen)" in tonight)
        assertTrue("if (hello) item(key = \"hello\") { com.bigpapituna.sharpears.extras.Extras.KitchenHello(kitchen)" in tonight)
    }
}
