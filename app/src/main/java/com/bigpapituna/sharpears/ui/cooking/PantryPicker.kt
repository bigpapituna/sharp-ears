package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.cooking.Pantry
import com.bigpapituna.sharpears.engine.cooking.Recipe

/**
 * "What have you got?" (packs, the Dinners level): a dozen pantry chips; the dinners below are the bundled ones that use
 * what is picked (Pantry.filter), all of them with nothing picked. Tapping one opens its lesson ([onOpen], the recipe id).
 * The integrator puts this at the top of the Dinners level on Learn's cooking road (`--es screen pantry` shows it alone).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantryPicker(recipes: List<Recipe>, onOpen: (Recipe) -> Unit, modifier: Modifier = Modifier) {
    var have by remember { mutableStateOf(emptySet<String>()) }
    val shown = remember(recipes, have) { Pantry.filter(recipes, have) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("What have you got?", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Pantry.CHIPS.forEach { chip ->
                val on = chip.label in have
                FilterChip(selected = on, onClick = {
                    have = if (on) have - chip.label else have + chip.label
                    Log.d(TAG, "cook: pantry ${have.sorted()} -> ${Pantry.filter(recipes, have).map { it.id }}")
                }, label = { Text(chip.label) })
            }
        }
        Text(when {
            have.isEmpty() -> "Every dinner"
            shown.isEmpty() -> "Nothing with that yet. Try fewer things."
            else -> "${shown.size} with what you have"
        }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        shown.forEach { r ->
            Surface(Modifier.fillMaxWidth().clickable { onOpen(r) }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.padding(14.dp)) {
                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                    Text("Serves ${r.serves}, about ${com.bigpapituna.sharpears.engine.plural(r.minutes, "minute")}", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
