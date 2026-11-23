package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.AppClock
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.engine.cooking.Ask
import com.bigpapituna.sharpears.engine.cooking.Kitchen
import com.bigpapituna.sharpears.engine.cooking.PickQuestion
import com.bigpapituna.sharpears.engine.cooking.Picker
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.plural
import com.bigpapituna.sharpears.ui.Numeric
import com.bigpapituna.sharpears.ui.motion.ScreenMotion
import com.bigpapituna.sharpears.ui.motion.pressScale
import com.bigpapituna.sharpears.ui.reducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * 2.27 "What should I eat?" (engine/cooking/Picker.kt has the rules): a full-screen flow over Tonight, one question per screen,
 * one tap answers and moves on, Back (the button or the system's) undoes the last answer, the cross closes. Then every dish
 * that fits, in one lazy list (cook-pick, Roy 2026-11-20: "All available options should be shown"; 2.27 showed three and paged
 * with "Show me others"); a tap opens the recipe page as a shelf card does. The column is 1200 dp at most (as 2.26.1's cook
 * step), the choices 520 dp, so a landscape tablet never stretches them edge to edge.
 * cook-motion: the questions slide on and back (ScreenMotion), their choices rise in one after another (30 ms apart); the
 * answers so far are a trail of chips under the top bar ("Dinner", "Up to 30 minutes"), a tap goes back to that question; the
 * kind follows the time of day (Breakfast first before 11:00, Lunch from 11:00, Dinner from 16:00, outlined as the one to tap) and "Same as last
 * time" replays the answers that reached the dishes last time (KitchenStore.lastPick). The dishes, every one still: one "Best
 * match" first, then the rest under sticky time bands with their counts, as compact rows, sorted as picked, quickest or lightest.
 */

/**
 * The flow over [dishes] (every dish the kitchen knows, no skills); [kitchen] keeps the last answers and knows the ratings;
 * [onOpen] a pick's recipe page, [onClose] back to Tonight.
 */
@Composable
fun WhatToEat(dishes: List<Recipe>, kitchen: KitchenStore, onOpen: (Recipe) -> Unit, onClose: () -> Unit) {
    val answers = remember { mutableStateListOf<Pair<Ask, String>>() }
    val seed = remember { System.nanoTime() }
    val given = answers.toMap()
    val question = remember(dishes, given) { Picker.next(dishes, given) }
    val hour = remember { AppClock.now().hour }
    val last = remember(dishes) { Picker.replay(dishes, Picker.decode(kitchen.lastPick)) }
    val still = reducedMotion()
    fun back() { if (answers.isEmpty()) onClose() else answers.removeAt(answers.lastIndex) }
    fun backTo(i: Int) { while (answers.size > i) answers.removeAt(answers.lastIndex) }
    // What reached the dishes is kept for "Same as last time".
    LaunchedEffect(question == null) { if (question == null && answers.isNotEmpty()) kitchen.lastPick = Picker.encode(answers.toList()) }

    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // The dialog's own window: dark clock and icons on a light screen, as under it.
        val view = LocalView.current
        val light = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).run { isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light }
        } }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).systemBarsPadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 1200.dp).fillMaxSize().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (answers.isNotEmpty()) TextButton(onClick = { Log.d(TAG, "picker: back"); back() }) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Back", Modifier.padding(start = 6.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    if (question == null && answers.isNotEmpty()) TextButton(onClick = { answers.clear(); Log.d(TAG, "picker: start over") }) { Text("Start over") }
                    IconButton(onClick = { Log.d(TAG, "picker: closed"); onClose() }) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = "Close")
                    }
                }
                // The trail: each answer so far, a tap back to its question.
                if (answers.isNotEmpty()) LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(answers.toList(), key = { _, a -> a.first.name }) { i, (ask, key) ->
                        AssistChip(onClick = { Log.d(TAG, "picker: back to ${ask.name.lowercase()} from the trail"); backTo(i) },
                            label = { Text(Picker.trailLabel(ask, key)) })
                    }
                }
                AnimatedContent(answers.toList(), Modifier.fillMaxWidth().weight(1f), label = "picker",
                    transitionSpec = { if (targetState.size >= initialState.size) ScreenMotion.forward(still) else ScreenMotion.back(still) }) { shown ->
                    // A tap in the screen that is leaving does nothing (its question is not the one asked any more).
                    val current = shown == answers.toList()
                    val q = remember(shown) { Picker.next(dishes, shown.toMap()) }
                    if (q != null) QuestionPage(q, hour, still, sameAsLast = last.takeIf { shown.isEmpty() && it.isNotEmpty() },
                        onSameAsLast = { if (current) { answers.addAll(last); Log.d(TAG, "picker: same as last time ${Picker.encode(last)}") } },
                        onAnswer = { key ->
                            if (current) {
                                answers += q.ask to key
                                Log.d(TAG, "picker: ${q.ask} = $key -> ${Picker.matches(dishes, answers.toMap()).size} dishes")
                            }
                        })
                    else Results(remember(shown) { Picker.picks(Picker.matches(dishes, shown.toMap()), seed) }, Picker.summary(shown.toMap()), kitchen, onOpen)
                }
            }
        }
    }
}

