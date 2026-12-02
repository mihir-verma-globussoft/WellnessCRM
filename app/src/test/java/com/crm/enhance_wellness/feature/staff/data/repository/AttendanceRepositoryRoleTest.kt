package com.crm.enhance_wellness.feature.staff.data.repository

import com.crm.enhance_wellness.core.network.TokenManager
import com.crm.enhance_wellness.core.network.WellnessApiService
import com.crm.enhance_wellness.feature.staff.domain.model.StaffRole
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Base64

class AttendanceRepositoryRoleTest {

    private val tokenManager: TokenManager = mockk()
    private val repository = AttendanceRepositoryImpl(mockk<WellnessApiService>(), tokenManager)

    private fun jwt(payloadJson: String): String {
        val enc = Base64.getUrlEncoder().withoutPadding()
        return "${enc.encodeToString("""{"alg":"HS256"}""".toByteArray())}." +
            "${enc.encodeToString(payloadJson.toByteArray())}.signature"
    }

    @Test
    fun `reads the role claim from the token`() = runTest {
        coEvery { tokenManager.getToken() } returns jwt("""{"userId":1,"tenantId":2,"userType":"STAFF","role":"ADMIN"}""")

        assertEquals(StaffRole.ADMIN, repository.getRole())
    }

    @Test
    fun `a manager token is a manager`() = runTest {
        coEvery { tokenManager.getToken() } returns jwt("""{"role":"MANAGER"}""")

        assertEquals(StaffRole.MANAGER, repository.getRole())
    }

    @Test
    fun `a missing role claim is plain staff`() = runTest {
        coEvery { tokenManager.getToken() } returns jwt("""{"userId":1}""")

        assertEquals(StaffRole.STAFF, repository.getRole())
    }

    @Test
    fun `no token or a garbled token never grants extra access`() = runTest {
        coEvery { tokenManager.getToken() } returns null
        assertEquals(StaffRole.STAFF, repository.getRole())

        coEvery { tokenManager.getToken() } returns "not-a-jwt"
        assertEquals(StaffRole.STAFF, repository.getRole())

        coEvery { tokenManager.getToken() } returns "a.!!!.c"
        assertEquals(StaffRole.STAFF, repository.getRole())
    }
}
