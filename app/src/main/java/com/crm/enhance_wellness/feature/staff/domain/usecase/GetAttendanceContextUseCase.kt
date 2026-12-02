package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceContext
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import javax.inject.Inject

class GetAttendanceContextUseCase @Inject constructor(
    private val repository: AttendanceRepository,
) {
    suspend operator fun invoke(): Result<AttendanceContext> = try {
        Result.Success(repository.getContext())
    } catch (e: Exception) {
        e.toAttendanceError()
    }
}
