package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceContext
import com.crm.enhance_wellness.feature.staff.domain.model.GeofencePolicy
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationStatus
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceContextUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetMyRegularizationsUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.SubmitRegularizationUseCase
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffRegularizationUiEvent
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StaffRegularizationViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val getContext: GetAttendanceContextUseCase = mockk()
    private val getRequests: GetMyRegularizationsUseCase = mockk()
    private val submit: SubmitRegularizationUseCase = mockk()

    private val context = AttendanceContext("Asia/Kolkata", "2026-12-02", GeofencePolicy(false, emptyList()))
    private val existing = RegularizationRequest(1, "2026-11-30", 1L, 2L, "old", RegularizationStatus.APPROVED, null)
    private val created = RegularizationRequest(2, "2026-12-01", 3L, 4L, "new", RegularizationStatus.PENDING, null)

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { getContext() } returns Result.Success(context)
        coEvery { getRequests() } returns Result.Success(listOf(existing))
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(args: Map<String, String> = emptyMap()) =
        StaffRegularizationViewModel(getContext, getRequests, submit, SavedStateHandle(args))

    private fun StaffRegularizationViewModel.fillForm() {
        onEvent(StaffRegularizationUiEvent.OpenForm)
        onEvent(StaffRegularizationUiEvent.DateChanged("2026-12-01"))
        onEvent(StaffRegularizationUiEvent.CheckInChanged("09:30"))
        onEvent(StaffRegularizationUiEvent.CheckOutChanged("18:00"))
        onEvent(StaffRegularizationUiEvent.ReasonChanged("Forgot to punch"))
    }

    @Test
    fun `loads existing requests`() {
        val state = vm().uiState.value

        assertFalse(state.isLoading)
        assertEquals(listOf(existing), state.requests)
    }

    @Test
    fun `opening the form defaults the date to clinic today`() {
        val vm = vm()

        vm.onEvent(StaffRegularizationUiEvent.OpenForm)

        assertEquals("2026-12-02", vm.uiState.value.form?.date)
    }

    @Test
    fun `successful submit closes the form and adds the request first`() {
        coEvery { submit(any(), "2026-12-02") } returns Result.Success(created)
        val vm = vm()
        vm.fillForm()

        vm.onEvent(StaffRegularizationUiEvent.Submit)

        val state = vm.uiState.value
        assertNull(state.form)
        assertFalse(state.isSubmitting)
        assertEquals(listOf(created, existing), state.requests)
        assertEquals("Request submitted", state.message?.text)
    }

    @Test
    fun `a failed submit keeps the form open with the error`() {
        coEvery { submit(any(), any()) } returns Result.Error(
            "ATTENDANCE_REGULARIZATION_ALREADY_PENDING",
            "A regularisation request is already pending for this date",
            409,
        )
        val vm = vm()
        vm.fillForm()

        vm.onEvent(StaffRegularizationUiEvent.Submit)

        val state = vm.uiState.value
        assertNotNull(state.form)
        assertEquals("A regularisation request is already pending for this date", state.form?.error)
        assertEquals(listOf(existing), state.requests)
        assertFalse(state.isSubmitting)
    }

    @Test
    fun `editing a field clears the previous error`() {
        coEvery { submit(any(), any()) } returns Result.Error("INVALID_INPUT", "Enter a reason", 400)
        val vm = vm()
        vm.fillForm()
        vm.onEvent(StaffRegularizationUiEvent.Submit)

        vm.onEvent(StaffRegularizationUiEvent.ReasonChanged("Because"))

        assertNull(vm.uiState.value.form?.error)
    }

    @Test
    fun `cancelling closes the form without submitting`() {
        val vm = vm()
        vm.fillForm()

        vm.onEvent(StaffRegularizationUiEvent.CloseForm)

        assertNull(vm.uiState.value.form)
    }

    @Test
    fun `a load failure is shown`() {
        coEvery { getRequests() } returns Result.Error("NETWORK_ERROR", "No internet connection. Please try again.")

        assertEquals("No internet connection. Please try again.", vm().uiState.value.error)
    }

    @Test
    fun `opened from a history row the form is prefilled in clinic time`() {
        // 2026-12-01 09:30 and 18:00 in Asia/Kolkata (UTC+5:30) = 04:00 and 12:30 UTC.
        val checkIn = java.time.Instant.parse("2026-12-01T04:00:00Z").toEpochMilli()
        val checkOut = java.time.Instant.parse("2026-12-01T12:30:00Z").toEpochMilli()

        val form = vm(mapOf("date" to "2026-12-01", "checkIn" to "$checkIn", "checkOut" to "$checkOut")).uiState.value.form

        assertNotNull(form)
        assertEquals("2026-12-01", form!!.date)
        assertEquals("09:30", form.checkInTime)
        assertEquals("18:00", form.checkOutTime)
        assertFalse(form.checkOutNextDay)
    }

    @Test
    fun `a prefilled overnight row turns on the next day switch`() {
        val checkIn = java.time.Instant.parse("2026-12-01T16:30:00Z").toEpochMilli() // 22:00 IST
        val checkOut = java.time.Instant.parse("2026-12-01T23:30:00Z").toEpochMilli() // 05:00 IST next day

        val form = vm(mapOf("date" to "2026-12-01", "checkIn" to "$checkIn", "checkOut" to "$checkOut")).uiState.value.form

        assertEquals(true, form?.checkOutNextDay)
    }

    @Test
    fun `no arguments means no form until asked for`() {
        assertNull(vm(mapOf("date" to "", "checkIn" to "", "checkOut" to "")).uiState.value.form)
    }

    @Test
    fun `the next day switch sends the following day as check out date`() {
        val slot = io.mockk.slot<com.crm.enhance_wellness.feature.staff.domain.model.RegularizationDraft>()
        coEvery { submit(capture(slot), any()) } returns Result.Success(created)
        val vm = vm()
        vm.fillForm()
        vm.onEvent(StaffRegularizationUiEvent.CheckOutNextDayChanged(true))

        vm.onEvent(StaffRegularizationUiEvent.Submit)

        assertEquals("2026-12-01", slot.captured.date)
        assertEquals("2026-12-02", slot.captured.checkOutDate)
    }
}
