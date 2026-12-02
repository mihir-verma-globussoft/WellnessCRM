package com.crm.enhance_wellness.feature.auth.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.auth.domain.model.LoginOutcome
import com.crm.enhance_wellness.feature.auth.domain.model.Patient
import com.crm.enhance_wellness.feature.auth.domain.model.TenantOption
import com.crm.enhance_wellness.feature.auth.domain.model.TenantSelectionRequiredException
import com.crm.enhance_wellness.feature.auth.domain.repository.AuthRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class LoginUseCaseTest {

    private lateinit var repository: AuthRepository
    private lateinit var useCase: LoginUseCase

    private val fakePatient = Patient(userId = 1, name = "Priya", email = "priya@example.com")

    @BeforeEach
    fun setUp() {
        repository = mockk()
        useCase = LoginUseCase(repository)
    }

    @Test
    fun `returns Success with patient on successful login`() = runTest {
        coEvery { repository.login("priya@example.com", "secret123", null) } returns fakePatient

        val result = useCase("priya@example.com", "secret123")

        assertTrue(result is Result.Success)
        assertEquals(LoginOutcome.SignedIn(fakePatient), (result as Result.Success).data)
    }

    @Test
    fun `returns INVALID_CREDENTIALS on 401`() = runTest {
        val response = Response.error<Patient>(401, "".toResponseBody())
        coEvery { repository.login(any(), any(), any()) } throws HttpException(response)

        val result = useCase("priya@example.com", "wrongpassword")

        assertTrue(result is Result.Error)
        assertEquals("INVALID_CREDENTIALS", (result as Result.Error).code)
    }

    @Test
    fun `returns INVALID_INPUT on 400`() = runTest {
        val response = Response.error<Patient>(400, "".toResponseBody())
        coEvery { repository.login(any(), any(), any()) } throws HttpException(response)

        val result = useCase("", "")

        assertTrue(result is Result.Error)
        assertEquals("INVALID_INPUT", (result as Result.Error).code)
    }

    @Test
    fun `returns NETWORK_ERROR on IOException`() = runTest {
        coEvery { repository.login(any(), any(), any()) } throws IOException()

        val result = useCase("priya@example.com", "secret123")

        assertTrue(result is Result.Error)
        assertEquals("NETWORK_ERROR", (result as Result.Error).code)
    }

    @Test
    fun `returns TenantSelectionRequired outcome when email exists in several tenants`() = runTest {
        val options = listOf(TenantOption(1, "Clinic A", "a"), TenantOption(2, "Clinic B", null))
        coEvery { repository.login(any(), any(), null) } throws TenantSelectionRequiredException(options)

        val result = useCase("priya@example.com", "secret123")

        assertTrue(result is Result.Success)
        assertEquals(LoginOutcome.TenantSelectionRequired(options), (result as Result.Success).data)
    }

    @Test
    fun `forwards the chosen tenant id to the repository`() = runTest {
        coEvery { repository.login("priya@example.com", "secret123", 2) } returns fakePatient

        val result = useCase("priya@example.com", "secret123", tenantId = 2)

        assertEquals(LoginOutcome.SignedIn(fakePatient), (result as Result.Success).data)
    }
}
