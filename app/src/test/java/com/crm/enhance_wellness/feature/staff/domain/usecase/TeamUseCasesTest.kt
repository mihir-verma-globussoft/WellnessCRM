package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceApiException
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationStatus
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewDecision
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewFilter
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewableRequest
import com.crm.enhance_wellness.feature.staff.domain.model.StaffRole
import com.crm.enhance_wellness.feature.staff.domain.model.StaffSummary
import com.crm.enhance_wellness.feature.staff.domain.model.TeamSummary
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TeamUseCasesTest {

    private val repository: AttendanceRepository = mockk()

    private fun staff(id: Int, name: String?, email: String? = null) =
        StaffSummary(id, name, email, days = 1, minutes = 60, late = 0, absent = 0, leaves = 0)

    private fun summary(vararg s: StaffSummary) = TeamSummary(3, 0, 0, 0, 0, 0, 0, 180, s.toList())

    // ── team summary ─────────────────────────────────────────────────────────

    @Test
    fun `team summary sorts staff by display name ignoring case`() = runTest {
        coEvery { repository.getTeamSummary("2026-11-03", "2026-12-02") } returns
            summary(staff(1, "zoya"), staff(2, "Asha"), staff(3, null, "bala@x.com"))

        val result = GetTeamSummaryUseCase(repository)("2026-11-03", "2026-12-02") as Result.Success

        assertEquals(listOf(2, 3, 1), result.data.staff.map { it.userId })
    }

    @Test
    fun `an inverted range is rejected without a request`() = runTest {
        val result = GetTeamSummaryUseCase(repository)("2026-12-02", "2026-11-03")

        assertTrue(result is Result.Error && result.code == "INVALID_INPUT")
        coVerify(exactly = 0) { repository.getTeamSummary(any(), any()) }
    }

    @Test
    fun `a 403 for a non manager keeps the backend message`() = runTest {
        coEvery { repository.getTeamSummary(any(), any()) } throws AttendanceApiException("FORBIDDEN", "Insufficient role", 403)

        val result = GetTeamSummaryUseCase(repository)("2026-11-03", "2026-12-02") as Result.Error

        assertEquals("FORBIDDEN", result.code)
        assertEquals("Insufficient role", result.message)
    }

    @Test
    fun `display name falls back to email then id`() {
        assertEquals("a@x.com", staff(1, null, "a@x.com").displayName)
        assertEquals("User #1", staff(1, " ").copy(name = null).displayName)
    }

    // ── review list and decisions ────────────────────────────────────────────

    private val pending = RegularizationRequest(5, "2026-12-01", 1L, 2L, "Forgot", RegularizationStatus.PENDING, null)
    private val approved = pending.copy(status = RegularizationStatus.APPROVED, reviewNote = "ok")

    @Test
    fun `review list passes the filter through`() = runTest {
        val item = ReviewableRequest(pending, "Asha", "a@x.com", 7)
        coEvery { repository.getReviewRequests(ReviewFilter.ALL) } returns listOf(item)

        assertEquals(Result.Success(listOf(item)), GetReviewRequestsUseCase(repository)(ReviewFilter.ALL))
    }

    @Test
    fun `a decision needs a reason`() = runTest {
        val result = ReviewRegularizationUseCase(repository)(5, ReviewDecision.APPROVE, "   ")

        assertTrue(result is Result.Error && result.code == "INVALID_INPUT")
        coVerify(exactly = 0) { repository.reviewRequest(any(), any(), any()) }
    }

    @Test
    fun `a decision reason over 500 characters is rejected`() = runTest {
        val result = ReviewRegularizationUseCase(repository)(5, ReviewDecision.REJECT, "x".repeat(501))

        assertTrue(result is Result.Error && result.code == "INVALID_INPUT")
    }

    @Test
    fun `an approval is sent with the trimmed reason`() = runTest {
        coEvery { repository.reviewRequest(5, ReviewDecision.APPROVE, "ok") } returns approved

        assertEquals(Result.Success(approved), ReviewRegularizationUseCase(repository)(5, ReviewDecision.APPROVE, "  ok  "))
    }

    @Test
    fun `approving your own request keeps the backend code`() = runTest {
        coEvery { repository.reviewRequest(any(), any(), any()) } throws
            AttendanceApiException("SELF_APPROVAL_NOT_ALLOWED", "You cannot approve your own attendance request", 403)

        val result = ReviewRegularizationUseCase(repository)(5, ReviewDecision.APPROVE, "ok") as Result.Error

        assertEquals("SELF_APPROVAL_NOT_ALLOWED", result.code)
    }

    @Test
    fun `an already reviewed request keeps its conflict code`() = runTest {
        coEvery { repository.reviewRequest(any(), any(), any()) } throws
            AttendanceApiException("REGULARIZATION_REQUEST_ALREADY_REVIEWED", "This request has already been reviewed", 409)

        val result = ReviewRegularizationUseCase(repository)(5, ReviewDecision.REJECT, "no") as Result.Error

        assertEquals("REGULARIZATION_REQUEST_ALREADY_REVIEWED", result.code)
    }

    // ── role ─────────────────────────────────────────────────────────────────

    @Test
    fun `role comes from the repository`() = runTest {
        coEvery { repository.getRole() } returns StaffRole.MANAGER

        assertEquals(Result.Success(StaffRole.MANAGER), GetStaffRoleUseCase(repository)())
    }
}
