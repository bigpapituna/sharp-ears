package com.bigpapituna.sharpears.ui.cooking

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.RectangleShape
import com.bigpapituna.sharpears.ui.motion.pressScale
import com.bigpapituna.sharpears.ui.reducedMotion
import com.bigpapituna.sharpears.ui.motion.Shimmer
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.AppClock
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.engine.CourseLesson
import com.bigpapituna.sharpears.engine.cooking.FeedState
import com.bigpapituna.sharpears.engine.cooking.Cookbook
import com.bigpapituna.sharpears.engine.cooking.Allergen
import androidx.compose.material3.HorizontalDivider
import com.bigpapituna.sharpears.engine.cooking.Cuisines
import com.bigpapituna.sharpears.engine.cooking.Diet
import com.bigpapituna.sharpears.engine.cooking.Main
import com.bigpapituna.sharpears.engine.cooking.DishFilter
import com.bigpapituna.sharpears.engine.cooking.DishFilters
import com.bigpapituna.sharpears.engine.cooking.DishSearch
import com.bigpapituna.sharpears.engine.cooking.Filtered
import com.bigpapituna.sharpears.engine.cooking.TimeBucket
import com.bigpapituna.sharpears.engine.cooking.TonightPick
import com.bigpapituna.sharpears.engine.cooking.ShopItem
import com.bigpapituna.sharpears.engine.cooking.Shopping
import com.bigpapituna.sharpears.ui.motion.ScreenMotion
import com.bigpapituna.sharpears.ui.motion.rememberHaptics
import com.bigpapituna.sharpears.engine.cooking.Kitchen
import com.bigpapituna.sharpears.engine.cooking.Pantry
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.cooking.Recipes
import com.bigpapituna.sharpears.engine.cooking.Servings
import com.bigpapituna.sharpears.engine.cooking.Shelf
import com.bigpapituna.sharpears.engine.plural
import com.bigpapituna.sharpears.ui.ChunkyButton
import com.bigpapituna.sharpears.ui.Numeric

/*
 * 2.21 kitchen, Tonight (CLAUDE.md "2.21.0 kitchen"): cooking's menu. Shelves of big photo cards, each a dish with its time,
 * difficulty and the skills it uses; a tap opens its recipe page (RecipePage.kt). "Plan my week" picks up to five dinners and lunches
 * and makes one grocery list. Skills are not on it: they are their own tab.
 */

