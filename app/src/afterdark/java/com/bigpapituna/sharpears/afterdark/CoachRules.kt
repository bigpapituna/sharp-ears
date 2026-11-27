package com.bigpapituna.sharpears.afterdark

import com.bigpapituna.sharpears.engine.MiniJson
import com.bigpapituna.sharpears.engine.cooking.Cookbook
import com.bigpapituna.sharpears.engine.cooking.Cooked
import com.bigpapituna.sharpears.engine.family.Profile
import com.bigpapituna.sharpears.engine.family.ProfileKind
import com.bigpapituna.sharpears.engine.lessons.CheerCoach
import com.bigpapituna.sharpears.engine.lessons.CheerFrequency
import com.bigpapituna.sharpears.engine.lessons.StepPopRules
import com.bigpapituna.sharpears.engine.praise.Heat
import com.bigpapituna.sharpears.extras.Moment
import java.time.LocalDate

/*
 * 2.16, the coach voice (CLAUDE.md "2.16 coach voice"): Roy's ElevenLabs banks, one per voice (157 lines each), a low, flirty
 * grown-up coach for consenting adults, talking to the player as a woman ("good girl") or a man ("good boy"). Everything about it lives in src/afterdark; this file is its rules, Android-free and tested on the JVM
 * (src/afterdark/test). The door (extras/Extras.kt here) plays what [CoachBrain] picks, only while [CoachGate.on] says so.
 */

/**
 * One recorded line: its file ("run5_03_w" is assets/coach/<voice>/run5_03_w.ogg), its bank, who it is for ([forWho]: "any",
 * or "w" / "m", the line said to a woman or to a man), the caption shown, its length. heat-dial: [heat] as lines.json writes it
 * (a line added with its heat), else null: assets/coach/heat.json's, else Heat.DEFAULT.
 */
data class CoachLine(val id: String, val moment: String, val forWho: String, val caption: String, val ms: Long, val heat: Int? = null)

/**
 * A voice: its folder under assets/coach ([id], the tester's `coach_voice_id`), the name Settings shows and where in the list
 * (assets/coach/<voice>/voice.json, written by scripts/coach_bank.py). The voices are whatever folders the build has: a new
 * folder is a new choice, no code change.
 */
data class CoachVoice(val id: String, val name: String, val order: Int) {
    companion object {
        fun parse(json: String): CoachVoice = (MiniJson.read(json) as Map<*, *>).let { m ->
            CoachVoice(m["id"] as String, m["name"] as String, (m["order"] as? Number)?.toInt() ?: 99)
        }
        /** The voices in the order Settings lists them (then by name). */
        fun sorted(voices: List<CoachVoice>) = voices.sortedWith(compareBy<CoachVoice> { it.order }.thenBy { it.name })
    }
}

/** A voice's bank, read from assets/coach/<voice>/lines.json (scripts/coach_bank.py writes it): the lines of each moment. */
class CoachBank(val lines: List<CoachLine>) {
    private val byMoment = lines.groupBy { it.moment }
    /** The lines of [moment] for a player who is [forWho] ("w" or "m"; null: not said, so only the lines for anyone). */
    fun of(moment: String, forWho: String? = null): List<CoachLine> = byMoment[moment].orEmpty().filter { it.forWho == ANY || it.forWho == forWho }

    /** 2.20: the voice picker's preview: the longest greeting for anyone of [PREVIEW_MS] at most, else the shortest line. */
    fun preview(): CoachLine? = of("start").filter { it.ms <= PREVIEW_MS }.maxByOrNull { it.ms } ?: lines.minByOrNull { it.ms }

    companion object {
        /** Every bank the recordings have, one or more lines each. */
        val MOMENTS = listOf("start", "run5", "run10", "run20", "run40", "run", "recovery", "halfway", "hard_passed", "steady",
            "focus5", "focus10", "focus15", "focus20", "focus30", "nudge", "step_passed", "mistake", "hard", "finish", "stars3",
            "stars2", "comeback", "streak", "goodnight")
        const val ANY = "any"
        const val PREVIEW_MS = 5_000L

        fun parse(json: String): CoachBank = CoachBank((MiniJson.read(json) as List<*>).map { e ->
            val m = e as Map<*, *>
            val id = m["id"] as String
            CoachLine(id, m["moment"] as String, (m["for"] as? String) ?: ANY, m["caption"] as String, (m["ms"] as Number).toLong(),
                Heat.field(m["heat"]) { throw IllegalArgumentException("lines.json: $id: $it") })
        })
    }
}

/**
 * The wall between the coach and anyone but a grown-up. It asks the profile's own kind and band (Profile.isKid, true for a
 * little kid and a big kid alike, and Profile.bigKid), never the kid skin (ui/family/KidsMode.kt's UI helper: the little kid's skin only,
 * false for a big kid). A kid or a big kid never sees the setting and never hears a line, whatever is stored (a grown-up
 * made a kid in Family keeps the value, unused). Off until a grown-up turns it on behind the parent gate.
 */
