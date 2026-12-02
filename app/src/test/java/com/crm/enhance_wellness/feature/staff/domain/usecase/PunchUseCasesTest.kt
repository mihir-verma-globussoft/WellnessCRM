package com.crm.enhance_wellness.feature.staff.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceApiException
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.model.PunchLocation
import com.crm.enhance_wellness.feature.staff.domain.repository.AttendanceRepository
import com.crm.enhance_wellness.feature.staff.domain.repository.LocationProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.IOException

class PunchUseCasesTest {

    private lateinit var repository: AttendanceRepository
    private lateinit var location: LocationProvider
    private lateinit var clockIn: ClockInUseCase
    private lateinit var clockOut: ClockOutUseCase

    private val record = AttendanceRecord(1, "2026-12-02", 1_000L, null, null, "PRESENT", "MANUAL")
    private val fix = PunchLocation(12.9, 77.6, 8.0)

    @BeforeEach
    fun setUp() {
        repository = mockk()
        location = mockk()
        clockIn = ClockInUseCase(repository, location)
        clockOut = ClockOutUseCase(repository, location)
    }

    @Test
    fun `clock in sends the current location`() = runTest {
        coEvery { location.currentLocation() } returns fix
        coEvery { repository.clockIn(fix) } returns record

        val result = clockIn()

        assertEquals(record, (result as Result.Success).data)
        coVerify { repository.clockIn(fix) }
    }

    @Test
    fun `clock in still goes ahead without a location`() = runTest {
        coEvery { location.currentLocation() } returns null
        coEvery { repository.clockIn(null) } returns record

        assertTrue(clockIn() is Result.Success)
    }

    @Test
    fun `backend code and message are kept for already clocked in`() = runTest {
        coEvery { location.currentLocation() } returns null
        coEvery { repository.clockIn(null) } throws
            AttendanceApiException("ALREADY_CLOCKED_IN", "Already clocked in for today", 409)

        val error = clockIn() as Result.Error

        assertEquals("ALREADY_CLOCKED_IN", error.code)
        assertEquals("Already clocked in for today", error.message)
        assertEquals(409, error.httpStatus)
    }

    @Test
    fun `geofence rejection keeps the backend message`() = runTest {
        coEvery { location.currentLocation() } returns fix
        coEvery { repository.clockIn(fix) } throws
            AttendanceApiException("OUTSIDE_RADIUS", "You are 450 m from Indiranagar", 403)

        val error = clockIn() as Result.Error

        assertEquals("OUTSIDE_RADIUS", error.code)
        assertEquals("You are 450 m from Indiranagar", error.message)
    }

    @Test
    fun `a 401 becomes UNAUTHORIZED`() = runTest {
        coEvery { location.currentLocation() } returns null
        coEvery { repository.clockOut(null) } throws AttendanceApiException(null, "Unauthorized", 401)

        assertEquals("UNAUTHORIZED", (clockOut() as Result.Error).code)
    }

    @Test
    fun `no open clock in is reported on clock out`() = runTest {
        coEvery { location.currentLocation() } returns null
        coEvery { repository.clockOut(null) } throws
            AttendanceApiException("NO_OPEN_CLOCK_IN", "No open clock-in for today. Punch In first.", 409)

        assertEquals("NO_OPEN_CLOCK_IN", (clockOut() as Result.Error).code)
    }

    @Test
    fun `offline is a network error`() = runTest {
        coEvery { location.currentLocation() } returns null
        coEvery { repository.clockIn(null) } throws IOException()

        assertEquals("NETWORK_ERROR", (clockIn() as Result.Error).code)
    }

    @Test
    fun `an error without a backend code falls back to the http status`() = runTest {
        coEvery { location.currentLocation() } returns null
        coEvery { repository.clockIn(null) } throws AttendanceApiException(null, "Failed to clock in", 500)

        assertEquals("HTTP_500", (clockIn() as Result.Error).code)
    }
}
