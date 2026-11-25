package com.bigpapituna.sharpears.engine.cooking

import org.junit.Assert.assertEquals
import org.junit.Test

/** cook-find: downloads on mobile data ask once, keep the answer, and wait for Wi-Fi by default (DataPolicy, DataUse). */
class DataUseTest {
    @Test fun wifiAlwaysGoesAndOfflineAlwaysWaits() {
        for (use in DataUse.entries) {
            assertEquals(use.name, DataGo.NOW, DataPolicy.go(use, online = true, unmetered = true))
            assertEquals(use.name, DataGo.WAIT, DataPolicy.go(use, online = false, unmetered = false))
        }
    }

    @Test fun mobileDataAsksOnceThenFollowsTheAnswer() {
        assertEquals(DataGo.ASK, DataPolicy.go(DataUse.UNASKED, online = true, unmetered = false))
        assertEquals(DataGo.WAIT, DataPolicy.go(DataUse.WIFI_ONLY, online = true, unmetered = false))
        assertEquals(DataGo.NOW, DataPolicy.go(DataUse.MOBILE_OK, online = true, unmetered = false))
    }

    @Test fun noAnswerIsWifiOnlyAndTheAnswerIsKept() {
        assertEquals(DataUse.WIFI_ONLY, DataUse.answered(null))
        assertEquals(DataUse.WIFI_ONLY, DataUse.answered(false))
        assertEquals(DataUse.MOBILE_OK, DataUse.answered(true))
        for (u in DataUse.entries) assertEquals(u, DataUse.of(u.name))
        assertEquals(DataUse.UNASKED, DataUse.of(null))
        assertEquals(DataUse.UNASKED, DataUse.of("sometimes"))
    }

    @Test fun aWaitingDownloadSaysSo() {
        val s = OfflineSet("x", listOf("a.webp"), voice = false)
        assertEquals(OfflineState.WAITING, Offline.state(s, { false }, voiceMissing = false, running = false, failed = false, waiting = true))
        assertEquals(OfflineState.NONE, Offline.state(s, { false }, voiceMissing = false, running = false, failed = false, waiting = false))
    }
}