/**
 * Learn's Tonight tab for cooking. [onCook] opens a dish's session (its lesson), [onLesson] a skill's lesson from a recipe
 * page's "Learn this first" link; [done] tells which skills were learned.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KitchenTonight(kitchen: KitchenStore, done: (String) -> Boolean, onCook: (CourseLesson) -> Unit, onLesson: (CourseLesson) -> Unit) {
    LaunchedEffect(Unit) { TrendingFeed.start() }
    LaunchedEffect(Unit) { LibraryFeed.start() }
    LaunchedEffect(Unit) { ClipFeed.start() }       // cook-hosted: the built-in recipes' clip map, ready before a cook opens
    // 2.33.0: the kitchen's shared recorded lines (pace, play, timers, notes) from the media host, once (a host that has them).
    LaunchedEffect(Unit) { com.bigpapituna.sharpears.audio.Narration.want(com.bigpapituna.sharpears.audio.Narration.pack(com.bigpapituna.sharpears.audio.Narration.KITCHEN)) }
    val trending = TrendingFeed.shown()
    // 2.26: the library's recipes (recipes/library.json) are on the shelves below like a bundled dish, never on Trending's.
    val library = LibraryFeed.shown()
    val dinners = remember(trending, library) { (Recipes.all.filter { !it.skill } + trending + library).distinctBy { it.id } }
    var open by remember { mutableStateOf<Recipe?>(null) }
    var planning by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var choosing by remember { mutableStateOf(false) }          // 2.27: "What should I eat?"
    var shopping by remember { mutableStateOf<String?>(null) }   // cook-find: the shopping list open, with its note ("" for none)
    var have by remember { mutableStateOf(kitchen.pantry) }     // cook-motion: kept, so the pantry shelf opens as it was left
    var only by remember { mutableStateOf<String?>(null) }       // the Trending shelf's category chip
    var query by rememberSaveable { mutableStateOf("") }        // cook-find: the search box
    var filter by remember { mutableStateOf(kitchen.filter) }  // cook-find: the filters, kept per profile
    var filtering by remember { mutableStateOf(false) }
    // cook-find: the filters hold for everything on Tonight (the search, the shelves, the picker, the pantry), never for Plan my week.
    val fitted = remember(dinners, filter) { DishFilters.apply(dinners, filter) }
    val fit = fitted.shown
    val found = remember(fit, query) { DishSearch.search(fit, query) }
    // cook-find: Tonight in one tap: one dish from what fits, the hour's kind first, not cooked this week first (TonightPick).
    val today = AppClock.today()
    // walk-238: the pick held for the day once shown (KitchenStore.tonightPick): the order below is computed again as the
    // library and Trending arrive, and the card used to follow its first, so it swapped by itself. Only "Something else" moves it.
    val day = today.toEpochDay()
    var held by remember(kitchen.profileId, day) { mutableStateOf(TonightPick.heldOn(kitchen.tonightPick, day)) }
    fun holdPick(id: String) { held = id; kitchen.tonightPick = TonightPick.hold(day, id) }
    val cooks = remember(kitchen.version.intValue) { kitchen.book.cooks() }
    val picks = remember(fit, today, cooks) {
        TonightPick.order(fit, AppClock.now().hour, cooks.filter { it.day >= today.minusDays(7) }.map { it.recipeId }.toSet(),
            TonightPick.seed(today.toEpochDay(), kitchen.profileId))
    }
    val haptics = rememberHaptics()
    val searching = DishSearch.words(query).sumOf { it.length } >= DishSearch.MIN_CHARS
    val still = reducedMotion()
    val week = Cookbook.week(AppClock.today())
    val planned = remember(kitchen.version.intValue, week) { kitchen.book.plan(week) }
    fun show(r: Recipe, from: String) { Log.d(TAG, "tonight: ${r.id} opened from $from"); open = r }
    val hello = com.bigpapituna.sharpears.extras.Extras.helloShown(kitchen)   // cook-hello: a first-run card from the build's extra, or no row

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        if (hello) item(key = "hello") { com.bigpapituna.sharpears.extras.Extras.KitchenHello(kitchen) { w, r -> com.bigpapituna.sharpears.analytics.Events.cookIntro(w, r) } }
        item(key = "plan") {
            val title: @Composable (Modifier) -> Unit = { m ->
                Text(if (planned.isEmpty()) "What are we cooking tonight?" else "This week: ${plural(planned.size, Kitchen.planWord(planned, dinners))} planned",
                    style = MaterialTheme.typography.titleMedium, modifier = m.clickable(enabled = planned.isNotEmpty()) { planning = true })
            }
            // cook-find: the shopping list, with how many things are left to buy.
            val left = remember(kitchen.version.intValue) { kitchen.shop.items().count { !it.done } }
            // walk-238 (font scale 2: the badge's "6" covered the cart): the count keeps its size at any font scale, the icon says it to TalkBack.
            val badgeSize = with(LocalDensity.current) { 11.dp.toSp() }
            val tools: @Composable () -> Unit = {
                IconButton(onClick = { shopping = ""; Log.d(TAG, "tonight: shopping list opened, $left left") }, Modifier.size(48.dp)) {
                    BadgedBox(badge = { if (left > 0) Badge { Text(if (left > 99) "99+" else "$left", fontSize = badgeSize, lineHeight = badgeSize) } }) {
                        Icon(painterResource(R.drawable.ic_shopping_cart), contentDescription = if (left == 0) "Shopping list" else "Shopping list, ${plural(left, "thing")} to buy")
                    }
                }
                OutlinedButton(onClick = { planning = true; Log.d(TAG, "tonight: plan my week opened") }) { Text("Plan my week") }
            }
            // walk-238 (font scale 2: the title was a column of one or two words beside the buttons): at large text the title has the
            // row to itself and the cart and Plan my week go under it.
            if (largeText()) Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                title(Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { tools() }
            } else Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                title(Modifier.weight(1f))
                tools()
            }
        }
        // cook-find: one box over every dish, built-in and library, by name and main ingredient (engine/cooking/DishSearch.kt).
        // While it finds, its results stand in for the shelves; cleared, the shelves come back as they were.
        item(key = "search") { SearchBox(query, { query = it }) }
        item(key = "filters") {
            FilterRow(filter, fitted, onOpen = { filtering = true; Log.d(TAG, "tonight: filters opened") },
                onChange = { filter = it; kitchen.filter = it; Log.d(TAG, "tonight: filters ${it.encode().ifEmpty { "off" }}") })
        }
        if (searching) {
            item(key = "found-note") {
                Text(if (found.isEmpty()) NOTHING_FOUND else plural(found.size, "dish", "dishes"), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp))
            }
            items(found, key = { "found-" + it.id }) { r ->
                FoundRow(r, onClick = { show(r, "search") }, Modifier.animateItem(fadeInSpec = if (still) null else tween(150),
                    placementSpec = if (still) null else tween(220, easing = FastOutSlowInEasing), fadeOutSpec = if (still) null else tween(120)))
            }
        } else {
            TonightPick.shown(picks, held)?.let { r ->
                item(key = "pick") {
                    // Held as it is shown (a held dish a filter now leaves out gives way to the first that fits, held in turn).
                    LaunchedEffect(r.id, day) { if (r.id != held) { holdPick(r.id); Log.d(TAG, "tonight: pick held for today, ${r.id}") } }
                    PickCard(r, why = { d -> TonightPick.why(d, cooks.map { it.recipeId }.toSet()) }, still, onOpen = { d -> show(d, "pick") },
                        onAgain = { TonightPick.next(picks, r)?.let { n -> holdPick(n.id); haptics.tick(); Log.d(TAG, "tonight: something else, ${n.id}") } })
                }
            }
            // 2.27: a few questions, then every dish that fits (WhatToEat.kt; cook-pick: no cap of three), for when the shelves are too many to choose from.
            item(key = "picker") {
                val ask: @Composable () -> Unit = { ChunkyButton(onClick = { choosing = true; Log.d(TAG, "tonight: what should I eat opened") }) { Text("What should I eat?") } }
                val help: @Composable (Modifier) -> Unit = { m -> Text(PICKER_HELP, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = m) }
                // walk-238 (font scale 2: the line beside the button broke mid-word, "quic / k"): at large text it goes under the button.
                if (largeText()) Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ask(); help(Modifier.fillMaxWidth())
                } else Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ask(); help(Modifier.weight(1f))
                }
            }
            // cook-audit: the library could not be reached (every try failed) and none was kept: one line, and Try again.
            if (LibraryFeed.state.value == FeedState.FAILED && LibraryFeed.manifest.value == null) item(key = "unreached") {
                Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(LIBRARY_UNREACHED, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = { Log.d(TAG, "tonight: try again"); LibraryFeed.start(asked = true); TrendingFeed.start(asked = true); ClipFeed.start(asked = true) }) { Text("Try again") }
                }
            }
            val trendingFit = trending.filter { DishFilters.fits(it, filter) }
            if (trendingFit.isNotEmpty()) item(key = "trending") {
                val kinds = Recipes.CATEGORIES.filter { c -> trendingFit.any { it.category == c } }
                Shelf(Shelf.TRENDING.title, trendingFit.filter { only == null || it.category == only }, onOpen = { show(it, "trending") }, fresh = true,
                    // More than four: chips to show one kind (only the kinds there are).
                    extra = if (trendingFit.size <= 4 || kinds.size < 2) null else ({
                        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item { FilterChip(selected = only == null, onClick = { only = null }, label = { Text("All") }) }
                            items(kinds) { k -> FilterChip(selected = only == k, onClick = { only = if (only == k) null else k; Log.d(TAG, "tonight: trending shows ${only ?: "all"}") },
                                label = { Text(Kitchen.categoryLabel(k)) }) }
                        }
                    }))
            }
            for (s in listOf(Shelf.QUICK, Shelf.LIGHT, Shelf.DATE_NIGHT, Shelf.COMFORT, Shelf.IMPRESS)) {
                val on = Kitchen.shelf(fit, s)
                if (on.isNotEmpty()) item(key = s.name) { Shelf(s.title, on, onOpen = { show(it, s.name.lowercase()) }) }
            }
            // 2.26: one shelf per kind of dish (cook-lunch: Breakfast, Lunch, Dinners, ...), so every dish has a place whatever its time or tags.
            for ((kind, on) in Kitchen.byCategory(fit)) item(key = "kind-$kind") { Shelf(Kitchen.shelfTitle(kind), on, onOpen = { show(it, kind) }) }
            item(key = "pantry") {
                val shown = Pantry.filter(fit, have)
                Shelf(Shelf.PANTRY.title, shown, onOpen = { show(it, "pantry") },
                    action = { TextButton(onClick = { picking = true; Log.d(TAG, "cook: pantry opened from Tonight") }) { Text(if (have.isEmpty()) "Choose" else "Change") } },
                    note = when { have.isEmpty() -> "Tell me what is in the fridge"; shown.isEmpty() -> "Nothing with that yet. Try fewer things."
                        else -> "${shown.size} with ${have.joinToString(", ") { it.lowercase() }}" })
            }
        }
    }

    open?.let { r -> RecipeSheet(r, kitchen, done, onDismiss = { open = null },
        onStart = { l -> open = null; Log.d(TAG, "tonight: start cooking ${r.id}"); onCook(l) },
        onLesson = { l -> open = null; onLesson(l) }) }
    if (choosing) WhatToEat(fit, kitchen, onOpen = { r -> choosing = false; show(r, "picker") }, onClose = { choosing = false })
    if (planning) PlanSheet(Kitchen.plannable(dinners), kitchen, week, onDismiss = { planning = false }, onShop = { note -> planning = false; shopping = note })
    shopping?.let { note -> ShoppingSheet(kitchen, note.ifEmpty { null }, onDismiss = { shopping = null }) }
    if (filtering) FilterSheet(filter, dinners, onChange = { filter = it; kitchen.filter = it }, onDismiss = { filtering = false; Log.d(TAG, "tonight: filters ${filter.encode().ifEmpty { "off" }}") })
    if (picking) ModalBottomSheet(onDismissRequest = { picking = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        PantryChips(have, { have = it; kitchen.pantry = it; Log.d(TAG, "cook: pantry ${it.sorted()} -> ${Pantry.filter(fit, it).map { r -> r.id }}") },
            Modifier.padding(horizontal = 20.dp))
        ChunkyButton(onClick = { picking = false }, Modifier.fillMaxWidth().padding(20.dp).navigationBarsPadding()) {
            Text(Pantry.filter(fit, have).size.let { if (have.isEmpty()) "Show every dinner" else "Show ${plural(it, "dish", "dishes")}" })
        }
    }
}

/**
 * One shelf: its title (and [action] at the end of the header), a [note] under it, [extra] (Trending's chips), then the cards
 * ([done]: a card wears a tick, the Skills shelves').
 */
