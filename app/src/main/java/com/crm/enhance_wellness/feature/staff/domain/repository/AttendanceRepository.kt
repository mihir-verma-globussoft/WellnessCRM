package com.crm.enhance_wellness.feature.staff.domain.repository

import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceContext
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.model.PunchLocation
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationDraft
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewDecision
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewFilter
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewableRequest
import com.crm.enhance_wellness.feature.staff.domain.model.StaffRole
import com.crm.enhance_wellness.feature.staff.domain.model.TeamSummary

/**
 * Attendance is never cached locally: it must reflect what the server recorded, since the
 * same row is also written by the web app and by biometric devices.
 * Methods throw [com.crm.enhance_wellness.feature.staff.domain.model.AttendanceApiException]
 * for backend errors and `IOException` when offline.
 */
interface AttendanceRepository {
    suspend fun getContext(): AttendanceContext
    suspend fun clockIn(location: PunchLocation?): AttendanceRecord
    suspend fun clockOut(location: PunchLocation?): AttendanceRecord
    /** @param from @param to inclusive `yyyy-MM-dd` bounds, newest first in the result. */
    suspend fun getHistory(from: String, to: String): List<AttendanceRecord>
    suspend fun getRegularizations(): List<RegularizationRequest>
    suspend fun submitRegularization(draft: RegularizationDraft): RegularizationRequest

    /** The signed-in account's role, read from its login token (no network call). */
    suspend fun getRole(): StaffRole

    // Manager / admin only; the backend answers 403 for anyone else.
    suspend fun getTeamSummary(from: String, to: String): TeamSummary
    suspend fun getReviewRequests(filter: ReviewFilter): List<ReviewableRequest>
    suspend fun reviewRequest(id: Int, decision: ReviewDecision, note: String): RegularizationRequest
}

/** Reads the device location. Returns null when permission is missing or no fix arrives in time. */
interface LocationProvider {
    suspend fun currentLocation(): PunchLocation?
}
