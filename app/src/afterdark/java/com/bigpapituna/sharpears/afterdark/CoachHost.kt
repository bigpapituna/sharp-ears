package com.bigpapituna.sharpears.afterdark

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.analytics.Tester
import com.bigpapituna.sharpears.audio.ClipPlayer
import com.bigpapituna.sharpears.audio.MicInput
import com.bigpapituna.sharpears.audio.Stage
import com.bigpapituna.sharpears.audio.Voice
import com.bigpapituna.sharpears.data.Prefs
import com.bigpapituna.sharpears.engine.family.PlainLook
import com.bigpapituna.sharpears.engine.family.Profile
import com.bigpapituna.sharpears.engine.lessons.CheerFrequency
import com.bigpapituna.sharpears.engine.lessons.StepPopRules
import com.bigpapituna.sharpears.engine.voice.ExtraTurn
import com.bigpapituna.sharpears.extras.ExtraLine
import com.bigpapituna.sharpears.extras.Moment

/**
 * The coach voice on the phone (2.16): the profile open ([open]), the wall ([on]: CoachGate for the profile read live at every
 * moment), the bank (assets/coach/lines.json, read once), the picks ([CoachBrain]) and one clip at a time (2.18: audio/ClipPlayer.kt, the voice's too).
 *
 * A line never plays over another, over the voice (it waits until Voice.speaking clears) or under the step pop's chime ([chime]:
 * a line playing stops, one waiting waits the chime out). While a line waits or plays, Voice.extraTalking is true, so a lesson
 * step does not start by itself under it (PlayerScreen's autoStart). The mic: the Stage's (2.18, audio/Stage.kt): deaf from the
 * line's start until exactly its end (or its cut, [hush]) plus the room's ring, the notes ducked under it, "Listening again" after.
 * All on the main thread.
 */
@android.annotation.SuppressLint("StaticFieldLeak")    // the application context; the mic and voice are replaced at each profile open
internal object CoachHost {
    /**
     * The tester's super properties (analytics/EVENTS.md): whether lines play for the profile open, which voice (its folder, or
     * "off") and how it talks to the player ("w", "m", or "unset"), to compare voices and players. Never a line or its id.
     */
    const val PROPERTY = "coach_voice"
    const val VOICE_PROPERTY = "coach_voice_id"
    const val FOR_PROPERTY = "coach_for"

    private val main = Handler(Looper.getMainLooper())
    private var context: Context? = null
    private var who: (() -> Profile)? = null
    internal var prefs: Prefs? = null
        private set
    private var mic: MicInput? = null
    private var voice: Voice? = null
    private var brain = CoachBrain(bags = com.bigpapituna.sharpears.engine.praise.Praise.bags)
    private val banks = HashMap<String, CoachBank>()
    private var voiceList: List<CoachVoice>? = null

    /** [atPause]: a held reaction let go at a pause in the try (2.19.0): it may start while the mic listens (deaf for it). */
    private class Pending(val line: CoachLine, val voice: String, val moment: Moment, val overlay: Boolean, val turn: ExtraTurn,
                          val askedAt: Long = SystemClock.uptimeMillis(), val atPause: Boolean = false)
    private var pending: Pending? = null
    /** 2.19.0: the reaction asked mid-try, held for the next pause (CoachHold); [lastKey] is the player's last key. */
    private val reaction = CoachHold<Pending>()
    private var lastKey = 0L
    /** The line loading or playing in [clips]. */
    private var playing: Pending? = null
    private var chimeUntil = 0L
    private val waiters = ArrayList<() -> Unit>()

    /** Words the overlay shows (lines with no bubble of their own), [seq] counting up so the same words twice both show. */
    data class Caption(val seq: Int, val text: String, val ms: Long)
    val caption = mutableStateOf<Caption?>(null)
    private var seq = 0

    /** 2.17 (M3): lines held (a profile's first lesson until a step is passed): none plays or waits. */
    private var held = false


    private fun now() = SystemClock.uptimeMillis()

