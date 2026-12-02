package com.crm.enhance_wellness.feature.staff.data.repository

import com.crm.enhance_wellness.core.network.TokenManager
import com.crm.enhance_wellness.core.network.WellnessApiService
import com.crm.enhance_wellness.feature.staff.data.mapper.toDomain
import com.crm.enhance_wellness.feature.staff.data.mapper.toRequest
import com.crm.enhance_wellness.feature.staff.data.mapper.toReviewable
import com.crm.enhance_wellness.feature.staff.data.remote.dto.RegularizationCreateDto
import com.crm.enhance_wellness.feature.staff.data.remote.dto.ReviewBodyDto
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceApiException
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
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import org.json.JSONObject
import retrofit2.Response
import javax.inject.Inject
import java.util.Base64
import javax.inject.Singleton

@Singleton
class AttendanceRepositoryImpl @Inject constructor(
    private val api: WellnessApiService,
    private val tokenManager: TokenManager,
) : AttendanceRepository {

    override suspend fun getContext(): AttendanceContext =
        unwrap(api.getAttendanceContext()).toDomain()

    override suspend fun clockIn(location: PunchLocation?): AttendanceRecord =
        unwrap(api.clockIn(location.toRequest())).toDomain()

    override suspend fun clockOut(location: PunchLocation?): AttendanceRecord =
        unwrap(api.clockOut(location.toRequest())).toDomain()

    override suspend fun getHistory(from: String, to: String): List<AttendanceRecord> =
        unwrap(api.getMyAttendance(from, to)).map { it.toDomain() }

    override suspend fun getRegularizations(): List<RegularizationRequest> =
        unwrap(api.getMyRegularizations()).map { it.toDomain() }

    override suspend fun submitRegularization(draft: RegularizationDraft): RegularizationRequest =
        unwrap(
            api.submitRegularization(
                RegularizationCreateDto(
                    date = draft.date,
                    reason = draft.reason,
                    // The backend reads these as clinic-local time, in exactly this format.
                    requestedCheckInAt = "${draft.date}T${draft.checkInTime}",
                    requestedCheckOutAt = "${draft.effectiveCheckOutDate}T${draft.checkOutTime}",
                ),
            ),
        ).toDomain()

    /**
     * The login token is a JWT whose payload carries `role`. Reading it here (rather than
     * storing it at login) also covers sessions that were signed in before this existed.
     * The token is only decoded, never verified: the backend re-checks the role on every call.
     */
    override suspend fun getRole(): StaffRole {
        val payload = tokenManager.getToken()?.split(".")?.getOrNull(1) ?: return StaffRole.STAFF
        val role = runCatching {
            JSONObject(String(Base64.getUrlDecoder().decode(payload))).optString("role")
        }.getOrNull()
        return StaffRole.from(role)
    }

    override suspend fun getTeamSummary(from: String, to: String): TeamSummary =
        unwrap(api.getAttendanceSummary(from, to)).toDomain()

    override suspend fun getReviewRequests(filter: ReviewFilter): List<ReviewableRequest> =
        unwrap(api.getReviewRequests(filter.query)).map { it.toReviewable() }

    override suspend fun reviewRequest(id: Int, decision: ReviewDecision, note: String): RegularizationRequest =
        unwrap(api.reviewRegularization(id, ReviewBodyDto(decision.name, note))).request.toDomain()

    /**
     * Returns the body of a successful response, or throws [AttendanceApiException] carrying
     * the backend's `{ "error", "code" }` so callers can show its message and react to its code.
     */
    private fun <T> unwrap(response: Response<T>): T {
        if (response.isSuccessful) {
            return response.body() ?: throw AttendanceApiException(null, "Empty response from server", response.code())
        }
        val raw = runCatching { response.errorBody()?.string() }.getOrNull()
        val json = runCatching { JSONObject(raw ?: "") }.getOrNull()
        throw AttendanceApiException(
            code = json?.optString("code")?.takeIf { it.isNotBlank() },
            message = json?.optString("error")?.takeIf { it.isNotBlank() }
                ?: "Request failed (${response.code()})",
            httpStatus = response.code(),
        )
    }
}