/** Under a choice that would leave no dish (greyed out, not tappable). */
private const val NO_DISHES = "No dishes yet"

/** One question: its words, "Same as last time" on the first when there was one, then its choices rising in one by one. */
@Composable
private fun QuestionPage(q: PickQuestion, hour: Int, still: Boolean, sameAsLast: List<Pair<Ask, String>>?, onSameAsLast: () -> Unit, onAnswer: (String) -> Unit) {
    val (choices, suggested) = remember(q, hour) { Picker.ordered(q, hour) }
    val rise = remember(q) { List(choices.size) { Animatable(if (still) 1f else 0f) } }
    LaunchedEffect(q) { if (!still) rise.forEachIndexed { i, a -> launch { delay(i * STAGGER_MS); a.animateTo(1f, tween(180, easing = FastOutSlowInEasing)) } } }
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("What should I eat?", style = MaterialTheme.typography.labelLarge, color = c.primary)
            Text(q.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(bottom = 4.dp).semantics { heading() })
            if (sameAsLast != null) AssistChip(onClick = onSameAsLast,
                label = { Text("Same as last time: " + sameAsLast.filter { it.second != Picker.ANY }.joinToString(", ") { Picker.label(it.first, it.second) }
                    .ifEmpty { "anything" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_repeat), contentDescription = null, modifier = Modifier.size(18.dp)) })
            Spacer(Modifier.size(4.dp))
            choices.forEachIndexed { i, choice ->
                val open = q.open(choice)
                val lead = choice.key == suggested
                val ink = (if (lead) c.primary else c.onSurface).let { if (open) it else it.copy(alpha = 0.38f) }
                OutlinedButton(onClick = { onAnswer(choice.key) }, Modifier.fillMaxWidth().heightIn(min = 60.dp).graphicsLayer {
                        alpha = rise[i].value; translationY = (1f - rise[i].value) * 8.dp.toPx()
                    }, enabled = open, border = if (lead) BorderStroke(2.dp, c.primary) else BorderStroke(1.dp, c.outline)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(choice.label, style = MaterialTheme.typography.titleMedium, color = ink)
                        if (!open) Text(NO_DISHES, style = MaterialTheme.typography.labelMedium, color = ink)
                    }
                }
            }
        }
    }
}

/** cook-motion: the choices come in this far apart. */
private const val STAGGER_MS = 30L

/** Cards to a row on a wide window. */
private const val COLUMNS = 3