    fun open(context: Context, who: () -> Profile, prefs: Prefs, mic: MicInput, voice: Voice) {
        hush()
        this.context = context.applicationContext
        VoicePacks.root = context.filesDir
        // 2.36.0: a pack the host has a newer version of comes down again on Wi-Fi (the breath-fixed voices), once a start.
        // cook-audit (lines audit): only for a grown-up the coach is offered to (CoachGate.offered, the profile wall); a kid's
        // profile never fetches or swaps a coach pack. The first grown-up opened in the process checks then.
        val app = context.applicationContext
        if (CoachGate.offered(who())) VoicePacks.checkForUpdates { com.bigpapituna.sharpears.data.Network.unmetered(app) }
        else Log.d(TAG, "coach: voice packs not checked (a kid's profile)")
        com.bigpapituna.sharpears.audio.Narration.register(CoachAudio)
        this.who = who
        this.prefs = prefs
        this.mic = mic
        this.voice = voice
        brain = CoachBrain(bags = com.bigpapituna.sharpears.engine.praise.Praise.bags)
        on()
    }

    fun close() = hush()

    /** The Encouragement in force for the profile open (the Plain look reads as Off). */
    private fun frequency(): CheerFrequency {
        val p = who?.invoke() ?: return CheerFrequency.OFF
        val pr = prefs ?: return CheerFrequency.OFF
        return PlainLook.cheerFrequency(PlainLook.on(p.audience, pr.plainLook), pr.cheerFrequency)
    }

    /** The voices this build has (a folder with a voice.json under assets/coach), in Settings' order; read once. */
    fun voices(): List<CoachVoice> = voiceList ?: context?.let { c ->
        val found = c.assets.list("coach").orEmpty().mapNotNull { dir ->
            runCatching { CoachVoice.parse(c.assets.open("coach/$dir/voice.json").reader(Charsets.UTF_8).use { it.readText() }) }.getOrNull()
                ?.takeIf { it.id == dir }
        }
        CoachVoice.sorted(found).also { voiceList = it; Log.d(TAG, "coach: voices ${it.joinToString { v -> v.id }}") }
    }.orEmpty()

    /** The voice that plays for the profile open (CoachGate.voiceOf), or null for Off. */
    private fun voice(): String? = CoachGate.voiceOf(prefs?.extraString(CoachGate.KEY), voices().map { it.id })

    /** How the coach talks to the player open: "w", "m", or null (unset: only the lines for anyone). */
    private fun forWho(): String? = CoachGate.forOf(prefs?.extraString(CoachGate.FOR_KEY))

    /** heat-dial: the profile's Heat setting (CoachGate.heatOf: Flirty when never set), read at every line. */
    private fun heatDial(): Int = CoachGate.heatOf(prefs?.extraString(CoachGate.HEAT_KEY))

    /**
     * heat-dial: the dial the app's bags draw at (Extras.dial): [heatDial] while the coach narrates for the profile open
     * (CoachGate.narrates: a grown-up, a voice chosen, the Plain look off; not hushed by Only with headphones), else null.
     */
    fun dial(): Int? {
        val p = who?.invoke() ?: return null
        val pr = prefs ?: return null
        if (!CoachGate.narrates(p, voice(), PlainLook.on(p.audience, pr.plainLook)) || speakerHushed(pr)) return null
        return heatDial()
    }

    /**
     * 2.31.0 gate (Extras.coachOn): the coach is on for the profile open (CoachGate.narrates: a grown-up, a voice chosen, the
     * Plain look off), heard now or hushed by Only with headphones: where Cooking together is offered and kept.
     */
    fun coachOn(): Boolean {
        val p = who?.invoke() ?: return false
        val pr = prefs ?: return false
        return CoachGate.narrates(p, voice(), PlainLook.on(p.audience, pr.plainLook))
    }

    /** heat-dial: assets/coach/heat.json (HeatMap), read once; a bad file logs and counts every line as 2. */
    private var heatMap: Map<String, Int>? = null
    private fun heats(): Map<String, Int> = heatMap ?: context?.let { c ->
        runCatching { HeatMap.parse(c.assets.open(HeatMap.FILE).reader(Charsets.UTF_8).use { it.readText() }) }
            .onFailure { Log.w(TAG, "coach: ${it.message}") }.getOrDefault(emptyMap()).also { heatMap = it }
    }.orEmpty()

    /** heat-dial: [line]'s heat in heat.json, by the line itself (an id) or its SpokenCatalog key; null: not listed. */
    fun heat(line: String): Int? = heats().let { it[line] ?: it[com.bigpapituna.sharpears.engine.SpokenCatalog.key(line)] }

