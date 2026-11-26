package com.bigpapituna.sharpears.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {
    private fun json(tag: String, url: String = "https://github.com/bigpapituna/sharp-ears/releases/download/$tag/sharp-ears.apk", draft: Boolean = false) =
        """{"tag_name":"$tag","draft":$draft,"prerelease":false,"body":"# Sharp Ears\n\n- **Search** on Tonight\n- Filters","assets":[{"name":"sharp-ears.apk","size":99975374,"browser_download_url":"$url"}]}"""

    @Test fun readsTheLatestRelease() {
        val r = AppUpdate.parse(json("v2.39.0"))!!
        assertEquals("2.39.0", r.version)
        assertEquals(99975374L, r.bytes)
        assertEquals("Search on Tonight\nFilters", r.notes)
        assertNull(AppUpdate.parse(json("v2.39.0", draft = true)))
        assertNull(AppUpdate.parse(json("nightly")))
        assertNull(AppUpdate.parse(json("v2.39.0", url = "https://evil.example/sharp-ears.apk")))   // only GitHub's hosts
        assertNull(AppUpdate.parse("not json"))
    }

    @Test fun comparesVersionsByNumber() {
        assertTrue(AppUpdate.newer("2.39.0", "2.38.2"))
        assertTrue(AppUpdate.newer("2.38.10", "2.38.9"))
        assertTrue(AppUpdate.newer("3.0", "2.99.99"))
        assertFalse(AppUpdate.newer("2.38.2", "2.38.2"))
        assertFalse(AppUpdate.newer("2.38.1", "2.38.2"))
        assertFalse(AppUpdate.newer("junk", "2.38.2"))
        assertTrue(AppUpdate.newer("2.38.3", "2.38.2-afterdark"))
    }

    @Test fun laterHoldsAVersionOffForThreeDays() {
        val r = AppUpdate.parse(json("v2.39.0"))
        assertTrue(AppUpdate.ask(r, "2.38.2", null, 0, 100))
        assertFalse(AppUpdate.ask(r, "2.38.2", "2.39.0", 100, 102))
        assertTrue(AppUpdate.ask(r, "2.38.2", "2.39.0", 100, 103))
        assertTrue(AppUpdate.ask(r, "2.38.2", "2.38.9", 100, 101))    // Later on an older one does not hold a newer one
        assertFalse(AppUpdate.ask(r, "2.39.0", null, 0, 100))
        assertFalse(AppUpdate.ask(null, "2.38.2", null, 0, 100))
    }
}
