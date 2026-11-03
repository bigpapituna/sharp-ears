package com.bigpapituna.sharpears.ui.cooking

import com.bigpapituna.sharpears.engine.cooking.Recipes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** 2.20.2: every recipe step has its photo; every clip names a real step; no media host, no stream. */
class StepMediaTest {
    companion object {
        @BeforeClass @JvmStatic fun bind() { Recipes.read = { File("src/main/assets/cooking", it).readText() } }
    }

    @Test fun everyStepHasAPhoto() {
        assertEquals(Recipes.BUNDLED.toSet(), STEP_PHOTOS.keys)
        for (r in Recipes.all) assertEquals("${r.id}: one photo per step", r.steps.size, STEP_PHOTOS.getValue(r.id).size)
    }

    @Test fun everyClipIsOnARealStep() {
        assertTrue(Recipes.clips.isNotEmpty())
        for ((id, steps) in Recipes.clips) for ((i, file) in steps) {
            assertTrue("$id step $i", i in Recipes.of(id).steps.indices)
            assertTrue("$id step $i: $file", file.endsWith(".mp4") && '/' !in file)
        }
    }

    @Test fun clipUrlNeedsAHost() {
        val (id, steps) = Recipes.clips.entries.first()
        val (i, file) = steps.entries.first()
        assertEquals("http://h/cooking/$file", Recipes.clipUrl("http://h/", id, i))
        assertNull(Recipes.clipUrl("", id, i))
        assertNull(Recipes.clipUrl("http://h/", id, 999))
    }
}
