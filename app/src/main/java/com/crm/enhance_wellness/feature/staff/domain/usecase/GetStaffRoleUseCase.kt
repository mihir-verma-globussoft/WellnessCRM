package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import com.crm.enhance_wellness.feature.staff.domain.model.StaffRole
import javax.inject.Inject

class GetStaffRoleUseCase @Inject constructor(
    private val repository: AttendanceRepository,
) {
    suspend operator fun invoke(): Result<StaffRole> = try {
        Result.Success(repository.getRole())
    } catch (e: Exception) {
        e.toAttendanceError()
    }
}