    /**
     * Lines play now for the profile open: CoachGate.on, asked of the profile as it is now (a kid, a big kid: never). Keeps the
     * tester's three super properties up to date (Tester.extra sends only a change).
     */
    fun on(): Boolean {
        val p = who?.invoke()
        val pr = prefs
        val v = voice()
        val on = p != null && pr != null && !speakerHushed(pr) && PlainLook.on(p.audience, pr.plainLook).let { plain ->
            CoachGate.on(p, v, PlainLook.cheerFrequency(plain, pr.cheerFrequency), plain)
        }
        Tester.extra(PROPERTY, on)
        Tester.extra(VOICE_PROPERTY, if (on && v != null) v else CoachGate.OFF)
        Tester.extra(FOR_PROPERTY, CoachGate.forProperty(prefs?.extraString(CoachGate.FOR_KEY)))
        return on
    }

    /** 2.24: "Only with headphones" is on and none are in: the coach says nothing (the normal voice narrates). */
    private fun speakerHushed(pr: Prefs): Boolean = pr.extraFlag(VoiceNotes.PHONES_KEY) == true && !Stage.headphones()

    /**
     * 2.24: a voice note the coach left, its [caption] and the file to play; heat-dial: [after], the place the next pick walks
     * on from once it is given (VoiceNotes.AT_KEY).
     */
    data class Note(val caption: String, val path: String, val voiceName: String, val after: Int? = null)
    /** notes.json's {key, caption, heat?}: the key, the caption and the heat (its own, else heat.json's, else 2). */
    private var notes: List<Triple<String, String, Int>>? = null

    /**
     * The note a finish would give now (VoiceNotes.pick at the Heat setting: in order, passing over the ones the dial does not
     * draw), or null: no voice, the Plain look, or the voice has not recorded it.
     */
    fun peekNote(): Note? {
        val pr = prefs ?: return null
        val v = voice() ?: return null
        val c = context ?: return null
        val list = notes ?: runCatching {
            (com.bigpapituna.sharpears.engine.MiniJson.read(c.assets.open("coach/notes.json").reader(Charsets.UTF_8).use { it.readText() }) as List<*>)
                .map { e -> (e as Map<*, *>).let { m ->
                    val key = m["key"] as String
                    Triple(key, m["caption"] as String, com.bigpapituna.sharpears.engine.praise.Heat.field(m["heat"]) { error("notes.json: $key: $it") }
                        ?: heats()[key] ?: com.bigpapituna.sharpears.engine.praise.Heat.DEFAULT)
                } }
        }.onFailure { Log.w(TAG, "coach: ${it.message}") }.getOrDefault(emptyList()).also { notes = it }
        val given = pr.extraString(VoiceNotes.GIVEN_KEY)?.toIntOrNull() ?: 0
        val at = pr.extraString(VoiceNotes.AT_KEY)?.toIntOrNull() ?: given
        val (i, after) = VoiceNotes.pick(given, list.map { it.third }, heatDial(), at) { narration(list[it].first) != null } ?: return null
        val path = narration(list[i].first) ?: return null
        return Note(list[i].second, path, voices().firstOrNull { it.id == v }?.name ?: v, after)
    }

    /** cook-notes: the kitchen's notes (assets/coach/cook_notes.json, CookNotes.parse), read once; a bad file logs and gives none. */
    private var cookNoteList: List<CookNote>? = null
    private fun cookNotes(): List<CookNote> = cookNoteList ?: context?.let { c ->
        runCatching { CookNotes.parse(c.assets.open(CookNotes.FILE).reader(Charsets.UTF_8).use { it.readText() }) }
            .onFailure { Log.w(TAG, "coach: ${it.message}") }.getOrDefault(emptyList()).also { cookNoteList = it }
    }.orEmpty()

    /** cook-step (Extras.coachName): the voice's first name, "Liam" of "Liam (American)", when the coach is on; else null. */
    fun coachName(): String? = if (!coachOn()) null else voiceName().substringBefore(" (").trim().takeIf { it.isNotEmpty() }

    private fun voiceName(): String = voice()?.let { v -> voices().firstOrNull { it.id == v }?.name ?: v }.orEmpty()