object CoachGate {
    /** Prefs key (the profile's own file, Prefs.extraString): the voice chosen (its folder), absent or "off" for Off. */
    const val KEY = "coachVoice"
    /** Prefs key: how the coach talks to the player, "w" (as a woman) or "m" (as a man); asked when it is turned on. */
    const val FOR_KEY = "coachFor"
    const val OFF = "off"
    /** Prefs key: the one-time notice was read and accepted on this profile. */
    const val NOTICE_KEY = "coachNotice"

    /** The setting is offered: a grown-up's profile only. */
    fun offered(p: Profile): Boolean = p.kind == ProfileKind.ADULT && !p.isKid && !p.bigKid

    /**
     * The voice that plays for [stored] (the folder saved, or null / "off") among the build's [voices]: the saved one, or the
     * first when the saved one is not in this build; null for Off, and with no voice in the build at all.
     */
    fun voiceOf(stored: String?, voices: List<String>): String? = when {
        stored.isNullOrBlank() || stored == OFF -> null
        stored in voices -> stored
        else -> voices.firstOrNull()
    }

    /**
     * 2.17 (audit M4): the third answer, "Just use my name": only the lines for anyone, and the course's lines with a woman's
     * and a man's take in the normal voice (as unset). Stored as [NAME].
     */
    const val NAME = "name"

    /** How the coach talks to the player: "w" or "m" as saved, else null (only the lines for anyone: unset, or [NAME]). */
    fun forOf(stored: String?): String? = stored?.takeIf { it == "w" || it == "m" }

    /** The question "How should your coach talk to you?" was answered: as a woman, as a man, or just by name. */
    fun answered(stored: String?): Boolean = stored == "w" || stored == "m" || stored == NAME

    /** The tester's `coach_for`: "w", "m", "name", or "unset". */
    fun forProperty(stored: String?): String = stored?.takeIf { answered(it) } ?: "unset"

    /**
     * Lines play: a grown-up ([offered]) who chose a [voice] (null: Off, the default), with Encouragement not Off ([frequency],
     * with the Plain look already folded in by PlainLook.cheerFrequency) and the Plain look off ([plain]).
     */
    fun on(p: Profile, voice: String?, frequency: CheerFrequency, plain: Boolean): Boolean =
        offered(p) && voice != null && frequency != CheerFrequency.OFF && !plain

    /**
     * The course is narrated in the coach's voice (the spoken guidance, not the cheers, so Encouragement does not matter): a
     * grown-up ([offered]) with a [voice] chosen and the Plain look off.
     */
    fun narrates(p: Profile, voice: String?, plain: Boolean): Boolean = offered(p) && voice != null && !plain

    /**
     * The narration's file for [key] in a voice's course folder ([files]): the player's own variant first, then the one for
     * anyone. heat-dial: at Sweet ([heat] 1) the sweet take "<key>_s.ogg" (the plain words, warmly) comes first, at Spicy the
     * spicy take "<key>_h.ogg", when the voice has it; else the ordinary one, as at Flirty.
     */
    fun narrationOf(key: String, forWho: String?, files: Set<String>, heat: Int = Heat.DEFAULT): String? =
        listOfNotNull(when (heat) { Heat.SWEET -> "${key}_s.ogg"; Heat.SPICY -> "${key}_h.ogg"; else -> null },
            forWho?.let { "${key}_$it.ogg" }, "$key.ogg").firstOrNull { it in files }

    /** heat-dial: Prefs key (the profile's own file, beside [KEY]): how forward the coach is, one of [HEATS]; absent is Flirty. */
    const val HEAT_KEY = "coachHeat"
    /** What is stored for heat 1, 2 and 3. */
    val HEATS = listOf("sweet", "flirty", "spicy")

    /** The dial for [stored] (Heat: 1 Sweet, 2 Flirty, 3 Spicy): Flirty, today's tone, when never set or unknown. */
    fun heatOf(stored: String?): Int = HEATS.indexOf(stored).takeIf { it >= 0 }?.plus(1) ?: Heat.DEFAULT

    /** What [heat] is stored as. */
    fun heatWord(heat: Int): String = HEATS[heat.coerceIn(Heat.RANGE) - 1]
}

/**
 * heat-dial: the heat of the lines already written, assets/coach/heat.json: {"<line id or SpokenCatalog key>": 1 | 2 | 3}.
 * A line id is a bank line's (lines.json, "run5_03_w") or a wait moment's ("quiz-steak-rest"); a key is the 16 hex digits of
 * a spoken line's words (a pace line, a yes chef line, a voice note's key). A line not listed is 2 (Heat.DEFAULT); a line whose
 * own file writes its heat (lines.json, play.json, notes.json, cook_notes.json "heat") keeps its own. docs/heat-content.md.
 */
object HeatMap {
    const val FILE = "coach/heat.json"
    private val ID = Regex("[a-z0-9]+([_-][a-z0-9]+)*")

