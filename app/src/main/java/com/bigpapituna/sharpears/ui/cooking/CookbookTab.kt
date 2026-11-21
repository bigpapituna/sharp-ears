package com.bigpapituna.sharpears.ui.cooking

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import com.bigpapituna.sharpears.ui.motion.pressScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.cooking.CookbookEntry
import com.bigpapituna.sharpears.engine.cooking.Kitchen
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.ui.ChunkyButton
import com.bigpapituna.sharpears.ui.SubjectTile
import com.bigpapituna.sharpears.engine.subject.Subject
import java.io.File
import java.time.format.DateTimeFormatter

/**
 * 2.21: Learn's Cookbook tab for cooking: every dish saved from a finish screen, newest first, as a grid of plates (the photo
 * taken, or the dish's own picture), each with its day, rating, note and "Cook again" (its recipe page). Empty, it says so
 * warmly and points to Tonight ([onTonight]). cook-notes: the build's extra adds its own section under the plates (Extras.CookNotes).
 */
@Composable
fun KitchenCookbook(kitchen: KitchenStore, done: (String) -> Boolean, onCook: (CourseLesson) -> Unit, onLesson: (CourseLesson) -> Unit,
                    onTonight: () -> Unit) {
    val entries = remember(kitchen.version.intValue) { kitchen.book.entries() }
    var open by remember { mutableStateOf<Recipe?>(null) }
    if (entries.isEmpty()) Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        SubjectTile(Subject.COOKING, 96.dp, shape = MaterialTheme.shapes.large)
        Text("Your cookbook is empty for now. Cook something tonight, snap the plate, and it lives here.",
            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 420.dp))
        ChunkyButton(onClick = onTonight) { Text("Find something for tonight") }
        com.bigpapituna.sharpears.extras.Extras.CookNotes(kitchen, Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(top = 8.dp))
    } else LazyVerticalGrid(GridCells.Adaptive(168.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(entries, key = { it.at }) { e -> Plate(e, kitchen, onCookAgain = Recipes.find(e.recipeId)?.let { r -> { open = r } }) }
        // cook-notes: the build's extra may list what it gave after each cook, under the plates (nothing without it).
        item(key = "notes", span = { GridItemSpan(maxLineSpan) }) { com.bigpapituna.sharpears.extras.Extras.CookNotes(kitchen, Modifier.fillMaxWidth().padding(top = 8.dp)) }
    }
    open?.let { r -> RecipeSheet(r, kitchen, done, onDismiss = { open = null }, onStart = { l -> open = null; onCook(l) }, onLesson = { l -> open = null; onLesson(l) }) }
}

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy")

/** cook-two: the Cookbook's mark on a dish cooked together. */
internal const val COOKED_TOGETHER = "Cooked together"

/**
 * One dish in the grid: its plate, title, day and kind, the stars given, the note, "Cook again" (null: the recipe is gone).
 * cook-motion: the whole plate is a tap target for Cook again too (it pressed only on the small text button), with a press scale.
 */
@Composable
private fun Plate(e: CookbookEntry, kitchen: KitchenStore, onCookAgain: (() -> Unit)?) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().then(if (onCookAgain != null) Modifier.pressScale(0.97f) else Modifier).clip(MaterialTheme.shapes.large).background(c.surfaceContainerHigh)
        .then(if (onCookAgain != null) Modifier.clickable(role = Role.Button, onClickLabel = "Cook ${e.title} again", onClick = onCookAgain) else Modifier)) {
        val photo = rememberPhoto(e.photo?.let { File(kitchen.photos, it) }, 720)
        val square = Modifier.fillMaxWidth().aspectRatio(1f)
        if (photo != null) Image(photo, contentDescription = "Your plate of ${e.title}", contentScale = ContentScale.Crop, modifier = square)
        else RecipeImage(e.recipeId, square)
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(e.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(e.day.format(DAY), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                Text(Kitchen.categoryLabel(e.category), style = MaterialTheme.typography.bodySmall, color = c.primary)
            }
            if (e.rating > 0) Stars(e.rating, 16)
            // cook-two: a dish cooked with Cooking together on.
            if (e.together) Text(COOKED_TOGETHER, style = MaterialTheme.typography.labelSmall, color = c.primary,
                modifier = Modifier.clip(MaterialTheme.shapes.small).background(c.primaryContainer.copy(alpha = 0.5f)).padding(horizontal = 6.dp, vertical = 2.dp))
            if (e.notes.isNotBlank()) Text(e.notes, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (onCookAgain != null) TextButton(onClick = onCookAgain, Modifier.padding(start = 2.dp)) { Text("Cook again") }
        else Text("", Modifier.padding(6.dp))
    }
}

/** [n] of five stars, the rest dim. */
@Composable
internal fun Stars(n: Int, sizeDp: Int, modifier: Modifier = Modifier) {
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = "$n of 5 stars" }) {
        repeat(5) { i ->
            Icon(painterResource(R.drawable.ic_star), contentDescription = null, modifier = Modifier.size(sizeDp.dp),
                tint = if (i < n) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
