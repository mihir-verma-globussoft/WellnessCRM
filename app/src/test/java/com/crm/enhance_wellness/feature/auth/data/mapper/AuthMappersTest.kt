package com.crm.enhance_wellness.feature.auth.data.mapper

import com.crm.enhance_wellness.feature.auth.data.remote.dto.LoginResponseDto
import com.crm.enhance_wellness.feature.auth.data.remote.dto.UserSummaryDto
import com.crm.enhance_wellness.feature.auth.domain.model.UserSegment
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AuthMappersTest {

    private fun response(userType: String) = LoginResponseDto(
        token = "t",
        user = UserSummaryDto(id = 7, email = "a@b.c", name = "Name", userType = userType),
        tenant = null,
    )

    @Test
    fun `customer login maps to patient segment`() {
        assertEquals(UserSegment.PATIENT, response("CUSTOMER").toPatient().segment)
    }

    @Test
    fun `staff login maps to staff segment`() {
        val patient = response("STAFF").toPatient()
        assertEquals(UserSegment.STAFF, patient.segment)
        assertEquals(7, patient.userId)
    }
}
