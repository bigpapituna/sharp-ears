package com.bigpapituna.sharpears.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bigpapituna.sharpears.data.Network
import com.bigpapituna.sharpears.data.Updater
import com.bigpapituna.sharpears.engine.AppUpdate
import com.bigpapituna.sharpears.engine.family.Audience
import com.bigpapituna.sharpears.ui.family.LocalProfile
import kotlinx.coroutines.launch

/**
 * 2.38.3: "Sharp Ears 2.39.0 is ready" for a grown-up (never a kid's profile), once the daily check finds a newer release.
 * Update downloads it here with a bar, then Android's installer takes over; Later holds that version off for three days.
 */
@Composable
fun UpdatePrompt() {
    if (LocalProfile.current.audience != Audience.GROWN_UP) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<AppUpdate.Release?>(null) }
    var progress by remember { mutableFloatStateOf(-1f) }      // -1: not downloading
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { release = Updater.check(context) }
    val r = release ?: return
    val mb = (r.bytes / 1_000_000).coerceAtLeast(1)
    val metered = remember { !Network.unmetered(context) }
    fun start() {
        failed = false; progress = 0f
        scope.launch {
            runCatching { Updater.download(context, r) { progress = it } }
                .onSuccess { Updater.install(context, it); release = null }
                .onFailure { failed = true; progress = -1f; android.util.Log.d(com.bigpapituna.sharpears.TAG, "update: download failed (${it.message})") }
        }
    }
    AlertDialog(
        onDismissRequest = { if (progress < 0f) { Updater.later(context, r.version); release = null } },
        title = { Text("Sharp Ears ${r.version} is ready") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    progress >= 0f -> {
                        Text("Downloading, ${(progress * 100).toInt()}%")
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                    failed -> Text("The download did not finish. Check your connection and try again.")
                    else -> {
                        if (r.notes.isNotBlank()) Text(r.notes, style = MaterialTheme.typography.bodyMedium)
                        Text(if (metered) "$mb MB, on mobile data." else "$mb MB.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Android will ask you to tap Install. Your profiles and progress stay.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { if (progress < 0f) TextButton(onClick = ::start) { Text(if (failed) "Try again" else "Update") } },
        dismissButton = { if (progress < 0f) TextButton(onClick = { Updater.later(context, r.version); release = null }) { Text("Later") } },
    )
}
