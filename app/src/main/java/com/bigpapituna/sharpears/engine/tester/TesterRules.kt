package com.bigpapituna.sharpears.engine.tester

import com.bigpapituna.sharpears.engine.brief.BriefEvent

/*
 * Tester analytics (CLAUDE.md "Tester analytics"): the rules, Android-free and tested on the JVM. analytics/Tester.kt on the
 * phone asks them; the PostHog SDK (only on a build with POSTHOG_KEY) and the tester diary act on what they say.
 *
 * Roy's terms (2026-10-21): one phone-wide switch, "Help Roy test", behind the parent gate, on a phone Roy hands to a tester
 * (he asks the tester, and a child's parent, himself); when it is on every profile on the phone is recorded, kids too, with all
 * text masked, no sound ever, the profile's kind and never its name. Since 2.13 (Roy, 2026-10-25) the switch is on by default
 * where its row shows ([switchOn]: a build with the dashboard key, or a debug build, where nothing is sent without the key),
 * and a grown-up sees a one-time notice saying so; a choice made on the phone, on or off, always wins. The diary is its own
 * switch, off by default, and goes only to Roy's address. The feature is removed before any public release.
 */

/** One analytics event: its [name] and properties (ids, numbers and words of the app's own; never a name or an address). */
data class TesterEvent(val name: String, val props: Map<String, Any> = emptyMap())

object TesterRules {
    /** A stage counts as stuck from this many tries, or when it was let go. */
    const val STUCK_TRIES = 3

    /**
     * The SDK may be set up: the build carries the SDK and a project key, and the phone's switch is on. Anything else
     * creates nothing (no setup, no thread, no file, no network).
     */
    fun sdkMayStart(sdkCompiled: Boolean, hasKey: Boolean, switchOn: Boolean): Boolean = sdkCompiled && hasKey && switchOn

    /** "Help Roy test" shows on a build with a key, and on Roy's debug builds without one (it then says nothing is sent). */
    fun rowShown(hasKey: Boolean, debuggable: Boolean): Boolean = hasKey || debuggable

    /**
     * "Help Roy test" as the phone has it (2.13): the choice saved on it ([stored], true or false) wins; with none saved it is on
     * where the row shows ([rowShown]) and off elsewhere. A keyless build has no SDK, so on or off it sends nothing.
     */
    fun switchOn(stored: Boolean?, rowShown: Boolean): Boolean = stored ?: rowShown

    /** The default, not a choice, turns the switch on now: nothing saved yet and the row shows. Once, then it is saved. */
    fun defaultTurnsOn(stored: Boolean?, rowShown: Boolean): Boolean = stored == null && rowShown

    /** The tester event sent once when the default turned the switch on (no properties). */
    const val DEFAULT_ON_EVENT = "tester_default_on"

    /**
     * 2.15 merge: what Help Roy test sends, in one place: the Settings line and the default-on notice (analytics/TesterSettings.kt)
     * and the microphone card and privacy page (engine/MicTrust.kt) all say these words.
     */
    const val SENDS = "screen recordings, app events and error reports"

    /** 2.15: the microphone could not hear the piano; one property, "cause": "noise" or "silence". */
    const val MIC_NOT_HEARD = "mic_not_heard"

    /**
     * The default turned the switch on: a grown-up sees the notice once, never a kid (it waits for a grown-up's profile). 2.17
     * (audit M1): never during the first-run cards ([onboarding]): the onboarding shows it itself, as a sheet after the welcome
     * card, so it never covers the welcome card's Continue.
     */
    fun showsNotice(pending: Boolean, kid: Boolean, onboarding: Boolean = false): Boolean = pending && !kid && !onboarding

    /** 2.17: the onboarding's sheet comes as the welcome card ([step] 0) is left forward, while the notice waits. */
    fun noticeAfterWelcome(pending: Boolean, step: Int): Boolean = pending && step == 0

    /** "Email Roy a daily diary" shows only on a build with the diary's address. */
    fun diaryShown(diaryTo: String): Boolean = diaryTo.isNotBlank()

