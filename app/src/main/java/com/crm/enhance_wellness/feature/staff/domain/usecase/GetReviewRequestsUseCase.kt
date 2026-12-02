package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewFilter
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewableRequest
import javax.inject.Inject

class GetReviewRequestsUseCase @Inject constructor(
    private val repository: AttendanceRepository,
) {
    suspend operator fun invoke(filter: ReviewFilter): Result<List<ReviewableRequest>> = try {
        Result.Success(repository.getReviewRequests(filter))
    } catch (e: Exception) {
        e.toAttendanceError()
    }
}
