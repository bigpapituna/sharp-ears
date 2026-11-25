package com.bigpapituna.sharpears.ui.cooking

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.bigpapituna.sharpears.ui.reducedMotion
import com.bigpapituna.sharpears.ui.motion.shaking
import com.bigpapituna.sharpears.ui.motion.shakeOnce
import com.bigpapituna.sharpears.ui.motion.Haptics
import com.bigpapituna.sharpears.ui.Good
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.engine.cooking.CardKind
import com.bigpapituna.sharpears.engine.cooking.CookPlay
import com.bigpapituna.sharpears.engine.cooking.PlayCard
import com.bigpapituna.sharpears.engine.cooking.PlayContent
import com.bigpapituna.sharpears.engine.cooking.Rescue
import com.bigpapituna.sharpears.engine.cooking.Taste

/*
 * cook-play: the session's small cards under the step (a wait moment, the taste card, "what's next"'s peek) and the rescue
 * sheet. The words come from engine/cooking/CookPlay.kt; CookSession decides when each shows.
 */

/**
 * The room a card takes under a stacked picture (CookStepLayout's extra): three lines of words (72 dp), a row of answers (40 dp,
 * two rows for the taste card's four), the gaps and the padding; the peek's (its label row in place of the answers) is the same.
 */
internal fun playCardRoom(card: PlayCard?): Dp = if (card != null && card.kind == CardKind.TASTE && card.picked < 0) 188.dp else 140.dp

/**
 * A card waiting for an answer: its question and two buttons (a quiz's or a tease's answers, a dare's Done and Skip) or the taste
 * card's four; answered, the line said for it in their place. [hint]: what to say (CookPlay.earsHint) while the mic listens, on the
 * card itself as well as in the header chip.
 * cook-motion: the answer shows on the buttons first, for [ANSWER_SHOWN_MS] before they go: a quiz's right answer turns green and
 * pops (a spring 1 to 1.06 and back, dampingRatio 0.5); a wrong one shakes (ParentGate's shake) while the right one is outlined
 * green; a tease's, a dare's or the taste card's pick (no right answer) pops in the accent. With reduced motion, the colours alone.
 */
@Composable
internal fun PlayCardView(card: PlayCard, play: PlayContent, haptics: Haptics? = null, modifier: Modifier = Modifier, hint: String? = null, onPick: (Int) -> Unit) {
    val question = when (card.kind) { CardKind.TASTE -> CookPlay.TASTE_ASK; else -> play.wait(card.id)?.say ?: return }
    val answers = when (card.kind) { CardKind.TASTE -> Taste.entries.map { it.label }; else -> play.wait(card.id)?.answers ?: return }
    val right = if (card.kind == CardKind.QUIZ) play.wait(card.id)?.right?.takeIf { it >= 0 } else null
    val still = reducedMotion()
    // The buttons stay a moment after the pick, showing it (a recreate within the moment shows the rest of it).
    val buttons = remember(card.id, card.step, card.picked) {
        mutableStateOf(card.picked < 0 || SystemClock.elapsedRealtime() - card.since < ANSWER_SHOWN_MS) }
    val pop = remember(card.id, card.step) { Animatable(1f) }
    val shake = remember(card.id, card.step) { Animatable(0f) }
    val shakePx = with(LocalDensity.current) { 10.dp.toPx() }
    LaunchedEffect(card.id, card.step, card.picked) {
        if (card.picked < 0) return@LaunchedEffect
        if (SystemClock.elapsedRealtime() - card.since < 300) {
            val wrong = right != null && card.picked != right
            if (wrong) haptics?.miss() else haptics?.tick()
            if (!still) {
                if (wrong) launch { shake.shakeOnce() }
                else launch { pop.animateTo(1.06f, spring(dampingRatio = 0.5f, stiffness = 1200f)); pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 600f)) }
            }
        }
        delay((ANSWER_SHOWN_MS - (SystemClock.elapsedRealtime() - card.since)).coerceAtLeast(0))
        buttons.value = false
    }
    PlayBox(modifier) {
        // 2.32.0 walk fix: the whole question (it was cut at three lines on the Fold with room to spare); short of room, it scrolls.
        Text(if (card.picked < 0) question else card.reply, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite })
        if (hint != null && card.picked < 0) Text(hint, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (buttons.value) answers.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { j, label ->
                    val i = row * 2 + j
                    val look = when {
                        card.picked == i && (right == null || right == i) -> AnswerLook.CHOSEN_RIGHT
                        card.picked == i -> AnswerLook.CHOSEN_WRONG
                        right == i && card.picked >= 0 -> AnswerLook.RIGHT_SHOWN
                        else -> AnswerLook.PLAIN
                    }
                    AnswerButton(label, look, neutral = right == null, enabled = card.picked < 0, onClick = { onPick(i) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).then(when (look) {
                            AnswerLook.CHOSEN_RIGHT -> Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                            AnswerLook.CHOSEN_WRONG -> Modifier.shaking(shake, shakePx)
                            else -> Modifier
                        }))
                }
            }
        }
    }
}

