package com.crm.enhance_wellness.feature.staff.data.remote.dto

import com.squareup.moshi.JsonClass

// GET /api/attendance/me, POST /api/attendance/clock-in and /clock-out. The backend row has
// more columns (GPS audit fields, location ids); only what the app shows is mapped.
@JsonClass(generateAdapter = true)
data class AttendanceDto(
    val id: Int,
    val date: String,
    val clockInAt: String? = null,
    val clockOutAt: String? = null,
    val totalMinutes: Int? = null,
    val status: String? = null,
    val source: String? = null,
)

// GET /api/attendance/context
@JsonClass(generateAdapter = true)
data class AttendanceContextDto(
    val vertical: String? = null,
    val attendanceTimezone: String,
    val attendanceDate: String,
    val geofence: GeofenceDto? = null,
)

@JsonClass(generateAdapter = true)
data class GeofenceDto(
    val enabled: Boolean = false,
    val locations: List<GeofenceLocationDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class GeofenceLocationDto(
    val id: Int,
    val name: String? = null,
    val geofenceRadiusM: Int? = null,
)

// Body for clock-in / clock-out. Null fields are omitted, which the backend reads as "no fix".
@JsonClass(generateAdapter = true)
data class PunchRequestDto(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracy: Double? = null,
)

// GET/POST /api/attendance/regularization-requests
@JsonClass(generateAdapter = true)
data class RegularizationDto(
    val id: Int,
    val date: String,
    val requestedCheckInAt: String,
    val requestedCheckOutAt: String,
    val reason: String,
    val status: String? = null,
    val reviewNote: String? = null,
    // Only on the admin review list.
    val userId: Int? = null,
    val user: ReviewUserDto? = null,
)

@JsonClass(generateAdapter = true)
data class ReviewUserDto(
    val id: Int,
    val name: String? = null,
    val email: String? = null,
)

// PATCH /api/attendance/regularization-requests/:id
@JsonClass(generateAdapter = true)
data class ReviewBodyDto(val decision: String, val reviewNote: String)

// PATCH response is { request, attendance }; only the updated request is used.
@JsonClass(generateAdapter = true)
data class ReviewResponseDto(val request: RegularizationDto)

// GET /api/attendance/summary?from&to (managers and admins)
@JsonClass(generateAdapter = true)
data class AttendanceSummaryDto(
    val totalRows: Int? = null,
    val present: Int = 0,
    val halfDay: Int = 0,
    val late: Int = 0,
    val absent: Int = 0,
    val early: Int = 0,
    val onTime: Int = 0,
    val totalMinutes: Int = 0,
    val byUser: Map<String, StaffSummaryDto> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class StaffSummaryDto(
    val userId: Int,
    val name: String? = null,
    val email: String? = null,
    val days: Int = 0,
    val minutes: Int = 0,
    val late: Int = 0,
    val absent: Int = 0,
    val leaves: Int = 0,
)

// requestedCheckInAt / requestedCheckOutAt are clinic-local `yyyy-MM-ddTHH:mm`, not UTC.
@JsonClass(generateAdapter = true)
data class RegularizationCreateDto(
    val date: String,
    val reason: String,
    val requestedCheckInAt: String,
    val requestedCheckOutAt: String,
)
