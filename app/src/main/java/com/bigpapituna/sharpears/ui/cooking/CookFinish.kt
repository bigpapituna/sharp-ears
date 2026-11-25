package com.bigpapituna.sharpears.ui.cooking

import android.app.Activity
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.bigpapituna.sharpears.ui.reducedMotion
import com.bigpapituna.sharpears.ui.motion.Haptics
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bigpapituna.sharpears.R
import com.bigpapituna.sharpears.TAG
import com.bigpapituna.sharpears.data.AppClock
import com.bigpapituna.sharpears.data.KitchenStore
import com.bigpapituna.sharpears.data.Share
import com.bigpapituna.sharpears.engine.cooking.CookbookEntry
import com.bigpapituna.sharpears.engine.cooking.Cooked
import com.bigpapituna.sharpears.engine.cooking.Recipe
import com.bigpapituna.sharpears.ui.ChunkyButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
 * cook-two: [together], cooked with Cooking together on: logged and saved with the cook, so the Cookbook marks it.
 */
@Composable
fun CookFinish(r: Recipe, kitchen: KitchenStore, line: String, together: Boolean, onDone: () -> Unit, modifier: Modifier = Modifier,
               haptics: Haptics? = null) {
    val context = LocalContext.current
    val still = reducedMotion()
    val scope = rememberCoroutineScope()
    // cook-motion: each star pops as the rating reaches it, 40 ms apart (a settled spring), so a 5 reads as five, not one.
    val starPop = remember { List(5) { Animatable(1f) } }
    var photo by rememberSaveable { mutableStateOf<String?>(null) }     // the plate's file name, once taken
    var pending by rememberSaveable { mutableStateOf<String?>(null) }   // the file the camera is writing
    var rating by rememberSaveable { mutableIntStateOf(0) }
    var notes by rememberSaveable { mutableStateOf("") }
    var saved by rememberSaveable { mutableStateOf(false) }
    var noCamera by remember { mutableStateOf(false) }
    // cook-notes: the finish's own time is the cook's id, saved so a recreate is the same cook: logged once (Cookbook.cooks),
    // and the build's extra gives at most one thing for it (Extras.CookNote).
    val cookAt = rememberSaveable { System.currentTimeMillis() }
    val fresh = remember(cookAt) { kitchen.book.cooked(Cooked(cookAt, r.id, AppClock.today(), r.category, r.shelves, together = together)) }
    // cook-hello: cook_finished once, when the cook is first logged (a recreate finds it logged: no second event).
    remember(cookAt) { if (fresh) com.bigpapituna.sharpears.analytics.Events.cookFinished(r.id, r.category, r.skill, r.steps.size, together) }
    // 2.22.1 (QA K-03): the finish takes no tap for a moment, so a second tap on the last step's Finish (or Next) never opens
    // the camera or saves by itself.
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(FINISH_ARM_MS); armed = true }
    // 2.22.1 (review R-14): a plate photo left without Save or Not now (Back, the system back) is deleted, not orphaned; a
    // recreate keeps it, as the finish comes back with it (the session is saved state, R-01).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(Unit) {
        onDispose {
            val recreating = lifecycle.currentState == Lifecycle.State.DESTROYED && (context as? Activity)?.isFinishing != true
            if (!saved && !recreating) listOfNotNull(photo, pending).forEach { if (File(kitchen.photos, it).delete()) Log.d(TAG, "cook: plate photo $it left unsaved, deleted") }
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = pending?.let { File(kitchen.photos, it) }
        if (ok && f != null && f.length() > 0) { photo?.let { File(kitchen.photos, it).delete() }; photo = f.name; Log.d(TAG, "cook: plate photo ${f.name}, ${f.length() / 1024} KB") }
        else { f?.delete(); Log.d(TAG, "cook: plate photo not taken") }
        pending = null
    }
    fun snap() {
        if (!armed) return
        val f = kitchen.newPhoto()
        pending = f.name
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
        try { camera.launch(uri) } catch (e: ActivityNotFoundException) { noCamera = true; pending = null; Log.d(TAG, "cook: no camera app ($e)") }
    }
    val plate = rememberPhoto(photo?.let { File(kitchen.photos, it) }, 1280)

    // 2.22.1 (QA K-03): the photo is at most about a third of the height, so on the unfolded Fold the stars, the note and Save
    // are on screen without a scroll (the 4:3 photo at 520 dp wide took the whole of it).
    BoxWithConstraints(modifier.fillMaxSize()) {
    val photoMax = (maxHeight * 0.36f).coerceAtLeast(160.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        com.bigpapituna.sharpears.extras.Extras.CookNote(kitchen, cookAt, Modifier.widthIn(max = 520.dp).fillMaxWidth())
        if (!saved) {
            CoachLine(line, Modifier.fillMaxWidth())
            Box(Modifier.widthIn(max = 520.dp).heightIn(max = photoMax).aspectRatio(4f / 3f).clip(MaterialTheme.shapes.large)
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
                    // 2.22.1 (QA K-11): an unpicked star in outline, not outlineVariant (faint beige on cream, grey on black).
                    tint = if (n <= rating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(48.dp).graphicsLayer { scaleX = starPop[n - 1].value; scaleY = starPop[n - 1].value }.clip(CircleShape)
                        .clickable(role = Role.RadioButton, onClickLabel = "$n of 5") {
                            rating = n
                            if (!still) for (k in 0 until n) scope.launch {
                                delay(k * 40L)
                                starPop[k].animateTo(1.25f, tween(90, easing = FastOutSlowInEasing))
                                starPop[k].animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 600f))
                            }
                        }
                        .semantics { contentDescription = "$n of 5 stars" }.padding(8.dp))
            }
            OutlinedTextField(notes, { notes = it.take(280) }, Modifier.widthIn(max = 520.dp).fillMaxWidth(), label = { Text("A note for next time") }, maxLines = 3)
            Row(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (armed) { photo?.let { File(kitchen.photos, it).delete() }; Log.d(TAG, "cook: ${r.id} not saved to the cookbook"); onDone() } }) { Text("Not now") }
                Spacer(Modifier.weight(1f))
                ChunkyButton(onClick = {
                    if (!armed) return@ChunkyButton
                    kitchen.book.add(CookbookEntry(System.currentTimeMillis(), r.id, r.title, r.category, AppClock.today(), rating, notes.trim(), photo, together))
                    kitchen.book.rate(cookAt, rating)
                    saved = true
                    haptics?.success()       // cook-motion: the plate goes into the book: the finish's peak
                    Log.d(TAG, "cook: ${r.id} saved to the cookbook, $rating stars, photo ${photo ?: "none"}")
                }) { Text("Save to Cookbook") }
            }
        } else ShareStep(r, plate, onDone)
    }
    // cook-motion: confetti once, as the plate is saved (none in the Plain look, Candlelight or with reduced motion).
    if (saved) com.bigpapituna.sharpears.ui.Confetti("plate-$cookAt", Modifier.matchParentSize())
    }
}

