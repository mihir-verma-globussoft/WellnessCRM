package com.crm.enhance_wellness.feature.staff.data.mapper

import com.crm.enhance_wellness.core.util.DateUtil
import com.crm.enhance_wellness.feature.staff.data.remote.dto.AttendanceContextDto
import com.crm.enhance_wellness.feature.staff.data.remote.dto.AttendanceDto
import com.crm.enhance_wellness.feature.staff.data.remote.dto.AttendanceSummaryDto
import com.crm.enhance_wellness.feature.staff.data.remote.dto.PunchRequestDto
import com.crm.enhance_wellness.feature.staff.data.remote.dto.RegularizationDto
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceContext
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.model.GeofenceLocation
import com.crm.enhance_wellness.feature.staff.domain.model.GeofencePolicy
import com.crm.enhance_wellness.feature.staff.domain.model.PunchLocation
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationStatus
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewableRequest
import com.crm.enhance_wellness.feature.staff.domain.model.StaffSummary
import com.crm.enhance_wellness.feature.staff.domain.model.TeamSummary

fun AttendanceDto.toDomain(): AttendanceRecord = AttendanceRecord(
    id = id,
    // The backend stores the clinic-local day as midnight UTC, so the first ten characters
    // are the calendar date regardless of the phone's timezone.
    date = date.take(DATE_LENGTH),
    clockInAt = DateUtil.parseIso8601(clockInAt)?.time,
    clockOutAt = DateUtil.parseIso8601(clockOutAt)?.time,
    totalMinutes = totalMinutes,
    status = status ?: "PRESENT",
    source = source ?: "MANUAL",
)

fun AttendanceContextDto.toDomain(): AttendanceContext = AttendanceContext(
    timezone = attendanceTimezone,
    today = attendanceDate,
    geofence = GeofencePolicy(
        enabled = geofence?.enabled ?: false,
        locations = geofence?.locations.orEmpty().map {
            GeofenceLocation(id = it.id, name = it.name ?: "Clinic", radiusMeters = it.geofenceRadiusM)
        },
    ),
)

fun PunchLocation?.toRequest(): PunchRequestDto =
    if (this == null) PunchRequestDto()
    else PunchRequestDto(latitude = latitude, longitude = longitude, accuracy = accuracyMeters)

fun RegularizationDto.toDomain(): RegularizationRequest = RegularizationRequest(
    id = id,
    date = date.take(DATE_LENGTH),
    requestedCheckInAt = DateUtil.parseIso8601(requestedCheckInAt)?.time ?: 0L,
    requestedCheckOutAt = DateUtil.parseIso8601(requestedCheckOutAt)?.time ?: 0L,
    reason = reason,
    status = RegularizationStatus.from(status),
    reviewNote = reviewNote,
)

fun RegularizationDto.toReviewable(): ReviewableRequest = ReviewableRequest(
    request = toDomain(),
    staffName = user?.name,
    staffEmail = user?.email,
    userId = userId ?: user?.id,
)

fun AttendanceSummaryDto.toDomain(): TeamSummary = TeamSummary(
    // Same fallback as the web page when the backend omits the row count.
    totalRows = totalRows ?: (present + halfDay + late + absent),
    present = present,
    absent = absent,
    early = early,
    onTime = onTime,
    late = late,
    halfDay = halfDay,
    totalMinutes = totalMinutes,
    staff = byUser.values.map {
        StaffSummary(
            userId = it.userId, name = it.name, email = it.email, days = it.days,
            minutes = it.minutes, late = it.late, absent = it.absent, leaves = it.leaves,
        )
    },
)

private const val DATE_LENGTH = 10
