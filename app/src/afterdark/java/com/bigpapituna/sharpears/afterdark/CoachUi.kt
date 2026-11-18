package com.bigpapituna.sharpears.afterdark

import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.RadioButton
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.Prefs
import com.bigpapituna.sharpears.engine.family.PlainLook
import com.bigpapituna.sharpears.engine.lessons.CheerFrequency
import com.bigpapituna.sharpears.ui.LocalPlain
import com.bigpapituna.sharpears.ui.family.LocalParentGate
import com.bigpapituna.sharpears.ui.family.LocalProfile
import com.bigpapituna.sharpears.ui.pup.BubbleTail
import com.bigpapituna.sharpears.ui.pup.CheerBubble
import kotlinx.coroutines.delay

/** The words of Settings > Playing > Coach voice, its one-time notice and its question (2.16). */
internal object CoachCopy {
    const val TITLE = "Coach voice"
    const val LINE = "A low, flirty grown-up voice cheers you on while you play, its words on screen. For adults only. " +
        "It follows Encouragement: as often, and quiet when that is Off."
    const val OFF = "Off"
    const val PLAIN = "Off in Plain look."
    const val QUIET = "Encouragement is Off, so the coach stays quiet."
    const val NOTICE_TITLE = "For adults only"
    const val NOTICE = "The coach voice is flirty and suggestive: a low voice saying things like \"Good girl\" or \"Good boy\" and " +
        "\"Just like that\". It is never explicit, but it is meant for grown-ups. Keep it off on a profile a child uses, and " +
        "wear headphones around others."
    const val NOTICE_YES = "Turn it on"
    const val NOTICE_NO = "Not now"
    const val ASK = "How should your coach talk to you?"
    const val AS_WOMAN = "As a woman"
    const val AS_MAN = "As a man"
    /** 2.17 (audit M4): neither: the lines for anyone. */
    const val BY_NAME = "Just use my name"
    /** 2.17 (audit M3): the mic hears again after a line. */
    /** 2.20 voice packs: a voice whose course is not on the phone yet, its download, a failed one, the preview. */
    const val DOWNLOAD = "Download, ${VoicePacks.SIZE}"
    const val DOWNLOADING = "Downloading"
    const val FAILED = "Download failed. Tap to try again."
    const val LISTEN = "Listen"
    /** 2.24: the coach stays quiet on the phone's speaker. */
    const val PHONES = "Only with headphones"
    const val PHONES_LINE = "The coach stays quiet unless headphones are in."
    /** 2.24 voice notes, on a lesson's finish. */
    fun noteTitle(voice: String) = "$voice left you a voice note"
    const val NOTE_TAP = "Tap to listen"
    const val NOTE_PLAY = "Play voice note"
    const val NOTE_STOP = "Stop voice note"
    /** cook-notes: the Cookbook tab's section of the notes earned after cooking. */
    const val COOK_NOTES = "Voice notes"
    const val COOK_NOTES_FIRST = "Finish a dish to hear the first one."
    const val COOK_NOTES_NEXT = "Cook once more to hear the next one."
    const val COOK_NOTES_PHONES = "Put your headphones in to listen."
    /** heat-dial: how forward the coach is, Sweet / Flirty / Spicy (CoachGate.HEATS, in order), one plain line each. */
    const val HEAT = "Heat"
    /** cook-audio: the recipe page's quiet line while a recipe's lines come in, or when some did not. */
    fun audioLoading(voice: String, pct: Int) = "Downloading $voice's lines for this recipe: $pct%"
    fun audioFailed(voice: String) = "Some of $voice's lines did not download. They show on screen until they do."
    /** cook-audio: Settings, under the voice: the recipe lines kept on the phone. */
    fun audioKept(mb: String) = "Kitchen lines on this phone: $mb"
    const val AUDIO_KEPT_LINE = "They download again as you open recipes."
    const val AUDIO_CLEAR = "Clear"
    val HEAT_NAMES = listOf("Sweet", "Flirty", "Spicy")
    val HEAT_LINES = listOf("Warm and kind. No innuendo.", "Playful teasing and a little innuendo.",
        "Bolder innuendo and more wanting. Never explicit.")
}

/**
 * heat-dial: Heat, Sweet / Flirty / Spicy (CoachGate.HEAT_KEY, the profile's own file beside the voice; Flirty when never set),
 * read at every line, so a change takes effect at the next one. Settings shows radio rows with each one's line ([rows]); the
 * recipe page chips and the chosen one's line, as its talk level does. Only where the coach is offered and a voice chosen.
 */
