@file:Suppress("UNUSED_PARAMETER")

package com.bigpapituna.sharpears.extras

import android.content.Context
import androidx.compose.runtime.Composable
import com.bigpapituna.sharpears.audio.MicInput
import com.bigpapituna.sharpears.audio.Voice
import com.bigpapituna.sharpears.data.Prefs
import com.bigpapituna.sharpears.engine.family.Profile

/**
 * The extra's door on a build without it (src/noafterdark; app/build.gradle.kts picks this file when secrets.properties has no
 * AFTERDARK=true, or with -Psharpears.afterdark=false). Every call does nothing: no line is ever taken, nothing is shown, the
 * screens keep their own words. src/afterdark has the same object with the same calls.
 */
object Extras {
    /** This build has the extra. */
    const val BUILT = false

    /** What's new lines the extra adds, by version: none. */
    val WHATS_NEW: Map<String, List<String>> = emptyMap()

    /** MainActivity opened a profile: [who] is read live at every moment. */
    fun open(context: Context, who: () -> Profile, prefs: Prefs, mic: MicInput, voice: Voice) {}

    /** 2.24: the Candlelight look for [who]: never without the extra. */
    fun candle(who: Profile, prefs: Prefs): Boolean = false

    /** The profile closed or the app left the screen. */
    fun close() {}

    /** A moment the screen shows words for in its own bubble: the words to show instead, or null for its own. */
    fun line(m: Moment, count: Int? = null, afterMs: Long = 0L): ExtraLine? = null

    /** A moment with no bubble of its own. */
    fun say(m: Moment) {}

    /** A spoken line's own narration (an asset path) for the profile open: none here. */
    fun narration(key: String): String? = null

    /** 2.27.2: the extra narrates the kitchen for the profile open: never here. */
    fun narratesCooking(): Boolean = false

    /** heat-dial: the extra's dial for the profile open (Heat, 1 to 3): none here, so every bag draws as before. */
    fun dial(): Int? = null

    /** heat-dial: [line]'s heat (by the line, its id or its key) as the extra wrote it down: none here. */
    fun heat(line: String): Int? = null

    /** heat-dial: its dial on the recipe page, beside the talk level: nothing. */
    @Composable fun HeatPart() {}

    /** 2.31.0: the extra offers Cooking together for the profile open: never here. */
    fun together(): Boolean = false

    /** cook-step: the extra's voice's first name for the profile open (Settings' captions switch): none here. */
    fun speakerName(): String? = null

    /** A step, a try or a run began. */
    fun stepBegan() {}

    /** 2.19.0: the player struck a key (nothing to do without the extra). */
    fun heard() {}

    /** cook-shelves: the extra's own words over the Skills tab's "Try this next" card for [lessonId]: none, the card keeps its own. */
    fun tryNext(lessonId: String): String? = null

    /** Runs [then] once no line of the extra plays: at once here. */
    fun afterLine(then: () -> Unit) = then()

    /** The step pop's chime sounds for [ms]. */
    fun chime(ms: Long) {}

    /** cook-audit: the extra's voice may sound only through headphones (none here). */
    fun phonesOnly(): Boolean = false

    /** Whatever the extra plays stops (a page moving on, a screen left). */
    fun hush() {}

    /** Holds the extra's lines until let go (a profile's first lesson, until a step is passed): nothing to hold here. */
    fun hold(on: Boolean) {}

    /** Its part of Settings > Playing, under Encouragement: nothing. */
    @Composable fun SettingsPart(prefs: Prefs, sub: @Composable (String) -> Unit) {}

    /** Its words over every screen: nothing. */
    /** 2.24: its part of a grown-up's lesson finish ([cooking]: a dish's): nothing. */
    @Composable fun VoiceNote(modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier, cooking: Boolean = false) {}

    /** cook-notes: its part of a dish's finish screen, the cook finished at [at]: nothing. */
    @Composable fun CookNote(kitchen: com.bigpapituna.sharpears.data.KitchenStore, at: Long, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {}

    /** cook-notes: its section of the Cookbook tab: nothing. */
    @Composable fun CookNotes(kitchen: com.bigpapituna.sharpears.data.KitchenStore, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {}

    /** cook-hello: Tonight's first-run card for the profile open: none here, so Tonight makes no row for it. */
    @Composable fun helloShown(kitchen: com.bigpapituna.sharpears.data.KitchenStore): Boolean = false

    /** cook-hello: that card: nothing. */
    @Composable fun KitchenHello(kitchen: com.bigpapituna.sharpears.data.KitchenStore, onIntro: (watched: Boolean, replay: Boolean) -> Unit) {}

    @Composable fun Overlay() {}
}
