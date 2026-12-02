package com.crm.enhance_wellness.feature.staff.domain.model

/** One day's attendance for the signed-in staff member. Times are epoch millis (UTC). */
data class AttendanceRecord(
    val id: Int,
    /** Clinic-local calendar date, `yyyy-MM-dd`. */
    val date: String,
    val clockInAt: Long?,
    val clockOutAt: Long?,
    val totalMinutes: Int?,
    val status: String,
    val source: String,
) {
    val isClockedIn: Boolean get() = clockInAt != null
    val isClockedOut: Boolean get() = clockOutAt != null
}

data class GeofenceLocation(
    val id: Int,
    val name: String,
    val radiusMeters: Int?,
)

/**
 * Whether the backend will check where the staff member is when they punch. When
 * [enabled] is false (no clinic assigned, or not a wellness tenant) location is optional.
 */
data class GeofencePolicy(
    val enabled: Boolean,
    val locations: List<GeofenceLocation>,
)

data class AttendanceContext(
    /** IANA zone id the clinic keeps attendance in, e.g. `Asia/Kolkata`. */
    val timezone: String,
    /** Today's date in [timezone], `yyyy-MM-dd`. */
    val today: String,
    val geofence: GeofencePolicy,
)

/** A GPS reading taken at punch time. */
data class PunchLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double?,
)

enum class RegularizationStatus { PENDING, APPROVED, REJECTED, UNKNOWN;
    companion object {
        fun from(value: String?): RegularizationStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: UNKNOWN
    }
}

data class RegularizationRequest(
    val id: Int,
    val date: String,
    val requestedCheckInAt: Long,
    val requestedCheckOutAt: Long,
    val reason: String,
    val status: RegularizationStatus,
    val reviewNote: String?,
)

/**
 * What the staff member typed. Times are clinic-local `HH:mm`; [date] is `yyyy-MM-dd`.
 * [checkOutDate] is null for a same-day shift; set it to the following day for an overnight one.
 */
data class RegularizationDraft(
    val date: String,
    val checkInTime: String,
    val checkOutTime: String,
    val reason: String,
    val checkOutDate: String? = null,
) {
    /** The day the check-out falls on. */
    val effectiveCheckOutDate: String get() = checkOutDate ?: date
}

/** A failed attendance call, with the backend's own error code and message. */
class AttendanceApiException(
    val code: String?,
    override val message: String,
    val httpStatus: Int,
) : Exception(message)
