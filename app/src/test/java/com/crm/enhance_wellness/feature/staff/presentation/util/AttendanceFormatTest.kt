package com.crm.enhance_wellness.feature.staff.presentation.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class AttendanceFormatTest {

    @Test
    fun `duration formats minutes and hours`() {
        assertEquals("—", AttendanceFormat.duration(null))
        assertEquals("45m", AttendanceFormat.duration(45))
        assertEquals("1h 0m", AttendanceFormat.duration(60))
        assertEquals("8h 30m", AttendanceFormat.duration(510))
    }

    @Test
    fun `missing time is a dash`() {
        assertEquals("—", AttendanceFormat.time(null, "Asia/Kolkata"))
    }

    @Test
    fun `time is shown in the clinic timezone not the phone's`() {
        val tenAmUtc = Instant.parse("2026-12-02T10:00:00Z").toEpochMilli()

        // 10:00 UTC is 15:30 in Kolkata and 05:00 in New York.
        assertTrue(AttendanceFormat.time(tenAmUtc, "Asia/Kolkata").startsWith("3:30"))
        assertTrue(AttendanceFormat.time(tenAmUtc, "America/New_York").startsWith("5:00"))
    }

    @Test
    fun `an unknown timezone falls back instead of crashing`() {
        assertEquals(ZoneId.systemDefault(), AttendanceFormat.zoneOf("Not/AZone"))
    }

    @Test
    fun `a bad date is shown as typed`() {
        assertEquals("not-a-date", AttendanceFormat.day("not-a-date"))
    }
}
