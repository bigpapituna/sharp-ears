package com.bigpapituna.sharpears.ui

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.Report
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.subject.Subject
import com.bigpapituna.sharpears.engine.subject.SubjectPicker
import com.bigpapituna.sharpears.ui.pup.Pose

/*
 * 2.20, subjects (docs/PACKS-PLAN.md): the subject badge and its gallery, Today's card for a subject, Learn's road for a subject with no lessons yet, and the lesson
 * runner's host for the steps a subject draws itself (a chess puzzle, a piece's reach, a cooking session).
 */

/** A subject's picture (res/drawable-nodpi tile_*, 2.20 art generated with Google Gemini). */
fun subjectPhoto(subject: Subject): Int = when (subject) {
    Subject.PIANO -> com.bigpapituna.sharpears.R.drawable.tile_piano
    Subject.UKULELE -> com.bigpapituna.sharpears.R.drawable.tile_ukulele
    Subject.GUITAR -> com.bigpapituna.sharpears.R.drawable.tile_guitar
    Subject.CHESS -> com.bigpapituna.sharpears.R.drawable.tile_chess
    Subject.COOKING -> com.bigpapituna.sharpears.R.drawable.tile_cooking
}

/** A subject's picture [size] across, in a circle or, as the badge has it, a rounded square ([shape]). */
@Composable
fun SubjectTile(subject: Subject, size: Dp, modifier: Modifier = Modifier, shape: Shape = CircleShape) =
    Image(painterResource(subjectPhoto(subject)), contentDescription = null, contentScale = ContentScale.Crop,
        modifier = modifier.size(size).clip(shape))

/**
 * The subject badge (2.20 picker, Roy's "Badge + photo gallery"): the subject being learned as its photo in a rounded square,
 * its name and a chevron, on every tab (the top of the rail; a slim row over the tab on a phone and the Fold's cover). A tap
 * opens [SubjectGallery]. Shown only to someone with more than one subject (SubjectPicker.shown).
 */
