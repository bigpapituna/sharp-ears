package com.bigpapituna.sharpears.extras

import android.content.Context
import androidx.compose.runtime.Composable
import com.bigpapituna.sharpears.afterdark.CoachHost
import com.bigpapituna.sharpears.afterdark.CoachOverlay
import com.bigpapituna.sharpears.afterdark.CoachSettings
import com.bigpapituna.sharpears.audio.MicInput
import com.bigpapituna.sharpears.audio.Voice
import com.bigpapituna.sharpears.data.Prefs
import com.bigpapituna.sharpears.engine.family.Profile

/**
 * The extra's door on a build with it (src/afterdark; app/build.gradle.kts picks this file when secrets.properties has
 * AFTERDARK=true): the 2.16 coach voice, for grown-ups only (CLAUDE.md "2.16 coach voice"). src/noafterdark has the same
 * object with the same calls doing nothing; the screens call only these.
 */
object Extras {
    /** This build has the extra. */
    const val BUILT = true

    /** What's new lines the extra adds, by version (merged after the app's own: engine/nav/Welcome.merged). */
    val WHATS_NEW: Map<String, List<String>> = mapOf(
        "2.16.0" to listOf("Grown-ups can turn on a coach voice in Settings, under Encouragement: pick a low, flirty voice to cheer you on. Adults only, and off until you turn it on."),
        // 2.16.1: the Fold never had 2.16.0, so this one says it all again, with the new tab and the four voices.
        "2.16.1" to listOf("Grown-ups can turn on a coach voice in Settings, Playing, under Encouragement: Liam, Rory, Claire or Sienna, low and flirty, to cheer you on. Adults only, and off until you turn it on."),
        // 2.16.2: the course narrated in Liam's voice (assets/coach/male_us/course); the app itself has nothing new to say.
        "2.16.2" to listOf("Liam now talks you through every lesson."),
        // 2.17.0: a third answer, a louder Liam, the notes a little quieter under him, quiet until the first step is passed.
        "2.17.0" to listOf("The coach can now just use your name, Liam is a little louder over the notes, and the coach waits for your first note before talking."),
        // 2.18.0: the stars line waits out the lesson's last words (it used to be skipped after Liam's finish).
        "2.18.0" to listOf("Finish a lesson with two or three stars and your coach now has the last word, after the lesson's own."),
        // 2.19.0: a reaction mid-try waits for a pause instead of being dropped; no greeting stacked before the first step.
        "2.19.0" to listOf("Your coach reacts to what you just played at the next pause, and gets out of the way when a lesson starts."),
        // 2.24.0: the Candlelight look, voice notes, only with headphones.
        "2.24.0" to listOf("With the coach voice on, the pup steps aside: a warm candlelit look, and your coach is the glow.",
            "Finish a lesson and Liam leaves you a voice note. A new one every time.",
            "New in Settings: Only with headphones keeps the coach quiet on the phone's speaker."),
        // 2.25.0: Liam's lines in two livelier tones, mixed in with the soft ones.
        "2.25.0" to listOf("Liam has 140 new lines, playful and proud ones, mixed in with his soft voice."),
        // 2.25.1: Liam's 717 low voice / seductive lines re-recorded with Roy's whisper pick (stock vocoder, EX .5 CF .5).
        "2.25.1" to listOf("Liam sounds more natural when he talks low: his whispered lines are re-recorded."),
        // 2.26.0: the recipe library (recipes/library.json on the media host), Liam's lines for batches 1 to 3.
        "2.26.0" to listOf("A hundred new recipes in the kitchen, breakfasts and desserts too, each kind on its own shelf in Tonight.",
            "Liam talks you through the steps of 75 of them."),
        // 2.26.1: the cook step screen adapts (ui/cooking/CookLayout.kt): two panes on a wide window, else the picture full width.
        "2.26.1" to listOf("Cooking steps use the whole screen on a folded-open phone or a tablet, with a bigger video."),
        // 2.27.0: "What should I eat?" on Tonight (engine/cooking/Picker.kt, ui/cooking/WhatToEat.kt).
        "2.27.0" to listOf("Not sure what to cook? Tap What should I eat? in the kitchen, answer a few quick questions and get three ideas."),
        // 2.27.2: a cooking lesson says only Liam's recorded lines (SpeakingPolicy.World.narratedOnly), the rest is shown.
        "2.27.2" to listOf("With the coach on, only Liam talks you through a recipe. A line he has not recorded yet stays on the screen."),
        // 2.30.0 (cook-fun): cook-basics' eight skills, cook-play's wait moments, taste card, Help and yes chef, cook-notes' voice
        // notes. Three lines, the most Welcome shows (the app's own map has none for it).
        "2.30.0" to listOf("Eight new kitchen skills, from a chicken broth and a white sauce to mayonnaise and seasoning to taste.",
            "Set the kitchen to Chatty and Liam brings a quiz or a dare while a timer runs. Tap Help when something goes wrong, or say yes chef to move on.",
            "Finish a dish and Liam leaves you a voice note. They wait for you in your Cookbook."),
        // 2.31.0 (cook-heat): the heat dial and Cooking together, both the coach's (the app's own map has none for it).
        "2.31.0" to listOf("Choose how forward Liam is: Sweet, Flirty or Spicy. Find Heat on a recipe's page or in Settings. Spicy is never explicit.",
            "Cooking together: turn it on from a recipe's page and you and your date take the steps in turn. Liam hands each step over, and the dish is marked in your Cookbook."),
        // 2.38.0 (cook-238): cook-audit and cook-step's cook fixes, cook-find's search and shopping list, cook-safety's recipe text.
        "2.38.0" to listOf("Find a dish faster: search and filters on Tonight, a one-tap pick, a real shopping list, and recipes you can save for offline.",
            "While you cook: a Previous step button, Pause and +1 min on a timer, one tap to mute Liam with his words written under the step, and swaps when you are missing something.",
            "Safer recipes: core temperatures for chicken and mince, allergens on every dinner, and a timer that chimes even with the phone locked."),
        // 2.37.0 (cook-video): cook-lunch's "lunch" kind and the library's batches 5 to 8 (scripts/stage_library.py).
        "2.37.0" to listOf("98 new recipes: 15 lunches, 25 drinks, and more dinners, breakfasts, sides, snacks and desserts.",
            "Lunch is a new kind of dish: it has its own shelf on Tonight, What should I eat? suggests one around midday, and Plan my week takes lunches too."),
        // 2.36.1 (cook-video): basics3's own step photos and covers (scripts/step_photos.py).
        "2.36.1" to listOf("All 30 new Skills lessons now have their own step photos and covers."),
        // 2.36.0 (cook-236): cook-motion, cook-pick, cook-variety and cook-basics3 merged, the voices' breath fix, the step photos.
        "2.36.0" to listOf("30 more Skills lessons on five new shelves: French sauces, stocks, sauces from around the world, rice and dough, butter and sugar.",
            "Liam opens each cook a different way, What should I eat? shows every option, the screens move more smoothly, and the voices sound cleaner."),
        // 2.35.0 (cook-shelves): the lessons' own step photos and covers (scripts/step_photos.py).
        "2.35.0" to listOf("Lessons are getting their own step photos and covers."),
        // 2.34.0 (cook-shelves): the Skills tab as open shelves, not a road (ui/cooking/Skills.kt).
        "2.34.0" to listOf("Skills are open shelves now: pick any lesson, in any order."),
        // 2.33.0 (cook-audio): Liam's recipe lines come from the media host, a recipe at a time (the app's own map has none for it).
        "2.33.0" to listOf("The app is much smaller: Liam's lines for each lesson and recipe now download when you open it, and stay on your phone for next time."),
        // 2.32.0 (cook-basics2): 24 more skills, the Skills road in seven levels (the app's own map has none for it).
        "2.32.0" to listOf("Twenty-four new kitchen skills, from an omelette and a stir-fry to gravy and a braise. Skills now has seven levels, from First moves to Low and slow."),
    )