@Composable
private fun HeatChoice(prefs: Prefs, rows: Boolean, modifier: Modifier = Modifier, heading: (@Composable (String) -> Unit)? = null) {
    val me = LocalProfile.current
    var heat by remember(prefs) { mutableStateOf(CoachGate.heatOf(prefs.extraString(CoachGate.HEAT_KEY))) }
    fun set(h: Int) {
        heat = h; prefs.setExtraString(CoachGate.HEAT_KEY, CoachGate.heatWord(h)); Log.d(TAG, "coach: heat ${CoachGate.heatWord(h)} for ${me.id}")
        CookAudioHost.again()       // cook-audio: the recipe open's takes at the new heat
    }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    if (rows) Column(modifier) {
        // 2.32.0 walk fix: Settings' own heading, as Coach voice above it (it was the small grey line of a question).
        if (heading != null) heading(CoachCopy.HEAT) else Text(CoachCopy.HEAT, style = MaterialTheme.typography.bodySmall, color = dim, modifier = Modifier.padding(top = 8.dp))
        Column(Modifier.selectableGroup().padding(top = 4.dp)) {
            for (h in com.bigpapituna.sharpears.engine.praise.Heat.RANGE) ChoiceRow(CoachCopy.HEAT_NAMES[h - 1], heat == h, CoachCopy.HEAT_LINES[h - 1]) { set(h) }
        }
    } else Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // ponytail: chips with the chosen one's line only, the talk level's pattern beside it; radio rows with a line each
        // (Settings') if the recipe page should spell out all three.
        Text(CoachCopy.HEAT, style = MaterialTheme.typography.labelLarge, color = dim)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (h in com.bigpapituna.sharpears.engine.praise.Heat.RANGE)
                androidx.compose.material3.FilterChip(heat == h, { set(h) }, label = { Text(CoachCopy.HEAT_NAMES[h - 1]) })
        }
        Text(CoachCopy.HEAT_LINES[heat - 1], style = MaterialTheme.typography.bodySmall, color = dim)
    }
}

/** heat-dial: the recipe page's Heat, beside the talk level: a grown-up (CoachGate.offered) with a voice chosen, the Plain look off. */
@Composable
internal fun CoachHeatPart() {
    if (!CoachGate.offered(LocalProfile.current) || LocalPlain.current.on) return
    val prefs = CoachHost.prefs ?: return
    if (CoachGate.voiceOf(prefs.extraString(CoachGate.KEY), remember { CoachHost.voices() }.map { it.id }) == null) return
    HeatChoice(prefs, rows = false)
}

/**
 * cook-audio (2.33.0): the recipe page's part, under Heat: [r]'s lines start coming as the page opens (CookAudioHost.want, which
 * asks the wall itself), with one quiet line while they do (a percentage) or when some did not (they come at the next open).
 * Nothing for a kid, the Plain look, Off, or once they are all in.
 */
@Composable
internal fun CookAudioPart(r: com.bigpapituna.sharpears.engine.cooking.Recipe, modifier: Modifier) {
    if (!CoachGate.offered(LocalProfile.current) || LocalPlain.current.on) return
    LaunchedEffect(r.id) { CookAudioHost.want(r) }
    val p = CookAudioHost.progress.value?.takeIf { it.recipe == r.id && !it.prefetch && it.total > 0 } ?: return
    val prefs = CoachHost.prefs ?: return
    val voices = remember { CoachHost.voices() }
    val name = CoachGate.voiceOf(prefs.extraString(CoachGate.KEY), voices.map { it.id })?.let { v -> voices.firstOrNull { it.id == v }?.name } ?: return
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (p.failed) CoachCopy.audioFailed(name) else CoachCopy.audioLoading(name, p.done * 100 / p.total),
            style = MaterialTheme.typography.bodySmall, color = dim)
        if (!p.failed) androidx.compose.material3.LinearProgressIndicator(progress = { p.done / p.total.toFloat() }, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * Settings > Playing > Coach voice, under Encouragement (2.16): Off or one of the build's voices (CoachHost.voices: whatever
 * folders it has, a new one a new choice), then how the coach talks to the player (as a woman or a man), for a grown-up's
 * profile only ([CoachGate.offered]: never a kid's or a big kid's, whatever is stored). Off by default. Turning it on from Off
 * asks the parent gate every time (LocalParentGate.guard), the first time also the notice that it is flirty and for adults only,
 * and how to talk to them when that was never answered; changing the voice while it is on, the woman or man answer, or Off need
 * none of that. In the Plain look it reads "Off in Plain look." (the choice kept). The values are the profile's own
 * (Prefs.extraString, CoachGate.KEY and FOR_KEY), never written to the brief's settings log (it would reach the AI brief and the
 * email).
 */
