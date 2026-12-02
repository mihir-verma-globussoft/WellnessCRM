package com.crm.enhance_wellness.feature.staff.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WorkingSummaryTest {

    private fun row(id: Int, date: String, minutes: Int?, status: String = "PRESENT") =
        AttendanceRecord(id, date, null, null, minutes, status, "MANUAL")

    @Test
    fun `sums this month and the last 30 days separately`() {
        val rows = listOf(
            row(1, "2026-12-02", 480),
            row(2, "2026-12-01", 420),
            row(3, "2026-11-20", 300), // last 30 days, but last month
        )

        val summary = WorkingSummary.from(rows, today = "2026-12-02")

        assertEquals(900, summary.monthMinutes)
        assertEquals(1200, summary.last30DaysMinutes)
    }

    @Test
    fun `average is per day with an attendance row`() {
        val rows = listOf(row(1, "2026-12-02", 400), row(2, "2026-12-01", 500))

        assertEquals(450, WorkingSummary.from(rows, "2026-12-02").averageMinutesPerDay)
    }

    @Test
    fun `rows outside the 30 day window and future rows are ignored`() {
        val rows = listOf(
            row(1, "2026-11-02", 999), // 30 days back is 2026-11-03
            row(2, "2026-12-03", 999), // after today
            row(3, "2026-11-03", 60),  // first day inside the window
        )

        val summary = WorkingSummary.from(rows, "2026-12-02")

        assertEquals(60, summary.last30DaysMinutes)
        assertEquals(0, summary.monthMinutes)
    }

    @Test
    fun `missing minutes count as zero and an empty list is all zeros`() {
        assertEquals(0, WorkingSummary.from(listOf(row(1, "2026-12-02", null)), "2026-12-02").last30DaysMinutes)
        assertEquals(WorkingSummary.EMPTY, WorkingSummary.from(emptyList(), "2026-12-02"))
    }

    @Test
    fun `an unparseable today gives an empty summary instead of crashing`() {
        assertEquals(WorkingSummary.EMPTY, WorkingSummary.from(listOf(row(1, "2026-12-02", 60)), ""))
    }

    @Test
    fun `stats count statuses case-insensitively and total the minutes`() {
        val stats = AttendanceStats.from(
            listOf(
                row(1, "2026-12-01", 480, "PRESENT"),
                row(2, "2026-12-02", 100, "present"),
                row(3, "2026-12-03", null, "ABSENT"),
                row(4, "2026-12-04", 200, "HALF_DAY"),
                row(5, "2026-12-05", 300, "LATE"),
                row(6, "2026-12-06", 50, "EARLY"),
            ),
        )

        assertEquals(AttendanceStats(present = 2, absent = 1, late = 1, halfDay = 1, early = 1, totalMinutes = 1130), stats)
    }
}
