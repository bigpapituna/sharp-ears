package com.bigpapituna.sharpears.ui.cooking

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
 * card's four; answered, the line said for it in their place.
 */
@Composable
internal fun PlayCardView(card: PlayCard, play: PlayContent, modifier: Modifier = Modifier, onPick: (Int) -> Unit) {
    val question = when (card.kind) { CardKind.TASTE -> CookPlay.TASTE_ASK; else -> play.wait(card.id)?.say ?: return }
    val answers = when (card.kind) { CardKind.TASTE -> Taste.entries.map { it.label }; else -> play.wait(card.id)?.answers ?: return }
    PlayBox(modifier) {
        // 2.32.0 walk fix: the whole question (it was cut at three lines on the Fold with room to spare); short of room, it scrolls.
        Text(if (card.picked < 0) question else card.reply, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite })
        if (card.picked < 0) answers.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEachIndexed { i, label ->
                    OutlinedButton(onClick = { onPick(row * 2 + i) }, Modifier.weight(1f)) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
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
 */
@Composable
internal fun ShownCard(lines: List<String>, modifier: Modifier = Modifier) {
    PlayBox(modifier) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).semantics { liveRegion = LiveRegionMode.Polite },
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