    /** The file, strictly: an object of ids or keys to 1, 2 or 3; anything else throws, naming the entry. */
    fun parse(text: String): Map<String, Int> {
        val m = MiniJson.read(text) as? Map<*, *> ?: throw IllegalArgumentException("heat.json: not an object")
        return m.entries.associate { (k, v) ->
            val id = k as String
            if (!ID.matches(id)) throw IllegalArgumentException("heat.json: \"$id\" is not a line id or key")
            id to (Heat.field(v) { throw IllegalArgumentException("heat.json: $id: $it") } ?: throw IllegalArgumentException("heat.json: $id: no heat"))
        }
    }
}

/**
 * Which lines a moment draws from, and when a line may play. Two kinds of moment: a play moment (the cheer pops' triggers, a
 * wrong key, a hint) keeps Encouragement's wait between lines and its cap a minute ([CheerCoach.gapMs] for a grown-up,
 * [CheerCoach.perMinute]); an event (a lesson's first playing step and its finish, the stars, a step passed, the comeback card,
 * Done for today) happens once where it happens, so it has no wait, but it counts toward the next play moment's.
 */
object CoachMoments {
    /** The events: no wait before them. */
    val EVENTS = setOf(Moment.START, Moment.STEP_PASSED, Moment.FINISH, Moment.STARS3, Moment.STARS2, Moment.COMEBACK, Moment.STREAK, Moment.GOODNIGHT)

    /** The focus minutes that have their own lines; any other (25, 35, ...) keeps the cheer pop's words. */
    val FOCUS_MINUTES = setOf(5, 10, 15, 20, 30)

    /**
     * 2.39.0 (Roy: between lesson scenes Liam's tone jumps around): the moments inside a lesson's flow, between one scene or try
     * and the next. They draw only from the soft lines ([steady]): not the livelier tone takes (2.25.0, ids "<moment>_tNN", playful
     * or proud). The bigger moments (start, finish, stars, streak, halfway, hard_passed, comeback, goodnight, focus) keep them.
     */
    val IN_FLOW = setOf(Moment.STEP_PASSED, Moment.MISTAKE, Moment.NUDGE, Moment.HARD, Moment.STEADY, Moment.RECOVERY, Moment.RUN)

    /** [l] is one of 2.25.0's livelier tone takes: its id is its bank's name, "_t" and a number ("step_passed_t03", "run5_t02_w"). */
    fun toneTake(l: CoachLine): Boolean = l.id.startsWith(l.moment + "_t") && l.id.getOrNull(l.moment.length + 2)?.isDigit() == true

    /**
     * The lines [m] draws from [pool]: an [IN_FLOW] moment's without the tone takes (the heat takes, "_hNN", stay: the dial draws
     * them as before), unless that leaves none; any other moment's all of them.
     */
    fun steady(m: Moment, pool: List<CoachLine>): List<CoachLine> =
        if (m !in IN_FLOW) pool else pool.filterNot(::toneTake).ifEmpty { pool }

    /**
     * The bank for [m]: a run of 20 or 40 always says its number; 5 and 10 roll ([numbered]) between their number and the plain
     * run lines, as the cheer pops do (CheerCoach.pool), so the plain ones are heard too; a run with another count is plain. A
     * focus pop names its minutes (null when none are recorded for them).
     */
    fun bankOf(m: Moment, count: Int?, numbered: Boolean): String? = when (m) {
        Moment.RUN -> when (count) {
            20, 40 -> "run$count"
            5, 10 -> if (numbered) "run$count" else "run"
            else -> "run"
        }
        Moment.FOCUS -> count?.takeIf { it in FOCUS_MINUTES }?.let { "focus$it" }
        else -> m.name.lowercase()
    }
}

/**
 * The coach's choices, deterministic for a seed: which line, if any, a moment gets now. Off with Encouragement Off; a play
 * moment waits [CheerCoach.gapMs] (15 s, 30 s with Less) after the last line and keeps to [CheerCoach.perMinute] (four, two
 * with Less) in any minute; a wrong key or a failed try ([Moment.MISTAKE], the sparing one) at most once a step, a hint or a
 * second failed try ([Moment.HARD]) once a step. QA praise pass: each bank (and the player's variant) is a shuffle bag
 * ([com.bigpapituna.sharpears.engine.praise.PraiseBags]): every line of it before any repeats, never the same twice in a row,
 * and the history kept across lessons and app restarts (the host hands the app's own bags; a test gets its own).
 */
class CoachBrain(seed: Long = System.nanoTime(), bags: com.bigpapituna.sharpears.engine.praise.PraiseBags? = null) {
    private val random = java.util.Random(seed)
    private val bags = bags ?: com.bigpapituna.sharpears.engine.praise.PraiseBags(random)
    private val recent = ArrayDeque<String>()
    private val times = ArrayDeque<Long>()
    private var lastMs: Long? = null
    private var mistakeThisStep = false
    private var hardThisStep = false

    /** The last [RECENT] ids played, newest last (tests). */
    val played: List<String> get() = recent.toList()

    /** A step, a try or a run began: a wrong key and a hint may have their line again. */
    fun stepBegan() { mistakeThisStep = false; hardThisStep = false }

