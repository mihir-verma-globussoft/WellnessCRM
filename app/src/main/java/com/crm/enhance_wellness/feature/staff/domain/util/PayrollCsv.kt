package com.crm.enhance_wellness.feature.staff.domain.util

import com.crm.enhance_wellness.feature.staff.domain.model.TeamSummary

/** The payroll export, with the same columns as the web page's "Export Payroll CSV". */
object PayrollCsv {
    private const val HEADER = "User ID,Days,Minutes,Late,Absent,Leaves"

    fun fileName(from: String, to: String) = "payroll-$from-to-$to.csv"

    fun build(summary: TeamSummary): String =
        (listOf(HEADER) + summary.staff.map { "${it.userId},${it.days},${it.minutes},${it.late},${it.absent},${it.leaves}" })
            .joinToString("\n")
}