    /** [n] as the voice open says it (the player's version, CoachGate.narrationOf) with its words, or null: not recorded. */
    private fun noteOf(n: CookNote, evenHushed: Boolean): Note? {
        val path = course(n.key, evenHushed) ?: return null
        return n.captionOf(path.substringAfterLast('/'))?.let { Note(it, path, voiceName()) }
    }

    /**
     * cook-notes: the note the cook finished at [at] earned (CookNoteBook.earn: once a cook, a milestone first, else the
     * sequence), or null: the coach does not narrate the kitchen now (narratesCooking: a grown-up, a voice with the kitchen
     * recorded, the Plain look off, not hushed), or no note left that the voice has recorded.
     */
    fun cookNote(kitchen: com.bigpapituna.sharpears.data.KitchenStore, at: Long): Note? {
        if (!narratesCooking()) return null
        val notes = cookNotes()
        val key = CookNoteBook(kitchen.book).earn(at, notes, { narration(it) != null }, heatDial(), heats()) ?: return null
        Log.d(TAG, "coach: cook note $key for the cook at $at")
        return notes.firstOrNull { it.key == key }?.let { noteOf(it, evenHushed = false) }
    }

    /** cook-notes: the Cookbook's "Voice notes": the notes earned that the voice has recorded, newest first, with their day. */
    class CookShelf(val notes: List<Pair<EarnedNote, Note>>, val next: Boolean, val hushed: Boolean)

    /** The shelf now, or null: the coach does not narrate the kitchen (Only with headphones aside) or has none of its notes recorded. */
    fun cookShelf(kitchen: com.bigpapituna.sharpears.data.KitchenStore): CookShelf? {
        val pr = prefs ?: return null
        if (course(com.bigpapituna.sharpears.engine.SpokenCatalog.key(com.bigpapituna.sharpears.engine.cooking.COOK_ALONG), evenHushed = true) == null) return null
        val notes = cookNotes()
        if (notes.none { course(it.key, evenHushed = true) != null }) return null
        val book = CookNoteBook(kitchen.book)
        val listed = book.earned().mapNotNull { e -> notes.firstOrNull { it.key == e.key }?.let { noteOf(it, evenHushed = true) }?.let { e to it } }
        val next = book.next(notes, { course(it, evenHushed = true) != null }, heatDial(), heats())
        return if (listed.isEmpty() && !next) null else CookShelf(listed, next, speakerHushed(pr))
    }

    /** cook-notes: a dish's lesson finish gives way to its finish screen's note: the coach narrates the kitchen with one recorded. */
    fun cookNotesHere(): Boolean = narratesCooking() && cookNotes().any { narration(it.key) != null }

    /**
     * [n] was given: the next finish gives the next one. The count stays the real number given (a note that names one comes at
     * it); 2.31.0 gate: the walk's place goes past the ones its pick passed over.
     */
    fun noteGiven(n: Note) {
        prefs?.let {
            it.setExtraString(VoiceNotes.GIVEN_KEY, ((it.extraString(VoiceNotes.GIVEN_KEY)?.toIntOrNull() ?: 0) + 1).toString())
            n.after?.let { a -> it.setExtraString(VoiceNotes.AT_KEY, a.toString()) }
        }
    }

    /**
     * Plays [n] now, asked by a tap: whatever the coach or the voice says stops first. 2.30.0: while it plays the coach is busy
     * (no line of its own starts) and Voice.extraTalking is true, so a cook's timer line at the finish waits for its end
     * (CookSession) instead of talking over it.
     */
    fun playNote(n: Note, started: () -> Unit, ended: () -> Unit) {
        val c = context ?: return
        hush()
        voice?.stop()
        val player = clipPlayer(c)
        Log.d(TAG, "coach: voice note ${n.path}")
        val token = Any()
        note = token
        voice?.extraTalking?.value = true
        player.play(n.path, started = { com.bigpapituna.sharpears.ui.CandleState.speaking.value = true; started() },
            ended = {
                com.bigpapituna.sharpears.ui.CandleState.speaking.value = false
                if (note === token) { note = null; settle() }
                ended()
            })
    }

    /** 2.30.0: the voice note playing ([playNote]'s), or null. */
    private var note: Any? = null