    /** Whether [m] may have a line at [nowMs] (the waits and caps), before a line is picked. */
    fun allowed(m: Moment, nowMs: Long, frequency: CheerFrequency): Boolean {
        if (frequency == CheerFrequency.OFF) return false
        if (m == Moment.MISTAKE && mistakeThisStep) return false
        if (m == Moment.HARD && hardThisStep) return false
        if (m in CoachMoments.EVENTS) return true
        while (times.isNotEmpty() && nowMs - times.first() >= 60_000) times.removeFirst()
        if (lastMs?.let { nowMs - it < CheerCoach.gapMs(kid = false, frequency) } == true) return false
        return times.size < CheerCoach.perMinute(frequency)
    }

    /**
     * The line for [m] now for a player who is [forWho] (null: none allowed, or none recorded for it), recorded as played.
     * heat-dial: drawn at [dial] (null: every line, as before), each line's heat its own, else [heats]' (heat.json), else 2.
     */
    fun pick(m: Moment, count: Int?, nowMs: Long, frequency: CheerFrequency, bank: CoachBank, forWho: String? = null,
             dial: Int? = null, heats: Map<String, Int> = emptyMap()): CoachLine? {
        if (!allowed(m, nowMs, frequency)) return null
        val name = CoachMoments.bankOf(m, count, numbered = random.nextBoolean())
        // 2.39.0: a moment inside a lesson's flow keeps to the soft lines (CoachMoments.steady); the bag's key is the same, so
        // its round and history carry on (PraiseBags tracks the lines of the pool it is handed).
        val pool = CoachMoments.steady(m, name?.let { bank.of(it, forWho) }.orEmpty())
        if (pool.isEmpty()) return null
        val heat = pool.associate { it.id to (it.heat ?: heats[it.id] ?: Heat.DEFAULT) }
        val id = bags.heated("coach.$name.${forWho ?: "-"}", pool.map { it.id }, dial) { heat.getValue(it) }
        val line = pool.first { it.id == id }
        recent.addLast(line.id); while (recent.size > RECENT) recent.removeFirst()
        times.addLast(nowMs); lastMs = nowMs
        if (m == Moment.MISTAKE) mistakeThisStep = true
        if (m == Moment.HARD) hardThisStep = true
        return line
    }

    companion object {
        const val RECENT = 6
    }
}

/** How a line plays round the microphone and the other sounds. */
object CoachSound {
    /**
     * The step pop chime's mic rule (StepPopRules.chimeMode: PLAY_DEAF, Stage.deafFor) for the line's whole length and the
     * room's ring after it (StepPopRules.ROOM_TAIL_MS), whenever the phone's speaker plays it: with the mic listening, and with it
     * off too, since a step's mic can start while the line still plays (the deaf window outlives a start). Headphones on: 0.
     */
    fun deafMs(lineMs: Long, headphones: Boolean): Long = if (headphones) 0L else lineMs + StepPopRules.ROOM_TAIL_MS

    /**
     * Whether a line makes the mic deaf at all: the phone's speaker plays it (no headphones). 2.18: the Stage's rule
     * (engine/stage/StageRule.deafens); the window itself, "Listening again" after it and the duck are the Stage's
     * (audio/Stage.lineStarts, from the line's start until exactly its end plus StepPopRules.ROOM_TAIL_MS).
     */
    fun deafens(headphones: Boolean): Boolean = com.bigpapituna.sharpears.engine.stage.StageRule.deafens(headphones)

    /**
     * 2.18.3 (Roy: "some keys are not being played when it's asking me to play the keys"): a line may start only when the mic
     * is not listening through the phone's speaker (StageRule.quiet: the player's turn, no headphones). Before, a line in the
     * middle of a try (a mistake, a recovery, a run, a nudge, the hint's "hard") made the mic deaf for its whole length, 3 to
     * 6 s, and the keys played meanwhile were dropped (emulator: 7 injected notes lost to a mistake line plus the octave hint).
     * The pup's cheers already skip the player's turn (CheerRules.micRule); the coach's lines are longer than any rest.
     */
    fun mayStart(micListening: Boolean, headphones: Boolean): Boolean =
        !com.bigpapituna.sharpears.engine.stage.StageRule.quiet(micListening, headphones)

    /**
     * How long a line asked for may wait before it is dropped: one asked while the mic listens on the speaker ([inTurn]) waits
     * [SHOWN_WAIT_MS] (the end of a try: the mic stops within a frame or two and the line plays; the middle of a run: the mic
     * keeps listening, the moment has passed and the line goes); else [WAIT_MS] for an overlay line, [SHOWN_WAIT_MS] for a
     * bubble's.
     */
    fun waitMs(overlay: Boolean, inTurn: Boolean): Long = if (overlay && !inTurn) WAIT_MS else SHOWN_WAIT_MS

    /** How long a line with no bubble of its own may wait for the voice, the chime or another line, before it is dropped. */
    const val WAIT_MS = 8_000L
    /** A line whose words a screen's bubble already shows must start almost at once: it waits this long at most past its delay. */
    const val SHOWN_WAIT_MS = 1_200L
    /** How long its words stay up: the line's length, at least the cheer pop's 1.6 s, at most [MAX_SHOW_MS]. */
    const val MAX_SHOW_MS = 6_500L
    fun showMs(lineMs: Long): Long = lineMs.coerceIn(CheerCoach.HOLD_MS, MAX_SHOW_MS)
}

