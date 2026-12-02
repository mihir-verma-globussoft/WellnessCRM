package com.crm.enhance_wellness.feature.staff.domain.model

import java.time.LocalDate
import java.time.format.DateTimeParseException

/** The "Working Summary" card: hours this month, over the last 30 days, and per day. */
data class WorkingSummary(
    val monthMinutes: Int,
    val last30DaysMinutes: Int,
    val averageMinutesPerDay: Int,
) {
    companion object {
        val EMPTY = WorkingSummary(0, 0, 0)

        /**
         * @param records attendance rows, any order; only the last 30 days up to [today] count
         * for the 30-day figures. [today] is the clinic-local date, `yyyy-MM-dd`.
         */
        fun from(records: List<AttendanceRecord>, today: String): WorkingSummary {
            val end = parse(today) ?: return EMPTY
            val start = end.minusDays(29)
            val window = records.filter { row -> parse(row.date)?.let { !it.isBefore(start) && !it.isAfter(end) } == true }
            val monthPrefix = today.take(7)
            val month = window.filter { it.date.startsWith(monthPrefix) }
            val last30 = window.sumOf { it.totalMinutes ?: 0 }
            val days = window.map { it.date }.toSet().size
            return WorkingSummary(
                monthMinutes = month.sumOf { it.totalMinutes ?: 0 },
                last30DaysMinutes = last30,
                averageMinutesPerDay = if (days == 0) 0 else Math.round(last30.toDouble() / days).toInt(),
            )
        }

        private fun parse(value: String): LocalDate? =
            try { LocalDate.parse(value) } catch (_: DateTimeParseException) { null }
    }
}

/** Status counts for the history overview ("Present", "Absent", ... "Total Minutes"). */
data class AttendanceStats(
    val present: Int,
    val absent: Int,
    val late: Int,
    val halfDay: Int,
    val early: Int,
    val totalMinutes: Int,
) {
    companion object {
        fun from(records: List<AttendanceRecord>): AttendanceStats {
            fun count(status: String) = records.count { it.status.equals(status, ignoreCase = true) }
            return AttendanceStats(
                present = count("PRESENT"),
                absent = count("ABSENT"),
                late = count("LATE"),
                halfDay = count("HALF_DAY"),
                early = count("EARLY"),
                totalMinutes = records.sumOf { it.totalMinutes ?: 0 },
            )
        }
    }
}
