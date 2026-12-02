package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import javax.inject.Inject

class GetAttendanceHistoryUseCase @Inject constructor(
    private val repository: AttendanceRepository,
) {
    /** @param from @param to inclusive `yyyy-MM-dd` bounds. Newest day first. */
    suspend operator fun invoke(from: String, to: String): Result<List<AttendanceRecord>> = try {
        Result.Success(repository.getHistory(from, to).sortedByDescending { it.date })
    } catch (e: Exception) {
        e.toAttendanceError()
    }
}