/**
 * 2.19.0: a coach reaction asked in the middle of a try (a mistake, a recovery, a run, a nudge, a hint) while the mic listens
 * through the phone's speaker. 2.18.3 dropped it, since a line there makes the mic deaf for 3 to 6 s and eats the player's
 * keys; but the coach reacting to what was just played is the point. So the most relevant one is held (one at most) and said
 * at the next natural pause: the player quiet for [quietMs] (a stall in wait mode, a stop), or in place of the line the step's
 * end would get. One older than [staleMs] is dropped; a newer reaction of the same rank or higher replaces the held one ([rank]:
 * a hint over a mistake or a recovery, those over a run or a halfway, everything over a nudge). Pure; the host polls it.
 */
class CoachHold<T : Any>(private val staleMs: Long = STALE_MS, private val quietMs: Long = QUIET_MS) {
    enum class Next { NONE, WAIT, SPEAK, STALE }

    private class Held<T>(val item: T, val rank: Int, val atMs: Long)
    private var held: Held<T>? = null

    /** The line held now, fresh or not (logs). */
    val item: T? get() = held?.item

    /** How long the held line has waited at [nowMs]. */
    fun ageMs(nowMs: Long): Long = held?.let { nowMs - it.atMs } ?: 0L

    /** Holds [item] of [rank] asked at [nowMs]: returns false (not held) when a fresher line of a higher rank is held. */
    fun offer(item: T, rank: Int, nowMs: Long): Boolean {
        val h = held
        if (h != null && nowMs - h.atMs <= staleMs && rank < h.rank) return false
        held = Held(item, rank, nowMs)
        return true
    }

    /**
     * At [nowMs], with the player's last key at [lastKeyMs]: [Next.SPEAK] (and the line, now let go) when the player has been
     * quiet for [quietMs] since the later of the key and the line; [Next.STALE] (dropped) past [staleMs]; else WAIT, or NONE.
     */
    fun next(nowMs: Long, lastKeyMs: Long): Pair<Next, T?> {
        val h = held ?: return Next.NONE to null
        if (nowMs - h.atMs > staleMs) { held = null; return Next.STALE to h.item }
        if (nowMs - maxOf(lastKeyMs, h.atMs) >= quietMs) { held = null; return Next.SPEAK to h.item }
        return Next.WAIT to null
    }

    /** A moment of [rank] gets a line now (the step's end, a failed try): the held line instead, when fresh and at least as relevant. */
    fun claim(rank: Int, nowMs: Long): T? {
        val h = held ?: return null
        held = null
        return h.item.takeIf { nowMs - h.atMs <= staleMs && h.rank >= rank }
    }

    fun clear() { held = null }

    companion object {
        const val STALE_MS = 8_000L
        const val QUIET_MS = 1_500L

        /** How much a moment says about what was just played. */
        fun rank(m: Moment): Int = when (m) {
            Moment.HARD -> 3
            Moment.MISTAKE, Moment.RECOVERY -> 2
            Moment.NUDGE, Moment.STEP_PASSED, Moment.START -> 0
            else -> 1
        }
    }
}

/**
 * 2.24 voice notes: after a finished lesson the coach leaves one (assets/coach/notes.json, in order, recorded as course lines in
 * the voice's course folder). The first [size] go in order, one a finish; after the last, the ones not tied to a count come back
 * in turn ([COUNTED]: the first, the 10th, the 20th, the 30th say how many lessons).
 */
object VoiceNotes {
    /** How many notes the profile was given so far (Prefs.extraString). */
    const val GIVEN_KEY = "coachNotesGiven"
    /** 2.24: the coach plays only through headphones (Prefs.extraFlag), the phone's speaker stays quiet. */
    const val PHONES_KEY = "coachPhonesOnly"
    val COUNTED = setOf(0, 9, 19, 29)

    /** The note to give after [given] were given, out of [size]; null when there are none. */
    fun index(given: Int, size: Int): Int? {
        if (size <= 0) return null
        if (given < size) return maxOf(0, given)
        val again = (0 until size).filter { it !in COUNTED }.ifEmpty { (0 until size).toList() }
        return again[(given - size) % again.size]
    }

    /**
     * 2.31.0 gate: the place in file order the dial's walk ([pick]) has reached (Prefs.extraString). The dial passes notes over,
     * so the place runs ahead of [GIVEN_KEY]'s count, which stays the real number given; absent, the place is the count.
     */
    const val AT_KEY = "coachNotesAt"