/**
 * The picks, every one ([picks], already in order): a heading with what they matched and how many, the sort chips, the best
 * match as one big card, then the rest under sticky time bands ([Picker.Band]), each with its count: photo rows on a phone,
 * rows of [COLUMNS] cards on a wide window.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Results(picks: List<Recipe>, summary: String, kitchen: KitchenStore, onOpen: (Recipe) -> Unit) {
    var sort by remember { mutableStateOf(Picker.Sort.PICKS) }
    val best = remember(picks) {
        val book = kitchen.book
        val ratings = book.entries().groupBy { it.recipeId }.mapValues { (_, e) -> e.maxOf { it.rating } }
        val week = AppClock.today().minusDays(7)
        Picker.best(picks, ratings, book.cooks().filter { it.day > week }.map { it.recipeId }.toSet())
    }
    val rest = remember(picks, best, sort) { Picker.sorted(picks.filter { it.id != best?.id }, sort) }
    val bands = remember(rest) { Picker.Band.entries.map { b -> b to rest.filter { Picker.band(it) == b } }.filter { it.second.isNotEmpty() } }
    val sorts = remember(picks) { Picker.sorts(picks) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Wide (600 dp or more): the shelf's cards, three to a row, up to 320 dp each, centred; else photo rows.
        val wide = maxWidth >= 600.dp
        val cardWidth = min((maxWidth - 32.dp) / COLUMNS, 320.dp)
        LazyColumn(Modifier.fillMaxSize(), state = rememberLazyListState(), contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (wide) 16.dp else 10.dp)) {
            item(key = "head") {
                Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (picks.size == 1) "How about this?" else "How about one of these?", style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.semantics { heading() })
                    Text("$summary: ${plural(picks.size, "dish", "dishes")}", style = Numeric.merge(MaterialTheme.typography.bodyLarge),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (picks.isEmpty()) Text("Nothing fits yet. Start over and try fewer answers.", style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (picks.size > 2) item(key = "sort") {
                Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    sorts.forEach { s -> FilterChip(selected = sort == s, onClick = { sort = s; Log.d(TAG, "picker: sorted ${s.name.lowercase()}") }, label = { Text(s.label) }) }
                }
            }
            best?.let { r -> item(key = "best-${r.id}") { BestMatch(r, Modifier.widthIn(max = 720.dp).fillMaxWidth()) { onOpen(r) } } }
            bands(bands, wide, cardWidth, onOpen)
        }
    }
}

/** The bands: a sticky header each ("Ready in 20 min", its count), then its dishes. */
@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.bands(bands: List<Pair<Picker.Band, List<Recipe>>>, wide: Boolean, cardWidth: Dp, onOpen: (Recipe) -> Unit) {
    for ((band, on) in bands) {
        stickyHeader(key = "band-${band.name}") {
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 4.dp, vertical = 8.dp)
                .semantics { heading() }, verticalAlignment = Alignment.CenterVertically) {
                Text(band.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(plural(on.size, "dish", "dishes"), style = Numeric.merge(MaterialTheme.typography.labelLarge), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (wide) {
            val across = minOf(on.size, COLUMNS)
            items(on.chunked(COLUMNS), key = { "row-${it.first().id}" }) { row ->
                Row(Modifier.width(cardWidth * across + 16.dp * (across - 1)), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { r -> RecipeCard(r, fresh = false, onClick = { onOpen(r) }, modifier = Modifier.width(cardWidth)) }
                }
            }
        } else items(on, key = { "pick-${it.id}" }) { r -> PickRow(r, Modifier.widthIn(max = 720.dp)) { onOpen(r) } }
    }
}

/** The one to lead with, full width: "Best match", the photo, the title, time and calories. */
@Composable
private fun BestMatch(r: Recipe, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(modifier.pressScale(0.97f).clip(MaterialTheme.shapes.large).background(c.surfaceContainerHigh)
        .clickable(role = Role.Button, onClickLabel = "Open ${r.title}", onClick = onClick)) {
        RecipeImage(r.id, Modifier.fillMaxWidth().aspectRatio(16f / 9f), maxPx = 1080)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Best match", style = MaterialTheme.typography.labelLarge, color = c.primary)
            Text(r.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Facts(r)
        }
    }
}

/** A pick on a phone, compact: a 96 dp photo, the title, time and calories beside it, about 88 dp tall. */
@Composable
private fun PickRow(r: Recipe, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().heightIn(min = 88.dp).pressScale(0.97f).clip(MaterialTheme.shapes.large).background(c.surfaceContainerHigh)
        .clickable(role = Role.Button, onClickLabel = "Open ${r.title}", onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RecipeImage(r.id, Modifier.width(96.dp).height(88.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Facts(r)
        }
    }
}

/** Time and calories, side by side. */
@Composable
private fun Facts(r: Recipe) {
    val c = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(Kitchen.time(r), style = Numeric.merge(MaterialTheme.typography.labelLarge), color = c.onSurfaceVariant)
        if (r.calories > 0) Text("${r.calories} cal", style = Numeric.merge(MaterialTheme.typography.labelLarge), color = c.onSurfaceVariant)
    }
}