    /** 2.24: the Candlelight look for [p] (MainActivity's LocalCandle): a voice chosen for a grown-up, the Plain look off. */
    fun candle(p: Profile, pr: Prefs): Boolean =
        CoachGate.narrates(p, CoachGate.voiceOf(pr.extraString(CoachGate.KEY), voices().map { it.id }), PlainLook.on(p.audience, pr.plainLook))

    private val busy get() = pending != null || playing != null || note != null

    private fun bank(): CoachBank? {
        val v = voice() ?: return null
        banks[v]?.let { return it }
        if (!ready(v)) return null                // 2.20: a voice whose pack is not in yet has only its greetings in the APK
        val c = context ?: return null
        // 2.20: a downloaded pack's bank first (VoicePacks), then the APK's.
        val f = VoicePacks.path("coach/$v/lines.json")
        return runCatching { CoachBank.parse(if (f.startsWith("/")) java.io.File(f).readText() else c.assets.open(f).reader(Charsets.UTF_8).use { it.readText() }) }
            .onFailure { Log.w(TAG, "coach: the bank of $v did not load", it) }.getOrNull()?.also { banks[v] = it }
    }

    /**
     * A moment whose words the screen's bubble shows now (a cheer pop, the step pop's line): the words and how long to show
     * them, or null (the screen's own). It must be able to play at once: nothing else of the coach's waiting or playing, the
     * voice quiet (unless it starts [afterMs] later, the step pop's line after its chime).
     */
    fun line(m: Moment, count: Int?, afterMs: Long): ExtraLine? {
        if (!on() || busy || held) return null
        if (afterMs == 0L && voice?.speaking?.value == true) return null
        // 2.18.3: never over the mic listening on the speaker (the player's turn): the bubble keeps the pup's words.
        // 2.19.0: the coach's line for it is held for the next pause (holdReaction), not dropped.
        if (afterMs == 0L && !mayStartNow()) { holdReaction(m, count); return null }
        // 2.19.0: a reaction held from the try takes the moment's place when it says as much (the step's end: always).
        reaction.claim(CoachHold.rank(m), now())?.let { h ->
            Log.d(TAG, "coach: ${h.line.id} (${h.moment.name.lowercase()}, held ${now() - h.askedAt} ms) said for ${m.name.lowercase()}")
            queue(Pending(h.line, h.voice, h.moment, overlay = false,
                ExtraTurn(startAt = now() + afterMs, waitMs = CoachSound.SHOWN_WAIT_MS, outlastsTheVoice = false), h.askedAt))
            return ExtraLine(h.line.caption, CoachSound.showMs(h.line.ms))
        }
        val b = bank() ?: return null
        val l = brain.pick(m, count, now(), frequency(), b, forWho(), heatDial(), heats()) ?: return null
        queue(Pending(l, voice()!!, m, overlay = false, ExtraTurn(startAt = now() + afterMs, waitMs = CoachSound.SHOWN_WAIT_MS, outlastsTheVoice = false)))
        return ExtraLine(l.caption, CoachSound.showMs(l.ms))
    }

    /**
     * 2.19.0: a moment in the middle of a try, the mic listening on the speaker: its line is picked now (the waits and caps
     * count it) and held for the next pause (CoachHold: quiet for 1.5 s, or the step's end), at most one, 8 s at most.
     */
    private fun holdReaction(m: Moment, count: Int?) {
        val b = bank() ?: return
        val l = brain.pick(m, count, now(), frequency(), b, forWho(), heatDial(), heats()) ?: return
        val p = Pending(l, voice()!!, m, overlay = true, ExtraTurn(startAt = now(), waitMs = 0L, outlastsTheVoice = false))
        val before = reaction.item
        if (!reaction.offer(p, CoachHold.rank(m), now())) { Log.d(TAG, "coach: ${m.name.lowercase()} ${l.id} not held, ${before?.line?.id} says more"); return }
        Log.d(TAG, "coach: ${m.name.lowercase()} ${l.id} held for a pause (the mic listens on the speaker)" +
            (before?.let { ", replaces ${it.line.id}" } ?: ""))
        main.removeCallbacks(pause)
        main.postDelayed(pause, PAUSE_POLL_MS)
    }

    /** The player struck a key (a right one or not): the held reaction waits for a pause after it. */
    fun heard() { lastKey = now() }