    /**
     * heat-dial: the note to give after [given] were given (the real count) at [dial], of notes with [heats] (in file order),
     * with the place to walk on from once it is given ([at]: the place reached so far). No dial: [index]'s, as before. With one
     * (2.31.0 gate): a [COUNTED] note comes at its own count and never earlier, since it says how many lessons, when the voice
     * has [recorded] it and it is no hotter than the dial ([Heat.fits]; else that count passes without it); the others are
     * walked in order from [at], passing over the counted ones, the ones not recorded and the ones the dial does not draw
     * (Heat.levels over the recorded notes' heats: the nearest when none is allowed). Null when there are none (or none recorded).
     */
    fun pick(given: Int, heats: List<Int>, dial: Int?, at: Int = given, recorded: (Int) -> Boolean = { true }): Pair<Int, Int>? {
        val size = heats.size
        val n = maxOf(0, given)
        val first = index(n, size) ?: return null
        if (dial == null) return first to n + 1
        if (n < size && n in COUNTED && recorded(n) && Heat.fits(dial, heats[n])) return n to maxOf(at, n + 1)
        val levels = Heat.levels(dial, heats.indices.filter(recorded).map { heats[it] }.toSet())
        val from = maxOf(n, at)
        return (from until from + 2 * size).firstNotNullOfOrNull { g ->
            index(g, size)!!.takeIf { (g >= size || it !in COUNTED) && heats[it] in levels && recorded(it) }?.let { it to g + 1 }
        }
    }
}

/**
 * cook-notes: a voice note the coach leaves after a cook (assets/coach/cook_notes.json; the writer's guide is
 * docs/cook-notes-content.md). [trigger]: [CookNotes.SEQ], the ordinary ones given in file order, or one of
 * [CookNotes.MILESTONES], given once, the first time a cook meets it, ahead of the sequence. [captions] by who it is said to:
 * "any" alone, or a "w" and an "m" version, recorded as <key>_w.ogg and <key>_m.ogg (the course lines' rule,
 * CoachGate.narrationOf), so a player who chose "Just use my name" never hears a w/m note.
 */
data class CookNote(val key: String, val trigger: String, val captions: Map<String, String>,
                    /** heat-dial: as its rows write it (all of a note's rows alike), else null: heat.json's, else 2. */
                    val heat: Int? = null) {
    /** The words of the version in [file] (a course file name, "<key>_w.ogg"): the one played. */
    fun captionOf(file: String): String? = when (file) {
        "${key}_w.ogg" -> captions["w"]
        "${key}_m.ogg" -> captions["m"]
        else -> captions["any"]
    }
}

/** A note one profile earned: its [key], the cook it came after ([at], Cooked.at) and that cook's [day]. */
data class EarnedNote(val key: String, val at: Long, val day: LocalDate)

object CookNotes {
    const val FILE = "coach/cook_notes.json"
    const val SEQ = "seq"
    /** In the order they go when one cook meets several: the rest wait for the next cooks, still ahead of the sequence. */
    val MILESTONES = listOf("first-dinner-together", "first-cook", "cook-3", "cook-5", "cook-10", "cook-20", "first-dessert", "first-date-night",
        "first-skill", "three-in-a-week", "cooked-again", "five-stars")
    /** What the writer was asked for: this many in the sequence, and one for each milestone. */
    const val WANTED_SEQ = 30
    val FOR = setOf("any", "w", "m")
    private val FIELDS = setOf("key", "trigger", "for", "caption", "heat")
    private val KEY = Regex("[0-9a-f]{16}")
    private val BANNED = listOf("[", "]", "—", "–", "·", "*", " - ")

    /**
     * The file, strictly: a list of {key, trigger, for (optional, "any"), caption}; a 16 hex digit key; a known trigger; a
     * caption that is trimmed, not blank, untagged and free of dashes and symbol glyphs; a key's versions share its trigger and
     * are "any" alone or "w" and "m"; one note a milestone at most. Anything else throws, naming the row.
     */
    fun parse(text: String): List<CookNote> {
        val rows = MiniJson.read(text) as? List<*> ?: fail("not a list")
        val byKey = LinkedHashMap<String, Pair<String, LinkedHashMap<String, String>>>()
        val heats = HashMap<String, Int?>()
        rows.forEachIndexed { i, v ->
            val m = v as? Map<*, *> ?: fail("row ${i + 1}: not an object")
            val key = m["key"] as? String ?: fail("row ${i + 1}: no key")
            val at = "row ${i + 1} ($key)"
            if (!KEY.matches(key)) fail("$at: the key is not 16 lowercase hex digits")
            (m.keys - FIELDS).firstOrNull()?.let { fail("$at: unknown field \"$it\"") }
            val trigger = m["trigger"] as? String ?: fail("$at: no trigger")
            if (trigger != SEQ && trigger !in MILESTONES) fail("$at: unknown trigger \"$trigger\"")
            val forWho = (m["for"] ?: "any") as? String ?: fail("$at: \"for\" is not a string")
            if (forWho !in FOR) fail("$at: \"for\" is \"$forWho\", not any, w or m")
            val caption = m["caption"] as? String ?: fail("$at: no caption")
            if (caption.isBlank() || caption != caption.trim()) fail("$at: the caption is blank or padded")
            BANNED.firstOrNull { it in caption }?.let { fail("$at: the caption has \"$it\" (a tag, a dash or a symbol)") }
            val heat = Heat.field(m["heat"]) { fail("$at: $it") }
            if (key in heats && heats[key] != heat) fail("$at: heat ${heat ?: "absent"}, its other version says ${heats[key] ?: "absent"}")
            heats[key] = heat
            val (t, versions) = byKey.getOrPut(key) { trigger to LinkedHashMap() }
            if (t != trigger) fail("$at: trigger \"$trigger\", its other version says \"$t\"")
            if (versions.put(forWho, caption) != null) fail("$at: a second \"$forWho\" version")
        }
        val notes = byKey.map { (k, v) -> CookNote(k, v.first, v.second, heats[k]) }
        for (n in notes) if (n.captions.keys != setOf("any") && n.captions.keys != setOf("w", "m"))
            fail("${n.key}: versions ${n.captions.keys}; a note is for anyone, or has one for a woman and one for a man")
        for (t in MILESTONES) if (notes.count { it.trigger == t } > 1) fail("two notes for \"$t\"")
        return notes
    }

