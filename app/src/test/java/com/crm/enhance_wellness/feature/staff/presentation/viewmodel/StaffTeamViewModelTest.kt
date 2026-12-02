package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.StaffSummary
import com.crm.enhance_wellness.feature.staff.domain.model.TeamSummary
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetTeamSummaryUseCase
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamEffect
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamUiEvent
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class StaffTeamViewModelTest {

    private val getSummary: GetTeamSummaryUseCase = mockk()
    private val summary = TeamSummary(
        totalRows = 2, present = 2, absent = 0, early = 1, onTime = 1, late = 0, halfDay = 0, totalMinutes = 960,
        staff = listOf(StaffSummary(7, "Asha", "a@x.com", 2, 960, 0, 0, 1)),
    )

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { getSummary(any(), any()) } returns Result.Success(summary)
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads the last 30 days by default like the web page`() {
        val state = StaffTeamViewModel(getSummary).uiState.value
        val today = LocalDate.now()

        assertFalse(state.isLoading)
        assertEquals(summary, state.summary)
        assertEquals(today.minusDays(30).toString(), state.from)
        assertEquals(today.toString(), state.to)
    }

    @Test
    fun `picking a range reloads for those dates`() {
        val vm = StaffTeamViewModel(getSummary)

        vm.onEvent(StaffTeamUiEvent.RangeSelected("2026-11-01", "2026-11-30"))

        assertEquals("2026-11-01", vm.uiState.value.from)
        coVerify { getSummary("2026-11-01", "2026-11-30") }
    }

    @Test
    fun `a failed load shows the error and keeps retry possible`() {
        coEvery { getSummary(any(), any()) } returns Result.Error("FORBIDDEN", "Insufficient role", 403)

        val state = StaffTeamViewModel(getSummary).uiState.value

        assertEquals("Insufficient role", state.error)
        assertFalse(state.isLoading)
    }

    @Test
    fun `export emits the csv for the period on screen`() = runTest {
        val vm = StaffTeamViewModel(getSummary)
        vm.onEvent(StaffTeamUiEvent.RangeSelected("2026-11-01", "2026-11-30"))

        vm.onEvent(StaffTeamUiEvent.Export)

        val effect = vm.effects.first() as StaffTeamEffect.ShareCsv
        assertEquals("payroll-2026-11-01-to-2026-11-30.csv", effect.fileName)
        assertEquals("User ID,Days,Minutes,Late,Absent,Leaves\n7,2,960,0,0,1", effect.content)
        assertFalse(vm.uiState.value.isExporting)
    }

    @Test
    fun `a failed export reports the error and shares nothing`() {
        val vm = StaffTeamViewModel(getSummary)
        coEvery { getSummary(any(), any()) } returns Result.Error("NETWORK_ERROR", "No internet connection. Please try again.")

        vm.onEvent(StaffTeamUiEvent.Export)

        val message = vm.uiState.value.message
        assertTrue(message?.isError == true)
        assertFalse(vm.uiState.value.isExporting)
    }
}
