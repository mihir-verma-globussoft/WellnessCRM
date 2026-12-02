package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceContext
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.model.GeofencePolicy
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.IOException

class HistoryUseCasesTest {

    private val repository: AttendanceRepository = mockk()

    private fun row(date: String) = AttendanceRecord(1, date, null, null, null, "PRESENT", "MANUAL")

    @Test
    fun `history is returned newest first`() = runTest {
        coEvery { repository.getHistory("2026-11-01", "2026-12-02") } returns
            listOf(row("2026-11-03"), row("2026-12-01"), row("2026-11-20"))

        val result = GetAttendanceHistoryUseCase(repository)("2026-11-01", "2026-12-02")

        assertEquals(
            listOf("2026-12-01", "2026-11-20", "2026-11-03"),
            (result as Result.Success).data.map { it.date },
        )
    }

    @Test
    fun `history offline is a network error`() = runTest {
        coEvery { repository.getHistory(any(), any()) } throws IOException()

        assertEquals("NETWORK_ERROR", (GetAttendanceHistoryUseCase(repository)("a", "b") as Result.Error).code)
    }

    @Test
    fun `context is passed through`() = runTest {
        val context = AttendanceContext("Asia/Kolkata", "2026-12-02", GeofencePolicy(false, emptyList()))
        coEvery { repository.getContext() } returns context

        assertEquals(context, (GetAttendanceContextUseCase(repository)() as Result.Success).data)
    }

    @Test
    fun `regularizations offline is a network error`() = runTest {
        coEvery { repository.getRegularizations() } throws IOException()

        assertEquals("NETWORK_ERROR", (GetMyRegularizationsUseCase(repository)() as Result.Error).code)
    }
}
