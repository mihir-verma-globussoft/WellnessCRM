package com.crm.enhance_wellness.feature.auth.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class UserSegmentTest {

    @Test
    fun `customer user type is a patient`() {
        assertEquals(UserSegment.PATIENT, UserSegment.fromUserType("CUSTOMER"))
        assertEquals(UserSegment.PATIENT, UserSegment.fromUserType("customer"))
    }

    @Test
    fun `any other user type is staff`() {
        assertEquals(UserSegment.STAFF, UserSegment.fromUserType("STAFF"))
        assertEquals(UserSegment.STAFF, UserSegment.fromUserType("OWNER"))
        assertEquals(UserSegment.STAFF, UserSegment.fromUserType("ADMIN"))
    }

    @Test
    fun `missing user type is staff so a patient is never guessed`() {
        assertEquals(UserSegment.STAFF, UserSegment.fromUserType(null))
    }

    @Test
    fun `stored segment round trips`() {
        assertEquals(UserSegment.STAFF, UserSegment.fromStored(UserSegment.STAFF.name))
        assertEquals(UserSegment.PATIENT, UserSegment.fromStored(UserSegment.PATIENT.name))
    }

    @Test
    fun `sessions saved before the staff segment existed are patients`() {
        assertEquals(UserSegment.PATIENT, UserSegment.fromStored(null))
        assertEquals(UserSegment.PATIENT, UserSegment.fromStored("garbage"))
    }
}