@Composable
internal fun Shelf(title: String, recipes: List<Recipe>, onOpen: (Recipe) -> Unit, fresh: Boolean = false, action: (@Composable () -> Unit)? = null,
                   note: String? = null, extra: (@Composable () -> Unit)? = null, done: (Recipe) -> Boolean = { false }) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            action?.invoke()
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp)) }
        extra?.invoke()
        // cook-motion: a card about 0.8 of the row (the window less the 20 dp edges), so 15 to 20% of the next one shows and says
        // "more this way"; 220 to 300 dp, so a phone gets a bigger photo and the unfolded Fold still shows three or more.
        val windowW = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
        val cardW = ((windowW - 40.dp) * 0.8f).coerceIn(220.dp, 300.dp)
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(recipes, key = { it.id }) { r -> RecipeCard(r, fresh, onClick = { onOpen(r) }, Modifier.width(cardW), done = done(r)) }
        }
    }
}

/**
 * A dish as a big photo card: the photo (with "New" and its kind on a Trending one), the title, time, difficulty, its skills.
 * cook-shelves (2.34.0): a [done] skill's photo is dimmed and "Done" with a tick takes the place of its time.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecipeCard(r: Recipe, fresh: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, done: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Column(modifier.width(240.dp).pressScale(0.97f).clip(MaterialTheme.shapes.large).background(c.surfaceContainerHigh)
        .clickable(role = Role.Button, onClickLabel = "Open ${r.title}", onClick = onClick)
        .then(if (done) Modifier.semantics { stateDescription = "Done" } else Modifier)) {
        Box(Modifier.fillMaxWidth()) {
            // 2.34.0: a done skill's photo dimmed, and "Done" in the accent where its time sits (the corner tick was easy to miss).
            RecipeImage(r.id, Modifier.fillMaxWidth().aspectRatio(4f / 3f).alpha(if (done) 0.45f else 1f))
            if (fresh) Text("New", style = MaterialTheme.typography.labelMedium, color = c.onPrimary,
                modifier = Modifier.padding(10.dp).clip(RoundedCornerShape(8.dp)).background(c.primary).padding(horizontal = 8.dp, vertical = 3.dp))
        }
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (fresh) Text(Kitchen.categoryLabel(r.category), style = MaterialTheme.typography.labelMedium, color = c.primary)
            Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
            if (done) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = c.primary, modifier = Modifier.size(20.dp))
                Text("Done", style = MaterialTheme.typography.labelLarge, color = c.primary)
            } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(Kitchen.time(r), style = Numeric.merge(MaterialTheme.typography.labelLarge), color = c.onSurfaceVariant)
                Text(Kitchen.difficulty(r), style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                if (r.calories > 0) Text("${r.calories} cal", style = Numeric.merge(MaterialTheme.typography.labelLarge), color = c.onSurfaceVariant)
            }
            val skills = Kitchen.skillsOf(r)
            if (skills.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                skills.forEach { SkillTag(it.label) }
            }
        }
    }
}

/** cook-find: what the search says when it finds nothing. */
internal const val NOTHING_FOUND = "Nothing by that name. Try the main thing in it, like chicken or lentils."

