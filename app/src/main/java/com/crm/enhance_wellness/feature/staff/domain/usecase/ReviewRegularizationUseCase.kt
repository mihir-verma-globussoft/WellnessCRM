package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewDecision
import javax.inject.Inject

class ReviewRegularizationUseCase @Inject constructor(
    private val repository: AttendanceRepository,
) {
    /** The backend requires a reason for both approving and rejecting, up to 500 characters. */
    suspend operator fun invoke(id: Int, decision: ReviewDecision, note: String): Result<RegularizationRequest> {
        val reason = note.trim()
        if (reason.isEmpty()) return Result.Error("INVALID_INPUT", "Enter a reason for this decision", 400)
        if (reason.length > MAX_NOTE_LENGTH) {
            return Result.Error("INVALID_INPUT", "Reason must be $MAX_NOTE_LENGTH characters or fewer", 400)
        }
        return try {
            Result.Success(repository.reviewRequest(id, decision, reason))
        } catch (e: Exception) {
            e.toAttendanceError()
        }
    }

    private companion object {
        const val MAX_NOTE_LENGTH = 500
    }
}
