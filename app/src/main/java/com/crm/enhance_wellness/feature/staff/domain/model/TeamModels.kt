package com.crm.enhance_wellness.feature.staff.domain.model

/** One staff member's totals for a period, from `GET /api/attendance/summary`. */
data class StaffSummary(
    val userId: Int,
    val name: String?,
    val email: String?,
    val days: Int,
    val minutes: Int,
    val late: Int,
    val absent: Int,
    val leaves: Int,
) {
    val displayName: String get() = name?.takeIf { it.isNotBlank() } ?: email ?: "User #$userId"
}

/** All-staff totals for a period. */
data class TeamSummary(
    val totalRows: Int,
    val present: Int,
    val absent: Int,
    val early: Int,
    val onTime: Int,
    val late: Int,
    val halfDay: Int,
    val totalMinutes: Int,
    val staff: List<StaffSummary>,
)

/** A correction request as an admin sees it: who asked, plus the request itself. */
data class ReviewableRequest(
    val request: RegularizationRequest,
    val staffName: String?,
    val staffEmail: String?,
    val userId: Int?,
) {
    val staffLabel: String
        get() = staffName?.takeIf { it.isNotBlank() } ?: staffEmail ?: "Staff member #${userId ?: "?"}"
}

enum class ReviewDecision { APPROVE, REJECT }

enum class ReviewFilter(val label: String, val query: String) {
    PENDING("Pending", "PENDING"),
    ALL("All requests", "ALL"),
}