/** cook-find: Tonight's search box: a dish's name or its main ingredient, cleared with the cross. */
@Composable
private fun SearchBox(query: String, onQuery: (String) -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(query, { onQuery(it.take(60)) }, Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp),
        placeholder = { Text("Search a dish, ingredient or cuisine") }, singleLine = true, shape = RoundedCornerShape(28.dp),
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = if (query.isEmpty()) null else ({
            IconButton(onClick = { onQuery(""); Log.d(TAG, "tonight: search cleared") }) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear the search") }
        }),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }))
}

/** cook-find: what the filter sheet says under the diets. */
internal const val DIET_NOTE = "Read from the ingredients. Parmesan, gelatine and a plain stock count as not vegetarian. Vegan needs a dish whose label lists what it contains."

/** cook-find: what the filter sheet says under the allergens: an unlabelled dish is unknown, never free of them. */
internal const val ALLERGEN_NOTE = "A dish shows only when its label says it has none of these, \"may contain\" included. A dish with no allergen label stays hidden while one is on. Always check the packets too."

/** cook-find: the line under Tonight's filters while one is on: how many fit, and how many are hidden for want of a label. */
internal fun fitLine(f: Filtered): String = (if (f.shown.isEmpty()) "No dish fits all of these. Try fewer." else "${plural(f.shown.size, "dish", "dishes")} ${if (f.shown.size == 1) "fits" else "fit"}.") +
    if (f.unknown > 0) " ${plural(f.unknown, "more has", "more have")} no allergen label, so ${if (f.unknown == 1) "it is" else "they are"} hidden." else ""