/** cook-motion: how long a picked card keeps its buttons, showing the answer, before its line takes their place. */
internal const val ANSWER_SHOWN_MS = 1000L

private enum class AnswerLook { PLAIN, CHOSEN_RIGHT, CHOSEN_WRONG, RIGHT_SHOWN }

/** One answer: outlined; picked and right, green (the accent when there is no right answer, [neutral]); the right one shown, outlined green. */
@Composable
private fun AnswerButton(label: String, look: AnswerLook, neutral: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val win = if (neutral) c.primary else Good
    val fill by animateColorAsState(if (look == AnswerLook.CHOSEN_RIGHT) win else Color.Transparent, tween(150), label = "answer")
    val ink = when (look) { AnswerLook.CHOSEN_RIGHT -> if (neutral) c.onPrimary else Color.Black; AnswerLook.CHOSEN_WRONG -> c.onSurfaceVariant; else -> c.onSurface }
    val edge = when (look) { AnswerLook.RIGHT_SHOWN -> BorderStroke(2.dp, Good); AnswerLook.CHOSEN_RIGHT -> BorderStroke(1.dp, win); else -> BorderStroke(1.dp, c.outline) }
    // Not "enabled = false" once picked: a disabled button greys out the answer it is showing.
    OutlinedButton(onClick = { if (enabled) onClick() }, modifier, border = edge,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = fill, contentColor = ink)) {
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** "What's next": the following step's words ([number] is its number; null: none, the last step), with a close. */
@Composable
internal fun PeekCard(number: Int?, text: String, modifier: Modifier = Modifier, onClose: () -> Unit) {
    PlayBox(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (number != null) "Coming up: step $number" else "Coming up", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose, Modifier.size(32.dp)) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Close", modifier = Modifier.size(18.dp)) }
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite })
    }
}

/**
 * 2.32.0 walk fix: what the voice could not say (the coach on and the line not recorded yet: a handoff, a tip, a pace line, the
 * pair's start), newest last, each for its reading time (CookPlay.readMs). Before, the log said "shown, not said" and nothing showed.
 * cook-step 1: the captions too (CookCaptions). [announce] false when every line on it is being said aloud: TalkBack does not
 * read over the voice (audit ux 15); a line nobody says is announced.
 */
@Composable
internal fun ShownCard(lines: List<String>, modifier: Modifier = Modifier, announce: Boolean = true) {
    PlayBox(modifier) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).then(if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface) }
        }
    }
}

@Composable
private fun PlayBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

/**
 * "What's wrong?": every problem of [rescue] as a row; [picked] (its id) shows its [fix] (the line said for it) and "Something
 * else" back to the list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RescueSheet(rescue: List<Rescue>, picked: String?, fix: String, onPick: (Rescue) -> Unit, onBack: () -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetMaxWidth = 720.dp,
        containerColor = c.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val problem = rescue.firstOrNull { it.id == picked }
            Text(problem?.problem ?: "What's wrong?", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            if (problem == null) {
                rescue.forEachIndexed { i, r ->
                    if (i > 0) HorizontalDivider(color = c.outlineVariant)
                    Text(r.problem, style = MaterialTheme.typography.bodyLarge, color = c.onSurface,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { onPick(r) }.padding(vertical = 14.dp))
                }
            } else {
                Text(fix, style = MaterialTheme.typography.bodyLarge, color = c.onSurface, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onBack) { Text("Something else") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Back to cooking") }
                }
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}
