package com.crm.enhance_wellness.feature.staff.domain.model

/**
 * What a signed-in staff account may see, taken from the `role` in its login token.
 * Mirrors the web page: managers and admins get the all-staff view, only admins review
 * correction requests (the backend enforces both).
 */
enum class StaffRole {
    ADMIN, MANAGER, STAFF;

    val canViewTeam: Boolean get() = this == ADMIN || this == MANAGER
    val canReviewRequests: Boolean get() = this == ADMIN

    companion object {
        fun from(value: String?): StaffRole =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: STAFF
    }
}
