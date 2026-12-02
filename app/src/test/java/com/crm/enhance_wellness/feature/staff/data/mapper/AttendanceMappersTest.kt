package com.crm.enhance_wellness.feature.staff.data.mapper

import com.crm.enhance_wellness.feature.staff.data.remote.dto.AttendanceContextDto
import com.crm.enhance_wellness.feature.staff.data.remote.dto.AttendanceDto
import com.crm.enhance_wellness.feature.staff.data.remote.dto.GeofenceDto
import com.crm.enhance_wellness.feature.staff.data.remote.dto.GeofenceLocationDto
import com.crm.enhance_wellness.feature.staff.data.remote.dto.RegularizationDto
import com.crm.enhance_wellness.feature.staff.domain.model.PunchLocation
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationStatus
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AttendanceMappersTest {

    @Test
    fun `attendance row maps date and punch times`() {
        val record = AttendanceDto(
            id = 5,
            date = "2026-12-02T00:00:00.000Z",
            clockInAt = "2026-12-02T04:00:00.000Z",
            clockOutAt = "2026-12-02T12:30:00.000Z",
            totalMinutes = 510,
            status = "PRESENT",
            source = "MANUAL",
        ).toDomain()

        assertEquals("2026-12-02", record.date)
        assertTrue(record.isClockedIn)
        assertTrue(record.isClockedOut)
        assertEquals(510 * 60_000L, record.clockOutAt!! - record.clockInAt!! )
        assertEquals(510, record.totalMinutes)
    }

    @Test
    fun `an open punch has no clock out`() {
        val record = AttendanceDto(1, "2026-12-02T00:00:00.000Z", "2026-12-02T04:00:00.000Z").toDomain()

        assertTrue(record.isClockedIn)
        assertFalse(record.isClockedOut)
        assertNull(record.clockOutAt)
        assertEquals("PRESENT", record.status)
        assertEquals("MANUAL", record.source)
    }

    @Test
    fun `context without geofence info means geofencing is off`() {
        val context = AttendanceContextDto(
            vertical = "wellness", attendanceTimezone = "Asia/Kolkata", attendanceDate = "2026-12-02",
        ).toDomain()

        assertFalse(context.geofence.enabled)
        assertEquals("Asia/Kolkata", context.timezone)
        assertEquals("2026-12-02", context.today)
    }

    @Test
    fun `context maps geofence locations`() {
        val context = AttendanceContextDto(
            attendanceTimezone = "Asia/Kolkata",
            attendanceDate = "2026-12-02",
            geofence = GeofenceDto(true, listOf(GeofenceLocationDto(3, "Indiranagar", 150), GeofenceLocationDto(4, null, null))),
        ).toDomain()

        assertTrue(context.geofence.enabled)
        assertEquals(listOf("Indiranagar", "Clinic"), context.geofence.locations.map { it.name })
        assertEquals(150, context.geofence.locations.first().radiusMeters)
        assertNull(context.geofence.locations.last().radiusMeters)
    }

    @Test
    fun `punch request carries the fix, or nothing`() {
        val withFix = PunchLocation(12.97, 77.59, 9.5).toRequest()
        assertEquals(12.97, withFix.latitude)
        assertEquals(77.59, withFix.longitude)
        assertEquals(9.5, withFix.accuracy)

        val without = (null as PunchLocation?).toRequest()
        assertNull(without.latitude)
        assertNull(without.longitude)
        assertNull(without.accuracy)
    }

    @Test
    fun `regularization maps status case-insensitively and tolerates unknown values`() {
        fun dto(status: String?) = RegularizationDto(
            1, "2026-12-01T00:00:00.000Z", "2026-12-01T04:00:00.000Z", "2026-12-01T12:00:00.000Z", "why", status,
        )

        assertEquals(RegularizationStatus.PENDING, dto("PENDING").toDomain().status)
        assertEquals(RegularizationStatus.APPROVED, dto("approved").toDomain().status)
        assertEquals(RegularizationStatus.REJECTED, dto("REJECTED").toDomain().status)
        assertEquals(RegularizationStatus.UNKNOWN, dto("SOMETHING_NEW").toDomain().status)
        assertEquals(RegularizationStatus.UNKNOWN, dto(null).toDomain().status)
        assertNotNull(dto("PENDING").toDomain().requestedCheckInAt)
        assertEquals("2026-12-01", dto("PENDING").toDomain().date)
    }
}