@Composable
internal fun CoachSettings(prefs: Prefs, sub: @Composable (String) -> Unit) {
    val me = LocalProfile.current
    if (!CoachGate.offered(me)) return
    val voices = remember { CoachHost.voices() }
    if (voices.isEmpty()) return
    val gate = LocalParentGate.current
    val plain = LocalPlain.current.on
    val v = prefs.version.intValue
    val chosen = if (v >= 0) CoachGate.voiceOf(prefs.extraString(CoachGate.KEY), voices.map { it.id }) else null
    val forStored = if (v >= 0) prefs.extraString(CoachGate.FOR_KEY)?.takeIf { CoachGate.answered(it) } else null
    // Turning on: the voice waiting for the notice and the question, and which of the two shows.
    var turningOn by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf(false) }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    fun set(voice: String?) {
        prefs.setExtraString(CoachGate.KEY, voice ?: CoachGate.OFF)
        if (voice == null || voice != chosen) CoachHost.hush()
        CoachHost.on()
        Log.d(TAG, "coach: voice ${voice ?: "off"} for ${me.id}")
    }
    /**
     * 2.20: on with [voice] once its course is on the phone; else its pack downloads first and the voice in use stays until it
     * is in (VoicePacks: the app's download, it goes on after Settings is left), then switches, unless the choice changed meanwhile.
     */
    fun fetch(voice: String, switch: Boolean) {
        val before = prefs.extraString(CoachGate.KEY)
        VoicePacks.download(voice) { CoachHost.packIn(voice); if (switch && prefs.extraString(CoachGate.KEY) == before) set(voice) }
    }
    fun turnOn(voice: String) = if (CoachHost.ready(voice)) set(voice) else fetch(voice, switch = true)
    fun setFor(w: String) { prefs.setExtraString(CoachGate.FOR_KEY, w); CoachHost.on(); Log.d(TAG, "coach: talks to ${me.id} as $w"); CookAudioHost.again() }
    /** After the gate: the notice once, the question once, then on. */
    fun proceed(voice: String) {
        when {
            prefs.extraFlag(CoachGate.NOTICE_KEY) != true -> { turningOn = voice; notice = true; Log.d(TAG, "coach: the notice") }
            !CoachGate.answered(prefs.extraString(CoachGate.FOR_KEY)) -> { turningOn = voice; notice = false; Log.d(TAG, "coach: asks how to talk") }
            else -> { turningOn = null; turnOn(voice) }
        }
    }
    sub(CoachCopy.TITLE)
    if (plain) { Text(CoachCopy.PLAIN, style = MaterialTheme.typography.bodyMedium, color = dim); return }
    Text(CoachCopy.LINE, style = MaterialTheme.typography.bodySmall, color = dim)
    Column(Modifier.selectableGroup().padding(top = 4.dp)) {
        ChoiceRow(CoachCopy.OFF, chosen == null) { if (chosen != null) set(null) }
        for (voice in voices) {
            val pack = VoicePacks.states[voice.id]
            val detail = when (pack) {
                is VoicePacks.State.Loading -> CoachCopy.DOWNLOADING + (pack.fraction?.let { ", ${(it * 100).toInt()}%" } ?: "")
                VoicePacks.State.Failed -> CoachCopy.FAILED
                null -> CoachCopy.DOWNLOAD.takeUnless { CoachHost.ready(voice.id) }
            }
            // The preview is in the APK for every voice; from Off it asks the gate first, like turning the coach on.
            val listen = { if (chosen == null) gate.guard { CoachHost.preview(voice.id) } else CoachHost.preview(voice.id) }
            ChoiceRow(voice.name, chosen == voice.id, detail, listen) {
                when {
                    chosen == voice.id -> if (!CoachHost.ready(voice.id)) fetch(voice.id, switch = false)
                    chosen != null -> turnOn(voice.id)                     // on already: another voice, no gate
                    else -> gate.guard { proceed(voice.id) }
                }
            }
        }
    }
    if (chosen != null) {
        Text(CoachCopy.ASK, style = MaterialTheme.typography.bodySmall, color = dim, modifier = Modifier.padding(top = 8.dp))
        // 2.17: three answers as radio rows (a third segment did not fit the cover screen with its words).
        Column(Modifier.selectableGroup().padding(top = 4.dp)) {
            ChoiceRow(CoachCopy.AS_WOMAN, forStored == "w") { setFor("w") }
            ChoiceRow(CoachCopy.AS_MAN, forStored == "m") { setFor("m") }
            ChoiceRow(CoachCopy.BY_NAME, forStored == CoachGate.NAME) { setFor(CoachGate.NAME) }
        }
        // heat-dial: how forward the coach is, beside the voice and how it talks to you.
        HeatChoice(prefs, rows = true, heading = sub)
        // cook-audio: the recipe lines downloaded so far, and Clear (shown once there are some).
        val kept = CookAudioHost.bytes.longValue
        if (kept > 0) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(CoachCopy.audioKept("%.1f MB".format(kept / 1e6)), style = MaterialTheme.typography.bodyLarge)
                Text(CoachCopy.AUDIO_KEPT_LINE, style = MaterialTheme.typography.bodySmall, color = dim)
            }
            TextButton(onClick = { CookAudioHost.clear() }) { Text(CoachCopy.AUDIO_CLEAR) }
        }
        if (PlainLook.cheerFrequency(false, prefs.cheerFrequency) == CheerFrequency.OFF)
            Text(CoachCopy.QUIET, style = MaterialTheme.typography.bodySmall, color = dim)
        // 2.24: only through headphones (CoachHost.speakerHushed).
        val phones = prefs.extraFlag(VoiceNotes.PHONES_KEY) == true
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp)
            .toggleable(phones, role = Role.Switch) { prefs.setExtraFlag(VoiceNotes.PHONES_KEY, it); CoachHost.hush(); CoachHost.on() },
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(CoachCopy.PHONES, style = MaterialTheme.typography.bodyLarge)
                Text(CoachCopy.PHONES_LINE, style = MaterialTheme.typography.bodySmall, color = dim)
            }
            Switch(phones, onCheckedChange = null)
        }
    }
    val waiting = turningOn
    if (waiting != null && notice) AlertDialog(onDismissRequest = { turningOn = null; notice = false },
        title = { Text(CoachCopy.NOTICE_TITLE) },
        text = { Text(CoachCopy.NOTICE) },
        confirmButton = { TextButton(onClick = { notice = false; prefs.setExtraFlag(CoachGate.NOTICE_KEY, true); proceed(waiting) }) { Text(CoachCopy.NOTICE_YES) } },
        dismissButton = { TextButton(onClick = { turningOn = null; notice = false; Log.d(TAG, "coach: the notice, not now") }) { Text(CoachCopy.NOTICE_NO) } })
    else if (waiting != null) AlertDialog(onDismissRequest = { turningOn = null },
        title = { Text(CoachCopy.ASK) },
        text = {
            Column {
                for ((w, label) in listOf("w" to CoachCopy.AS_WOMAN, "m" to CoachCopy.AS_MAN, CoachGate.NAME to CoachCopy.BY_NAME))
                    TextButton(onClick = { setFor(w); turningOn = null; turnOn(waiting) }, modifier = Modifier.fillMaxWidth()) { Text(label) }
            }
        },
        confirmButton = {})
}

