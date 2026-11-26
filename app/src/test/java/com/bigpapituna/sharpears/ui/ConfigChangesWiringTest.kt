package com.bigpapituna.sharpears.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * walk-238: changing the phone's font size in the middle of a cook brought the session back at its first step: fontScale was
 * not in MainActivity's configChanges, so the activity was recreated. Font size and bold text are now handled in place, as
 * display size (density) and a fold already were; Compose re-reads them itself (AndroidComposeView.onConfigurationChanged gives
 * LocalDensity the new font scale and the font resolver the new weight), so the app's own reads must go through LocalDensity or
 * a DrawScope, never a Configuration kept from before.
 */
class ConfigChangesWiringTest {
    private val manifest = File("src/main/AndroidManifest.xml").readText().replace("\r\n", "\n")

    private fun configChanges(): Set<String> {
        val activity = Regex("<activity\\s+android:name=\"\\.MainActivity\"[^>]*>").find(manifest)?.value
            ?: error("no MainActivity in the manifest")
        val value = Regex("android:configChanges=\"([^\"]*)\"").find(activity)?.groupValues?.get(1)
            ?: error("MainActivity has no configChanges")
        return value.split('|').map { it.trim() }.toSet()
    }

    @Test fun fontSizeBoldTextAndDisplaySizeDoNotRecreateTheActivity() {
        val handled = configChanges()
        for (c in listOf("fontScale", "fontWeightAdjustment", "density", "orientation", "screenSize", "smallestScreenSize", "screenLayout"))
            assertTrue("$c in MainActivity's configChanges", c in handled)
        // Dark mode and a locale still recreate (resources and strings are chosen again); the cook's saved state covers those.
        assertFalse("uiMode" in handled)
        assertFalse("locale" in handled)
    }

    @Test fun theActivityLetsComposeSeeTheChange() {
        val main = File("src/main/java/com/bigpapituna/sharpears/MainActivity.kt").readText().replace("\r\n", "\n")
        assertEquals(1, Regex("override fun onConfigurationChanged\\(").findAll(main).count())
        assertTrue("override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {\n        super.onConfigurationChanged(newConfig)" in main)
    }

    @Test fun fontScaleIsReadWhereItRecomposes() {
        // A Configuration's fontScale read once (in a remember, a field) would keep the old size after an in-place change.
        val src = File("src/main/java")
        val stale = src.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .filter { f -> Regex("[cC]onfiguration(\\.current)?\\.fontScale").containsMatchIn(f.readText()) }
            .map { it.relativeTo(src).path }.toList()
        assertEquals(emptyList<String>(), stale)
    }

    @Test fun theCookSessionStillKeepsItsPlaceAcrossARecreate() {
        // Dark mode, a locale change and a process death still recreate: the session's step stays saved state (2.22.1).
        val cook = File("src/main/java/com/bigpapituna/sharpears/ui/cooking/CookSession.kt").readText()
        assertTrue("var at by rememberSaveable { mutableIntStateOf(0) }" in cook)
    }
}
