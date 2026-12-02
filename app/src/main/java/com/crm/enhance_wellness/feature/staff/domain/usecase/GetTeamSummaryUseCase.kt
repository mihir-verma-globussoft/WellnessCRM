package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import com.crm.enhance_wellness.feature.staff.domain.model.TeamSummary
import javax.inject.Inject

class GetTeamSummaryUseCase @Inject constructor(
    private val repository: AttendanceRepository,
) {
    /** @param from @param to inclusive `yyyy-MM-dd` bounds. Staff are sorted by name. */
    suspend operator fun invoke(from: String, to: String): Result<TeamSummary> {
        if (from > to) return Result.Error("INVALID_INPUT", "The start date must not be after the end date", 400)
        return try {
            val summary = repository.getTeamSummary(from, to)
            Result.Success(summary.copy(staff = summary.staff.sortedBy { it.displayName.lowercase() }))
        } catch (e: Exception) {
            e.toAttendanceError()
        }
    }
}