/**
 * cook-find: the Filters button (with how many are on) and a chip per filter on, each with a cross to take it off; under it,
 * while any is on, how many dishes fit ([fitLine]).
 */
@Composable
private fun FilterRow(filter: DishFilter, fitted: Filtered, onOpen: () -> Unit, onChange: (DishFilter) -> Unit) {
    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = !filter.isEmpty, onClick = onOpen, label = { Text(if (filter.isEmpty) "Filters" else "Filters, ${filter.count}") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_filter_list), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) })
            Recipes.CATEGORIES.filter { it in filter.kinds }.forEach { k -> OnChip(Kitchen.categoryLabel(k)) { onChange(filter.copy(kinds = filter.kinds - k)) } }
            filter.mains.sortedBy { it.ordinal }.forEach { m -> OnChip(m.label) { onChange(filter.copy(mains = filter.mains - m)) } }
            Cuisines.ALL.filterKeys { it in filter.cuisines }.forEach { (k, l) -> OnChip(l) { onChange(filter.copy(cuisines = filter.cuisines - k)) } }
            filter.diet?.let { d -> OnChip(d.label) { onChange(filter.copy(diet = null)) } }
            filter.avoid.sortedBy { it.ordinal }.forEach { a -> OnChip("No ${a.label.lowercase()}") { onChange(filter.copy(avoid = filter.avoid - a)) } }
            filter.time?.let { t -> OnChip(t.label) { onChange(filter.copy(time = null)) } }
        }
        if (!filter.isEmpty) Text(fitLine(fitted), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp))
    }
}

/** cook-find: one filter that is on, as a chip; its cross takes it off. */
@Composable
private fun OnChip(label: String, onRemove: () -> Unit) {
    InputChip(selected = true, onClick = onRemove, label = { Text(label) },
        trailingIcon = { Icon(painterResource(R.drawable.ic_close), contentDescription = "Remove $label", Modifier.size(18.dp)) })
}

/**
 * cook-find: the filters: one diet, any allergens to leave out, one total time; each change holds at once ([onChange]) and
 * the button says how many dishes it leaves.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(filter: DishFilter, dishes: List<Recipe>, onChange: (DishFilter) -> Unit, onDismiss: () -> Unit) {
    val left = remember(dishes, filter) { DishFilters.apply(dishes, filter) }
    val c = MaterialTheme.colorScheme
    @Composable fun Pick(label: String, on: Boolean, onClick: () -> Unit) = FilterChip(selected = on, onClick = onClick, label = { Text(label) },
        leadingIcon = if (on) ({ Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }) else null)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetMaxWidth = 720.dp) {
        // cook-filters: the chips scroll; how many fit and Show stay pinned under them (the sheet is taller than a phone now).
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding()) {
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Filters", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            // cook-filters: meal, main ingredient and cuisine first, pick any of each; only the kinds and cuisines there are dishes for.
            val kinds = remember(dishes) { Recipes.CATEGORIES.filter { k -> dishes.any { it.category == k } } }
            val cuisines = remember(dishes) { Cuisines.present(dishes) }
            Text("Meal", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                kinds.forEach { k -> Pick(Kitchen.categoryLabel(k), k in filter.kinds) { onChange(filter.copy(kinds = if (k in filter.kinds) filter.kinds - k else filter.kinds + k)) } }
            }
            Text("Main ingredient", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Main.entries.forEach { m -> Pick(m.label, m in filter.mains) { onChange(filter.copy(mains = if (m in filter.mains) filter.mains - m else filter.mains + m)) } }
            }
            if (cuisines.isNotEmpty()) {
                Text("Cuisine", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    cuisines.forEach { k -> Pick(Cuisines.ALL.getValue(k), k in filter.cuisines) { onChange(filter.copy(cuisines = if (k in filter.cuisines) filter.cuisines - k else filter.cuisines + k)) } }
                }
            }
            Text("Diet", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Diet.entries.forEach { d -> Pick(d.label, filter.diet == d) { onChange(filter.copy(diet = if (filter.diet == d) null else d)) } }
            }
            Text(DIET_NOTE, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Text("Leave out", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Allergen.entries.forEach { a -> Pick(a.label, a in filter.avoid) { onChange(filter.copy(avoid = if (a in filter.avoid) filter.avoid - a else filter.avoid + a)) } }
            }
            Text(ALLERGEN_NOTE, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            Text("Total time", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeBucket.entries.forEach { t -> Pick(t.label, filter.time == t) { onChange(filter.copy(time = if (filter.time == t) null else t)) } }
            }
        }
            HorizontalDivider(Modifier.padding(top = 8.dp))
            if (!filter.isEmpty) Text(fitLine(left), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onChange(DishFilter()) }, enabled = !filter.isEmpty) { Text("Clear all") }
                Spacer(Modifier.weight(1f))
                ChunkyButton(onClick = onDismiss) { Text(if (left.shown.isEmpty()) "Close" else "Show ${plural(left.shown.size, "dish", "dishes")}") }
            }
        }
    }
}

/**
 * cook-find: Tonight in one tap: the dish picked for now ([r]) as a big photo card, a tap (or "Let's cook this") opens its page;
 * "Something else" swaps it for the next pick, sliding in as a step forward does (a cut with reduced motion).
 */
