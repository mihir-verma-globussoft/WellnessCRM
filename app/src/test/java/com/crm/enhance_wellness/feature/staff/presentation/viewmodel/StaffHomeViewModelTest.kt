package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceContext
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.model.GeofencePolicy
import com.crm.enhance_wellness.feature.staff.domain.usecase.ClockInUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.ClockOutUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceContextUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceHistoryUseCase
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHomeUiEvent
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
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StaffHomeViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val getContext: GetAttendanceContextUseCase = mockk()
    private val getHistory: GetAttendanceHistoryUseCase = mockk()
    private val clockIn: ClockInUseCase = mockk()
    private val clockOut: ClockOutUseCase = mockk()

    private val context = AttendanceContext("Asia/Kolkata", "2026-12-02", GeofencePolicy(false, emptyList()))
    private fun row(inAt: Long? = null, outAt: Long? = null) =
        AttendanceRecord(1, "2026-12-02", inAt, outAt, null, "PRESENT", "MANUAL")

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { getContext() } returns Result.Success(context)
        coEvery { getHistory(any(), any()) } returns Result.Success(emptyList())
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun vm() = StaffHomeViewModel(getContext, getHistory, clockIn, clockOut)

    @Test
    fun `loads context and finds no punch yet`() {
        val state = vm().uiState.value

        assertFalse(state.isLoading)
        assertNull(state.error)
        assertEquals(context, state.context)
        assertNull(state.today)
        assertFalse(state.isClockedIn)
    }

    @Test
    fun `an already open punch is shown as clocked in`() {
        coEvery { getHistory(any(), any()) } returns Result.Success(listOf(row(inAt = 1_000)))

        val state = vm().uiState.value

        assertTrue(state.isClockedIn)
        assertFalse(state.isDayComplete)
    }

    @Test
    fun `a completed day cannot be punched again`() {
        coEvery { getHistory(any(), any()) } returns Result.Success(listOf(row(inAt = 1_000, outAt = 2_000)))
        val vm = vm()

        vm.onEvent(StaffHomeUiEvent.Punch)

        assertTrue(vm.uiState.value.isDayComplete)
        coVerify(exactly = 0) { clockIn() }
        coVerify(exactly = 0) { clockOut() }
    }

    @Test
    fun `punching with no open clock in clocks in`() {
        coEvery { clockIn() } returns Result.Success(row(inAt = 5_000))
        val vm = vm()

        vm.onEvent(StaffHomeUiEvent.Punch)

        val state = vm.uiState.value
        assertTrue(state.isClockedIn)
        assertFalse(state.isPunching)
        assertEquals("Clocked in", state.message?.text)
        assertFalse(state.message!!.isError)
    }

    @Test
    fun `punching with an open clock in clocks out`() {
        coEvery { getHistory(any(), any()) } returns Result.Success(listOf(row(inAt = 1_000)))
        coEvery { clockOut() } returns Result.Success(row(inAt = 1_000, outAt = 9_000))
        val vm = vm()

        vm.onEvent(StaffHomeUiEvent.Punch)

        assertTrue(vm.uiState.value.isDayComplete)
        assertEquals("Clocked out", vm.uiState.value.message?.text)
    }

    @Test
    fun `a geofence rejection is shown as an error and the state is unchanged`() {
        coEvery { clockIn() } returns Result.Error("OUTSIDE_RADIUS", "You are 450 m from the clinic", 403)
        val vm = vm()

        vm.onEvent(StaffHomeUiEvent.Punch)

        val state = vm.uiState.value
        assertFalse(state.isClockedIn)
        assertFalse(state.isPunching)
        assertEquals("You are 450 m from the clinic", state.message?.text)
        assertTrue(state.message!!.isError)
    }

    @Test
    fun `already clocked in re-reads today instead of trusting the screen`() {
        coEvery { clockIn() } returns Result.Error("ALREADY_CLOCKED_IN", "Already clocked in for today", 409)
        val vm = vm()
        // The punch happened elsewhere (web, biometric) between the first load and the tap.
        coEvery { getHistory(any(), any()) } returns Result.Success(listOf(row(inAt = 1_000)))

        vm.onEvent(StaffHomeUiEvent.Punch)

        assertTrue(vm.uiState.value.isClockedIn)
        assertTrue(vm.uiState.value.message!!.isError)
    }

    @Test
    fun `a load failure shows the error and offers retry`() {
        coEvery { getContext() } returns Result.Error("NETWORK_ERROR", "No internet connection. Please try again.")
        val vm = vm()

        assertEquals("No internet connection. Please try again.", vm.uiState.value.error)

        coEvery { getContext() } returns Result.Success(context)
        vm.onEvent(StaffHomeUiEvent.Refresh)

        assertNull(vm.uiState.value.error)
        assertNotNull(vm.uiState.value.context)
    }

    @Test
    fun `geofence flag follows the context`() {
        coEvery { getContext() } returns Result.Success(
            context.copy(geofence = GeofencePolicy(true, emptyList())),
        )

        assertTrue(vm().uiState.value.geofenceEnabled)
    }

    @Test
    fun `denied then granted location toggles the banner state`() {
        val vm = vm()

        vm.onEvent(StaffHomeUiEvent.LocationPermissionDenied)
        assertTrue(vm.uiState.value.locationDenied)

        vm.onEvent(StaffHomeUiEvent.LocationPermissionGranted)
        assertFalse(vm.uiState.value.locationDenied)
    }

    @Test
    fun `message is cleared once shown`() {
        coEvery { clockIn() } returns Result.Success(row(inAt = 5_000))
        val vm = vm()
        vm.onEvent(StaffHomeUiEvent.Punch)

        vm.onEvent(StaffHomeUiEvent.MessageShown)

        assertNull(vm.uiState.value.message)
    }

    @Test
    fun `working summary covers the month and the last 30 days`() {
        coEvery { getHistory(any(), any()) } returns Result.Success(
            listOf(
                AttendanceRecord(1, "2026-12-02", 1L, 2L, 480, "PRESENT", "MANUAL"),
                AttendanceRecord(2, "2026-11-20", 1L, 2L, 300, "PRESENT", "MANUAL"),
            ),
        )

        val summary = vm().uiState.value.summary

        assertEquals(480, summary.monthMinutes)
        assertEquals(780, summary.last30DaysMinutes)
        assertEquals(390, summary.averageMinutesPerDay)
    }

    @Test
    fun `a punch updates the summary without another request`() {
        coEvery { getHistory(any(), any()) } returns Result.Success(listOf(row(inAt = 1_000)))
        coEvery { clockOut() } returns Result.Success(
            AttendanceRecord(1, "2026-12-02", 1_000, 2_000, 120, "PRESENT", "MANUAL"),
        )
        val vm = vm()

        vm.onEvent(StaffHomeUiEvent.Punch)

        assertEquals(120, vm.uiState.value.summary.monthMinutes)
        coVerify(exactly = 1) { getHistory(any(), any()) }
    }

    @Test
    fun `history window reaches back a month so one call feeds both today and the summary`() {
        vm()

        val from = java.time.LocalDate.now().minusDays(31).toString()
        coVerify { getHistory(from, java.time.LocalDate.now().plusDays(1).toString()) }
    }
}
