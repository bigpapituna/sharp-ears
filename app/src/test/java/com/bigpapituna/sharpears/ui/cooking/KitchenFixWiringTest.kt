package com.bigpapituna.sharpears.ui.cooking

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
        for (v in listOf("ticked", "doneLine", "paces")) assertTrue("$v is saved", Regex("""val $v = rememberSaveable[ ({]""").containsMatchIn(s))
        assertTrue("only the clock and the talk setting are plain", Regex("""by remember \{""").findAll(s).count() == 1 && "var now by remember {" in s)
        // A step opened before the recreate is not opened again (said, its clock reset, its check-in rearmed).
        assertTrue("if (opened == at) return@LaunchedEffect" in s)
    }

    @Test fun aTrendingPictureStartsTheFeed() {
        // K-01: the Cookbook, "Cook again" and a session drew a Trending dish as the cooking tile until Tonight had opened.
        val clip = src("ui/cooking/StepClip.kt")
        assertTrue("@Composable\ninternal fun trendingPhoto(recipeId: String): String? {\n    LaunchedEffect(Unit) { TrendingFeed.start() }" in clip)
        assertTrue("rememberMedia(trendingPhoto(recipeId), 900)" in src("ui/cooking/Tonight.kt"))
    }

    @Test fun aNewPathShowsItsOwnPicture() {
        // R-05: produceState kept the first plate's bitmap when the path changed ("Take it again" showed and shared it).
        val media = src("ui/cooking/Media.kt")
        assertTrue("value = path?.let { decoded.get(it) }\n        if (path == null || value != null) return@produceState" in media)
        assertTrue("value = file?.let { decoded.get(it.path) }" in media)
        // R-04: the feed's IO errors are logged, not thrown out of its scope; R-12: a fetch has a size cap.
        assertTrue("CoroutineExceptionHandler { _, e -> Log.d(TAG, \"trending: failed (\$e)\") }" in media)
        assertTrue("c.inputStream.use { capped(it) }" in media && "override fun sizeOf(key: String, value: ImageBitmap)" in media)
    }
}
