package com.bigpapituna.sharpears.engine.cooking

import com.bigpapituna.sharpears.engine.SpokenCatalog
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.engine.theory.spokenTheory

/**
 * 2.27.2 (Roy: "make sure that Liam's voice is the only one playing"): every line a cooking lesson says to a grown-up, so each
 * one can have Liam's narration (with the coach on, a line he has not recorded is shown, not said: SpeakingPolicy.World.narratedOnly).
 * [fixed]: the lesson's own lines, the session's bags and finishes, "how long" and the timers' lines, every time [CookPace.words]
 * can say; [of]: a recipe's, what you need as the lesson reads it and each step's text, chat and ask, with every tip and
 * question its talk file adds (cook-talk, engine/cooking/Talk.kt). Not here: the session's
 * PREP_LINE (ui/cooking, the tests add it) and the finish's reward sheet (its words are the world's, shown when Liam has none).
 * scripts/liam_cooking_gap.json lists the ones still waiting for a recording (CookingVoiceTest).
 */
object CookLines {
    /** The steps whose "Time's up on step N." is recorded ahead of any recipe; a longer recipe's come with it ([of]). */
    const val TIMER_STEPS = 20

    fun fixed(): List<String> = buildList {
        add(COOK_ALONG); add("Lesson complete.")
        PaceBag.entries.forEach { addAll(it.lines) }
        for (stars in 1..3) for (rushed in listOf(false, true)) add(CookPace.finish(stars, rushed))
        // "how long", through CookPace.howLong itself: each of its sentences with each time it can say.
        val step = CookStep("t", 1, timer = true)
        add(CookPace.howLong(step, 0, listOf(KitchenTimer(0, null, 0)), 0))
        add(CookPace.howLong(CookStep("t"), 0, emptyList(), 0))
        for (s in (1..7 * 3600).distinctBy { CookPace.words(it * 1000L) }) {
            add(CookPace.howLong(step, 0, listOf(KitchenTimer(0, null, s * 1000L)), 0))
            add(CookPace.howLong(CookStep("t", s), 0, emptyList(), 0))
            add(CookPace.howLong(CookStep("t"), 1, listOf(KitchenTimer(0, null, s * 1000L)), 0))
        }
        for (i in 0 until TIMER_STEPS) add(CookTimers.line(KitchenTimer(i, null, 0)))
    }.map(SpokenCatalog::normalize).distinct()

    /**
     * [r]'s lines: its lesson's (what you need, scene by scene as the lesson reads it), then each step's text, its tips and its
     * questions (its own chat and ask, then [talk]'s). [talk] is the recipe's talk file ([Talks.of]: a bundled one's from
     * assets/cooking/talk; a library recipe read from a folder is handed its talk.json, CookingVoiceTest.exportTheLines).
     */
    fun of(r: Recipe, talk: RecipeTalk = Talks.of(r)): List<String> = buildList {
        for (s in cookLesson(r).steps) if (s.scenes.isEmpty()) add(s.text.replace("\n\n", " ")) else s.scenes.forEach { add(spokenTheory(it.say)) }
        r.steps.forEachIndexed { i, s ->
            add(s.text); addAll(talk.tips(r, i)); addAll(talk.asks(r, i))
            if (s.timer) add(CookTimers.line(KitchenTimer(i, null, 0)))
        }
    }.filter(String::isNotBlank).map(SpokenCatalog::normalize).distinct()
}
