package com.bigpapituna.sharpears.ui.cooking

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.engine.cooking.SwapTable
import com.bigpapituna.sharpears.engine.cooking.Substitutions
import com.bigpapituna.sharpears.ui.motion.pressScale
import com.bigpapituna.sharpears.ui.reducedMotion

/** cook-step 5: the step's action under its words, and the sheet's title. */
internal const val MISSING = "Missing something?"

/**
 * cook-step 5 ("I'm missing X"): the step's ingredients ([needs], Substitutions.forStep), a row each; [picked] (one of them)
 * shows its swaps from [table] (what to use, then how much, the catch and any allergen it adds), or why nothing stands in, or
 * that the table has none; "Something else" goes back to the list. Shown only, never said: Liam has no recordings of the swaps.
 * The list and a swap swap with a short fade (a cut with reduced motion).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwapSheet(needs: List<String>, table: SwapTable, picked: String?, onPick: (String) -> Unit, onBack: () -> Unit, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val still = reducedMotion()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetMaxWidth = 720.dp,
        containerColor = c.surfaceContainerLow) {
        AnimatedContent(picked, transitionSpec = { if (still) EnterTransition.None togetherWith ExitTransition.None
            else fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(120)) }, label = "swap") { line ->
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (line == null) {
                    Text(MISSING, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    Text("Pick what you don't have.", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    needs.forEachIndexed { i, n ->
                        if (i > 0) HorizontalDivider(color = c.outlineVariant)
                        Text(n, style = MaterialTheme.typography.bodyLarge, color = c.onSurface,
                            modifier = Modifier.fillMaxWidth().pressScale(0.97f).clip(RoundedCornerShape(12.dp)).heightIn(min = 48.dp)
                                .clickable(role = Role.Button, onClickLabel = "Show a swap") { onPick(n) }.padding(vertical = 14.dp))
                    }
                } else {
                    val item = table.find(line)
                    Text(item?.ingredient?.replaceFirstChar(Char::uppercase) ?: line, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when {
                            item == null -> Text(Substitutions.NOTHING, style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
                            item.noSwap || item.swaps.isEmpty() -> Text(item.note.ifBlank { Substitutions.NOTHING }, style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
                            else -> item.swaps.forEach { s ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(s.use, style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
                                    Substitutions.detail(s).takeIf { it.isNotEmpty() }?.let {
                                        Text(it, style = MaterialTheme.typography.bodyMedium, color = if (s.allergens.isNotEmpty()) c.error else c.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onBack, Modifier.heightIn(min = 48.dp)) { Text("Something else") }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onDismiss, Modifier.heightIn(min = 48.dp)) { Text("Back to cooking") }
                    }
                }
                Spacer(Modifier.size(12.dp))
            }
        }
    }
}
