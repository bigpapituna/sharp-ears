package com.bigpapituna.sharpears.ui.cooking

import com.bigpapituna.sharpears.engine.cooking.CookStep
import com.bigpapituna.sharpears.engine.cooking.Recipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.22.1: the kitchen's QA fix round (C:\dev\piano-qa REVIEW-2.21-code.md R-xx, QA-2.21-kitchen.md K-xx), where the fix is in a
 * composable and the JVM can only read it.
 */
class KitchenFixWiringTest {
    private fun src(path: String) = File("src/main/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")

    @Test fun theCookSessionIsSavedState() {
        // R-01: a dark-mode flip, the camera trip or a process death rebuilt the session from scratch: PREP, step 1, no timers.
        val s = src("ui/cooking/CookSession.kt")
        for (v in listOf("phase", "at", "view", "opened", "stepAt", "quietFrom", "checkedIn", "timers", "stars", "asking", "asks"))
            assertTrue("$v is saved", Regex("""var $v by rememberSaveable[ ({]""").containsMatchIn(s))
        for (v in listOf("ticked", "doneLine", "paces", "heard")) assertTrue("$v is saved", Regex("""val $v = rememberSaveable[ ({]""").containsMatchIn(s))
        assertTrue("only the clock and the talk setting are plain", Regex("""by remember \{""").findAll(s).count() == 1 && "var now by remember {" in s)
        // A step opened before the recreate is not opened again (said, its clock reset, its check-in rearmed).
        assertTrue("if (opened == at) return@LaunchedEffect" in s)
    }

    @Test fun aTrendingPictureStartsTheFeed() {
        // K-01: the Cookbook, "Cook again" and a session drew a Trending dish as the cooking tile until Tonight had opened.
        val clip = src("ui/cooking/StepClip.kt")
        assertTrue("@Composable\ninternal fun trendingPhoto(recipeId: String): String? {\n    LaunchedEffect(Unit) { TrendingFeed.start() }" in clip)
        // cook-motion: the art decodes off the main thread (rememberArt); a Trending photo still starts the feed.
        val tonight = src("ui/cooking/Tonight.kt")
        assertTrue("val trending = if (art == null) trendingPhoto(recipeId) else null" in tonight && "rememberMedia(trending, maxOf(maxPx, 900), missed)" in tonight)
    }

    @Test fun aNewPathShowsItsOwnPicture() {
        // R-05: produceState kept the first plate's bitmap when the path changed ("Take it again" showed and shared it).
        val media = src("ui/cooking/Media.kt")
        assertTrue("value = path?.let { decoded.get(it) }\n        if (path == null || value != null) return@produceState" in media)
        assertTrue("value = file?.let { decoded.get(it.path) }" in media)
        // R-04: the feed's IO errors are logged, not thrown out of its scope; R-12: a fetch has a size cap.
        assertTrue("CoroutineExceptionHandler { _, e -> Log.d(TAG, \"\$name: failed (\$e)\") }" in media)
        assertTrue("c.inputStream.use { capped(it) }" in media && "override fun sizeOf(key: String, value: ImageBitmap)" in media)
    }

    @Test fun theFinishFitsTakesNoStrayTapAndLeavesNoPhoto() {
        val finish = src("ui/cooking/CookFinish.kt")
        // K-03: the photo is a third of the height at most, and nothing on the finish takes a tap in its first moment (the
        // last step's Finish sat where "Snap your plate" opens, and a second tap opened the camera by itself).
        assertTrue("Box(Modifier.widthIn(max = 520.dp).heightIn(max = photoMax).aspectRatio(4f / 3f)" in finish)
        assertTrue("LaunchedEffect(Unit) { delay(FINISH_ARM_MS); armed = true }" in finish)
        assertTrue("fun snap() {\n        if (!armed) return" in finish && "if (!armed) return@ChunkyButton" in finish && "TextButton(onClick = { if (armed) {" in finish)
        // R-14: a photo left without Save or Not now is deleted, except across a recreate (the finish comes back with it).
        assertTrue("if (!saved && !recreating) listOfNotNull(photo, pending)" in finish)
        // K-11: the unpicked stars are visible.
        assertTrue("MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline," in finish)
    }

    @Test fun aDishSpeaksCookingNotPiano() {
        val lesson = src("ui/LessonScreen.kt")
        // K-07: a long title ends in an ellipsis; K-10: a dish's card counts its recipe's steps, no Retries.
        assertTrue("maxLines = if (cookWide && !cookShort) 2 else 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis" in lesson)
        assertTrue("if (cooked != null) emptyList() else listOf(Stat(\"\$retries\"" in lesson)
        // K-09: the dinner line and Plan my week are for dinners only.
        // cook-variety: still a dinner's only, the opener drawn in DINNER_START's place.
        assertTrue("if (r.category != \"dinner\") null else Heated.opener(r, PaceBag.DINNER_START, kitchen.book.cooks(), page = true)" in src("ui/cooking/RecipePage.kt"))
        // cook-variety: the first step's opener in CHAT_START's place, Chatty only, not the page's kind again.
        assertTrue("if (talk == CookTalk.CHATTY && at == 0) say(Heated.opener(recipe, PaceBag.CHAT_START, kitchen.book.cooks(), page = false))" in src("ui/cooking/CookSession.kt"))
        assertTrue("PlanSheet(Kitchen.plannable(dinners), kitchen, week" in src("ui/cooking/Tonight.kt"))
        // cook-two: a dinner cooked together has the pair's finish line in its place (CookTwoWiringTest); still a dinner's only.
        val session = src("ui/cooking/CookSession.kt")
        assertTrue("doneLine.value = if (!dinner) finish else if (together && play.two.finish.isNotEmpty())" in session)
        assertTrue("                else Heated.next(PaceBag.DINNER_DONE)" in session)
    }

    /** cook-motion + cook-lunch: the finish says what was made; a lunch's "Lunch's ready", as a breakfast's and a dinner's. */
    @Test fun theFinishSaysWhatWasMade() {
        fun dish(category: String) = Recipe("x", "X", 1, 5, listOf("1 egg"), listOf(CookStep("Eat it.", 30)), category = category)
        assertEquals(listOf("Breakfast's ready", "Lunch's ready", "Dinner's ready", "Ready to eat", "Ready to eat", "Dessert's ready", "Drinks are up"),
            com.bigpapituna.sharpears.engine.cooking.Recipes.CATEGORIES.map { dishFinishTitle(dish(it)) })
        // A lunch's page has no DINNER_START opener and shows its kind; its finish says the stars line, not DINNER_DONE (K-09).
        assertTrue("if (r.category != \"dinner\") Text(Kitchen.categoryLabel(r.category)" in src("ui/cooking/RecipePage.kt"))
        assertTrue("val dinner = recipe.category == \"dinner\"" in src("ui/cooking/CookSession.kt"))
    }
}
