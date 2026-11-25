package com.bigpapituna.sharpears.afterdark

import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.BuildConfig
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.engine.cooking.KitchenHello
import com.bigpapituna.sharpears.ui.ChunkyButton
import com.bigpapituna.sharpears.ui.cooking.HostedVideo
import com.bigpapituna.sharpears.ui.cooking.HostedVideoDialog
import com.bigpapituna.sharpears.ui.cooking.VideoEnd
import com.bigpapituna.sharpears.ui.family.LocalProfile
import com.bigpapituna.sharpears.ui.reducedMotion

/**
 * cook-hello: Liam's intro video (docs: sharp-ears-audit/intro-video.md), on the media host beside the step clips and never in
 * the APK. A remade video gets a new name here, so a phone that cached the old one fetches it again. Nothing offers it until
 * the host has answered that it is there ([there]): a 404 shows nothing, and a host that could not be asked is asked again the
 * next time the kitchen or Settings opens.
 */
internal object LiamIntro {
    const val PATH = "cooking/intro/liam-intro.mp4"
    const val LABEL = "Liam's intro video"
    /** The host has it (true), has not (false), or nobody knows yet (null). */
    val there = mutableStateOf<Boolean?>(null)
    @Volatile private var asking = false

    fun url(): String? = BuildConfig.MEDIA_BASE_URL.takeIf { it.isNotEmpty() }?.let { it + PATH }

    suspend fun ask() {
        if (there.value != null || asking) return
        val u = url() ?: run { there.value = false; return }
        asking = true
        try { there.value = HostedVideo.there(u) } finally { asking = false }
        Log.d(TAG, "coach: intro ${when (there.value) { true -> "on the host"; false -> "not on the host"; null -> "not asked, again later" }}")
    }

    /** It could not play after all (gone from the host, a bad file): nothing offers it again until the next start. */
    fun failed() { there.value = false }
}

/** cook-hello: the words of the kitchen's first-run card. */
internal object HelloCopy {
    const val TITLE = "Meet Liam"
    const val LINE = "45 seconds on how cooking with him works: what he does, and what you can say back."
    const val PLAY = "Play"
    const val SKIP = "Skip"
    const val REPLAY = "Watch Liam's intro"
}

/**
 * cook-hello (Extras.helloShown): Tonight has a card for the profile open, so it makes a row for it. Asks the host about the
 * intro the first time the voice narrates the kitchen here.
 */
@Composable
internal fun kitchenHelloShown(kitchen: KitchenStore): Boolean {
    val me = LocalProfile.current
    if (!CoachGate.offered(me)) return false
    val prefs = CoachHost.prefs ?: return false
    val pv = prefs.version.intValue
    val narrates = remember(pv, me.id) { CoachHost.narratesCooking() }
    if (narrates) LaunchedEffect(Unit) { LiamIntro.ask() }
    val kv = kitchen.version.intValue
    val intro = remember(kv) { kitchen.book.extra(KitchenHello.INTRO_KEY) }
    return KitchenHello.card(me.audience, narrates, LiamIntro.there.value, intro) != KitchenHello.Card.NONE
}

/**
 * cook-hello (Extras.KitchenHello): the card at the top of Tonight. The first time the kitchen opens with Liam narrating it (a
 * grown-up, Liam chosen, not hushed by Only with headphones, the Plain look off: CoachHost.narratesCooking), "Meet Liam" with
 * Play and Skip; it never plays by itself, and it stays until it is watched or skipped. After that, a small "Watch Liam's
 * intro". [onIntro] hears how each play ended (watched, or skipped with the card's Skip or the player's), and whether it was a
 * replay; a play that fails says nothing and the card goes quietly.
 */