@Composable
private fun PickCard(r: Recipe, why: (Recipe) -> String, still: Boolean, onOpen: (Recipe) -> Unit, onAgain: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 20.dp).pressScale(0.97f).clip(MaterialTheme.shapes.large)
        .background(c.surfaceContainerHigh).clickable(role = Role.Button, onClickLabel = "Open ${r.title}") { onOpen(r) }) {
        AnimatedContent(r, Modifier.fillMaxWidth(), label = "tonight pick", contentKey = { it.id },
            transitionSpec = { ScreenMotion.forward(still) }) { d ->
            Column(Modifier.fillMaxWidth()) {
                RecipeImage(d.id, Modifier.fillMaxWidth().aspectRatio(16f / 9f), maxPx = 900)
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Tonight's pick", style = MaterialTheme.typography.labelLarge, color = c.primary)
                    // walk-238 (S4): two lines kept for a one-line title, so Something else does not move the row under the card.
                    Text(d.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(why(d), style = Numeric.merge(MaterialTheme.typography.bodyMedium), color = c.onSurfaceVariant)
                }
            }
        }
        // walk-238 (font scale 2: "Let's cook this" wrapped into a round blob cut off by the card): at large text the main action
        // takes the card's width and Something else goes under it.
        if (largeText()) Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ChunkyButton(onClick = { onOpen(r) }, Modifier.fillMaxWidth()) { Text("Let's cook this") }
            TextButton(onClick = onAgain, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Something else") }
        } else Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onAgain, Modifier.heightIn(min = 48.dp)) { Text("Something else") }
            Spacer(Modifier.weight(1f))
            ChunkyButton(onClick = { onOpen(r) }) { Text("Let's cook this") }
        }
    }
}

/** cook-pick: the line beside (at large text, under) "What should I eat?". */
internal const val PICKER_HELP = "A few quick taps, then every dish that fits"

/** cook-find: one dish the search found, as a row: its photo, title, kind and time. */
@Composable
private fun FoundRow(r: Recipe, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 16.dp).pressScale(0.97f).clip(RoundedCornerShape(14.dp))
        .clickable(role = Role.Button, onClickLabel = "Open ${r.title}", onClick = onClick).heightIn(min = 72.dp).padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        RecipeImage(r.id, Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)), maxPx = 192)
        Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(Kitchen.categoryLabel(r.category) + ", " + Kitchen.time(r), style = Numeric.merge(MaterialTheme.typography.bodyMedium), color = c.onSurfaceVariant)
        }
    }
}

/** cook-audit: Tonight's line when the recipe library could not be reached and none is kept. */
internal const val LIBRARY_UNREACHED = "The recipe library could not be reached. These are the dishes on this phone."

/** A skill's small label ("Searing"). */
@Composable
internal fun SkillTag(label: String) = Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer,
    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 8.dp, vertical = 3.dp))

/**
 * A dish's photo, cropped: the bundled art, a Trending card's photo once here, the cooking tile when it has neither.
 * cook-motion: the bundled art is decoded off the main thread too (rememberArt, into Media.kt's cache, at about [maxPx] on its
 * long side: 480 for a 240 dp card), so a shelf scrolling in never decodes on the frame; a Shimmer holds its place while it
 * loads and the photo fades in over 150 ms (at once with reduced motion, or when it was decoded before). cook-audit: a host photo
 * that cannot load (offline, not on the host, will not decode) shows the cooking tile, not a shimmer for ever.
 */
