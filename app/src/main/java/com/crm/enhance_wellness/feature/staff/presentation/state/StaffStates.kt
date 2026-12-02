package com.crm.enhance_wellness.feature.staff.presentation.state

import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceContext
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRange
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceStats
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewDecision
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewFilter
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewableRequest
import com.crm.enhance_wellness.feature.staff.domain.model.TeamSummary
import com.crm.enhance_wellness.feature.staff.domain.model.WorkingSummary

/** A one-off message shown in a snackbar, then cleared with `MessageShown`. */
data class StaffMessage(val text: String, val isError: Boolean = false)

// ── Today ────────────────────────────────────────────────────────────────────

data class StaffHomeUiState(
    val isLoading: Boolean = true,
    /** True until `/context` (clinic date, timezone, geofence) arrives; punching waits for it. */
    val isContextLoading: Boolean = true,
    /** Set when today's attendance could not be loaded; the punch button is hidden. */
    val error: String? = null,
    val context: AttendanceContext? = null,
    val today: AttendanceRecord? = null,
    val summary: WorkingSummary = WorkingSummary.EMPTY,
    val isPunching: Boolean = false,
    val locationDenied: Boolean = false,
    val message: StaffMessage? = null,
) {
    val geofenceEnabled: Boolean get() = context?.geofence?.enabled == true
    val isClockedIn: Boolean get() = today?.isClockedIn == true
    val isDayComplete: Boolean get() = today?.isClockedOut == true
}

sealed class StaffHomeUiEvent {
    object Refresh : StaffHomeUiEvent()
    object Punch : StaffHomeUiEvent()
    object LocationPermissionDenied : StaffHomeUiEvent()
    object LocationPermissionGranted : StaffHomeUiEvent()
    object MessageShown : StaffHomeUiEvent()
}

// ── History ──────────────────────────────────────────────────────────────────

data class StaffHistoryUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val timezone: String = "",
    val range: AttendanceRange = AttendanceRange.LAST_30_DAYS,
    /** Clinic-local today; the latest date a custom range may end on. Blank until known. */
    val today: String = "",
    /** The window being shown, inclusive `yyyy-MM-dd`. Blank until the first load. */
    val from: String = "",
    val to: String = "",
    val records: List<AttendanceRecord> = emptyList(),
) {
    val stats: AttendanceStats get() = AttendanceStats.from(records)
}

sealed class StaffHistoryUiEvent {
    object Refresh : StaffHistoryUiEvent()
    data class RangeSelected(val range: AttendanceRange) : StaffHistoryUiEvent()
    data class CustomRangeSelected(val from: String, val to: String) : StaffHistoryUiEvent()
}

// ── Regularization ───────────────────────────────────────────────────────────

data class RegularizationFormState(
    val date: String = "",
    val checkInTime: String = "",
    val checkOutTime: String = "",
    /** The shift ran past midnight, so check-out is on the day after [date]. */
    val checkOutNextDay: Boolean = false,
    val reason: String = "",
    val error: String? = null,
)

data class StaffRegularizationUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val context: AttendanceContext? = null,
    val requests: List<RegularizationRequest> = emptyList(),
    /** Null while the form is closed. */
    val form: RegularizationFormState? = null,
    val isSubmitting: Boolean = false,
    val message: StaffMessage? = null,
)

sealed class StaffRegularizationUiEvent {
    object Refresh : StaffRegularizationUiEvent()
    object OpenForm : StaffRegularizationUiEvent()
    object CloseForm : StaffRegularizationUiEvent()
    data class DateChanged(val date: String) : StaffRegularizationUiEvent()
    data class CheckInChanged(val time: String) : StaffRegularizationUiEvent()
    data class CheckOutChanged(val time: String) : StaffRegularizationUiEvent()
    data class CheckOutNextDayChanged(val nextDay: Boolean) : StaffRegularizationUiEvent()
    data class ReasonChanged(val reason: String) : StaffRegularizationUiEvent()
    object Submit : StaffRegularizationUiEvent()
    object MessageShown : StaffRegularizationUiEvent()
}

// ── Team (managers and admins) ───────────────────────────────────────────────

data class StaffTeamUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    /** Inclusive `yyyy-MM-dd` window the totals cover. */
    val from: String = "",
    val to: String = "",
    val summary: TeamSummary? = null,
    val isExporting: Boolean = false,
    val message: StaffMessage? = null,
)

sealed class StaffTeamUiEvent {
    object Refresh : StaffTeamUiEvent()
    data class RangeSelected(val from: String, val to: String) : StaffTeamUiEvent()
    object Export : StaffTeamUiEvent()
    object MessageShown : StaffTeamUiEvent()
}

/** One-shot results the screen turns into Android actions. */
sealed class StaffTeamEffect {
    data class ShareCsv(val fileName: String, val content: String) : StaffTeamEffect()
}

// ── Approvals (admins) ───────────────────────────────────────────────────────

data class StaffReviewUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val filter: ReviewFilter = ReviewFilter.PENDING,
    val requests: List<ReviewableRequest> = emptyList(),
    /** Clinic timezone for showing requested times; blank until it arrives. */
    val timezone: String = "",
    /** The decision reason typed for each request id. The backend requires one. */
    val notes: Map<Int, String> = emptyMap(),
    /** The request currently being approved or rejected. */
    val busyId: Int? = null,
    val message: StaffMessage? = null,
)

sealed class StaffReviewUiEvent {
    object Refresh : StaffReviewUiEvent()
    data class FilterChanged(val filter: ReviewFilter) : StaffReviewUiEvent()
    data class NoteChanged(val id: Int, val text: String) : StaffReviewUiEvent()
    data class Decide(val id: Int, val decision: ReviewDecision) : StaffReviewUiEvent()
    object MessageShown : StaffReviewUiEvent()
}
