package com.bigpapituna.sharpears.extras

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * cook-hello (sharp-ears-audit/build.md S3): Liam's full cooking script, coach_cooking.json (about 3.7 MB of {key, orig, coach}
 * rows), is the recording scripts' input and the tests', never read by the app. It lives in src/afterdark/coach beside
 * coach_play.json and coach_pace.json, a folder no source set packages, so no APK carries it, the build without the coach least
 * of all. Runs in both builds (src/afterdark is on every checkout).
 */
class CoachScriptOutOfApkTest {
    private val script = File("src/afterdark/coach/coach_cooking.json")

    @Test fun itIsOutOfEveryAssetsFolder() {
        assertTrue(script.isFile && script.length() > 1_000_000)
        val assets = File("src").listFiles()!!.map { File(it, "assets") }.filter { it.isDirectory }
        assertTrue(assets.any { it.path.replace('\\', '/').endsWith("main/assets") })
        for (a in assets) assertTrue("$a holds it", a.walkTopDown().none { it.name == "coach_cooking.json" })
        // The build packages main's assets, and src/afterdark/assets with the extra; never src/afterdark/coach.
        val gradle = File("build.gradle.kts").readText()
        assertFalse("afterdark/coach\"" in gradle)
        assertEquals(1, Regex("""assets\.srcDir\(""").findAll(gradle).count())
        assertTrue("""if (afterdark) sourceSets.getByName("main").assets.srcDir("src/afterdark/assets")""" in gradle)
    }

    /** Nothing in the app reads it: no source names it (Recipes.read opens "<id>.json", the talk files, openers and play). */
    @Test fun noAppCodeReadsIt() {
        val code = listOf("src/main/java", "src/afterdark/java", "src/noafterdark/java").map(::File)
            .flatMap { d -> d.walkTopDown().filter { it.extension == "kt" || it.extension == "java" }.toList() }
        assertTrue(code.size > 100)
        for (f in code) assertFalse("${f.path} names it", "coach_cooking" in f.readText())
        // The scripts that append to it write it in its new place.
        for (s in listOf("../scripts/cooking_gap.py", "../scripts/stage_library.py")) {
            val t = File(s).readText()
            assertTrue(s, "COACH = APP / \"afterdark\" / \"coach\" / \"coach_cooking.json\"" in t)
            assertFalse(s, "\"main\" / \"assets\" / \"cooking\" / \"coach_cooking.json\"" in t)
        }
    }
}
