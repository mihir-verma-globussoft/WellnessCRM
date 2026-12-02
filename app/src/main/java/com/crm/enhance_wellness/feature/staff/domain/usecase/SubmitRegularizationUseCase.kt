package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationDraft
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeParseException
import javax.inject.Inject

class SubmitRegularizationUseCase @Inject constructor(
    private val repository: AttendanceRepository,
) {
    /**
     * @param today the clinic-local date (`yyyy-MM-dd`) from the attendance context. A
     * correction can be requested for today or any earlier day, never a future one.
     *
     * The checks mirror the backend's so an obviously bad form is rejected immediately
     * instead of after a slow round trip. The backend remains the authority.
     */
    suspend operator fun invoke(draft: RegularizationDraft, today: String): Result<RegularizationRequest> {
        validate(draft, today)?.let { return Result.Error("INVALID_INPUT", it, 400) }
        return try {
            Result.Success(repository.submitRegularization(draft.copy(reason = draft.reason.trim())))
        } catch (e: Exception) {
            e.toAttendanceError()
        }
    }

    private fun validate(draft: RegularizationDraft, today: String): String? {
        val date = parseDate(draft.date) ?: return "Choose a valid attendance date"
        val todayDate = parseDate(today) ?: return "Could not determine today's date. Please try again."
        if (date.isAfter(todayDate)) return "Choose a date that is today or earlier"

        val reason = draft.reason.trim()
        if (reason.isEmpty()) return "Enter a reason"
        if (reason.length > MAX_REASON_LENGTH) return "Reason must be $MAX_REASON_LENGTH characters or fewer"

        val checkIn = parseTime(draft.checkInTime) ?: return "Enter the check-in time as HH:mm, e.g. 09:30"
        val checkOut = parseTime(draft.checkOutTime) ?: return "Enter the check-out time as HH:mm, e.g. 18:00"
        val checkOutDate = parseDate(draft.effectiveCheckOutDate) ?: return "Choose a valid check-out date"
        if (!LocalDateTime.of(checkOutDate, checkOut).isAfter(LocalDateTime.of(date, checkIn))) {
            return "Check-out must be later than check-in"
        }
        return null
    }

    private fun parseDate(value: String): LocalDate? =
        try { LocalDate.parse(value.trim()) } catch (_: DateTimeParseException) { null }

    private fun parseTime(value: String): LocalTime? =
        if (!TIME_PATTERN.matches(value.trim())) null
        else try { LocalTime.parse(value.trim()) } catch (_: DateTimeParseException) { null }

    private companion object {
        const val MAX_REASON_LENGTH = 500
        val TIME_PATTERN = Regex("""\d{2}:\d{2}""")
    }
}
