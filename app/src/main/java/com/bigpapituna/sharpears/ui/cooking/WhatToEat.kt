package com.bigpapituna.sharpears.ui.cooking

import android.util.Log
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.bigpapituna.sharpears.engine.cooking.Ask
import com.bigpapituna.sharpears.engine.cooking.Kitchen
import com.bigpapituna.sharpears.engine.cooking.Picker
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.engine.plural
import com.bigpapituna.sharpears.ui.Numeric

/*
 * 2.27 "What should I eat?" (engine/cooking/Picker.kt has the rules): a full-screen flow over Tonight, one question per screen,
 * one tap answers and moves on, Back (the button or the system's) undoes the last answer, the cross closes. Then every dish
 * that fits, in one lazy list (cook-pick, Roy 2026-11-20: "All available options should be shown"; 2.27 showed three and paged
 * with "Show me others"); a tap opens the recipe page as a shelf card does. The column is 1200 dp at most (as 2.26.1's cook
 * step), the choices 520 dp, so a landscape tablet never stretches them edge to edge.
 */

/** The flow over [dishes] (every dish the kitchen knows, no skills); [onOpen] a pick's recipe page, [onClose] back to Tonight. */
@Composable
fun WhatToEat(dishes: List<Recipe>, onOpen: (Recipe) -> Unit, onClose: () -> Unit) {
    val answers = remember { mutableStateListOf<Pair<Ask, String>>() }
    val seed = remember { System.nanoTime() }
    val given = answers.toMap()
    val question = remember(dishes, given) { Picker.next(dishes, given) }
    // Each screen (a question, the picks) opens at its top: a long list scrolled down does not carry over to the question Back opens.
    val list = remember(given) { LazyListState() }
    fun back() { if (answers.isEmpty()) onClose() else answers.removeAt(answers.lastIndex) }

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
                    IconButton(onClick = { Log.d(TAG, "picker: closed"); onClose() }) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = "Close")
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    // Wide (600 dp or more): the shelf's cards, three to a row, up to 320 dp each, centred; else photo rows.
                    val wide = maxWidth >= 600.dp
                    val cardWidth = min((maxWidth - 32.dp) / COLUMNS, 320.dp)
                    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (wide) 16.dp else 12.dp)) {
                        // cook-pick: every choice of the question, in order; one that would leave no dish is greyed out, not tappable.
                        if (question != null) item(key = "question-${question.ask}") {
                            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("What should I eat?", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(question.title, style = MaterialTheme.typography.headlineMedium,
                                    modifier = Modifier.padding(bottom = 12.dp).semantics { heading() })
                                for (c in question.choices) {
                                    val open = question.open(c)
                                    val ink = MaterialTheme.colorScheme.onSurface.let { if (open) it else it.copy(alpha = 0.38f) }
                                    OutlinedButton(onClick = {
                                        answers += question.ask to c.key
                                        Log.d(TAG, "picker: ${question.ask} = ${c.key} -> ${Picker.matches(dishes, answers.toMap()).size} dishes")
                                    }, Modifier.fillMaxWidth().heightIn(min = 60.dp), enabled = open) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(c.label, style = MaterialTheme.typography.titleMedium, color = ink)
                                            if (!open) Text(NO_DISHES, style = MaterialTheme.typography.labelMedium, color = ink)
                                        }
                                    }
                                }
                            }
                        } else results(Picker.picks(Picker.matches(dishes, given), seed), Picker.summary(given), wide, cardWidth,
                            onAgain = { answers.clear(); Log.d(TAG, "picker: start over") }, onOpen = onOpen)
                    }
                }
            }
        }
    }
}

/** Cards to a row on a wide window. */
private const val COLUMNS = 3

/** Under a choice that would leave no dish (greyed out, not tappable). */
private const val NO_DISHES = "No dishes yet"

/**
 * The picks, every one ([picks], already in order): a heading, what they matched with "Start over" beside it (at the top, so a
 * long list never hides it), then the cards ([wide]: rows of [COLUMNS] cards [cardWidth] wide, a short last row lined up under
 * the first) or the photo rows.
 */
private fun LazyListScope.results(picks: List<Recipe>, summary: String, wide: Boolean, cardWidth: Dp, onAgain: () -> Unit, onOpen: (Recipe) -> Unit) {
    item(key = "head") {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (picks.size == 1) "How about this?" else "How about one of these?", style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() })
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("$summary: ${plural(picks.size, "dish", "dishes")}", style = Numeric.merge(MaterialTheme.typography.bodyLarge),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = onAgain) { Text("Start over") }
            }
        }
    }
    if (wide) {
        val across = minOf(picks.size, COLUMNS)
        items(picks.chunked(COLUMNS), key = { "row-${it.first().id}" }) { row ->
            Row(Modifier.width(cardWidth * across + 16.dp * (across - 1)), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { r -> RecipeCard(r, fresh = false, onClick = { onOpen(r) }, modifier = Modifier.width(cardWidth)) }
            }
        }
    } else items(picks, key = { "pick-${it.id}" }) { r -> PickRow(r) { onOpen(r) } }
}

/** A pick on a phone: the photo on the left, the title, time and calories beside it. */
@Composable
private fun PickRow(r: Recipe, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(c.surfaceContainerHigh)
        .clickable(role = Role.Button, onClickLabel = "Open ${r.title}", onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        RecipeImage(r.id, Modifier.width(148.dp).aspectRatio(4f / 3f))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(Kitchen.time(r), style = Numeric.merge(MaterialTheme.typography.labelLarge), color = c.onSurfaceVariant)
                if (r.calories > 0) Text("${r.calories} cal", style = Numeric.merge(MaterialTheme.typography.labelLarge), color = c.onSurfaceVariant)
            }
        }
    }
}
