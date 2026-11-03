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
}