/**
 * One choice of a list: the whole row selects it, TalkBack reads it as a radio button. 2.20: a voice's row may have a [detail]
 * line under its name (its download) and a Listen button ([listen], its preview).
 */
@Composable
private fun ChoiceRow(label: String, selected: Boolean, detail: String? = null, listen: (() -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (listen != null) TextButton(onClick = listen) { Text(CoachCopy.LISTEN) }
    }
}

/**
 * The words of a line that has no bubble of its own (a lesson's first playing step, its finish and stars, a wrong key, a hint,
 * the comeback card, Done for today): the pup's gold bubble at the top of the screen for the line's length, fading in and out.
 * Drawn over every screen by MainActivity and over the song recap's window; never for a kid's or big kid's profile (nothing
 * plays for one either). It takes no touches.
 */
@Composable
internal fun CoachOverlay() {
    if (!CoachGate.offered(LocalProfile.current) || LocalPlain.current.on) return
    val c = CoachHost.caption.value
    var shown by remember { mutableStateOf<CoachHost.Caption?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(c?.seq) {
        if (c == null) { visible = false; return@LaunchedEffect }
        shown = c
        visible = true
        delay(c.ms)
        visible = false
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 8.dp, start = 16.dp, end = 16.dp), contentAlignment = Alignment.TopCenter) {
        val words = shown?.text
        if (words != null) AnimatedVisibility(visible, enter = fadeIn() + slideInVertically { -it / 2 }, exit = fadeOut() + slideOutVertically { -it / 2 }) {
            CheerBubble(words, BubbleTail.BOTTOM, Modifier.widthIn(max = 340.dp), MaterialTheme.typography.titleSmall)
        }
        // 2.17 (audit M3): "Listening again" as the mic hears again after a line (the Stage's since 2.18).
        com.bigpapituna.sharpears.ui.ListeningAgain(hidden = visible)
    }
}