    /** What happens on screen is written to the tester log while either switch is on (the diary reads it; nothing else does). */
    fun records(switchOn: Boolean, diaryOn: Boolean, diaryTo: String): Boolean = switchOn || (diaryOn && diaryShown(diaryTo))

    /**
     * cook-hello: an event goes to the dashboard only now: Help Roy test is on ([switchOn], the person's opt-in, off whenever
     * they turn it off) and the dashboard's SDK runs ([sdkRunning]: only on a build with the PostHog key, started after the
     * opt-in). Tester.capture asks this for every event the app sends (analytics/Events.kt's included).
     */
    fun captures(switchOn: Boolean, sdkRunning: Boolean): Boolean = switchOn && sdkRunning

    /**
     * An imported song's id is made from its file name, and a My songs id from its title (2.15: those were missed), either may
     * hold someone's name: it goes out as "user-song" (AppEvents.songId tells them from the bundled songs).
     */
    fun safeId(id: String?): String? = id?.let { if (AppEvents.songId(it) == AppEvents.MY_SONG) "user-song" else it }

    /**
     * The screen a route names (MainActivity.routeOf: "home:LEARN/lesson:2:find-c"), as one event's name: its last part, a
     * lesson without its step ("lesson:find-c"), an imported song as "song:user-song", a pop song's page without its key,
     * pattern and tempo ("popsong:let-it-be"). Never a name: routes hold only ids.
     */
    fun screenOf(route: String): String {
        val last = route.substringAfterLast('/')
        val parts = last.split(':')
        return when (parts[0]) {
            "lesson" -> "lesson:" + (parts.getOrNull(2) ?: "?")
            "song" -> "song:" + safeId(parts.getOrNull(1) ?: "?")
            "popsong" -> "popsong:" + (parts.getOrNull(1) ?: "?")
            else -> last
        }
    }

    /** The lesson a route is on (its last part), or null. */
    fun lessonOf(route: String): String? = route.substringAfterLast('/').split(':').takeIf { it[0] == "lesson" }?.getOrNull(2)

    /** The route with imported songs' ids replaced, as the screen event's "route" property. */
    fun safeRoute(route: String): String = route.split('/').joinToString("/") { p ->
        if (p.startsWith("song:")) "song:" + safeId(p.removePrefix("song:")) else p
    }

    /**
     * "kid" or "adult" from a kid flag: the only thing about a profile that goes out (never its name, never its id). 2.15: a big
     * kid's events say "big_kid" (analytics/Tester.kt refines this word with AppEvents.refineKind, AppEvents.profileKind).
     */
    fun profileKind(isKid: Boolean): String = if (isKid) "kid" else "adult"

    /**
     * A screen change from [before] to [after] (routes; [before] null at start): a lesson that was not open before has
     * started. Returns its event, or null.
     */
    fun lessonStarted(before: String?, after: String): TesterEvent? {
        val now = lessonOf(after) ?: return null
        if (before != null && lessonOf(before) == now) return null
        return TesterEvent("lesson_started", mapOf("lesson" to now))
    }

    /**
     * An ai: or email: log line (data/BriefAi.kt, engine/brief/email/EmailSender.kt; written to carry no key, address, name or
     * body) as a result: ("ai" or "email", the outcome in one word), or null for lines that are not a result.
     */
    fun resultOf(line: String): Pair<String, String>? {
        if (line.startsWith("ai: ")) {
            val t = line.removePrefix("ai: ")
            return "ai" to when {
                t.startsWith("reply in ") -> "reply"
                t.startsWith("no reply within") -> "timeout"
                " from the cache" in t -> "cache"
                " not asked: " in t -> "not_asked"
                " reply not usable" in t -> "unusable"
                t.startsWith("the transport failed") -> "failed"
                Regex("^[A-Z_]+( after |: )").containsMatchIn(t) -> t.substringBefore(' ').trimEnd(':')
                else -> return null
            }
        }
        if (line.startsWith("email: ")) {
            val t = line.removePrefix("email: ")
            return "email" to when {
                Regex(" sent \\(").containsMatchIn(t) -> "sent"
                " not sent: " in t -> t.substringAfter(" not sent: ").substringBefore(' ').trimEnd(':', ',').ifBlank { "refused" }
                " failed: " in t -> t.substringAfter(" failed: ").substringBefore(':').trim()
                " failed (" in t -> "failed"
                else -> return null
            }
        }
        return null
    }