    private val pause = Runnable { pausePoll() }

    private fun pausePoll() {
        if (reaction.item == null) return
        if (!on()) { reaction.clear(); return }
        // Something of the coach's, the voice or the chime first (the pause starts after them); the line still goes stale.
        val turnTaken = busy || voice?.talkingOrAboutTo == true || now() < chimeUntil
        val (next, h) = reaction.next(now(), lastKeyMs = if (turnTaken) now() else lastKey)
        when (next) {
            CoachHold.Next.STALE -> Log.d(TAG, "coach: ${h!!.line.id} dropped, no pause within ${CoachHold.STALE_MS} ms")
            CoachHold.Next.SPEAK -> {
                Log.d(TAG, "coach: ${h!!.line.id} said at a pause, held ${now() - h.askedAt} ms")
                queue(Pending(h.line, h.voice, h.moment, overlay = true,
                    ExtraTurn(startAt = now(), waitMs = CoachSound.SHOWN_WAIT_MS, outlastsTheVoice = true), h.askedAt, atPause = true))
            }
            else -> main.postDelayed(pause, PAUSE_POLL_MS)
        }
    }

    /** A moment with no bubble of its own: the line plays when the voice and the chime allow (CoachSound.WAIT_MS at most), its words in the overlay. */
    fun say(m: Moment) {
        if (!on() || busy || held) return
        // 2.19.0: asked mid-try (the mic on the speaker), the line is held for the next pause instead of a 1.2 s wait.
        if (!mayStartNow()) return holdReaction(m, null)
        reaction.claim(CoachHold.rank(m), now())?.let { h ->
            Log.d(TAG, "coach: ${h.line.id} (${h.moment.name.lowercase()}, held ${now() - h.askedAt} ms) said for ${m.name.lowercase()}")
            return queue(Pending(h.line, h.voice, h.moment, overlay = true,
                ExtraTurn(startAt = now(), waitMs = CoachSound.WAIT_MS, outlastsTheVoice = true), h.askedAt))
        }
        val b = bank() ?: return
        val l = brain.pick(m, null, now(), frequency(), b, forWho(), heatDial(), heats()) ?: return
        queue(Pending(l, voice()!!, m, overlay = true,
            ExtraTurn(startAt = now(), waitMs = CoachSound.waitMs(overlay = true, inTurn = false), outlastsTheVoice = true)))
    }

    /** 2.18.3: a line may start now: the mic is not listening through the phone's speaker (CoachSound.mayStart). */
    private fun mayStartNow(): Boolean = CoachSound.mayStart(mic?.listening == true, Stage.headphones())

    /** Each voice's course narration files (assets/coach/<voice>/course), listed once; read on the voice's worker thread too. */
    private val courseFiles = java.util.concurrent.ConcurrentHashMap<String, Set<String>>()

    /**
     * A spoken line's narration in the coach's voice for the profile open, as an asset path, or null (the normal voice):
     * CoachGate.narrates (a grown-up with a voice chosen, the Plain look off), and the file there (CoachGate.narrationOf).
     */
    fun narration(key: String): String? = course(key, evenHushed = false)

    /** [narration], or with [evenHushed] the file even while Only with headphones keeps the speaker quiet (the Cookbook's list). */
    private fun course(key: String, evenHushed: Boolean): String? {
        val p = who?.invoke() ?: return null
        val pr = prefs ?: return null
        val v = voice() ?: return null
        if (!CoachGate.narrates(p, v, PlainLook.on(p.audience, pr.plainLook)) || (!evenHushed && speakerHushed(pr))) return null
        if (context == null) return null
        val files = bundled(v)
        // 2.20: the downloaded pack's course first (filesDir/coach/<voice>/course, an absolute path), then the APK's.
        // heat-dial: the line's sweet or spicy take at Sweet or Spicy, when the voice has it (CoachGate.narrationOf).
        // cook-audio: then the takes downloaded from the media host (CoachAudio: the APK's copy wins when both have it).
        return VoicePacks.narration(key, forWho(), v, files, heatDial(), CoachAudio.local(CookAudio.folder(v)))
    }