    private fun fail(why: String): Nothing = throw IllegalArgumentException("cook_notes.json: $why")

    /** What [notes] lacks against what the writer was asked for (empty: complete). */
    fun gaps(notes: List<CookNote>): List<String> =
        listOfNotNull(notes.count { it.trigger == SEQ }.takeIf { it < WANTED_SEQ }?.let { "seq: $it of $WANTED_SEQ" }) +
            MILESTONES.filter { t -> notes.none { it.trigger == t } }.map { "no note for $it" }

    /**
     * The milestones the cook just finished meets: [cooks] newest first, that cook first (Cookbook.cooks). Each is about that
     * cook, so a milestone met while the coach was off is not heard later: the count is exactly 1, 3, 5, 10, 20; its kind or
     * shelf for the first time; three or more in its ISO week; a dish logged before; the plate before it saved with 5 stars
     * (the stars come after the finish screen, so the next cook hears about them).
     */
    fun met(cooks: List<Cooked>): List<String> {
        val now = cooks.firstOrNull() ?: return emptyList()
        val before = cooks.drop(1)
        val week = Cookbook.week(now.day)
        // 2.32.0 walk fix: the counts are of dishes, not skill lessons ("Your first dinner with me" came after a braise lesson):
        // a skill counts toward none of them, and the first dish after skills is the first cook.
        val dishes = if (now.category == SKILL) emptyList() else cooks.filter { it.category != SKILL }
        fun first(of: (Cooked) -> Boolean) = of(now) && before.none(of)
        return MILESTONES.filter { t ->
            when (t) {
                // cook-two: the first dinner cooked with Cooking together on; first in MILESTONES, so it goes ahead of any met with it.
                "first-dinner-together" -> first { it.together && it.category == "dinner" }
                "first-cook" -> dishes.size == 1
                "cook-3" -> dishes.size == 3
                "cook-5" -> dishes.size == 5
                "cook-10" -> dishes.size == 10
                "cook-20" -> dishes.size == 20
                "first-dessert" -> first { it.category == "dessert" }
                "first-date-night" -> first { "date-night" in it.shelves }
                "first-skill" -> first { it.category == SKILL }
                "three-in-a-week" -> dishes.count { Cookbook.week(it.day) == week } >= 3
                "cooked-again" -> before.any { it.recipeId == now.recipeId }
                "five-stars" -> before.firstOrNull()?.rating == 5
                else -> false
            }
        }
    }

    /**
     * The note to give: the first of [due] with a note [recorded] and not [earned], else the next such of the sequence; null:
     * none. heat-dial: at [dial] the sequence passes over the notes the dial does not draw (Heat.levels over the open ones'
     * heats, so the nearest heat when none is allowed); they stay unearned for another dial. A milestone is its one note: 2.31.0
     * gate, it is given only when no hotter than the dial ([fits]; Sweet promises no innuendo), else it passes unheard
     * (CookNoteBook.earn drops it from the due ones). A note's heat ([heatOf]): its own, else [heats]' (heat.json), else 2.
     * [notDinner]: the cook was not a dinner (a skill lesson, a lunch, a breakfast, a dessert...).
     */
    fun pick(notes: List<CookNote>, earned: Set<String>, due: List<String>, recorded: (String) -> Boolean,
             dial: Int? = null, heats: Map<String, Int> = emptyMap(), notDinner: Boolean = false): CookNote? {
        // 2.32.0 walk fix: after a skill lesson, a note that speaks of dinner is passed over (it stays for a dish; a milestone due
        // stays due). cook-lunch: after any cook that is not a dinner too ("Your first dinner with me" over a lunch); it waits for one. ponytail: a word test on the captions, as the taste card's; a field in cook_notes.json if words mislead it.
        fun open(n: CookNote) = n.key !in earned && recorded(n.key) && !(notDinner && aboutDinner(n))
        due.firstNotNullOfOrNull { t -> notes.firstOrNull { it.trigger == t && open(it) && fits(it, dial, heats) } }?.let { return it }
        val seq = notes.filter { it.trigger == SEQ && open(it) }
        if (dial == null) return seq.firstOrNull()
        val levels = Heat.levels(dial, seq.map { heatOf(it, heats) }.toSet())
        return seq.firstOrNull { heatOf(it, heats) in levels }
    }

