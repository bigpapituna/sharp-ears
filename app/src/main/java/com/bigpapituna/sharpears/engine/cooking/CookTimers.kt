package com.bigpapituna.sharpears.engine.cooking

/**
 * 2.21: one of the session's kitchen timers. A step with a timer starts one when it opens; it keeps running after Next, so
 * the onions can soften while the garlic is minced. [said]: its "Time's up" has been spoken; [cleared]: off the bar (tapped
 * after it ended, or its step left after it ended). 2.22.1 (review R-01): Serializable, so the session's saved state carries the
 * running timers through a recreate or a process death ([endsAt] is elapsedRealtime, which keeps counting).
 */
data class KitchenTimer(val step: Int, val name: String?, val endsAt: Long, val said: Boolean = false, val cleared: Boolean = false,
                        /** cook-audit: its chime has sounded (CookTimers.toRing). */
                        val rung: Boolean = false) : java.io.Serializable

/** The timers' bookkeeping, Android-free (CookTimersTest): every function takes the list and gives the new one. */
object CookTimers {
    /**
     * [step]'s timer started at [now] for [seconds]: once per step, so going back to it never starts it again. 2.22.1 (QA K-04): a
     * [name] already on the bar gets its step's number ("steaks, step 6"), so no two pills or "Time's up" lines read the same;
     * 2.32.0: and the one already there gets its own ("steaks, step 5").
     */
    fun start(timers: List<KitchenTimer>, step: Int, seconds: Int, name: String?, now: Long): List<KitchenTimer> {
        if (seconds <= 0 || timers.any { it.step == step }) return timers
        // 2.32.0 walk fix: "Chicken" and "Chicken, step 6" read as the same timer; now both say their step ("Chicken, step 5").
        fun same(t: KitchenTimer) = name != null && !t.cleared && (t.name == name || t.name == "$name, step ${t.step + 1}")
        if (timers.none(::same)) return timers + KitchenTimer(step, name, now + seconds * 1000L)
        return timers.map { if (same(it)) it.copy(name = "$name, step ${it.step + 1}") else it } +
            KitchenTimer(step, "$name, step ${step + 1}", now + seconds * 1000L)
    }

    /** The timers that have ended at [now] and not been announced yet, soonest first. */
    fun due(timers: List<KitchenTimer>, now: Long): List<KitchenTimer> = timers.filter { !it.said && now >= it.endsAt }.sortedBy { it.endsAt }

    /** [due] ones marked said. */
    fun said(timers: List<KitchenTimer>, due: List<KitchenTimer>): List<KitchenTimer> = timers.map { t -> if (due.any { it.step == t.step }) t.copy(said = true) else t }

    /**
     * cook-audit: the timers that have ended at [now] and not chimed yet. The chime is the timer's own (audio/Stage.timerUp), not
     * the voice's queue: it sounds at once, whatever the voice is saying, and nothing the cook taps can drop it.
     */
    fun toRing(timers: List<KitchenTimer>, now: Long): List<KitchenTimer> = timers.filter { !it.rung && now >= it.endsAt }

    /** [ring] ones marked rung. */
    fun rung(timers: List<KitchenTimer>, ring: List<KitchenTimer>): List<KitchenTimer> = timers.map { t -> if (ring.any { it.step == t.step }) t.copy(rung = true) else t }

    /**
     * cook-audit: the cook has seen the screen (a command heard, Next or another button): every timer that has ended is put away,
     * its chip's [UP] with it. A running one stays.
     */
    fun ack(timers: List<KitchenTimer>, now: Long): List<KitchenTimer> = timers.map { if (!it.cleared && now >= it.endsAt) it.copy(cleared = true) else it }

    /** cook-audit: an ended timer's chip, until it is seen (it said "Up"). */
    const val UP = "Time's up"

