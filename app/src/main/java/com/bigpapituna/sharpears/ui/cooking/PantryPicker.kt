package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.cooking.Pantry
import com.bigpapituna.sharpears.engine.cooking.Recipe

/**
 * "What have you got?" on its own (`--es screen pantry`): the pantry chips; the dinners below are the ones that use what is
 * picked (Pantry.filter), all of them with nothing picked. 2.21: in the app it is Tonight's last shelf, its chips behind the
 * shelf's Choose (Tonight.kt).
 */
@Composable
fun PantryPicker(recipes: List<Recipe>, onOpen: (Recipe) -> Unit, modifier: Modifier = Modifier) {
    var have by remember { mutableStateOf(emptySet<String>()) }
    val shown = remember(recipes, have) { Pantry.filter(recipes, have) }
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PantryChips(have, { have = it; Log.d(TAG, "cook: pantry ${it.sorted()} -> ${Pantry.filter(recipes, it).map { r -> r.id }}") })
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
    // cook-basics: no covers made yet, the closest existing picture stands in (docs/ART-REQUESTS.md lists the covers wanted).
    // 2.35.0: a lesson with its own step photos gets its cover from one of them (skill_*, scripts/step_photos.py COVERS).
    "season-to-taste" -> R.drawable.skill_season_to_taste
    "broth" -> R.drawable.skill_stock
    "roux-white-sauce" -> R.drawable.skill_pan_sauce
    "tomato-sauce" -> R.drawable.dinner_shakshuka
    "caramelised-onions" -> R.drawable.skill_caramelised_onions
    "roast-vegetables" -> R.drawable.technique_sear_crust
    "pasta-water" -> R.drawable.skill_pasta_water
    "mayonnaise" -> R.drawable.technique_emulsion
    // 2.32.0 (cook-basics2): the same, for the 24 more (docs/ART-REQUESTS.md "cook-basics2").
    "garlic-ginger-herbs" -> R.drawable.skill_garlic_ginger_herbs
    "saute-sweat" -> R.drawable.skill_saute_sweat
    "blanch-steam" -> R.drawable.skill_blanch_steam
    "mashed-potatoes" -> R.drawable.skill_mashed_potatoes
    "poach" -> R.drawable.skill_poach
    "beans-lentils" -> R.drawable.dinner_curry
    "boiled-eggs" -> R.drawable.skill_eggs
    "omelette" -> R.drawable.dinner_frittata
    "pancake-batter" -> R.drawable.technique_emulsion
    "simple-dough" -> R.drawable.technique_pan_hot
    "brine-marinate" -> R.drawable.technique_resting
    "crisp-skin-fish" -> R.drawable.dinner_salmon
    "breaded-cutlet" -> R.drawable.technique_sear_crust
    "stir-fry" -> R.drawable.dinner_turkey_cups
    "roast-chicken" -> R.drawable.dinner_lemon_chicken
    "cheese-sauce" -> R.drawable.skill_pan_sauce
    "gravy" -> R.drawable.technique_fond
    "brown-butter" -> R.drawable.skill_pan_sauce
    "hollandaise" -> R.drawable.technique_emulsion
    "custard" -> R.drawable.technique_emulsion
    "pesto" -> R.drawable.technique_chiffonade
    "pureed-soup" -> R.drawable.skill_stock
    "curry-base" -> R.drawable.dinner_curry
    "braise" -> R.drawable.dinner_bolognese
    // cook-basics3: the 30 more, each on its own cover since 2.36.1 (art/covers-basics3, copied in by scripts/step_photos.py).
    "veloute" -> R.drawable.skill_veloute  // 2.36.0: its own cover
    "brown-sauce" -> R.drawable.skill_brown_sauce  // 2.36.0: its own cover
    "red-wine-reduction" -> R.drawable.skill_red_wine_reduction  // 2.36.0: its own cover
    "mushroom-cream-sauce" -> R.drawable.skill_mushroom_cream_sauce  // 2.36.0: its own cover
    "peppercorn-sauce" -> R.drawable.skill_peppercorn_sauce  // 2.36.0: its own cover (art/covers-basics3)
    "beurre-blanc" -> R.drawable.skill_beurre_blanc  // 2.36.0: its own cover
    "bearnaise" -> R.drawable.skill_bearnaise  // 2.36.0: its own cover
    "vegetable-stock" -> R.drawable.skill_vegetable_stock  // 2.36.0: its own cover
    "fish-stock" -> R.drawable.skill_fish_stock  // 2.36.0: its own cover
    "dashi" -> R.drawable.skill_dashi  // 2.36.0: its own cover
    "brown-beef-stock" -> R.drawable.skill_brown_beef_stock  // 2.36.0: its own cover
    "fresh-salsa" -> R.drawable.skill_fresh_salsa  // 2.36.0: its own cover
    "chimichurri" -> R.drawable.skill_chimichurri  // 2.36.0: its own cover
    "yogurt-sauce" -> R.drawable.skill_yogurt_sauce  // 2.36.0: its own cover
    "tahini-sauce" -> R.drawable.skill_tahini_sauce  // 2.36.0: its own cover
    "peanut-satay-sauce" -> R.drawable.skill_peanut_satay_sauce  // 2.36.0: its own cover
    "teriyaki-glaze" -> R.drawable.skill_teriyaki_glaze  // 2.36.0: its own cover
    "nuoc-cham" -> R.drawable.skill_nuoc_cham  // 2.36.0: its own cover
    "toast-grind-spices" -> R.drawable.skill_toast_grind_spices  // 2.36.0: its own cover
    "tadka" -> R.drawable.skill_tadka  // 2.36.0: its own cover
    "sushi-rice" -> R.drawable.skill_sushi_rice  // 2.36.0: its own cover
    "quick-pickles" -> R.drawable.skill_quick_pickles  // 2.36.0: its own cover
    "flatbread" -> R.drawable.skill_flatbread  // 2.36.0: its own cover
    "fresh-pasta" -> R.drawable.skill_fresh_pasta  // 2.36.0: its own cover
    "deep-frying" -> R.drawable.skill_deep_frying  // 2.36.0: its own cover
    "compound-butter" -> R.drawable.skill_compound_butter  // 2.36.0: its own cover
    "creaming-butter-sugar" -> R.drawable.skill_creaming_butter_sugar  // 2.36.0: its own cover
    "meringue" -> R.drawable.skill_meringue  // 2.36.0: its own cover
    "melting-chocolate" -> R.drawable.skill_melting_chocolate  // 2.36.0: its own cover
    "ground-meat-shaping" -> R.drawable.skill_ground_meat_shaping  // 2.36.0: its own cover
    "garlic-tomato-spaghetti" -> R.drawable.dinner_spaghetti
    "shakshuka" -> R.drawable.dinner_shakshuka
    "potato-onion-frittata" -> R.drawable.dinner_frittata
    "salmon-lemon-rice" -> R.drawable.dinner_salmon
    "parmesan-risotto" -> R.drawable.dinner_risotto
    "steak-pan-sauce-greens" -> R.drawable.dinner_steak
    "lemon-chicken-potatoes" -> R.drawable.dinner_lemon_chicken
    "beef-bolognese" -> R.drawable.dinner_bolognese
    "lemon-garlic-chicken-beans" -> R.drawable.dinner_lemon_garlic_chicken
    "cod-tomato-olive-beans" -> R.drawable.dinner_cod
    "chickpea-spinach-curry" -> R.drawable.dinner_curry
    "turkey-lettuce-cups" -> R.drawable.dinner_turkey_cups
    else -> null
}
