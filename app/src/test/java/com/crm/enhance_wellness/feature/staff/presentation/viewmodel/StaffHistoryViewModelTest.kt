package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceContext
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRange
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.model.GeofencePolicy
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceContextUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceHistoryUseCase
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHistoryUiEvent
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
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StaffHistoryViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val getContext: GetAttendanceContextUseCase = mockk()
    private val getHistory: GetAttendanceHistoryUseCase = mockk()

    private val context = AttendanceContext("Asia/Kolkata", "2026-12-02", GeofencePolicy(false, emptyList()))
    private val record = AttendanceRecord(1, "2026-12-01", 1L, 2L, 480, "PRESENT", "MANUAL")

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { getContext() } returns Result.Success(context)
        coEvery { getHistory(any(), any()) } returns Result.Success(listOf(record))
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun vm() = StaffHistoryViewModel(getContext, getHistory)

    @Test
    fun `defaults to the last 30 days ending on clinic today`() {
        val state = vm().uiState.value

        assertFalse(state.isLoading)
        assertEquals(listOf(record), state.records)
        assertEquals("Asia/Kolkata", state.timezone)
        coVerify { getHistory("2026-11-03", "2026-12-02") }
    }

    @Test
    fun `changing the range reloads without asking for the context again`() {
        val vm = vm()

        vm.onEvent(StaffHistoryUiEvent.RangeSelected(AttendanceRange.LAST_7_DAYS))

        assertEquals(AttendanceRange.LAST_7_DAYS, vm.uiState.value.range)
        coVerify { getHistory("2026-11-26", "2026-12-02") }
        coVerify(exactly = 1) { getContext() }
    }

    @Test
    fun `a context failure is shown`() {
        coEvery { getContext() } returns Result.Error("NETWORK_ERROR", "No internet connection. Please try again.")

        assertEquals("No internet connection. Please try again.", vm().uiState.value.error)
    }

    @Test
    fun `a history failure is shown and retry recovers`() {
        coEvery { getHistory(any(), any()) } returns Result.Error("HTTP_500", "Failed to load attendance history", 500)
        val vm = vm()
        assertEquals("Failed to load attendance history", vm.uiState.value.error)

        coEvery { getHistory(any(), any()) } returns Result.Success(listOf(record))
        vm.onEvent(StaffHistoryUiEvent.Refresh)

        assertEquals(null, vm.uiState.value.error)
        assertEquals(listOf(record), vm.uiState.value.records)
    }

    @Test
    fun `a custom range loads exactly those dates and survives refresh`() {
        val vm = vm()

        vm.onEvent(StaffHistoryUiEvent.CustomRangeSelected("2026-10-01", "2026-10-15"))
        vm.onEvent(StaffHistoryUiEvent.Refresh)

        assertEquals(AttendanceRange.CUSTOM, vm.uiState.value.range)
        assertEquals("2026-10-01", vm.uiState.value.from)
        assertEquals("2026-10-15", vm.uiState.value.to)
        coVerify(atLeast = 2) { getHistory("2026-10-01", "2026-10-15") }
    }

    @Test
    fun `choosing a preset after a custom range drops the custom window`() {
        val vm = vm()
        vm.onEvent(StaffHistoryUiEvent.CustomRangeSelected("2026-10-01", "2026-10-15"))

        vm.onEvent(StaffHistoryUiEvent.RangeSelected(AttendanceRange.LAST_7_DAYS))

        assertEquals("2026-11-26", vm.uiState.value.from)
        assertEquals("2026-12-02", vm.uiState.value.to)
    }

    @Test
    fun `clinic today is exposed so the date picker can stop there`() {
        assertEquals("2026-12-02", vm().uiState.value.today)
    }

    @Test
    fun `stats reflect the rows on screen`() {
        assertEquals(1, vm().uiState.value.stats.present)
        assertEquals(480, vm().uiState.value.stats.totalMinutes)
    }
}
