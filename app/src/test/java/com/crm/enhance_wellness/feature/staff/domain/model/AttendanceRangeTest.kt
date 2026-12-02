package com.crm.enhance_wellness.feature.staff.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.LocalDate

class AttendanceRangeTest {

    private val today = LocalDate.of(2026, 12, 2)

    @Test
    fun `last 7 days includes today and the six before`() {
        assertEquals("2026-11-26" to "2026-12-02", AttendanceRange.LAST_7_DAYS.bounds(today))
    }

    @Test
    fun `last 30 days includes today and the 29 before`() {
        assertEquals("2026-11-03" to "2026-12-02", AttendanceRange.LAST_30_DAYS.bounds(today))
    }

    @Test
    fun `this month starts on the first`() {
        assertEquals("2026-12-01" to "2026-12-02", AttendanceRange.THIS_MONTH.bounds(today))
    }

    @Test
    fun `windows cross a year boundary`() {
        assertEquals("2025-12-28" to "2026-01-03", AttendanceRange.LAST_7_DAYS.bounds(LocalDate.of(2026, 1, 3)))
    }
}
