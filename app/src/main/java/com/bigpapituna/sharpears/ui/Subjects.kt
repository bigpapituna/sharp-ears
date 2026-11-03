package com.bigpapituna.sharpears.ui

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.engine.Report
import com.bigpapituna.sharpears.engine.Step
import com.bigpapituna.sharpears.engine.playground.Game
import com.bigpapituna.sharpears.engine.subject.Subject
import com.bigpapituna.sharpears.ui.pup.Pose

/*
 * 2.20, subjects (docs/PACKS-PLAN.md): Home's subject chips, Learn's road for a subject with no lessons yet, and the lesson
 * runner's host for the steps a subject draws itself (a chess puzzle, a piece's reach, a cooking session).
 */

/** Home's row of subjects (grown-ups and big kids, Subject.forProfile); the chosen one is filled. A tap chooses, Learn follows. */
@Composable
fun SubjectChips(shown: List<Subject>, chosen: Subject, onPick: (Subject) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { s -> FilterChip(selected = s == chosen, onClick = { if (s != chosen) onPick(s) }, label = { Text(s.title) },
            leadingIcon = { SubjectTile(s, 24.dp) }) }
    }
}

/** A subject's picture (res/drawable-nodpi tile_*, 2.20 art generated with Google Gemini) in a circle [size] across. */
@Composable
fun SubjectTile(subject: Subject, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) =
    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(when (subject) {
        Subject.PIANO -> com.bigpapituna.sharpears.R.drawable.tile_piano
        Subject.UKULELE -> com.bigpapituna.sharpears.R.drawable.tile_ukulele
        Subject.GUITAR -> com.bigpapituna.sharpears.R.drawable.tile_guitar
        Subject.CHESS -> com.bigpapituna.sharpears.R.drawable.tile_chess
        Subject.COOKING -> com.bigpapituna.sharpears.R.drawable.tile_cooking
    }), contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape))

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
    when (val g = step.game) {
        // Chess (ui/chess): the puzzle board and the reach board.
        is Game.ChessPuzzle -> Box(modifier) { com.bigpapituna.sharpears.ui.chess.ChessPuzzleStage(g, onEnded) }
        is Game.ChessReach -> Box(modifier) { com.bigpapituna.sharpears.ui.chess.ChessReachStage(g, onEnded) }

        // Cooking (ui/cooking): the guided session.
        is Game.CookSession -> com.bigpapituna.sharpears.ui.cooking.CookSession(g, deps, onEnded, modifier)

        else -> {}
    }
}

