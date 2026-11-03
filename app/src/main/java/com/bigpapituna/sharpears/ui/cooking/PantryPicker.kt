package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.cooking.Pantry
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes

/**
 * "What have you got?" (packs, the Dinners level): a dozen pantry chips; the dinners below are the bundled ones that use
 * what is picked (Pantry.filter), all of them with nothing picked. Tapping one opens its lesson ([onOpen], the recipe id).
 * Learn's cooking road opens it from the Dinners level ([PantryButton]); `--es screen pantry` shows it alone.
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
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    recipeArt(r.id)?.let { RecipeThumb(it, 64); Spacer(Modifier.size(12.dp)) }
                    Column {
                        Text(r.title, style = MaterialTheme.typography.titleMedium)
                        Text("Serves ${r.serves}, about ${com.bigpapituna.sharpears.engine.plural(r.minutes, "minute")}", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/**
 * 2.20 merge: the Dinners level's door to the picker on Learn's cooking road, a button under the level's banner; the picker opens
 * in a sheet and a dinner picked opens its lesson ([onOpen] gets the recipe's id).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantryButton(onOpen: (recipeId: String) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true; Log.d(TAG, "cook: pantry opened from Learn") },
        modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text("What have you got?")
    }
    if (open) ModalBottomSheet(onDismissRequest = { open = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        PantryPicker(Recipes.all, onOpen = { r -> open = false; Log.d(TAG, "cook: pantry opens ${r.id}"); onOpen(r.id) })
    }
}

/** A recipe's picture (res/drawable-nodpi skill_* and dinner_*), cropped square with round corners. */
@Composable
fun RecipeThumb(art: Int, sizeDp: Int, modifier: Modifier = Modifier) =
    Image(painterResource(art), contentDescription = null, contentScale = ContentScale.Crop,
        modifier = modifier.size(sizeDp.dp).clip(RoundedCornerShape(10.dp)))

/** The picture of the bundled recipe [recipeId] (2.20 art, generated with Google Gemini); null for one without art. */
fun recipeArt(recipeId: String): Int? = when (recipeId) {
    "knife-cuts" -> R.drawable.skill_knife
    "pan-heat" -> R.drawable.skill_pan_heat
    "eggs-three-ways" -> R.drawable.skill_eggs
    "pan-sauce" -> R.drawable.skill_pan_sauce
    "stock" -> R.drawable.skill_stock
    "vinaigrette" -> R.drawable.skill_vinaigrette
    "rice" -> R.drawable.skill_rice
    "searing" -> R.drawable.skill_searing
    "garlic-tomato-spaghetti" -> R.drawable.dinner_spaghetti
    "shakshuka" -> R.drawable.dinner_shakshuka
    "potato-onion-frittata" -> R.drawable.dinner_frittata
    "salmon-lemon-rice" -> R.drawable.dinner_salmon
    "parmesan-risotto" -> R.drawable.dinner_risotto
    "steak-pan-sauce-greens" -> R.drawable.dinner_steak
    "lemon-chicken-potatoes" -> R.drawable.dinner_lemon_chicken
    "beef-bolognese" -> R.drawable.dinner_bolognese
    else -> null
}