@Composable
internal fun KitchenHelloPart(kitchen: KitchenStore, onIntro: (watched: Boolean, replay: Boolean) -> Unit) {
    val me = LocalProfile.current
    if (!CoachGate.offered(me)) return
    val prefs = CoachHost.prefs ?: return
    val pv = prefs.version.intValue
    val narrates = remember(pv, me.id) { CoachHost.narratesCooking() }
    val kv = kitchen.version.intValue
    val intro = remember(kv) { kitchen.book.extra(KitchenHello.INTRO_KEY) }
    val card = KitchenHello.card(me.audience, narrates, LiamIntro.there.value, intro)
    var playing by remember { mutableStateOf<Boolean?>(null) }     // a play open: is it a replay?
    fun answer(how: String) { kitchen.book.setExtra(KitchenHello.INTRO_KEY, how); Log.d(TAG, "coach: intro $how by ${me.id}") }
    val still = reducedMotion()
    // The row appears with the card in it: a fade and a short grow, so the shelves below move down, not jump (none with reduced motion).
    val enter = remember { MutableTransitionState(still) }.apply { targetState = true }
    AnimatedVisibility(enter, enter = if (still) EnterTransition.None else fadeIn(tween(150)) + expandVertically(tween(220, easing = FastOutSlowInEasing))) {
        // The intro answered: the card gives way to the small replay, a cross-fade as the row shrinks.
        AnimatedContent(card, transitionSpec = {
            if (still) EnterTransition.None togetherWith ExitTransition.None
            else (fadeIn(tween(150)) togetherWith fadeOut(tween(120))).using(SizeTransform(clip = false) { _, _ -> tween(220, easing = FastOutSlowInEasing) })
        }, label = "hello") { shown ->
            when (shown) {
                KitchenHello.Card.INTRO -> IntroCard(onPlay = { playing = false }, onSkip = { answer(KitchenHello.SKIPPED); onIntro(false, false) })
                KitchenHello.Card.REPLAY -> Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                    AssistChip(onClick = { playing = true }, label = { Text(HelloCopy.REPLAY) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_play_arrow), contentDescription = null, modifier = Modifier.size(18.dp)) })
                }
                KitchenHello.Card.NONE -> {}
            }
        }
    }
    val replay = playing
    val url = LiamIntro.url()
    if (replay != null && url != null) HostedVideoDialog(url, LiamIntro.LABEL) { end ->
        playing = null
        when (end) {
            VideoEnd.WATCHED -> { if (!replay) answer(KitchenHello.WATCHED); onIntro(true, replay) }
            VideoEnd.SKIPPED -> { if (!replay) answer(KitchenHello.SKIPPED); onIntro(false, replay) }
            VideoEnd.FAILED -> LiamIntro.failed()
        }
    }
}

/** "Meet Liam": what it is in a line, Play (the screen's main action) and Skip. */
@Composable
private fun IntroCard(onPlay: () -> Unit, onSkip: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp).clip(MaterialTheme.shapes.large)
        .background(c.surfaceContainerHigh).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(HelloCopy.TITLE, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(HelloCopy.LINE, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ChunkyButton(onClick = onPlay) {
                Icon(painterResource(R.drawable.ic_play_arrow), contentDescription = null, modifier = Modifier.size(20.dp))
                Text(HelloCopy.PLAY, Modifier.padding(start = 6.dp))
            }
            TextButton(onClick = onSkip, Modifier.heightIn(min = 48.dp)) { Text(HelloCopy.SKIP) }
        }
    }
}

/**
 * cook-hello: Settings > Playing > Coach voice, "Watch Liam's intro", while a voice is chosen and the host has it (a grown-up's
 * Settings only: CoachSettings returns before this for anyone else). A replay changes nothing and sends nothing.
 */
@Composable
internal fun IntroReplayRow() {
    LaunchedEffect(Unit) { LiamIntro.ask() }
    var playing by remember { mutableStateOf(false) }
    if (LiamIntro.there.value == true) TextButton(onClick = { playing = true }, Modifier.heightIn(min = 48.dp)) {
        Icon(painterResource(R.drawable.ic_play_arrow), contentDescription = null, modifier = Modifier.size(20.dp))
        Text(HelloCopy.REPLAY, Modifier.padding(start = 6.dp))
    }
    val url = LiamIntro.url()
    if (playing && url != null) HostedVideoDialog(url, LiamIntro.LABEL) { end -> playing = false; if (end == VideoEnd.FAILED) LiamIntro.failed() }
}