    /** The category of a skill lesson's cook (Cooked.category). */
    const val SKILL = "skill"
    private val DINNER = Regex("\\bdinners?\\b", RegexOption.IGNORE_CASE)
    /** [n] speaks of dinner in any of its versions: not a note for a skill lesson (2.32.0). */
    fun aboutDinner(n: CookNote): Boolean = n.captions.values.any { DINNER.containsMatchIn(it) }

    /** A note's heat: its own, else [heats]' (heat.json), else 2. */
    fun heatOf(n: CookNote, heats: Map<String, Int>): Int = n.heat ?: heats[n.key] ?: Heat.DEFAULT

    /** 2.31.0 gate: [n] may be given at [dial] as a milestone's note: no hotter than the dial reaches (Heat.fits). */
    fun fits(n: CookNote, dial: Int?, heats: Map<String, Int>): Boolean = Heat.fits(dial, heatOf(n, heats))

    /** A note's name in the Cookbook: its words up to the first pause after three or more, six words at most (then "..."). */
    fun title(caption: String): String {
        val words = caption.split(' ').filter { it.isNotEmpty() }
        val out = ArrayList<String>()
        for (w in words) {
            out += w
            if (out.size >= 3 && w.last() in ",.;:?!") return out.joinToString(" ").trimEnd(',', '.', ';', ':')
            if (out.size == 6 && out.size < words.size) return out.joinToString(" ").trimEnd(',', '.', ';', ':') + "..."
        }
        return out.joinToString(" ")
    }
}

/**
 * cook-notes: the notes one profile earned and the milestones waiting, kept in its kitchen (Cookbook.extra, the "kitchen"
 * preference file: backup, import and deleting the profile carry them). One note a cook at most, never the same twice.
 */
class CookNoteBook(private val book: Cookbook) {
    /** Every note earned, newest first. */
    fun earned(): List<EarnedNote> = runCatching {
        (MiniJson.read(book.extra(EARNED) ?: return emptyList()) as List<*>).mapNotNull { v ->
            val m = v as? Map<*, *> ?: return@mapNotNull null
            runCatching { EarnedNote(m["key"] as String, (m["at"] as Number).toLong(), LocalDate.parse(m["day"] as String)) }.getOrNull()
        }
    }.getOrDefault(emptyList())

    /** The milestones met that wait for a cook to give them (one cook met several). */
    fun due(): List<String> = book.extra(DUE)?.split(',')?.filter { it in CookNotes.MILESTONES }.orEmpty()

    /**
     * The cook finished at [at] (logged first, Cookbook.cooked) earns its note: the key, or null. Asked again for the same cook
     * (the finish shown again) it gives the same note or none, never a second. A cook is heard once: one no newer than the last
     * heard earns nothing. What it meets joins the milestones due, a milestone kept only while its note is [recorded] in the
     * voice (one not recorded passes unheard, as it would with the coach off), so a later recording never brings back an old one.
     */
    fun earn(at: Long, notes: List<CookNote>, recorded: (String) -> Boolean, dial: Int? = null, heats: Map<String, Int> = emptyMap()): String? {
        val earned = earned()
        earned.firstOrNull { it.at == at }?.let { return it.key }
        if ((book.extra(HEARD)?.toLongOrNull() ?: Long.MIN_VALUE) >= at) return null
        val history = book.cooks().dropWhile { it.at != at }
        if (history.isEmpty()) return null
        val keys = earned.map { it.key }.toSet()
        val given = notes.filter { it.key in keys }.map { it.trigger }.toSet()
        // 2.31.0 gate: a milestone whose note is hotter than the dial passes unheard, as one met with the coach off would.
        val due = (due() + CookNotes.met(history)).distinct()
            .filter { t -> t !in given && notes.any { it.trigger == t && it.key !in keys && recorded(it.key) && CookNotes.fits(it, dial, heats) } }
        val note = CookNotes.pick(notes, keys, due, recorded, dial, heats, notDinner = history.first().category != "dinner")
        book.setExtra(HEARD, at.toString())
        book.setExtra(DUE, due.filter { it != note?.trigger }.joinToString(",").ifEmpty { null })
        if (note != null) book.setExtra(EARNED, MiniJson.write((listOf(EarnedNote(note.key, at, history.first().day)) + earned).map {
            mapOf("key" to it.key, "at" to it.at, "day" to it.day.toString())
        }))
        return note?.key
    }

    /** Another cook would give a note now (one of the sequence left, or a milestone due): the Cookbook's line for the next. */
    fun next(notes: List<CookNote>, recorded: (String) -> Boolean, dial: Int? = null, heats: Map<String, Int> = emptyMap()): Boolean =
        CookNotes.pick(notes, earned().map { it.key }.toSet(), due(), recorded, dial, heats) != null

    companion object {
        const val EARNED = "cookNotes"
        const val DUE = "cookNotesDue"
        const val HEARD = "cookNotesHeard"
    }
}