    /** cook-audit: the timers still counting at [now]: each has a system alarm at its end (reminder/KitchenAlarm.kt). */
    fun running(timers: List<KitchenTimer>, now: Long): List<KitchenTimer> = timers.filter { now < it.endsAt }

    /**
     * cook-audit: the off-screen notification's words under "Time's up": the bar's label and the step ("Onion, step 5"), or the
     * step alone when the label is only that ("Step 5", "Steaks, step 6" as it is).
     */
    fun alarmText(step: Int, label: String?): String = when {
        label.isNullOrBlank() || label.equals("Step ${step + 1}", ignoreCase = true) -> "Step ${step + 1}"
        label.contains("step ${step + 1}", ignoreCase = true) -> label
        else -> "$label, step ${step + 1}"
    }


    /** What the bar shows: every timer not cleared
, the one ending soonest first (ended ones lead). */
    fun shown(timers: List<KitchenTimer>): List<KitchenTimer> = timers.filter { !it.cleared }.sortedBy { it.endsAt }

    /** [step]'s timer off the bar once it has ended (a running one stays: it is still counting for you). */
    fun clear(timers: List<KitchenTimer>, step: Int, now: Long): List<KitchenTimer> =
        timers.map { if (it.step == step && now >= it.endsAt) it.copy(cleared = true) else it }

    fun leftMs(t: KitchenTimer, now: Long): Long = (t.endsAt - now).coerceAtLeast(0)

    /**
     * The spoken line: "Time's up on step 5." 2.27.2: by the step's number, not its food ("Time's up: the onion."), so the lines
     * are a fixed set Liam records once for every recipe (CookLines); the bar still shows the name ([label]).
     */
    fun line(t: KitchenTimer): String = "${CookPace.TIMER_UP.removeSuffix(".")} on step ${t.step + 1}."

    /** The bar's label: "Onion", else "Step 5". */
    fun label(t: KitchenTimer): String = t.name?.replaceFirstChar(Char::uppercase) ?: "Step ${t.step + 1}"

    private val STOP = setOf("and", "with", "in", "into", "on", "over", "to", "for", "until", "from", "of", "is", "are", "has", "as", "out",
        "alone", "down", "up", "under", "then", "without", "away", "one", "two", "a", "an", "rest", "sit", "cool", "covered", "steam", "dry",
        "simmer", "cook", "back", "off", "at", "by", "about", "now", "stand")
    /**
     * Things a pan holds or sits on, not the food: never a timer's name. 2.22.1 (QA K-04): nor a heat's setting or a part of the
     * food ("the lowest setting", "until the skin is crisp", "the whites are set").
     */
    private val NOT_FOOD = setOf("heat", "lid", "pan", "pot", "edges", "top", "fridge", "counter", "plate", "oven", "grill", "boil", "water",
        "timer", "spoon", "knife", "board", "bowl", "tray", "side", "skillet", "wok",
        "lowest", "low", "medium", "high", "setting", "skin", "flesh", "juices", "liquid", "white", "whites", "yolk", "yolks", "grains", "way")

    /**
     * The food a timed step is about, from its words: the first "the <food>" ("Add the onion and carrot" is "onion", "Stir
     * in the tomato paste" is "tomato paste"), at most three words; null when it names none ("Simmer uncovered").
     */
    fun shortName(text: String): String? {
        val words = text.lowercase().split(Regex("\\s+"))
        for (i in words.indices) {
            if (words[i] != "the" && words[i] != "your") continue
            val name = mutableListOf<String>()
            for (w in words.drop(i + 1)) {
                val clean = w.trimEnd(',', '.', ';', ':')
                if (clean.isEmpty() || clean in STOP || !clean.all { it.isLetter() || it == '-' }) break
                name += clean
                if (clean != w || name.size == 3) break     // a comma or full stop ends the name
            }
            if (name.isNotEmpty() && name.first() !in NOT_FOOD) return name.joinToString(" ")
        }
        return null
    }
}