    /** [v]'s bundled course folder's names (assets/coach/<voice>/course), listed once; empty before the app's context is set. */
    internal fun bundled(v: String): Set<String> {
        val c = context ?: return emptySet()
        // 2.19.0 (B-02): a short listing is checked file by file (AssetIndex), never a line in the pup's voice by mistake.
        return courseFiles.getOrPut(v) {
            com.bigpapituna.sharpears.engine.voice.AssetIndex({ c.assets.list("coach/$v/course").orEmpty().toList() },
                { n -> c.assets.open("coach/$v/course/$n").close(); true }, { Log.w(TAG, "coach: the $v listing missed $it; found on disk") })
                .also { it.prime() }
        }
    }

    /**
     * cook-audio: who a recipe's takes are fetched for now (the voice, how it talks to the player, the Heat), or null: the coach
     * is not on for a grown-up (CookAudio.mayFetch, CoachGate.narrates: never for a kid or a big kid, Off or the Plain look). The
     * only door to a download (CoachAudio.token: the narration queue asks it before a unit and before each take).
     */
    internal fun fetchFor(): AudioFor? {
        val p = who?.invoke() ?: return null
        val pr = prefs ?: return null
        val v = voice()
        if (v == null || !CookAudio.mayFetch(p, v, PlainLook.on(p.audience, pr.plainLook))) return null
        return AudioFor(v, forWho(), heatDial())
    }

    /**
     * 2.27.2: the coach narrates the kitchen for the profile open now: [narration]'s checks, and his voice has the cooking lesson's
     * own line recorded (Liam's; a voice whose pack holds piano's only, or is not downloaded yet, leaves it to the normal voice).
     */
    fun narratesCooking(): Boolean =
        narration(com.bigpapituna.sharpears.engine.SpokenCatalog.key(com.bigpapituna.sharpears.engine.cooking.COOK_ALONG)) != null

    /**
     * 2.20: [voice] can talk on this phone: its pack is downloaded (VoicePacks), or the APK has its course folder and bank
     * (Liam's); else it says nothing (the normal voice narrates) and the picker offers the download. The APK's answer is read once per voice.
     */
    fun ready(voice: String): Boolean = VoicePacks.ready(voice) || shipped.getOrPut(voice) {
        val c = context ?: return false
        "course" in c.assets.list("coach/$voice").orEmpty() || c.assets.list("coach/$voice/course").orEmpty().isNotEmpty()
    }
    private val shipped = HashMap<String, Boolean>()

    /** 2.20: the voice's pack came in: its bank and course are read again from it. */
    fun packIn(voice: String) { banks.remove(voice); courseFiles.remove(voice) }

    /** 2.20: the picker's preview of [voice], a greeting of five seconds at most from its bank (the start_* lines stay in the APK). */
    fun preview(voice: String) {
        val c = context ?: return
        val player = clipPlayer(c)
        if (playing != null) return
        val id = runCatching { CoachBank.parse(c.assets.open("coach/$voice/lines.json").reader(Charsets.UTF_8).use { it.readText() }) }
            .getOrNull()?.preview()?.id ?: return
        Log.d(TAG, "coach: preview $voice/$id")
        player.play("coach/$voice/$id.ogg", started = {}, ended = {})
    }

    fun stepBegan() = brain.stepBegan()

    /** Runs [then] once no line waits or plays (at once when none does): the step's own voice line after the coach's. */
    fun afterLine(then: () -> Unit) { if (!busy) then() else waiters += then }

    /** The step pop's chime sounds for [ms]: a line playing stops, a line waiting waits it out. */
    fun chime(ms: Long) {
        chimeUntil = now() + ms
        if (playing != null) { Log.d(TAG, "coach: stopped for the step pop's chime"); clips?.stop() }
    }

    /** 2.17 (M3): hold every line (none plays or waits) or let them go again; holding stops what plays. */
    fun hold(on: Boolean) {
        if (held == on) return
        held = on
        Log.d(TAG, if (on) "coach: held until a step is passed" else "coach: free to talk")
        if (on) hush()
    }

    /** Everything stops: the line playing, the one waiting, its words. What waited on the line goes on now. */
    fun hush() {
        main.removeCallbacks(tick)
        main.removeCallbacks(pause)
        reaction.clear()
        pending = null
        clips?.stop()
        caption.value = null
        settle()
    }

    private fun queue(p: Pending) {
        pending = p
        voice?.extraTalking?.value = true
        main.removeCallbacks(tick)
        main.post(tick)
    }

