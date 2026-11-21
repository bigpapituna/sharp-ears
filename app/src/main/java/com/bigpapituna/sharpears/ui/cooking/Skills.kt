package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.bigpapituna.sharpears.ui.motion.pressScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.cooking.COOK_PREFIX
import com.bigpapituna.sharpears.engine.cooking.Kitchen
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.SKILL_GROUPS
import com.bigpapituna.sharpears.engine.cooking.SkillShelves
import com.bigpapituna.sharpears.engine.cooking.cookLesson
import com.bigpapituna.sharpears.extras.Extras
import com.bigpapituna.sharpears.ui.Numeric

/**
 * cook-shelves: Learn's Skills tab for cooking, shelves to pick from instead of a road (no order, no numbers, nothing locked):
 * one "Try this next" card (SkillShelves.tryNext, from what was cooked last), "Start here" (the fundamentals not done yet, gone
 * once they are), then the seven groups of SKILL_GROUPS as shelves of Tonight's cards, each with its count and a tick on a done
 * skill. A tap opens the skill's lesson ([onLesson]); [done] takes a lesson id.
 */
@Composable
fun KitchenSkills(kitchen: KitchenStore, done: (String) -> Boolean, onLesson: (CourseLesson) -> Unit) {
    val skills = remember { Recipes.all.filter { it.skill }.associateBy { it.id } }
    val cooked = remember(kitchen.version.intValue) { kitchen.book.cooks().map { it.recipeId } }
    val isDone = { r: Recipe -> done(COOK_PREFIX + r.id) }
    val pickId = SkillShelves.tryNext(cooked, done)
    val pick = pickId?.let(skills::get)
    val start = SkillShelves.startHere(done, pickId).mapNotNull(skills::get)
    fun open(r: Recipe, from: String) { Log.d(TAG, "skills: ${r.id} opened from $from"); onLesson(cookLesson(r)) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        pick?.let { r -> item(key = "pick") { TryNext(r) { open(r, "try next") } } }
        if (start.isNotEmpty()) item(key = "start") { Shelf("Start here", start, { open(it, "start here") }, note = "The moves most dishes lean on.") }
        for (g in SKILL_GROUPS) {
            val on = g.ids.mapNotNull(skills::get)
            if (on.isNotEmpty()) item(key = g.id) {
                Shelf(g.title, on, { open(it, g.id) }, note = g.about, done = isDone, action = {
                    Text("${on.count(isDone)} of ${on.size}", style = Numeric.merge(MaterialTheme.typography.labelLarge),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
                })
            }
        }
    }
}

/**
 * The one pick: its picture, "Try this next" (or, with the coach on for this profile, the build's extra's short written line in
 * its place; Extras.tryNext, never said), the skill's title and time. A tap opens it.
 */
@Composable
private fun TryNext(r: Recipe, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val coach = Extras.tryNext(COOK_PREFIX + r.id)
    Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp).pressScale(0.97f).clip(MaterialTheme.shapes.large).background(c.surfaceContainerHigh)
        .clickable(role = Role.Button, onClickLabel = "Open ${r.title}", onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        RecipeImage(r.id, Modifier.size(88.dp).clip(MaterialTheme.shapes.medium))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // 2.34.0: the coach's line held to two lines (one or two, the card keeps its height), with room above the title.
            if (coach != null) CoachLine(coach, Modifier.padding(bottom = 6.dp), lines = 2) else Text("Try this next", style = MaterialTheme.typography.labelLarge, color = c.primary)
            Text(r.title, style = MaterialTheme.typography.titleLarge)
            Text(Kitchen.time(r), style = Numeric.merge(MaterialTheme.typography.bodyMedium), color = c.onSurfaceVariant)
        }
    }
}
