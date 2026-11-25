package com.bigpapituna.sharpears.analytics

import com.bigpapituna.sharpears.engine.lessons.CheerFrequency
import com.bigpapituna.sharpears.engine.tester.AppEvents
import com.bigpapituna.sharpears.engine.tester.Flags
import java.util.concurrent.ConcurrentHashMap

/**
 * 2.15, the app's own events, sent from the screens (the taxonomy and its builders: engine/tester/AppEvents.kt; the table
 * Roy reads: analytics/EVENTS.md). One line at each place, through [Tester.track]: nothing goes out unless Help Roy test is
 * on, on a build with the PostHog key. The events made from the brief's own log (lesson steps, songs, chord charts, the
 * arcade, a session's length and practice, the layout, the daily time, the piano level) come from TesterTally instead.
 */
object Events {
    fun sightDrillDone(level: Int, score: Int, staff: Boolean) = Tester.track(AppEvents.sightDrillDone(level, score, if (staff) "staff" else "piece"))
    fun dailyPlanStarted(parts: Int) = Tester.track(AppEvents.dailyPlanStarted(parts))
    fun dailyPlanFinished(done: Int, of: Int, practiceSec: Long, complete: Boolean) = Tester.track(AppEvents.dailyPlanFinished(done, of, practiceSec, complete))
    fun onboardingStep(step: Int, completed: Boolean, who: String? = null, level: String? = null, goal: Int? = null) =
        Tester.track(AppEvents.onboardingStep(step, completed, who, level, goal))
    /** 2.17: the open profile's own settings (MainActivity at each profile open), never a screen's scratch copy (the placement check's). */
    @Volatile var profilePrefs: com.bigpapituna.sharpears.data.Prefs? = null

    /**
     * 2.17 (audit M5): the open profile's first right note, once ([input] mic, midi or touch), with the seconds since the profile
     * first opened (Prefs.firstOpenAt, set by MainActivity). Marked sent whether or not the dashboard records (once per profile).
     */
    fun firstNoteHeard(input: String) {
        val prefs = profilePrefs ?: return
        if (!com.bigpapituna.sharpears.engine.nav.FirstRun.sendsFirstNote(prefs.firstNoteSent)) return
        prefs.firstNoteSent = true
        val seconds = com.bigpapituna.sharpears.engine.nav.FirstRun.secondsSinceFirstOpen(prefs.firstOpenAt, System.currentTimeMillis())
        android.util.Log.d(com.bigpapituna.sharpears.TAG, "first note: $input, $seconds s after the first open")
        Tester.track(AppEvents.firstNote(input, seconds))
    }
    fun inputChosen(mic: Boolean) = Tester.track(AppEvents.inputChosen(mic))
    fun notificationAsk(result: String) = Tester.track(AppEvents.notificationAsk(result))
    fun bigKidMade() = Tester.track(AppEvents.bigKidMade())
    fun familyCardOpened() = Tester.track(AppEvents.familyCardOpened())
    fun briefEmailSetUp(yes: Boolean) = Tester.track(AppEvents.briefEmailSetUp(yes))
    fun timeCapReached(minutes: Int) = Tester.track(AppEvents.timeCapReached(minutes))
    fun gateOpened() = Tester.track(AppEvents.gateOpened())
    fun gateFailed() = Tester.track(AppEvents.gateFailed())
    fun tourCardSeen(which: String) = Tester.track(AppEvents.tourCardSeen(which))
    fun micPermission(granted: Boolean) = Tester.track(AppEvents.micPermission(granted))
    /** A library song the app played through for the listener (Listen mode keeps no run, so the brief has no event). */
    fun songListened(songId: String) = Tester.track(AppEvents.songPlayed(songId, "listen", stars = null, accuracy = null))
    /** Hear the band on a chord chart's page. */
    fun chartHeard(chart: String) = Tester.track(AppEvents.chartHeard(chart))

    // cook-hello: the cooking funnel, through Tester.track like every event here: nothing leaves the phone unless Help Roy test is
    // on, on a build with the PostHog key (TesterRules.captures). No new address, no new SDK.
    private val kitchenOpened = ConcurrentHashMap.newKeySet<String>()
    /** The kitchen opened on [tab], once per profile per app start (Learn opens again after every cook and every lesson). */
    fun cookingOpened(tab: String) { if (kitchenOpened.add(profilePrefs?.profileId ?: "")) Tester.track(AppEvents.cookingOpened(tab)) }
    fun cookStarted(recipe: String, kind: String?, skill: Boolean, talk: String, together: Boolean) =
        Tester.track(AppEvents.cookStarted(recipe, kind, skill, talk, together))
    fun cookFinished(recipe: String, kind: String?, skill: Boolean, steps: Int, together: Boolean) =
        Tester.track(AppEvents.cookFinished(recipe, kind, skill, steps, together))
    /** The kitchen's intro video (the build's extra hands it to Tonight, which sends it here). */
    fun cookIntro(watched: Boolean, replay: Boolean) = Tester.track(AppEvents.cookIntro(watched, replay))
}

/**
 * 2.15, the feature flags Roy runs experiments with (engine/tester/Flags.kt has the names, the defaults and the reading).
 * Read from PostHog only while the dashboard records; a value is kept for the rest of the profile's visit once it came
 * ([Tester.profile] forgets them), and until one comes the safe local default stands.
 */
object AppFlags {
    private val values = ConcurrentHashMap<String, Any>()

    private fun raw(key: String): Any? = values[key] ?: Tester.flag(key)?.also { values[key] = it }

    /** The plain-mode branch's one-time Plain look offer shows (default yes). */
    val plainLookOffer: Boolean get() = Flags.plainLookOffer(raw(Flags.PLAIN_LOOK_OFFER))

    /** Encouragement for a profile that never chose (default Often): data/Prefs.cheerFrequency. */
    val cheerFrequencyDefault: CheerFrequency get() = Flags.cheerFrequencyDefault(raw(Flags.CHEER_FREQUENCY_DEFAULT))

    /** Another profile opened: its flags are read afresh. */
    internal fun forget() = values.clear()
}
