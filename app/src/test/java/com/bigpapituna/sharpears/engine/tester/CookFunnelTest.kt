package com.bigpapituna.sharpears.engine.tester

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-hello: the cooking funnel's events (cooking_opened, cook_started, cook_finished, cook_intro) go only the app's opt-in way:
 * Events -> Tester.track -> Tester.capture, which sends nothing unless Help Roy test is on and the dashboard's SDK runs
 * (TesterRules.captures). They keep to the catalog and the privacy rule, and nothing new phones home.
 */
class CookFunnelTest {
    private val main = File("src/main/java/com/bigpapituna/sharpears")
    private fun src(path: String) = File(main, path).readText()

    @Test fun nothingGoesOutUnlessTheyOptedIn() {
        assertTrue(TesterRules.captures(switchOn = true, sdkRunning = true))
        assertFalse(TesterRules.captures(switchOn = false, sdkRunning = true))     // turned off: the SDK may still be up, paused
        assertFalse(TesterRules.captures(switchOn = true, sdkRunning = false))     // a keyless build: no SDK at all
        assertFalse(TesterRules.captures(switchOn = false, sdkRunning = false))
        val tester = src("analytics/Tester.kt")
        assertTrue("private val capturing get() = TesterRules.captures(switchOn.value, TesterSdk.running)" in tester)
        assertTrue("fun track(e: TesterEvent) = capture(e)" in tester)
        assertTrue("if (!capturing && !force) return" in tester)
        // Only the one-time default-on event is forced (2.13), never a cooking one.
        assertEquals(1, Regex("""force = true""").findAll(tester).count())
    }

    @Test fun theCookEventsGoThroughTrackOnly() {
        val events = src("analytics/Events.kt")
        val cook = events.substring(events.indexOf("// cook-hello: the cooking funnel"))
        for (f in listOf("cookingOpened", "cookStarted", "cookFinished", "cookIntro")) assertTrue(f, "fun $f(" in cook)
        assertEquals(4, Regex("""Tester\.track\(AppEvents\.cook""").findAll(cook).count())
        assertFalse("Tester.event(" in cook || "TesterSdk" in cook)
        // No new address: none of cook-hello's files opens a connection but the intro's HEAD to the media host.
        for (text in listOf(cook, src("ui/cooking/CookEvents.kt")))
            assertFalse(Regex("HttpURLConnection|URL\\(|OkHttp|TesterSdk").containsMatchIn(text))
    }

    @Test fun eachMomentSendsItsEventOnce() {
        assertTrue("LaunchedEffect(subject) { if (subject == com.bigpapituna.sharpears.engine.subject.Subject.COOKING) com.bigpapituna.sharpears.analytics.Events.cookingOpened(tab.wire) }" in src("ui/LearnScreen.kt"))
        assertTrue("fun cookingOpened(tab: String) { if (kitchenOpened.add(profilePrefs?.profileId ?: \"\")) Tester.track(AppEvents.cookingOpened(tab)) }" in src("analytics/Events.kt"))
        assertTrue("(step.game as? Game.CookSession)?.let { com.bigpapituna.sharpears.ui.cooking.CookStartedEvent(it.recipeId, deps.prefs.profileId) }" in src("ui/Subjects.kt"))
        assertTrue("rememberSaveable(recipeId) {" in src("ui/cooking/CookEvents.kt"))
        // The finish sends it when the Cookbook logs the cook the first time (Cookbook.cooked is false after a recreate).
        val finish = src("ui/cooking/CookFinish.kt")
        assertTrue("val fresh = remember(cookAt) { kitchen.book.cooked(" in finish)
        assertTrue("remember(cookAt) { if (fresh) com.bigpapituna.sharpears.analytics.Events.cookFinished(" in finish)
        assertTrue("Extras.KitchenHello(kitchen) { w, r -> com.bigpapituna.sharpears.analytics.Events.cookIntro(w, r) }" in src("ui/cooking/Tonight.kt"))
    }

    @Test fun theBuildersKeepToTheCatalogAndThePrivacyRule() {
        val events = listOf(AppEvents.cookingOpened("tonight"), AppEvents.cookStarted("salmon-lemon-rice", "dinner", false, "CHATTY", true),
            AppEvents.cookFinished("searing", "skill", true, 6, false), AppEvents.cookIntro(watched = true, replay = false),
            AppEvents.cookIntro(watched = false, replay = true))
        for (e in events) {
            val keys = AppEvents.CATALOG[e.name]
            assertTrue("${e.name} is not in the catalog", keys != null)
            assertEquals(e.name, keys!!.toSet(), e.props.keys)
            for (k in keys) assertFalse("${e.name}.$k", AppEvents.denied(k))
            for ((k, v) in e.props) assertTrue("${e.name}.$k = $v", v is Number || v is Boolean || (v is String && Regex("[a-z0-9:_+-]+").matches(v)))
        }
        assertEquals("chatty", events[1].props["talk"])
        assertEquals("watched", events[3].props["result"])
        assertEquals("skipped", events[4].props["result"])
    }

    @Test fun anythingNotAnAppIdGoesOutAsOther() {
        assertEquals("salmon-lemon-rice", AppEvents.cookWord("salmon-lemon-rice"))
        assertEquals("dinner", AppEvents.cookWord("Dinner"))
        for (bad in listOf(null, "", "Mum's lasagne", "a b", "x".repeat(80), "../etc", "é")) assertEquals("$bad", "other", AppEvents.cookWord(bad))
    }
}
