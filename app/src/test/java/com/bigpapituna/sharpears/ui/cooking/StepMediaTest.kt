package com.bigpapituna.sharpears.ui.cooking

import com.bigpapituna.sharpears.engine.cooking.ClipManifest
import com.bigpapituna.sharpears.engine.cooking.Recipes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** 2.20.2: every recipe step has its photo; no media host, no stream. cook-hosted: the built-in clips are the host's. */
class StepMediaTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    @Test fun everyStepHasAPhoto() {
        assertEquals(Recipes.BUNDLED.toSet(), STEP_PHOTOS.keys)
        for (r in Recipes.all) assertEquals("${r.id}: one photo per step", r.steps.size, STEP_PHOTOS.getValue(r.id).size)
    }

    /** 2.21: the step photos are on the media host, not in the APK; each is a plain path under cooking/steps/. */
    @Test fun theStepPhotosAreOnTheHost() {
        val hosted = STEP_PHOTOS.values.flatten().mapNotNull { it.path }.toSet()
        assertEquals(855, hosted.size)  // 2.23: 25 more for the four light dinners; 2.35.0: 93 lessons' own; 2.36.0: every own photo in art/steps (652 with the last six sauces and stocks); 2.36.1: 855, all 277 of basics3's
        // 2.36.0: a photo redone after its name went up is hosted under a hashed name (scripts/step_photos.py), so phones fetch it.
        for (p in hosted) assertTrue(p, Recipes.safePath(p) && Regex("""cooking/steps/step-[a-z0-9-]+(\.[0-9a-f]{8})?\.webp""").matches(p))
        assertTrue("every step is a drawable or a hosted file", STEP_PHOTOS.values.flatten().all { (it.res != 0) != (it.path != null) })
        assertEquals("no step photo left in the APK", 0, File("src/main/res/drawable-nodpi").list()!!.count { it.startsWith("step_") })
    }

    /** 2.36.1: each of cook-basics3's 30 lessons shows its own photo on every step and sits on its own cover. */
    @Test fun theBasics3LessonsHaveTheirOwnPhotosAndCovers() {
        for (id in com.bigpapituna.sharpears.engine.cooking.BasicsTest.IDS3) {
            STEP_PHOTOS.getValue(id).forEachIndexed { i, p ->
                assertTrue("$id $i: ${p.path}", p.path != null && Regex("""cooking/steps/step-$id-$i(\.[0-9a-f]{8})?\.webp""").matches(p.path))
            }
            assertTrue("$id: res/drawable-nodpi/skill_${id.replace('-', '_')}.webp", File("src/main/res/drawable-nodpi/skill_${id.replace('-', '_')}.webp").isFile)
        }
        val own = com.bigpapituna.sharpears.engine.cooking.BasicsTest.IDS3.map { recipeArt(it) }
        assertEquals("no basics3 cover borrowed or shared", 30, own.toSet().size)
    }

    /** cook-hosted: no clip and no clip map ship in the APK; the built-in recipes' clips come from the host's cooking/clips.json. */
    @Test fun noClipShipsInTheApk() {
        assertTrue("no clips.json in assets/cooking", !File("src/main/assets/cooking/clips.json").exists())
        val mp4 = File("src").walkTopDown().filter { it.isFile && it.extension.equals("mp4", true) }.toList()
        assertEquals("no mp4 under src", emptyList<File>(), mp4)
    }

    /** A built-in step with a clip in the host's map streams it from the host; one without keeps its photo (no url, 4:3). */
    @Test fun aBuiltInStepWithAndWithoutAClip() {
        val r = Recipes.of("shakshuka")
        val before = Recipes.clips
        try {
            Recipes.clips = ClipManifest.parse("""{"version":"v1","clips":{"shakshuka":{"0":"cooking/clips/shakshuka/clip-0-0a1b2c3d.mp4"}}}""")!!.clips
            assertEquals("http://h/cooking/clips/shakshuka/clip-0-0a1b2c3d.mp4", Recipes.clipUrl("http://h/", r.id, 0))
            assertNull("no media host, no stream", Recipes.clipUrl("", r.id, 0))
            assertNull("a step with no clip shows its photo", Recipes.clipUrl("http://h/", r.id, 1))
            assertNotNull("and that photo is there", STEP_PHOTOS.getValue(r.id)[1])
            assertNull("a step it does not have", Recipes.clipUrl("http://h/", r.id, 999))
            assertNull("another built-in recipe has none", Recipes.clipUrl("http://h/", "rice", 0))
            Recipes.clips = emptyMap()
            assertNull("before the map is read (or offline with none kept): the photo", Recipes.clipUrl("http://h/", r.id, 0))
        } finally { Recipes.clips = before }
    }
}
