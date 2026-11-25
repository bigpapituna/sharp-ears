package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.praise.PaceBag

/** How a step's Next came against its expected time. */
enum class Pace(val bag: PaceBag) { ON_TIME(PaceBag.PACE_ON_TIME), EARLY(PaceBag.PACE_EARLY), LATE(PaceBag.PACE_LATE) }

/**
 * What a heard phrase asks the session for. YES and NOT_YET answer the coach's question (CookTalk.CHATTY), else nothing.
 * cook-play: YES_CHEF ("yes chef") counts as NEXT and may earn a praise line, WHATS_NEXT ("what's next") says the following
 * step without moving on, HELP ("help") opens the rescue sheet; PICK_1 to PICK_4 answer the card under the step, heard only
 * while one waits (its words come from CookPlay.ears), so "first", "salt" or "done" in a step's own text never count.
 * cook-two: SWAP ("swap") gives the step being cooked to the other cook while Cooking together is on.
 * cook-audit: BACK ("back", "go back", "previous step") shows the step before the one on screen; nothing is undone.
 */
enum class CookCommand { NEXT, REPEAT, HOW_LONG, YES, NOT_YET, YES_CHEF, WHATS_NEXT, HELP, SWAP, BACK, PICK_1, PICK_2, PICK_3, PICK_4;
    /** A card's answer as its place (0 for PICK_1), else -1. */
    val pick: Int get() = if (ordinal >= PICK_1.ordinal) ordinal - PICK_1.ordinal else -1

    companion object {
        /**
         * "yes chef" first, then a card's answer when [picks] (each answer's words, CookPlay.ears) has exactly one that was
         * heard, then "how long", "what's next", "help", "swap", "repeat" / "again", "back" / "previous", "not yet" / "no",
         * "next" / "done" / "finished", "yes" / "ready"; else nothing.
         * cook-audit (session audit: "it's not done" moved on, "not ready yet" answered yes): a phrase that says not ("not",
         * "never", "isn't", "don't" and the other n't words) is never NEXT, YES or BACK. It is NOT_YET when it holds one of
         * their words ("it's not done", "not ready yet", "don't go next"), else nothing ("I don't know"). A question about the
         * next step ("what's the next step", "what do I do next") is WHATS_NEXT, not NEXT.
         */
        fun of(heard: String, picks: List<Set<String>> = emptyList()): CookCommand? {
            val t = heard.lowercase()
            val w = t.split(Regex("[^a-z]+")).filter { it.isNotEmpty() }.toSet()
            val spaced = " " + t.replace(Regex("[^a-z]+"), " ").trim() + " "
            val picked = picks.indices.filter { i -> picks[i].any { it in w } }.singleOrNull()
            val short = spaced.trim().split(' ').size <= 4
            val negated = w.any { it in NOT_WORDS } || NT.containsMatchIn(spaced)
            return when {
                " yes chef " in spaced || " yes chefs " in spaced -> YES_CHEF
                picked != null && picked < 4 -> entries[PICK_1.ordinal + picked]
                " how long " in spaced -> HOW_LONG
                ("what" in w || "whats" in w) && "next" in w -> WHATS_NEXT
                // ponytail: four words at most ("help", "help me", "I need help"), so a sentence with the word in it is not a call; a phrase list if real calls run longer.
                "help" in w && short -> HELP
                // cook-two, the same ponytail: "swap", "swap turns", "let's swap" (four words at most), not "swap the trays round".
                "swap" in w && short -> SWAP
                "repeat" in w || "again" in w -> REPEAT
                negated -> if ("yet" in w || w.any { it in NOT_YET_WORDS || it in NEXT_WORDS || it in YES_WORDS }) NOT_YET else null
                // cook-audit, the same ponytail: "back", "go back", "no, go back", "previous step", not "put it back in the pan".
                ("back" in w || "previous" in w) && short -> BACK
                w.any { it in NOT_YET_WORDS } -> NOT_YET
                w.any { it in NEXT_WORDS } -> NEXT
                w.any { it in YES_WORDS } -> YES
                else -> null
            }
        }
        private val NOT_YET_WORDS = setOf("no", "nope", "wait", "longer", "minute", "almost")
        private val NEXT_WORDS = setOf("next", "done", "finished")
        private val YES_WORDS = setOf("yes", "yeah", "yep", "yup", "ready", "sure", "ok", "okay")
        /** "not" and "never", and the n't words as a recogniser may write them with no apostrophe. */
        private val NOT_WORDS = setOf("not", "never", "isnt", "dont", "cant", "wont", "arent", "doesnt", "didnt", "havent", "hasnt", "wasnt")
        /** "isn't", "don't", "can't", "haven't" split at the apostrophe: a word ending in n, then a t alone. */
        private val NT = Regex("[a-z]n t ")
    }
}