/**
 * 2.24 voice notes: on a grown-up's lesson finish, "Liam left you a voice note" with a play button (CoachHost.peekNote: the
 * next one, given as it shows; none when the voice has not recorded it). The words show once it plays. Nothing for a kid.
 */
@Composable
internal fun VoiceNoteCard(modifier: Modifier, cooking: Boolean = false) {
    if (!CoachGate.offered(LocalProfile.current) || LocalPlain.current.on) return
    // cook-notes: a dish's finish had the kitchen's own note on its finish screen (CookNoteCard), so not this one too.
    if (cooking && remember { CoachHost.cookNotesHere() }) return
    val note = remember { CoachHost.peekNote() } ?: return
    LaunchedEffect(note) { CoachHost.noteGiven(note) }
    NoteCard(note, modifier)
}

/**
 * cook-notes: on a dish's finish screen (CookFinish), the note this cook earned (CoachHost.cookNote: once a cook, kept in the
 * profile's kitchen), in 2.24's card. Nothing for a kid, in the Plain look, or when there is none.
 */
@Composable
internal fun CookNoteCard(kitchen: com.bigpapituna.sharpears.data.KitchenStore, at: Long, modifier: Modifier) {
    if (!CoachGate.offered(LocalProfile.current) || LocalPlain.current.on) return
    val note = remember(at) { CoachHost.cookNote(kitchen, at) } ?: return
    NoteCard(note, modifier)
}

/** 2.24's card: "<voice> left you a voice note", play / stop, the words once it plays. */
@Composable
private fun NoteCard(note: CoachHost.Note, modifier: Modifier) {
    var playing by remember { mutableStateOf(false) }
    var heard by remember { mutableStateOf(false) }
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.primaryContainer).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledIconButton(onClick = {
            if (playing) { CoachHost.hush(); playing = false }
            else CoachHost.playNote(note, started = { playing = true; heard = true }, ended = { playing = false })
        }, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(if (playing) R.drawable.ic_stop else R.drawable.ic_play_arrow), contentDescription = if (playing) CoachCopy.NOTE_STOP else CoachCopy.NOTE_PLAY)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(CoachCopy.noteTitle(note.voiceName), style = MaterialTheme.typography.titleSmall, color = c.onPrimaryContainer)
            Text(if (heard) note.caption else CoachCopy.NOTE_TAP, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                color = c.onPrimaryContainer.copy(alpha = 0.8f))
        }
    }
}

private val NOTE_DAY = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy")

/**
 * cook-notes: the Cookbook tab's "Voice notes" (CoachHost.cookShelf): each note earned that the voice has recorded, newest
 * first, by its first words and its day, with play / stop and its words once played; then one quiet line when another cook
 * would bring one. Never a locked note's words. With Only with headphones on and none in, the list stays and a line asks for them.
 */
@Composable
internal fun CookNotesSection(kitchen: com.bigpapituna.sharpears.data.KitchenStore, modifier: Modifier) {
    if (!CoachGate.offered(LocalProfile.current) || LocalPlain.current.on) return
    val shelf = remember(kitchen.version.intValue) { CoachHost.cookShelf(kitchen) } ?: return
    var playing by remember { mutableStateOf<String?>(null) }
    val heard = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { if (playing != null) CoachHost.hush() } }
    val c = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(CoachCopy.COOK_NOTES, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() })
        if (shelf.hushed && shelf.notes.isNotEmpty()) Text(CoachCopy.COOK_NOTES_PHONES, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        for ((e, n) in shelf.notes) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val on = playing == e.key
            if (!shelf.hushed) FilledIconButton(onClick = {
                if (on) { CoachHost.hush(); playing = null }
                else CoachHost.playNote(n, started = { playing = e.key; if (e.key !in heard) heard += e.key }, ended = { if (playing == e.key) playing = null })
            }, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(if (on) R.drawable.ic_stop else R.drawable.ic_play_arrow), contentDescription = if (on) CoachCopy.NOTE_STOP else CoachCopy.NOTE_PLAY)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(CookNotes.title(n.caption), style = MaterialTheme.typography.titleSmall)
                Text(e.day.format(NOTE_DAY), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                if (e.key in heard) Text(n.caption, style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = c.onSurfaceVariant)
            }
        }
        if (shelf.next) Text(if (shelf.notes.isEmpty()) CoachCopy.COOK_NOTES_FIRST else CoachCopy.COOK_NOTES_NEXT,
            style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
    }
}