@Composable
fun SubjectBadge(subject: Subject, rail: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val tap = modifier.clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClickLabel = "Choose what to learn", onClick = onClick)
        .semantics(mergeDescendants = true) { contentDescription = "Learning ${subject.title}" }
    if (rail) Column(tap.padding(horizontal = 4.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SubjectTile(subject, 48.dp, shape = RoundedCornerShape(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The rail is 80 dp: at font scale 1.5 a long name shrinks a little rather than being cut.
            BasicText(subject.title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelMedium.copy(color = c.onSurface), maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize))
            Icon(painterResource(com.bigpapituna.sharpears.R.drawable.ic_expand_more), contentDescription = null, tint = c.onSurfaceVariant, modifier = Modifier.size(14.dp))
        }
    } else Row(tap.padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SubjectTile(subject, 32.dp, shape = RoundedCornerShape(8.dp))
        Text(subject.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(painterResource(com.bigpapituna.sharpears.R.drawable.ic_expand_more), contentDescription = null, tint = c.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

/**
 * The gallery the badge opens: "What do you want to learn?", a big photo card per subject the profile has ([cards]), the one
 * being learned marked. A tap picks ([onPick]: the caller keeps it, closes the sheet and opens Learn); Back or a swipe closes it
 * unchanged. Two columns on the unfolded screen ([wide]), one on a phone and the cover; nothing has a fixed height but the photo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectGallery(cards: List<SubjectPicker.Card>, current: Subject, wide: Boolean, onPick: (Subject) -> Unit, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { Log.d(TAG, "subjects: gallery open on ${current.id} (${cards.joinToString(",") { it.subject.id }})") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 840.dp, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        LazyVerticalGrid(GridCells.Fixed(if (wide) 2 else 1), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("What do you want to learn?", style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp).semantics { heading() })
            }
            items(cards, key = { it.subject.id }) { SubjectGalleryCard(it, it.subject == current) { onPick(it.subject) } }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.navigationBarsPadding()) }
        }
    }
}

@Composable
private fun SubjectGalleryCard(card: SubjectPicker.Card, on: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Column(Modifier.fillMaxWidth().clip(shape).background(c.surfaceContainerHigh)
        .then(if (on) Modifier.border(2.dp, c.primary, shape) else Modifier)
        .clickable(role = Role.Button, onClickLabel = "Learn ${card.subject.title}", onClick = onClick)) {
        Box {
            Image(painterResource(subjectPhoto(card.subject)), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(2f))
            if (on) Row(Modifier.padding(10.dp).clip(RoundedCornerShape(50)).background(c.primary).padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(painterResource(com.bigpapituna.sharpears.R.drawable.ic_check), contentDescription = null, tint = c.onPrimary, modifier = Modifier.size(16.dp))
                Text("Learning now", style = MaterialTheme.typography.labelMedium, color = c.onPrimary)
            }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(card.subject.title, style = MaterialTheme.typography.titleLarge)
            Text(card.line, style = Numeric.merge(MaterialTheme.typography.bodyMedium), color = c.onSurfaceVariant)
            LinearProgressIndicator(progress = { card.fraction }, Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
            Text(card.next?.let { "Continue: ${it.title}" } ?: "Every lesson done", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * Today's card for a subject other than piano (2.20 picker), in place of piano's plan: its photo, the lessons done, and the
 * next lesson of its road with Start ([onStart]); once all are done, the way to Learn ([onLearn]).
 */
@Composable
fun SubjectTodayCard(card: SubjectPicker.Card, onStart: () -> Unit, onLearn: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(c.surfaceContainerHigh)
        .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SubjectTile(card.subject, 64.dp, shape = RoundedCornerShape(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(card.subject.title, style = MaterialTheme.typography.labelLarge, color = c.primary, modifier = Modifier.semantics { heading() })
                Text(card.next?.let { "Continue: ${it.title}" } ?: "Every lesson done", style = MaterialTheme.typography.titleMedium)
                Text(card.line, style = Numeric.merge(MaterialTheme.typography.bodySmall), color = c.onSurfaceVariant)
            }
        }
        LinearProgressIndicator(progress = { card.fraction }, Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
        if (card.next != null) ChunkyButton(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Icon(painterResource(com.bigpapituna.sharpears.R.drawable.ic_play_arrow), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.size(6.dp))
            Text("Start")
        } else TextButton(onClick = onLearn, contentPadding = PaddingValues(horizontal = 0.dp)) { Text("Open Learn") }
    }
}

/** Songs' and Practice's small "Piano" label while another subject is being learned: those tabs stay piano's. */
@Composable
fun PianoTag(modifier: Modifier = Modifier) = Text("Piano", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer,
    modifier = modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 10.dp, vertical = 3.dp))

/** Learn's road for a subject whose course has no lessons yet (the content comes in its own branch). */
@Composable
fun SubjectSoon(subject: Subject, modifier: Modifier = Modifier) {
    LaunchedEffect(subject) { Log.d(TAG, "learn: ${subject.id} has no lessons yet") }
    PupSays(Pose.LEARNING, "${subject.title} lessons are coming soon.", modifier.widthIn(max = 560.dp).padding(20.dp), size = 96.dp)
}

/** True when [step] is a subject's own step, drawn by [SubjectStage] in place of the player (it carries no exercise). */
fun hasSubjectStage(step: Step): Boolean = when (step.game) {
    is Game.ChessPuzzle, is Game.ChessReach, is Game.CookSession -> true
    else -> false
}

/**
 * A subject's own step inside the lesson runner: the runner (scenes, Next, the step pop, cheers, the finish) is shared, the step
 * draws itself and calls [onEnded] with its run's report, as the Playground stages do (a puzzle step once its puzzles are
 * solved, a cooking session at its last step).
 */
@Composable
fun SubjectStage(step: Step, lessonId: String, deps: LessonDeps, onEnded: (Report) -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(step) { Log.d(TAG, "subject: $lessonId ${step.game?.name} step drawn") }
    (step.game as? Game.CookSession)?.let { com.bigpapituna.sharpears.ui.cooking.CookStartedEvent(it.recipeId, deps.prefs.profileId) }   // cook-hello
    when (val g = step.game) {
        // Chess (ui/chess): the puzzle board and the reach board.
        is Game.ChessPuzzle -> Box(modifier) { com.bigpapituna.sharpears.ui.chess.ChessPuzzleStage(g, onEnded) }
        is Game.ChessReach -> Box(modifier) { com.bigpapituna.sharpears.ui.chess.ChessReachStage(g, onEnded) }

        // Cooking (ui/cooking): the guided session.
        is Game.CookSession -> com.bigpapituna.sharpears.ui.cooking.CookSession(g, deps, onEnded, modifier)

        else -> {}
    }
}

