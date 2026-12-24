package com.luisjadiel.pkfiles.data

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun sizeUsesSpanishDecimalCommaAndUnits() {
        assertEquals("0 B", Format.size(0)); assertEquals("512 B", Format.size(512))
        assertEquals("1,0 KB", Format.size(1024)); assertEquals("1,5 MB", Format.size(1_572_864))
        assertEquals("2,0 GB", Format.size(2L * 1024 * 1024 * 1024)); assertEquals("0 B", Format.size(-5))
    }

    @Test fun dateSaysTodayAndYesterday() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 20, 15, 0, 0) }.timeInMillis
        val today = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 20, 8, 0, 0) }.timeInMillis
        val yesterday = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 19, 22, 0, 0) }.timeInMillis
        val older = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 10, 9, 0, 0) }.timeInMillis
        assertEquals("Hoy", Format.date(today, now)); assertEquals("Ayer", Format.date(yesterday, now))
        assertEquals("10 nov 2026", Format.date(older, now))
    }
}