/** cook-audit: what one Next does (CookPace.nextMove). */
enum class NextMove { DROP, RETURN, ARM, MOVE }

/** How much the coach says while you cook (2.22, the recipe page; kept per profile in KitchenStore). */
enum class CookTalk(val label: String) {
    /** Steps and timers only. */
    QUIET("Quiet"),
    /** 2.21's session: the steps, a line on your pace, a check-in when it goes quiet. */
    NORMAL("Normal"),
    /** NORMAL plus a remark after each step and a question on whether it's ready ("yes" moves on, "not yet" waits). */
    CHATTY("Chatty");
    companion object { fun of(stored: String?): CookTalk = entries.firstOrNull { it.name.equals(stored, true) } ?: CHATTY }
}

/** The session's rules, Android-free (CookPaceTest). */
object CookPace {
    /** On time is Next within [EARLY_BELOW]..[LATE_ABOVE] times the step's seconds. */
    const val EARLY_BELOW = 0.5
    const val LATE_ABOVE = 2.0

    /** The pace of a step left after [elapsedMs] that expected [seconds]; null for an untimed step (0). */
    fun of(elapsedMs: Long, seconds: Int): Pace? {
        if (seconds <= 0) return null
        val r = elapsedMs / (seconds * 1000.0)
        return when { r < EARLY_BELOW -> Pace.EARLY; r > LATE_ABOVE -> Pace.LATE; else -> Pace.ON_TIME }
    }

    /**
     * cook-audit (session audit S3: Next on the bolognese's 40-minute simmer, to fill the pasta pot meanwhile, was scolded as
     * rushing): a step left while its own timer still runs ([timers], [step], [now]) is not graded, like an untimed one; the
     * timers keep running after Next on purpose. Else [of].
     */
    fun graded(elapsedMs: Long, seconds: Int, step: Int, timers: List<KitchenTimer>, now: Long): Pace? =
        if (timers.any { it.step == step && now < it.endsAt }) null else of(elapsedMs, seconds)

    /**
     * The lesson's stars: 3 when no step ran over double its time, 2 when one did, 1 otherwise. 2.22.1 (QA K-08): at most 2 when
     * the dish was [rushed] (every step tapped through in seconds still had 3 stars and the on-time line).
     */
    fun stars(paces: List<Pace?>): Int = when (paces.count { it == Pace.LATE }) { 0 -> 3; 1 -> 2; else -> 1 }.let { if (rushed(paces)) minOf(it, 2) else it }

    /** More than half the timed steps were left before half their time. */
    fun rushed(paces: List<Pace?>): Boolean = paces.count { it == Pace.EARLY } * 2 > paces.count { it != null }

    /**
     * The stars as the Report's extraScore, so LessonScreen's stars (LessonStars.ofRun: 90 and up three, 60 and up two) read
     * them unchanged.
     */
    fun score(stars: Int): Int = when (stars) { 3 -> 100; 2 -> 75; else -> 0 }

    /** The step's checkIn is due: [quietMs] with nothing said or tapped, not yet asked this step. */
    fun checkInDue(quietMs: Long, checkIn: Int, asked: Boolean): Boolean = !asked && checkIn > 0 && quietMs >= checkIn * 1000L

    /**
     * CHATTY: seconds of quiet before the coach asks whether [step] is ready, the first time: its checkIn, else its time once
     * it takes a minute or more; 0 never (a quick step, and a timer's step, asked when its timer ends instead).
     */
    fun askAfter(step: CookStep): Int = when {
        step.timer -> 0
        step.checkIn > 0 -> step.checkIn
        step.seconds >= 60 -> step.seconds
        else -> 0
    }
    /**
     * cook-audit: a question waiting for yes / not yet expires this long after the voice last talked (it asked it): a stray
     * "okay" minutes later no longer moves the cook on. An expired question counts toward [MAX_ASKS]; the next comes [REASK] later.
     */
    const val ASK_MS = 20_000L
    fun askExpired(askedAt: Long, voiceAt: Long, now: Long): Boolean = askedAt > 0 && now - maxOf(askedAt, voiceAt) >= ASK_MS

    /** After "not yet", asked again this many seconds later, up to [MAX_ASKS] times a step. */
    const val REASK = 60
    const val MAX_ASKS = 3