@Composable
fun RecipeImage(recipeId: String, modifier: Modifier = Modifier, maxPx: Int = 480) {
    val art = recipeArt(recipeId)
    val trending = if (art == null) trendingPhoto(recipeId) else null
    val missed = remember(recipeId, trending) { mutableStateOf(false) }
    val img = if (art != null) rememberArt(art, maxPx) else rememberMedia(trending, maxOf(maxPx, 900), missed)
    if (art == null && (trending == null || (img == null && missed.value))) {
        Image(painterResource(R.drawable.tile_cooking), contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier); return
    }
    val still = reducedMotion()
    // Already decoded when first drawn: no fade (a shelf scrolled back shows its cards as they were).
    val shown = remember(recipeId) { Animatable(if (img != null || still) 1f else 0f) }
    LaunchedEffect(img != null) { if (img != null && shown.value < 1f) shown.animateTo(1f, tween(150, easing = FastOutSlowInEasing)) }
    Box(modifier) {
        if (shown.value < 1f) Shimmer(Modifier.matchParentSize(), RectangleShape)
        img?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().graphicsLayer { alpha = shown.value }) }
    }
}

/** The pantry's chips ("What have you got?"): [have] is what is picked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PantryChips(have: Set<String>, onChange: (Set<String>) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("What have you got?", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Pantry.CHIPS.forEach { chip ->
                val on = chip.label in have
                FilterChip(selected = on, onClick = { onChange(if (on) have - chip.label else have + chip.label) }, label = { Text(chip.label) })
            }
        }
    }
}

/**
 * "Plan my week": up to five dishes picked, then one grocery list (Servings.groceries: the same things merged, the rest as
 * written), shared or copied. The pick is saved for this week ([week]) as soon as the list is made.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanSheet(dinners: List<Recipe>, kitchen: KitchenStore, week: String, onDismiss: () -> Unit, onShop: (String) -> Unit) {
    val context = LocalContext.current
    val picked = remember { mutableStateListOf<String>().apply {
        addAll(Kitchen.planKept(kitchen.book.plan(week), dinners.map { it.id }.toSet(),
            // 2.26: a feed not in yet keeps every saved pick (as Trending alone did).
            listOf(TrendingFeed, LibraryFeed).map { f -> f.manifest.value?.entries?.filter { it.category in Kitchen.PLAN_KINDS }?.map { it.id } }
                .let { ids -> if (null in ids) null else ids.flatMap { it.orEmpty() }.toSet() }))
    } }
    var listing by remember { mutableStateOf(picked.isNotEmpty()) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetMaxWidth = 720.dp) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!listing) {
                Text("Plan my week", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text("Pick up to ${Cookbook.PLAN_MAX}. ${picked.size} picked.", style = Numeric.merge(MaterialTheme.typography.bodyMedium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                // cook-find (REPORT.md section 3): the grocery list button at the top, where it shows without scrolling (it sat
                // under about 90 rows of dishes).
                ChunkyButton(onClick = {
                    kitchen.book.savePlan(week, picked.toList()); listing = true
                    Log.d(TAG, "tonight: week $week planned ${picked.toList()}")
                }, Modifier.fillMaxWidth().padding(bottom = 4.dp), enabled = picked.isNotEmpty()) { Text("Make the grocery list") }
                dinners.forEach { r ->
                    val on = r.id in picked
                    val can = on || picked.size < Cookbook.PLAN_MAX
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = can, role = Role.Checkbox) { if (on) picked -= r.id else picked += r.id }
                        .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RecipeImage(r.id, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(r.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            // cook-lunch: a lunch says so (the dinners above it say nothing, as before).
                            Text(if (r.category == "dinner") Kitchen.time(r) else Kitchen.categoryLabel(r.category) + ", " + Kitchen.time(r),
                                style = Numeric.merge(MaterialTheme.typography.bodySmall), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Checkbox(checked = on, onCheckedChange = null, enabled = can)
                    }
                }
            } else {
                val chosen = picked.mapNotNull { id -> dinners.firstOrNull { it.id == id } }
                val all = Servings.groceries(chosen.map { r -> r.ingredients.map { Servings.scale(it, r.serves, kitchen.book.servings(r.id) ?: r.serves) } })
                // cook-find: the staples this cook always has are left off (the pantry, Shopping.staples), and said.
                val staples = remember(kitchen.version.intValue) { kitchen.shop.staples() }
                val list = Shopping.without(all, staples)
                val text = "Groceries for the week\n\n" + list.joinToString("\n") + "\n\nFor: " + chosen.joinToString(", ") { it.title }
                Text("Your grocery list", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                Text("For ${chosen.joinToString(", ") { it.title }}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ChunkyButton(onClick = {
                    val a = kitchen.shop.add(list)
                    Log.d(TAG, "tonight: week $week groceries added to the shopping list, ${a.added} lines")
                    onShop(addedNote(a.added, "the week", a.skipped))
                }, Modifier.fillMaxWidth(), enabled = list.isNotEmpty()) { Text("Add to my shopping list") }
                if (list.size < all.size) Text(leftOffNote(all - list.toSet()), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    list.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { listing = false }) { Text("Change") }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { copyText(context, "Grocery list", text) }) { Text("Copy") }
                    OutlinedButton(onClick = { shareText(context, "Share the grocery list", text) }) { Text("Share") }
                }
            }
        }
    }
}

/** cook-find: what the shopping list says after lines came in: how many, for what, and the staples left off. */
internal fun addedNote(added: Int, forWhat: String, skipped: List<String>): String =
    (if (added == 0) "Nothing new to buy for $forWhat." else "Added ${plural(added, "thing")} for $forWhat.") +
        if (skipped.isEmpty()) "" else " " + leftOffNote(skipped)

