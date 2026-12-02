package com.crm.enhance_wellness.feature.staff.domain.util

import com.crm.enhance_wellness.feature.staff.domain.model.StaffSummary
import com.crm.enhance_wellness.feature.staff.domain.model.TeamSummary
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PayrollCsvTest {

    private fun summary(vararg staff: StaffSummary) = TeamSummary(0, 0, 0, 0, 0, 0, 0, 0, staff.toList())

    @Test
    fun `uses the same columns as the web export`() {
        val csv = PayrollCsv.build(
            summary(
                StaffSummary(7, "Asha", "a@x.com", days = 20, minutes = 9600, late = 2, absent = 1, leaves = 3),
                StaffSummary(9, null, null, days = 0, minutes = 0, late = 0, absent = 0, leaves = 1),
            ),
        )

        assertEquals(
            "User ID,Days,Minutes,Late,Absent,Leaves\n7,20,9600,2,1,3\n9,0,0,0,0,1",
            csv,
        )
    }

    @Test
    fun `an empty period still has the header row`() {
        assertEquals("User ID,Days,Minutes,Late,Absent,Leaves", PayrollCsv.build(summary()))
    }

    @Test
    fun `file name carries the period`() {
        assertEquals("payroll-2026-11-03-to-2026-12-02.csv", PayrollCsv.fileName("2026-11-03", "2026-12-02"))
    }
}
