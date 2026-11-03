package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.praise.PaceBag

/** How a step's Next came against its expected time. */
enum class Pace(val bag: PaceBag) { ON_TIME(PaceBag.PACE_ON_TIME), EARLY(PaceBag.PACE_EARLY), LATE(PaceBag.PACE_LATE) }

/** What a heard phrase asks the session for. */
enum class CookCommand { NEXT, REPEAT, HOW_LONG;
    companion object {
        /** "how long" first, then "repeat" / "again", then "next" / "done" / "finished"; anything else is nothing. */
        fun of(heard: String): CookCommand? {
            val t = heard.lowercase()
            val w = t.split(Regex("[^a-z]+")).toSet()
            return when {
                "how long" in t.replace(Regex("[^a-z]+"), " ") -> HOW_LONG
                "repeat" in w || "again" in w -> REPEAT
                "next" in w || "done" in w || "finished" in w -> NEXT
                else -> null
            }
        }
    }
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

    /** The lesson's stars: 3 when no step ran over double its time, 2 when one did, 1 otherwise. */
    fun stars(paces: List<Pace?>): Int = when (paces.count { it == Pace.LATE }) { 0 -> 3; 1 -> 2; else -> 1 }

    /**
     * The stars as the Report's extraScore, so LessonScreen's stars (LessonStars.ofRun: 90 and up three, 60 and up two) read
     * them unchanged.
     */
    fun score(stars: Int): Int = when (stars) { 3 -> 100; 2 -> 75; else -> 0 }

    /** The step's checkIn is due: [quietMs] with nothing said or tapped, not yet asked this step. */
    fun checkInDue(quietMs: Long, checkIn: Int, asked: Boolean): Boolean = !asked && checkIn > 0 && quietMs >= checkIn * 1000L

    /** The finish, said after the last step. */
    fun finish(stars: Int): String = when (stars) {
        3 -> "That's it. Every step on time."
        2 -> "That's it. One step ran long, and it's done."
        else -> "That's it. A few steps ran long, and it's done all the same."
    }

    const val TIMER_UP = "Time's up."

    /** "how long": the timer's time left, else the step's expected time. */
    fun howLong(step: CookStep, elapsedMs: Long): String = when {
        step.timer -> (step.seconds * 1000L - elapsedMs).let { left -> if (left <= 0) "The timer is up." else "About ${words(left)} left on the timer." }
        step.seconds > 0 -> "This step takes about ${words(step.seconds * 1000L)}."
        else -> "Take as long as you need."
    }

    /** A time as the voice says it: "40 seconds", "1 minute", "3 minutes" (rounded up to the half minute past 90 s). */
    fun words(ms: Long): String {
        val s = ((ms + 999) / 1000).coerceAtLeast(1)
        if (s < 90) return if (s == 1L) "1 second" else "$s seconds"
        val m = (s + 29) / 60
        return if (m == 1L) "1 minute" else "$m minutes"
    }

    /** The timer as shown: "4:05". */
    fun clock(ms: Long): String = ((ms.coerceAtLeast(0) + 999) / 1000).let { "%d:%02d".format(it / 60, it % 60) }
}