    /**
     * The finish, said after the last step. 2.22.1 (QA K-08): a [rushed] dish is never on time; it gets one of Liam's recorded
     * early-pace lines (a new sentence here would have no narration).
     */
    fun finish(stars: Int, rushed: Boolean = false): String = when {
        rushed && stars >= 2 -> PaceBag.PACE_EARLY.lines.first { it.startsWith("Quicker than planned") }
        stars == 3 -> "That's it. Every step on time."
        stars == 2 -> "That's it. One step ran long, and it's done."
        else -> "That's it. A few steps ran long, and it's done all the same."
    }

    const val TIMER_UP = "Time's up."

    /**
     * "how long" on step [index] ([step]): its own timer's time left, else the step's expected time, else the timer ending soonest
     * (the onion's minutes left). 2.22.1 (review R-10): from the [timers] themselves at [now], so a timer tapped open
     * and an untimed step while another timer runs both answer right (it went by the step being cooked's own clock).
     * 2.27.2: a fixed set of sentences ([words]'s times, "another timer", not the food's name), so Liam records every one (CookLines).
     */
    fun howLong(step: CookStep, index: Int, timers: List<KitchenTimer>, now: Long): String {
        val own = timers.firstOrNull { it.step == index }
        val soonest = CookTimers.running(timers, now).minByOrNull { it.endsAt }     // cook-step 2: not a paused one
        return when {
            own != null -> CookTimers.leftMs(own, now).let { left -> if (left == 0L) "The timer is up." else "About ${words(left)} left on the timer." }
            step.seconds > 0 -> "This step takes about ${words(step.seconds * 1000L)}."
            soonest != null -> "Another timer is up in about ${words(CookTimers.leftMs(soonest, now))}."
            else -> "Take as long as you need."
        }
    }

    /**
     * A time as the voice says it. 2.27.2: from a fixed set, so every line with a time in it can be recorded (CookLines): up to
     * the next ten seconds to "50 seconds", then the nearest minute to "20 minutes", the nearest 5 to "55 minutes", the nearest
     * half hour from "1 hour" to "6 hours".
     */
    fun words(ms: Long): String {
        val s = ((ms + 999) / 1000).coerceAtLeast(1)
        if (s <= 50) return "${(s + 9) / 10 * 10} seconds"
        val m = ((s + 29) / 60).let { if (it in 21L..57L) (it + 2) / 5 * 5 else it }
        if (m < 58) return if (m == 1L) "1 minute" else "$m minutes"
        val halves = ((m + 15) / 30).coerceAtMost(12)
        return when { halves == 2L -> "1 hour"; halves == 3L -> "an hour and a half"; halves % 2 == 0L -> "${halves / 2} hours"; else -> "${halves / 2} and a half hours" }
    }

    /**
     * cook-audit: a second Next this soon after the last one (a wet thumb's double tap, a drop of water on the glass) is the same
     * press: it is dropped, so no step is skipped unread.
     */
    const val NEXT_GUARD_MS = 600L
    fun nextTooSoon(lastNextAt: Long, now: Long): Boolean = lastNextAt > 0 && now - lastNextAt in 0 until NEXT_GUARD_MS

    /**
     * cook-audit: the last step's Next only arms the finish ("Tap again to finish"); a second Next past the guard and within this
     * long ends the cook, so one slip (or one misheard "done") never throws the steps and the timers away.
     */
    const val FINISH_CONFIRM_MS = 4_000L
    fun finishArmed(armedAt: Long, now: Long): Boolean = armedAt > 0 && now - armedAt in 0 until FINISH_CONFIRM_MS
    fun finishConfirmed(armedAt: Long, now: Long): Boolean = finishArmed(armedAt, now) && now - armedAt >= NEXT_GUARD_MS

    /**
     * cook-audit: what a Next at [now] does: [NextMove.DROP] within [NEXT_GUARD_MS] of the last one ([lastNextAt]); else
     * [NextMove.RETURN] to the step being cooked when another is on screen ([lookingBack]); else on the [last] step
     * [NextMove.ARM] unless the finish armed at [finishAt] is confirmed now; else [NextMove.MOVE] on (or to the finish).
     */
    fun nextMove(lastNextAt: Long, finishAt: Long, now: Long, lookingBack: Boolean, last: Boolean): NextMove = when {
        nextTooSoon(lastNextAt, now) -> NextMove.DROP
        lookingBack -> NextMove.RETURN
        last && !finishConfirmed(finishAt, now) -> NextMove.ARM
        else -> NextMove.MOVE
    }

    /** cook-audit: Back (the button, "go back") shows the step before [view]: a look-back, the step being cooked stays as it is. */
    fun back(view: Int): Int = (view - 1).coerceAtLeast(0)

    /** The timer as shown: "4:05". */
    fun clock(ms: Long): String = ((ms.coerceAtLeast(0) + 999) / 1000).let { "%d:%02d".format(it / 60, it % 60) }
}
