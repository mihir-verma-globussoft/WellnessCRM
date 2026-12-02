package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import com.crm.enhance_wellness.feature.staff.domain.repository.LocationProvider
import javax.inject.Inject

class ClockOutUseCase @Inject constructor(
    private val repository: AttendanceRepository,
    private val locationProvider: LocationProvider,
) {
    suspend operator fun invoke(): Result<AttendanceRecord> = try {
        Result.Success(repository.clockOut(locationProvider.currentLocation()))
    } catch (e: Exception) {
        e.toAttendanceError()
    }
}
