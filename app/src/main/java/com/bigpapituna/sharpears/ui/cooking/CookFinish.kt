package com.bigpapituna.sharpears.ui.cooking

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.AppClock
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.data.Share
import com.bigpapituna.sharpears.engine.cooking.CookbookEntry
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.ui.ChunkyButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 2.21: the cook session's finish: the coach's line ([line]), "Snap your plate" (the phone's camera app through
 * ACTION_IMAGE_CAPTURE, writing into filesDir/cookbook through the FileProvider; the app asks for no camera permission), a 1 to
 * 5 rating and a note, then Save to Cookbook. Once saved, a card of the plate in the app's look (drawn by Compose, captured
 * as an image) goes to the share sheet. [onDone] when they are through (saved or not): the lesson's own finish follows.
 */
@Composable
fun CookFinish(r: Recipe, kitchen: KitchenStore, line: String, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var photo by rememberSaveable { mutableStateOf<String?>(null) }     // the plate's file name, once taken
    var pending by rememberSaveable { mutableStateOf<String?>(null) }   // the file the camera is writing
    var rating by rememberSaveable { mutableIntStateOf(0) }
    var notes by rememberSaveable { mutableStateOf("") }
    var saved by rememberSaveable { mutableStateOf(false) }
    var noCamera by remember { mutableStateOf(false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pending?.let { File(kitchen.photos, it) }
        if (ok && f != null && f.length() > 0) { photo?.let { File(kitchen.photos, it).delete() }; photo = f.name; Log.d(TAG, "cook: plate photo ${f.name}, ${f.length() / 1024} KB") }
        else { f?.delete(); Log.d(TAG, "cook: plate photo not taken") }
        pending = null
    }
    fun snap() {
        val f = kitchen.newPhoto()
        pending = f.name
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
        try { camera.launch(uri) } catch (e: ActivityNotFoundException) { noCamera = true; pending = null; Log.d(TAG, "cook: no camera app ($e)") }
    }
    val plate = rememberPhoto(photo?.let { File(kitchen.photos, it) }, 1280)

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        if (!saved) {
            CoachLine(line, Modifier.fillMaxWidth())
            Box(Modifier.widthIn(max = 520.dp).fillMaxWidth().aspectRatio(4f / 3f).clip(MaterialTheme.shapes.large)
                .clickable(role = Role.Button, onClickLabel = "Snap your plate") { snap() }, contentAlignment = Alignment.Center) {
                if (plate != null) Image(plate, contentDescription = "Your plate", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else RecipeImage(r.id, Modifier.fillMaxSize())
                Row(Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_photo_camera), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(if (plate == null) "Snap your plate" else "Take it again", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
            if (noCamera) Text("This phone has no camera app to take it with.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("How was it?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (n in 1..5) Icon(painterResource(R.drawable.ic_star), contentDescription = null,
                    tint = if (n <= rating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.RadioButton, onClickLabel = "$n of 5") { rating = n }
                        .semantics { contentDescription = "$n of 5 stars" }.padding(6.dp))
            }
            OutlinedTextField(notes, { notes = it.take(280) }, Modifier.widthIn(max = 520.dp).fillMaxWidth(), label = { Text("A note for next time") }, maxLines = 3)
            Row(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { photo?.let { File(kitchen.photos, it).delete() }; Log.d(TAG, "cook: ${r.id} not saved to the cookbook"); onDone() }) { Text("Not now") }
                Spacer(Modifier.weight(1f))
                ChunkyButton(onClick = {
                    kitchen.book.add(CookbookEntry(System.currentTimeMillis(), r.id, r.title, r.category, AppClock.today(), rating, notes.trim(), photo))
                    saved = true
                    Log.d(TAG, "cook: ${r.id} saved to the cookbook, $rating stars, photo ${photo ?: "none"}")
                }) { Text("Save to Cookbook") }
            }
        } else ShareStep(r, plate, onDone)
    }
}

/** After saving: the card as it will be shared, Share (the image, to the share sheet) and Done. */
@Composable
private fun ShareStep(r: Recipe, plate: androidx.compose.ui.graphics.ImageBitmap?, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    Text("In your cookbook. Share it?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    ShareCard(r, plate, AppClock.today(), Modifier.widthIn(max = 360.dp).fillMaxWidth()
        .drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) })
    Row(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = onDone) { Text("Done") }
        Spacer(Modifier.weight(1f))
        ChunkyButton(onClick = {
            scope.launch {
                val bmp = layer.toImageBitmap().asAndroidBitmap()
                val f = withContext(Dispatchers.IO) {
                    File(Share.fresh(context), "sharp-ears-${r.id}.png").also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                }
                Log.d(TAG, "cook: share card ${f.name} ${bmp.width}x${bmp.height}")
                Share.files(context, listOf(f), "Share your dinner", r.title)
            }
        }) { Text("Share") }
    }
}

private val CARD_DAY = DateTimeFormatter.ofPattern("d MMMM yyyy")

/** The shared card: the plate (or the dish's photo), its name, "Cooked with Sharp Ears" and the day, on the app's paper. */
@Composable
fun ShareCard(r: Recipe, plate: androidx.compose.ui.graphics.ImageBitmap?, day: LocalDate, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.clip(MaterialTheme.shapes.large).background(c.surfaceContainerHigh)) {
        val square = Modifier.fillMaxWidth().aspectRatio(1f)
        if (plate != null) Image(plate, contentDescription = null, contentScale = ContentScale.Crop, modifier = square) else RecipeImage(r.id, square)
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(r.title, style = MaterialTheme.typography.headlineSmall, color = c.onSurface)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_logo_mono), contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Cooked with Sharp Ears", style = MaterialTheme.typography.labelLarge, color = c.primary, modifier = Modifier.weight(1f))
                Text(day.format(CARD_DAY), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            }
        }
    }
}
