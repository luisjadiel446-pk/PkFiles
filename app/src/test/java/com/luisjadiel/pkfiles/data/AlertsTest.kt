package com.luisjadiel.pkfiles.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertsTest {
    @Test fun lowSpaceWarnsOnceUntilItRecovers() {
        val first = Alerts.lowSpace(free = 5, total = 100, alreadyWarned = false)
        assertTrue(first.notify); assertTrue(first.warned)
        assertFalse(Alerts.lowSpace(5, 100, true).notify)
        assertTrue(Alerts.lowSpace(11, 100, true).warned)
        assertFalse(Alerts.lowSpace(20, 100, true).warned)
        assertFalse(Alerts.lowSpace(0, 0, false).notify)
    }

    @Test fun newDownloadsIgnoresSeenHiddenAndPartial() {
        val now = setOf("a.pdf", "b.zip", ".oculto", "c.crdownload", "d.part", ".pending-1-e.jpg")
        assertEquals(listOf("b.zip"), Alerts.newDownloads(now, seen = setOf("a.pdf")))
    }
}