    private val tick = Runnable { step() }

    /**
     * 2.18 (bug 1): the turn is the speaking policy's rule (engine/voice ExtraTurn): an overlay line (the finish's stars) waits
     * the voice out however long Liam narrates, then plays; a bubble line keeps its short wait; a page moving on hushes it.
     */
    private fun step() {
        val p = pending ?: return
        val t = now()
        when (p.turn.next(t, voiceTalking = voice?.talkingOrAboutTo == true, blocked = t < chimeUntil || playing != null || (!p.atPause && !mayStartNow()))) {
            ExtraTurn.Next.DROP -> { Log.d(TAG, "coach: ${p.line.id} dropped, no quiet moment${if (!mayStartNow()) " (the mic listens on the speaker)" else ""}"); pending = null; settle() }
            ExtraTurn.Next.WAIT -> main.postDelayed(tick, POLL_MS)
            ExtraTurn.Next.GO -> { pending = null; play(p) }
        }
    }

    /** The clip player the voice uses too (audio/ClipPlayer.kt), one line at a time. */
    private var clips: ClipPlayer? = null
    /**
     * cook-audit: the coach's clip player, made once: a call or an alarm (its audio focus lost) or, with "Only with headphones"
     * on, headphones coming out stop the line and hush the coach (nothing it queued plays on through the speaker).
     */
    private fun clipPlayer(c: Context): ClipPlayer = clips ?: ClipPlayer(c).also { p ->
        p.onInterrupted = { why -> Log.d(TAG, "coach: $why, hushed"); main.post { hush() } }
        p.stopWhenUnplugged = ::phonesOnly
        clips = p
    }

    /** cook-audit: "Only with headphones" (VoiceNotes.PHONES_KEY) is on for the profile open. */
    fun phonesOnly(): Boolean = prefs?.extraFlag(VoiceNotes.PHONES_KEY) == true

    private fun play(p: Pending) {
        val c = context ?: return settle()
        val player = clipPlayer(c)
        playing = p
        player.play(VoicePacks.path("coach/${p.voice}/${p.line.id}.ogg"), started = { length ->
            if (playing !== p) return@play
            val lengthMs = length ?: p.line.ms
            val deafens = CoachSound.deafens(Stage.headphones())
            // 2.18: the Stage holds the mic deaf from now until exactly the line's end plus the room's ring, ducks the notes under
            // it (2.17) and shows "Listening again" after it (2.17), by its one rule (audio/Stage.kt).
            Stage.lineStarts(p, lengthMs, duck = true, cue = true)
            com.bigpapituna.sharpears.ui.CandleState.speaking.value = true
            if (p.overlay) caption.value = Caption(++seq, p.line.caption, CoachSound.showMs(lengthMs))
            Log.d(TAG, "coach: ${p.moment.name.lowercase()} ${p.voice}/${p.line.id} \"${p.line.caption}\" $lengthMs ms, sounds ${now() - p.askedAt} ms after it was asked, mic deaf " +
                if (deafens) "${CoachSound.deafMs(lengthMs, headphones = false)} ms" else "no (headphones)")
        }, ended = { finished -> done(p, finished) })
    }

    /** [p]'s line is over: played to its end ([finished]), failed, or cut short (the chime, a hush: no "Listening again"). */
    private fun done(p: Pending, finished: Boolean) {
        if (playing === p) {
            playing = null
            com.bigpapituna.sharpears.ui.CandleState.speaking.value = false
            if (!finished && !Stage.linePlaying(p)) Log.d(TAG, "coach: ${p.line.id} did not play")
            // The room's ring after the speaker stops, then "Listening again" when the mic listens (the Stage's, 2.18).
            Stage.lineEnds(p, StepPopRules.ROOM_TAIL_MS.toLong(), finished)
            if (!finished) caption.value = null
        }
        settle()
    }

    /** Nothing waits or plays: what waited on the line goes on (first, so a step never starts in the gap), then the voice's hold ends. */
    private fun settle() {
        if (busy) return
        val w = waiters.toList()
        waiters.clear()
        w.forEach { it() }
        if (!busy) voice?.extraTalking?.value = false
    }

    private const val POLL_MS = 50L
    private const val PAUSE_POLL_MS = 100L
}