    /** [line] safe for the diary: one line, no address, at most [max] characters. */
    fun safeLine(line: String, names: List<String> = emptyList(), max: Int = 160): String {
        var t = line.replace(Regex("\\s+"), " ").trim()
        t = ADDRESS.replace(t, "[address]")
        for (n in names.filter { it.length >= 2 }) t = t.replace(Regex("\\b" + Regex.escape(n) + "\\b", RegexOption.IGNORE_CASE), "[name]")
        return if (t.length > max) t.take(max - 3) + "..." else t
    }

    private val ADDRESS = Regex("[A-Za-z0-9._%+'-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*")
}

/**
 * A brief event (the parent brief's log, engine/brief/Events.kt) as analytics events. Keeps each open lesson's tries and
 * let-gos so its finish carries them. One per process; not thread-safe (Briefs logs from the main thread).
 */
class TesterTally {
    private class Open(var tries: Int = 0, var letGo: Int = 0)
    private val open = HashMap<String, Open>()
    /** 2.15: the kinds of play since the session started (AppEvents.partOf), for practice_session's parts. */
    private val parts = HashSet<String>()

    /** The analytics events [e] makes (2.15: also counts the session's kinds of play first). */
    fun eventsFor(e: BriefEvent): List<TesterEvent> { AppEvents.partOf(e)?.let(parts::add); return mapped(e) }

    private fun mapped(e: BriefEvent): List<TesterEvent> = when (e) {
        is BriefEvent.LessonStep -> {
            val o = open.getOrPut(e.lessonId) { Open() }
            o.tries += e.tries; if (e.letGo) o.letGo++
            val step = mapOf("lesson" to e.lessonId, "step" to e.stepIndex, "kind" to e.kind, "tries" to e.tries, "let_go" to e.letGo)
            listOfNotNull(
                AppEvents.lessonStepPassed(e),
                TesterEvent("stage_stuck", step).takeIf { e.letGo || e.tries >= TesterRules.STUCK_TRIES },
                TesterEvent("hint_step", step + mapOf("hints" to e.hintsUsed.size, "deepest" to (e.hintsUsed.maxOrNull() ?: 0))).takeIf { e.hintsUsed.isNotEmpty() },
            )
        }
        is BriefEvent.LessonDone -> {
            val o = open.remove(e.lessonId) ?: Open()
            listOf(TesterEvent("lesson_finished", mapOf("lesson" to e.lessonId, "stars" to e.stars, "tries" to o.tries, "let_go" to o.letGo,
                "seconds" to e.durationMs / 1000)))
        }
        // 2.15 (AppEvents): the session's length and practice, the arcade, and the settings the dashboard tracks.
        is BriefEvent.SessionStarted -> { parts.clear(); emptyList() }
        is BriefEvent.SessionEnded -> listOfNotNull(AppEvents.sessionLength(e.durationMs),
            AppEvents.practiceSession(e.practiceSec, parts.size).takeIf { e.practiceSec > 0 }).also { parts.clear() }
        is BriefEvent.GameRound -> listOf(AppEvents.arcadeGamePlayed(e))
        is BriefEvent.SettingChanged -> listOfNotNull(AppEvents.fromSetting(e))
        // 2.15: song_run became song_played (a song of the person's own as my_song, the accuracy as a bucket) and chord_chart_played.
        is BriefEvent.SongRun -> listOf(AppEvents.songRun(e))
        is BriefEvent.ToyOpened -> listOf(TesterEvent("toy_opened", mapOf("toy" to e.toy.wire, "seconds" to e.durationMs / 1000)))
        // 2.15: the mic could not hear the piano: the cause only (noise or silence), nothing else (AppEvents' catalog).
        is BriefEvent.MicNotHeard -> listOf(AppEvents.micNotHeard(e))
        else -> emptyList()
    }
}
