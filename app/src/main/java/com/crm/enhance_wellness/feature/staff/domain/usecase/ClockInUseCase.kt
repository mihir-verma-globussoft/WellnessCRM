package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import com.crm.enhance_wellness.feature.staff.domain.repository.LocationProvider
import javax.inject.Inject

class ClockInUseCase @Inject constructor(
    private val repository: AttendanceRepository,
    private val locationProvider: LocationProvider,
) {
    /**
     * Sends the current location when one is available. When there is none (permission
     * denied, no fix) the punch is still sent without coordinates and the backend decides:
     * it only rejects, with `LOCATION_REQUIRED`, when the staff member's clinic is geofenced.
     */
    suspend operator fun invoke(): Result<AttendanceRecord> = try {
        Result.Success(repository.clockIn(locationProvider.currentLocation()))
    } catch (e: Exception) {
        e.toAttendanceError()
    }
}
