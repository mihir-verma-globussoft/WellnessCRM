package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import javax.inject.Inject

class GetMyRegularizationsUseCase @Inject constructor(
    private val repository: AttendanceRepository,
) {
    suspend operator fun invoke(): Result<List<RegularizationRequest>> = try {
        Result.Success(repository.getRegularizations())
    } catch (e: Exception) {
        e.toAttendanceError()
    }
}