    /** MainActivity opened a profile: [who] is read live at every moment (a profile made a kid is a kid at once). */
    fun open(context: Context, who: () -> Profile, prefs: Prefs, mic: MicInput, voice: Voice) = CoachHost.open(context, who, prefs, mic, voice)

    /** 2.24: the Candlelight look for [who]: a grown-up with a voice chosen, the Plain look off (CoachGate.narrates). */
    fun candle(who: Profile, prefs: Prefs): Boolean = CoachHost.candle(who, prefs)

    /** The profile closed or the app left the screen: any line stops. */
    fun close() = CoachHost.close()

    /**
     * A moment the screen shows words for in its own bubble (a cheer pop, the step pop's line): the coach's words to show
     * instead, for how long, or null (the screen's own). [count]: a run's notes or the focus minutes; [afterMs]: the line starts
     * that much later (the step pop's chime first).
     */
    fun line(m: Moment, count: Int? = null, afterMs: Long = 0L): ExtraLine? = CoachHost.line(m, count, afterMs)

    /** A moment with no bubble of its own: the line plays when the voice is quiet, its words over the screen. */
    fun say(m: Moment) = CoachHost.say(m)

    /**
     * A spoken line's narration in the coach's voice (assets/coach/<voice>/course/<SpokenCatalog key>[_w|_m].ogg), as an asset
     * path, when the coach is on for a grown-up profile and that line is recorded; null otherwise (the normal voice). Called on
     * the voice's worker thread.
     */
    fun narration(key: String): String? = CoachHost.narration(key)

    /** 2.27.2: the coach narrates the kitchen for the profile open now (Liam, not hushed): a cooking lesson then says only his lines. */
    fun narratesCooking(): Boolean = CoachHost.narratesCooking()

    /**
     * heat-dial: how forward the coach is for the profile open (engine/praise/Heat: 1 Sweet, 2 Flirty, 3 Spicy; the profile's
     * own setting, Flirty when never set), or null when the coach does not narrate for it (a kid, Off, the Plain look, hushed):
     * then every bag draws as before.
     */
    fun dial(): Int? = CoachHost.dial()