/**
 * cook-motion: the lesson's own finish after a dish says what was made, not "Lesson complete!": a dinner's "Dinner's ready", a
 * breakfast's, a lunch's (cook-lunch), a dessert's, a drink's "Drinks are up", a side's or a snack's "Ready to eat", a skill's
 * "Skill learned".
 */
fun dishFinishTitle(r: Recipe): String = when {
    r.skill -> "Skill learned"
    r.category == "dinner" -> "Dinner's ready"
    r.category == "breakfast" -> "Breakfast's ready"
    r.category == "lunch" -> "Lunch's ready"
    r.category == "dessert" -> "Dessert's ready"
    r.category == "drink" -> "Drinks are up"
    else -> "Ready to eat"
}

/** How long ago a plate may have been saved and still be this cook's (the lesson's finish follows its own within minutes). */
private const val PLATE_FRESH_MS = 3 * 60 * 60 * 1000L

/**
 * cook-motion: the lesson finish's picture for a dish, in the pup's place: the plate just saved (its photo), else the dish's own
 * picture, as a rounded square [size] wide.
 */
@Composable
fun DishHero(r: Recipe, kitchen: KitchenStore, size: androidx.compose.ui.unit.Dp) {
    val entry = remember(r.id) { kitchen.book.entries().firstOrNull { it.recipeId == r.id && System.currentTimeMillis() - it.at < PLATE_FRESH_MS } }
    val plate = rememberPhoto(entry?.photo?.let { File(kitchen.photos, it) }, 900)
    val m = Modifier.size(size).clip(MaterialTheme.shapes.extraLarge)
    if (plate != null) Image(plate, contentDescription = "Your plate of ${r.title}", contentScale = ContentScale.Crop, modifier = m)
    else RecipeImage(r.id, m, maxPx = 900)
}

/** How long the finish waits before it takes a tap (QA K-03). */
internal const val FINISH_ARM_MS = 700L

/** After saving: the card as it will be shared, Share (the image, to the share sheet) and Done. */
@Composable
private fun ShareStep(r: Recipe, plate: androidx.compose.ui.graphics.ImageBitmap?, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layer = rememberGraphicsLayer()
    // cook-motion: the plate settles into its card (a spring from 0.9, dampingRatio 0.7); the image shared is drawn unscaled.
    val still = reducedMotion()
    val grow = remember { Animatable(if (still) 1f else 0.9f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 300f)) }
    Text("In your cookbook. Share it?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    ShareCard(r, plate, AppClock.today(), Modifier.widthIn(max = 360.dp).fillMaxWidth()
        .graphicsLayer { scaleX = grow.value; scaleY = grow.value; alpha = ((grow.value - 0.9f) * 20f).coerceIn(0f, 1f) }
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
