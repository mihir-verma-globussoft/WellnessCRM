package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceContext
import com.crm.enhance_wellness.feature.staff.domain.model.GeofencePolicy
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationStatus
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewDecision
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewFilter
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewableRequest
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceContextUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetReviewRequestsUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.ReviewRegularizationUseCase
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffReviewUiEvent
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StaffReviewViewModelTest {

    private val getRequests: GetReviewRequestsUseCase = mockk()
    private val review: ReviewRegularizationUseCase = mockk()
    private val getContext: GetAttendanceContextUseCase = mockk()

    private fun request(id: Int, status: RegularizationStatus = RegularizationStatus.PENDING) =
        ReviewableRequest(RegularizationRequest(id, "2026-12-01", 1L, 2L, "Forgot", status, null), "Staff $id", null, id)

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { getContext() } returns Result.Success(AttendanceContext("Asia/Kolkata", "2026-12-02", GeofencePolicy(false, emptyList())))
        coEvery { getRequests(any()) } returns Result.Success(listOf(request(1), request(2)))
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun vm() = StaffReviewViewModel(getRequests, review, getContext)

    @Test
    fun `starts on pending requests with the clinic timezone`() {
        val state = vm().uiState.value

        assertEquals(ReviewFilter.PENDING, state.filter)
        assertEquals(2, state.requests.size)
        assertEquals("Asia/Kolkata", state.timezone)
        coVerify { getRequests(ReviewFilter.PENDING) }
    }

    @Test
    fun `the list still loads when the slow context call fails`() {
        coEvery { getContext() } returns Result.Error("NETWORK_ERROR", "offline")

        val state = vm().uiState.value

        assertEquals(2, state.requests.size)
        assertEquals("", state.timezone)
    }

    @Test
    fun `changing the filter reloads`() {
        val vm = vm()

        vm.onEvent(StaffReviewUiEvent.FilterChanged(ReviewFilter.ALL))

        coVerify { getRequests(ReviewFilter.ALL) }
    }

    @Test
    fun `approving removes the request from the pending list and clears its note`() {
        coEvery { review(1, ReviewDecision.APPROVE, "ok") } returns
            Result.Success(request(1, RegularizationStatus.APPROVED).request)
        val vm = vm()
        vm.onEvent(StaffReviewUiEvent.NoteChanged(1, "ok"))

        vm.onEvent(StaffReviewUiEvent.Decide(1, ReviewDecision.APPROVE))

        val state = vm.uiState.value
        assertEquals(listOf(2), state.requests.map { it.request.id })
        assertNull(state.notes[1])
        assertNull(state.busyId)
        assertEquals("Request approved", state.message?.text)
    }

    @Test
    fun `under the All filter a reviewed request updates in place`() {
        coEvery { getRequests(ReviewFilter.ALL) } returns Result.Success(listOf(request(1), request(2)))
        val rejected = request(2, RegularizationStatus.REJECTED).request.copy(reviewNote = "no")
        coEvery { review(2, ReviewDecision.REJECT, "no") } returns Result.Success(rejected)
        val vm = vm()
        vm.onEvent(StaffReviewUiEvent.FilterChanged(ReviewFilter.ALL))
        vm.onEvent(StaffReviewUiEvent.NoteChanged(2, "no"))

        vm.onEvent(StaffReviewUiEvent.Decide(2, ReviewDecision.REJECT))

        val updated = vm.uiState.value.requests.first { it.request.id == 2 }.request
        assertEquals(RegularizationStatus.REJECTED, updated.status)
        assertEquals(2, vm.uiState.value.requests.size)
        assertEquals("Request rejected", vm.uiState.value.message?.text)
    }

    @Test
    fun `a failed decision keeps the request and the typed reason`() {
        coEvery { review(1, ReviewDecision.APPROVE, "ok") } returns
            Result.Error("SELF_APPROVAL_NOT_ALLOWED", "You cannot approve your own attendance request", 403)
        val vm = vm()
        vm.onEvent(StaffReviewUiEvent.NoteChanged(1, "ok"))

        vm.onEvent(StaffReviewUiEvent.Decide(1, ReviewDecision.APPROVE))

        val state = vm.uiState.value
        assertEquals(2, state.requests.size)
        assertEquals("ok", state.notes[1])
        assertTrue(state.message?.isError == true)
        assertNull(state.busyId)
    }

    @Test
    fun `a missing reason is rejected by the use case and surfaced`() {
        coEvery { review(1, ReviewDecision.APPROVE, "") } returns Result.Error("INVALID_INPUT", "Enter a reason for this decision", 400)

        val vm = vm()
        vm.onEvent(StaffReviewUiEvent.Decide(1, ReviewDecision.APPROVE))

        assertFalse(vm.uiState.value.message == null)
        assertEquals(2, vm.uiState.value.requests.size)
    }
}
