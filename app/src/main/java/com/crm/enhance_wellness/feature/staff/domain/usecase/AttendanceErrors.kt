package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceApiException
import java.io.IOException

/**
 * Maps any failure from the attendance repository to a [Result.Error].
 *
 * Backend codes (`ALREADY_CLOCKED_IN`, `LOCATION_REQUIRED`, `OUTSIDE_RADIUS`, ...) are kept
 * as-is so the UI can react to them, and the backend's message is used because it already
 * says what is wrong in plain words.
 */
internal fun Throwable.toAttendanceError(): Result.Error = when (this) {
    is AttendanceApiException ->
        if (httpStatus == 401) Result.Error("UNAUTHORIZED", "Session expired", 401)
        else Result.Error(code ?: "HTTP_$httpStatus", message, httpStatus)
    is IOException -> Result.Error("NETWORK_ERROR", "No internet connection. Please try again.")
    else -> Result.Error("UNEXPECTED_ERROR", message ?: "An unexpected error occurred")
}