/** cook-find: the staples a list left off, by their names ("Left off what you always have: salt, olive oil."). */
internal fun leftOffNote(lines: List<String>): String =
    "Left off what you always have: " + lines.map { Shopping.key(it) }.distinct().joinToString(", ") + "."

/**
 * cook-find: the shopping list (Shopping): what is left to buy first, each ticked off with a tap, the ticked ones struck through
 * below; "Always have it" makes a line's thing a staple, so it goes and stays off every list after; the staples are listed at
 * the end, a tap puts one back. [note]: what just came in (addedNote). Share and Copy send what is left to buy.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ShoppingSheet(kitchen: KitchenStore, note: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val v = kitchen.version.intValue
    val items = remember(v) { kitchen.shop.items() }
    val staples = remember(v) { kitchen.shop.staples().sorted() }
    val left = items.count { !it.done }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), sheetMaxWidth = 720.dp) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Shopping list", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text(when { items.isEmpty() -> SHOPPING_EMPTY; left == 0 -> "All ticked off."; else -> "${plural(left, "thing")} to buy" },
                style = Numeric.merge(MaterialTheme.typography.bodyMedium), color = c.onSurfaceVariant)
            note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.primary, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            if (items.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { shareText(context, "Share the shopping list", Shopping.text(items)) }, enabled = left > 0) { Text("Share") }
                OutlinedButton(onClick = { copyText(context, "Shopping list", Shopping.text(items)) }, enabled = left > 0) { Text("Copy") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { kitchen.shop.clearDone(); Log.d(TAG, "tonight: shopping list ticked cleared") }, enabled = items.any { it.done }) { Text("Clear ticked") }
            }
            items.withIndex().sortedBy { it.value.done }.forEach { (i, item) ->
                ShopRow(item, onTick = { kitchen.shop.tick(i) }, onHave = { kitchen.shop.have(item); Log.d(TAG, "tonight: always have ${Shopping.key(item.text)}") })
            }
            if (staples.isNotEmpty()) {
                Text("Always in my kitchen", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp).semantics { heading() })
                Text("These stay off your lists. Tap one to put it back on them.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    staples.forEach { st ->
                        InputChip(selected = false, onClick = { kitchen.shop.forget(st); Log.d(TAG, "tonight: no longer always have $st") }, label = { Text(st) },
                            trailingIcon = { Icon(painterResource(R.drawable.ic_close), contentDescription = "Put $st back on lists", Modifier.size(18.dp)) })
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** cook-find: what the shopping list says with nothing on it. */
internal const val SHOPPING_EMPTY = "Nothing on it yet. Add a dish from its page, or the week from Plan my week."

/** cook-find: one line of the shopping list: a tap anywhere ticks it; "Always have it" while it is still to buy. */
@Composable
private fun ShopRow(item: ShopItem, onTick: () -> Unit, onHave: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().pressScale(0.97f).clip(RoundedCornerShape(12.dp)).toggleable(item.done, role = Role.Checkbox, onValueChange = { onTick() })
        .heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = item.done, onCheckedChange = null, modifier = Modifier.padding(horizontal = 12.dp))
        Text(item.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            color = if (item.done) c.onSurfaceVariant else c.onSurface, textDecoration = if (item.done) TextDecoration.LineThrough else null)
        if (!item.done) TextButton(onClick = onHave, Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Always have ${Shopping.key(item.text)}" }) { Text("Always have it") }
    }
}

/** The share sheet for plain [text] (a shopping list). */
internal fun shareText(context: Context, title: String, text: String) {
    Log.d(TAG, "tonight: shared \"$title\", ${text.lines().size} lines")
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), title))
}

/** [text] on the clipboard (the system shows that it was copied). */
internal fun copyText(context: Context, label: String, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
    Log.d(TAG, "tonight: copied \"$label\"")
}
