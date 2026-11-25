package com.bigpapituna.sharpears.ui.cooking

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-audit (C:\Users\roy_y\OneDrive\Desktop\Claude Code\sharp-ears-audit): the fixes whose wiring lives in a composable the JVM
 * can only read. The rules themselves are tested Android-free (CookPaceTest, CookTimersTest and the rest).
 */
class CookAuditWiringTest {
    private fun src(path: String) = File("src/main/java/com/bigpapituna/sharpears", path).readText().replace("\r\n", "\n")
    private val s = src("ui/cooking/CookSession.kt")

    /** Item 3: Back mid-cook asks first; the arrow goes the same way for a cook only; piano's arrow is as it was. */
    @Test fun backMidCookAsksFirst() {
        assertTrue("BackHandler(enabled = phase == Phase.COOK && !leaving)" in s)
        assertTrue("LaunchedEffect(leaving) { if (leaving) backs?.onBackPressed() }" in s)
        assertTrue("if (leaveAsk && phase == Phase.COOK) AlertDialog(" in s && "Text(\"Keep cooking\")" in s && "Text(\"Leave\")" in s)
        val lesson = src("ui/LessonScreen.kt")
        assertTrue("IconButton(onClick = { if (cookWide && onArrow == null && backs != null) backs.onBackPressed() else { voice.stop(); (onArrow ?: onBack)() } })" in lesson)
        // The lesson's own Back that Leave hands on to (and that the arrow reached before) is unchanged.
        assertTrue("BackHandler { voice.stop(); leave() }" in src("MainActivity.kt"))
    }
}
