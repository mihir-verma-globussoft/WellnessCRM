package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceApiException
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationDraft
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationStatus
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SubmitRegularizationUseCaseTest {

    private lateinit var repository: AttendanceRepository
    private lateinit var useCase: SubmitRegularizationUseCase

    private val today = "2026-12-02"
    private val valid = RegularizationDraft(
        date = "2026-12-01", checkInTime = "09:30", checkOutTime = "18:00", reason = "Forgot to punch",
    )
    private val created = RegularizationRequest(
        7, "2026-12-01", 1L, 2L, "Forgot to punch", RegularizationStatus.PENDING, null,
    )

    @BeforeEach
    fun setUp() {
        repository = mockk()
        useCase = SubmitRegularizationUseCase(repository)
    }

    private suspend fun assertRejected(draft: RegularizationDraft, today: String = this.today) {
        val result = useCase(draft, today)
        assertEquals("INVALID_INPUT", (result as Result.Error).code)
        coVerify(exactly = 0) { repository.submitRegularization(any()) }
    }

    @Test
    fun `a valid request is submitted with the reason trimmed`() = runTest {
        val sent = valid.copy(reason = "Forgot to punch")
        coEvery { repository.submitRegularization(sent) } returns created

        val result = useCase(valid.copy(reason = "  Forgot to punch  "), today)

        assertEquals(created, (result as Result.Success).data)
    }

    @Test
    fun `today is allowed`() = runTest {
        coEvery { repository.submitRegularization(any()) } returns created
        assertEquals(created, (useCase(valid.copy(date = today), today) as Result.Success).data)
    }

    @Test
    fun `a future date is rejected`() = runTest { assertRejected(valid.copy(date = "2026-12-03")) }

    @Test
    fun `a malformed date is rejected`() = runTest { assertRejected(valid.copy(date = "02/12/2026")) }

    @Test
    fun `an impossible date is rejected`() = runTest { assertRejected(valid.copy(date = "2026-02-30")) }

    @Test
    fun `a blank reason is rejected`() = runTest { assertRejected(valid.copy(reason = "   ")) }

    @Test
    fun `a reason over 500 characters is rejected`() = runTest {
        assertRejected(valid.copy(reason = "x".repeat(501)))
    }

    @Test
    fun `a 500 character reason is accepted`() = runTest {
        coEvery { repository.submitRegularization(any()) } returns created
        assertEquals(created, (useCase(valid.copy(reason = "x".repeat(500)), today) as Result.Success).data)
    }

    @Test
    fun `malformed times are rejected`() = runTest {
        assertRejected(valid.copy(checkInTime = "9:30"))
        assertRejected(valid.copy(checkOutTime = "6pm"))
        assertRejected(valid.copy(checkInTime = "25:00"))
    }

    @Test
    fun `check out must be after check in`() = runTest {
        assertRejected(valid.copy(checkInTime = "18:00", checkOutTime = "09:30"))
        assertRejected(valid.copy(checkInTime = "09:30", checkOutTime = "09:30"))
    }

    @Test
    fun `an unknown today is rejected rather than guessed`() = runTest { assertRejected(valid, today = "") }

    @Test
    fun `a duplicate pending request keeps the backend code`() = runTest {
        coEvery { repository.submitRegularization(any()) } throws AttendanceApiException(
            "ATTENDANCE_REGULARIZATION_ALREADY_PENDING",
            "A regularisation request is already pending for this date",
            409,
        )

        val error = useCase(valid, today) as Result.Error

        assertEquals("ATTENDANCE_REGULARIZATION_ALREADY_PENDING", error.code)
    }

    @Test
    fun `an overnight shift with check out on the next day is accepted`() = runTest {
        coEvery { repository.submitRegularization(any()) } returns created
        val overnight = valid.copy(checkInTime = "22:00", checkOutTime = "05:00", checkOutDate = "2026-12-02")

        assertEquals(Result.Success(created), useCase(overnight, today))
    }

    @Test
    fun `an early check out time on the same day is still rejected`() = runTest {
        assertRejected(valid.copy(checkInTime = "22:00", checkOutTime = "05:00"))
    }

    @Test
    fun `a malformed check out date is rejected`() = runTest {
        assertRejected(valid.copy(checkOutDate = "tomorrow"))
    }
}
