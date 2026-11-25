package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.cooking.COOK_PREFIX
import com.bigpapituna.sharpears.engine.cooking.Cookbook
import com.bigpapituna.sharpears.engine.cooking.Kitchen
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.AllergenLine
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.CookTalk
import com.bigpapituna.sharpears.engine.cooking.Servings
import com.bigpapituna.sharpears.engine.cooking.cookLesson
import com.bigpapituna.sharpears.engine.praise.PaceBag
import com.bigpapituna.sharpears.ui.ChunkyButton
import com.bigpapituna.sharpears.ui.Numeric

/**
 * 2.21: a dish's recipe page, in a sheet over Tonight or the Cookbook: the photo, servings (the ingredient lines that start
 * with a number scale, Servings.scale; the choice is kept per dish), the ingredients, what it uses ("Learn this first: Searing,
 * 10 min" opens that skill's lesson until it is learned), the coach's line and the pairing, then "Shopping list" (the share sheet, as text)
 * and "Start cooking" ([onStart] with its lesson). cook-two: "Cooking together", the session's steps taken in turn with your date.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeSheet(r: Recipe, kitchen: KitchenStore, done: (String) -> Boolean, onDismiss: () -> Unit, onStart: (CourseLesson) -> Unit,
                onLesson: (CourseLesson) -> Unit) {
    val c = MaterialTheme.colorScheme
    var serves by remember(r.id) { mutableIntStateOf(kitchen.book.servings(r.id) ?: r.serves) }
    var talk by remember { mutableStateOf(kitchen.talk) }
    var together by remember { mutableStateOf(kitchen.together) }
    val lines = r.ingredients.map { Servings.scale(it, r.serves, serves) }
    val skills = remember(r.id) { Kitchen.skillsOf(r) }
    val learn = skills.firstOrNull { !done(COOK_PREFIX + it.recipeId) }
    var shopping by remember { mutableStateOf<String?>(null) }   // cook-find: the shopping list open, with what came in
    // The coach as a dinner companion: a line from his bag each time a dish's page opens (grown-ups only, as cooking is).
    // 2.22.1 (QA K-09): a dinner's page only ("Tonight's dinner, made by you" read on a bean salad; cook-lunch: a lunch's has none).
    // cook-variety: often a line for the moment instead of the generic bag (the dish's own, first time or a repeat, late...).
    val coach = remember(r.id) { if (r.category != "dinner") null else Heated.opener(r, PaceBag.DINNER_START, kitchen.book.cooks(), page = true) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetMaxWidth = 720.dp,
        containerColor = c.surfaceContainerLow) {
        // cook-motion: the page scrolls above a bar that stays (Start cooking was under the coach dial, the talk chips and the
        // together switch, off screen as the page opened).
        Column(Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            RecipeImage(r.id, Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(MaterialTheme.shapes.large), maxPx = 1280)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (r.category != "dinner") Text(Kitchen.categoryLabel(r.category), style = MaterialTheme.typography.labelLarge, color = c.primary)
                Text(r.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(Kitchen.time(r), style = Numeric.merge(MaterialTheme.typography.bodyMedium), color = c.onSurfaceVariant)
                    Text(Kitchen.difficulty(r), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    if (r.calories > 0) Text("About ${r.calories} calories a serving", style = Numeric.merge(MaterialTheme.typography.bodyMedium), color = c.onSurfaceVariant)
                }
                r.inspiredBy?.let { Text("Inspired by $it", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant) }
            }
            coach?.let {
                CoachLine(it)
            }
            if (r.serves > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Serves", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { serves = (serves - 1).coerceAtLeast(1); kitchen.book.saveServings(r.id, serves) }, enabled = serves > 1) {
                    Icon(painterResource(R.drawable.ic_remove), contentDescription = "Fewer servings")
                }
                Text("$serves", style = Numeric.merge(MaterialTheme.typography.titleLarge), modifier = Modifier.padding(horizontal = 6.dp))
                IconButton(onClick = { serves = (serves + 1).coerceAtMost(Cookbook.SERVES_MAX); kitchen.book.saveServings(r.id, serves)
                    Log.d(TAG, "tonight: ${r.id} for $serves") }, enabled = serves < Cookbook.SERVES_MAX) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = "More servings")
                }
            }
            Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(c.surfaceContainerHigh).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("You need", style = MaterialTheme.typography.labelLarge, color = c.primary)
                lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
            }
            // walk-238 (the line was small and grey like a footnote, and said "gluten, wheat"): safety information, so it has a heading
            // and body-size ink, and reads as a packet does (AllergenLine).
            if (r.allergens.isNotEmpty() || !r.allergensLabelled) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Allergens", style = MaterialTheme.typography.labelLarge, color = c.primary, modifier = Modifier.semantics { heading() })
                if (r.allergens.isNotEmpty()) Text(AllergenLine.of(r.allergens), style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
                // cook-find: a dish with no label says so; an empty page line read as "nothing in it" (DishFilters counts it as unknown).
                else if (!r.allergensLabelled) Text(NO_ALLERGEN_LABEL, style = MaterialTheme.typography.bodyLarge, color = c.onSurface)
            }
            if (skills.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Text("Uses", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    skills.forEach { SkillTag(it.label) }
                }
                learn?.let { s ->
                    val lesson = Recipes.find(s.recipeId)?.let(::cookLesson)
                    if (lesson != null) TextButton(onClick = { Log.d(TAG, "tonight: ${r.id} opens the ${s.recipeId} lesson"); onLesson(lesson) }) {
                        // cook-shelves: the skill lesson by its own title, the first of the dish's skills (Kitchen.skillsOf) not done yet.
                        Text("Learn this first: ${lesson.title}, ${Recipes.of(s.recipeId).minutes} min")
                    }
                }
            }
            r.pairing?.let {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("To go with it", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    Text(it, style = MaterialTheme.typography.bodyLarge)
                }
            }
            // cook-find: Download for offline (RecipeDownloads.kt): its clips, step photos and, for a grown-up, Liam's lines.
            OfflineRow(r, kitchen)
            // 2.22: how much the coach says while you cook, kept per profile.
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("While you cook", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CookTalk.entries.reversed().forEach { t ->
                        FilterChip(talk == t, { talk = t; kitchen.talk = t; Log.d(TAG, "tonight: cook talk ${t.name.lowercase()}") }, label = { Text(t.label) })
                    }
                }
                // 2.30.0: Chatty is also where cook-play's wait moments come (a quiz or a dare while a long timer runs).
                Text(when (talk) { CookTalk.CHATTY -> "Tips as you go, a question on how it's looking, and a quiz or a dare while a long timer runs."
                    CookTalk.NORMAL -> "Each step, a word on your pace, and a check-in."; CookTalk.QUIET -> "Just the steps and the timers." },
                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            // cook-two: Cooking together, kept per profile, off by default (engine/cooking/CookTwo.kt). 2.31.0: only where the
            // build's extra offers it for this profile (Extras.together), as the Heat below; elsewhere a stored "on" is kept, unused.
            if (com.bigpapituna.sharpears.extras.Extras.together()) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Cooking together", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                    Text("You and your date take the steps in turn. Tap whose turn it is to swap a step.",
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                Switch(together, { together = it; kitchen.together = it; Log.d(TAG, "tonight: cooking together ${if (it) "on" else "off"}") },
                    Modifier.padding(start = 12.dp))
            }
            // heat-dial: the build's extra's dial, beside the talk level (nothing without it, or where it is not offered).
            com.bigpapituna.sharpears.extras.Extras.HeatPart()
            // 2.33.0: this recipe's recorded lines come from the media host as the page opens (audio/Narration.kt), a quiet line meanwhile.
            com.bigpapituna.sharpears.ui.NarrationLine(remember(r.id) { com.bigpapituna.sharpears.audio.Narration.recipe(r) })
        }
        // The bar: Start cooking across, the shopping list as an outlined icon beside it.
        HorizontalDivider(color = c.outlineVariant)
        Row(Modifier.fillMaxWidth().background(c.surfaceContainerLow).padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            // cook-find: the dish's lines (for the servings chosen) go on the shopping list, the staples left off, and the list opens.
            OutlinedIconButton(onClick = {
                val a = kitchen.shop.add(lines)
                Log.d(TAG, "tonight: ${r.id} for $serves on the shopping list, ${a.added} lines, ${a.skipped.size} staples left off")
                shopping = addedNote(a.added, r.title, a.skipped)
            }, Modifier.size(52.dp)) { Icon(painterResource(R.drawable.ic_shopping_cart), contentDescription = "Add to the shopping list") }
            ChunkyButton(onClick = { onStart(cookLesson(r)) }, Modifier.weight(1f)) { Text("Start cooking") }
        }
        }
    }
    shopping?.let { note -> ShoppingSheet(kitchen, note, onDismiss = { shopping = null }) }
}

/** cook-find: the recipe page's line for a dish whose allergens are not listed (no built-in dinner since cook-safety). */
internal const val NO_ALLERGEN_LABEL = "Allergens not listed for this dish yet. Check the packets."

/** The coach's line beside a short accent bar (the recipe page, the finish). [lines]: held to exactly that many (the Skills card). */
@Composable
internal fun CoachLine(line: String, modifier: Modifier = Modifier, lines: Int? = null) {
    Row(modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
        Text(line, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 2.dp),
            minLines = lines ?: 1, maxLines = lines ?: Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
    }
}
