package com.bigpapituna.sharpears.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.audio.Narration
import com.bigpapituna.sharpears.audio.NarrationUnit

/** 2.33.0: the words of the hosted narration's quiet lines. */
object NarrationCopy {
    fun getting(pct: Int) = "Getting the voice ready: $pct%"
    const val START_NOW = "Start now"
    fun downloading(pct: Int) = "Downloading the voice for this recipe: $pct%"
    const val SOME_FAILED = "Some lines did not download yet. They will the next time you open this."
    fun kept(mb: String) = "Voice recordings on this phone: $mb"
    const val KEPT_LINE = "They download again as you open lessons and recipes."
    const val CLEAR = "Clear"
}

/** How long a lesson waits for its own lines before it starts with what it has (the download goes on). */
const val NARRATION_WAIT_MS = 5_000L

/**
 * 2.33.0: a lesson (or a Theory lesson) opening asks for its lines ([Narration.want]) and waits for them, a quiet line and a
 * bar meanwhile with Start now, at most [NARRATION_WAIT_MS]; then it starts anyway, each line not yet in falling back as it
 * always has (a grown-up hears the phone's voice, a kid reads, the kitchen with the coach shows it). True: go. Nothing to fetch
 * (all here, no media host, a kid with nothing coming): true at once.
 */
@Composable
fun narrationReady(unit: NarrationUnit): Boolean {
    // Asked as the lesson composes (so the first frame already knows whether it waits); once it goes it never waits again
    // (a Heat change asking again does not take an open lesson away).
    val went = remember(unit.id) { Narration.want(unit); BooleanArray(1) }
    var go by remember(unit.id) { mutableStateOf(false) }
    LaunchedEffect(unit.id) { kotlinx.coroutines.delay(NARRATION_WAIT_MS); go = true }
    if (went[0] || go || !Narration.pending(unit)) { went[0] = true; return true }
    val p = Narration.progress(unit)
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 420.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val pct = if (p == null || p.total == 0) 0 else p.done * 100 / p.total
            Text(NarrationCopy.getting(pct), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { go = true }) { Text(NarrationCopy.START_NOW) }
        }
    }
    return false
}

/** 2.33.0: the recipe page's quiet line while its lines come in (asked as it opens), or when some did not; nothing once all are in. */
@Composable
fun NarrationLine(unit: NarrationUnit, modifier: Modifier = Modifier) {
    LaunchedEffect(unit.id) { Narration.want(unit) }
    val p = Narration.progress(unit)?.takeIf { it.total > 0 } ?: return
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (p.failed) NarrationCopy.SOME_FAILED else NarrationCopy.downloading(p.done * 100 / p.total), style = MaterialTheme.typography.bodySmall, color = dim)
        if (!p.failed) LinearProgressIndicator(progress = { p.done / p.total.toFloat() }, modifier = Modifier.fillMaxWidth())
    }
}