    /** heat-dial: [line]'s heat as assets/coach/heat.json writes it (by the line or its id, then its SpokenCatalog key), or null. */
    fun heat(line: String): Int? = CoachHost.heat(line)

    /** heat-dial: the Heat setting on the recipe page, beside the talk level (where the coach is offered and a voice chosen). */
    @Composable fun HeatPart() = com.bigpapituna.sharpears.afterdark.CoachHeatPart()

    /**
     * 2.31.0 gate: Cooking together (the coach cooks with a couple) is offered and kept for the profile open: the coach is on for
     * it (a grown-up, a voice chosen, the Plain look off), heard now or hushed by Only with headphones.
     */
    fun together(): Boolean = CoachHost.coachOn()

    /** cook-step: the coach's first name ("Liam") when the coach is on for the profile open (as [together]), else null: Settings' captions switch. */
    fun speakerName(): String? = CoachHost.coachName()

    /**
     * cook-shelves: a short written line over the Skills tab's "Try this next" card, in the coach's voice, when the coach is on for
     * the profile open (as [together]: a grown-up, a voice chosen, the Plain look off), else null and the card keeps its plain
     * words. Shown only, never said: no recording, nothing in the spoken catalog. One per lesson, so it holds still on recompose.
     */
    fun tryNext(lessonId: String): String? =
        if (!CoachHost.coachOn()) null else TRY_NEXT[Math.floorMod(lessonId.hashCode(), TRY_NEXT.size)]
    private val TRY_NEXT = listOf("Make this one for me next.", "I picked this one for you. Humour me.", "This one next. I'll stay and watch.")

    /** A step, a try or a run began (a wrong key and a hint may have their line again). */
    fun stepBegan() = CoachHost.stepBegan()

    /** 2.19.0: the player struck a key: a coach reaction held mid-try waits for a pause after it. */
    fun heard() = CoachHost.heard()

    /** Runs [then] once no line of the coach's waits or plays (at once when none does). */
    fun afterLine(then: () -> Unit) = CoachHost.afterLine(then)

    /** The step pop's chime sounds for [ms]: a line playing stops, one waiting waits. */
    fun chime(ms: Long) = CoachHost.chime(ms)

    /** cook-audit: the coach's "Only with headphones" (headphones coming out stop his line, audio/ClipPlayer.kt). */
    fun phonesOnly(): Boolean = CoachHost.phonesOnly()

    /** Whatever plays or waits stops (a page moving on, a screen left). */
    fun hush() = CoachHost.hush()

    /**
     * 2.17 (audit M3): [on] holds every line (none plays or waits) until it is let go: a profile's first lesson holds them until
     * a step is passed, so the first note is heard. What is held is dropped, not kept for later.
     */
    fun hold(on: Boolean) = CoachHost.hold(on)

    /** Settings > Playing, under Encouragement: Coach voice (a grown-up's profile only). */
    @Composable fun SettingsPart(prefs: Prefs, sub: @Composable (String) -> Unit) = CoachSettings(prefs, sub)

    /** The words of a line with no bubble of its own, over every screen. */
    /**
     * 2.24: a grown-up's lesson finish: the coach's voice note, when there is one. cook-notes: none on a dish's finish
     * ([cooking]) while the voice has the kitchen's notes recorded (its finish screen had one: [CookNote]).
     */
    @Composable fun VoiceNote(modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier, cooking: Boolean = false) =
        com.bigpapituna.sharpears.afterdark.VoiceNoteCard(modifier, cooking)

    /** cook-notes: a dish's finish screen, the cook finished at [at]: the voice note it earned (assets/coach/cook_notes.json), if any. */
    @Composable fun CookNote(kitchen: com.bigpapituna.sharpears.data.KitchenStore, at: Long, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) =
        com.bigpapituna.sharpears.afterdark.CookNoteCard(kitchen, at, modifier)

    /** cook-notes: the Cookbook tab's "Voice notes": the notes earned, newest first, and a line for the next. */
    @Composable fun CookNotes(kitchen: com.bigpapituna.sharpears.data.KitchenStore, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) =
        com.bigpapituna.sharpears.afterdark.CookNotesSection(kitchen, modifier)

    /** cook-hello: Tonight has a first-run card for the profile open (afterdark/CoachHello.kt), so it makes a row for it. */
    @Composable fun helloShown(kitchen: com.bigpapituna.sharpears.data.KitchenStore): Boolean =
        com.bigpapituna.sharpears.afterdark.kitchenHelloShown(kitchen)

    /**
     * cook-hello: that card, at the top of Tonight: Liam's intro (Play or Skip) the first time a grown-up opens the kitchen with
     * him narrating it, then a small replay. [onIntro]: how a play of it ended (watched to its end or skipped; a replay or not).
     */
    @Composable fun KitchenHello(kitchen: com.bigpapituna.sharpears.data.KitchenStore, onIntro: (watched: Boolean, replay: Boolean) -> Unit) =
        com.bigpapituna.sharpears.afterdark.KitchenHelloPart(kitchen, onIntro)

    @Composable fun Overlay() = CoachOverlay()
}
