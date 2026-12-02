package com.crm.enhance_wellness.feature.auth.domain.usecase

import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.auth.domain.model.LoginOutcome
import com.crm.enhance_wellness.feature.auth.domain.model.TenantSelectionRequiredException
import com.crm.enhance_wellness.feature.auth.domain.repository.AuthRepository
import org.json.JSONObject
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val repository: AuthRepository,
) {
    suspend operator fun invoke(
        email: String,
        password: String,
        tenantId: Int? = null,
    ): Result<LoginOutcome> = try {
        Result.Success(LoginOutcome.SignedIn(repository.login(email, password, tenantId)))
    } catch (e: TenantSelectionRequiredException) {
        Result.Success(LoginOutcome.TenantSelectionRequired(e.tenants))
    } catch (e: HttpException) {
        val rawBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull() ?: ""
        val backendMessage = runCatching { JSONObject(rawBody).getString("error") }.getOrNull()
        when (e.code()) {
            400 -> Result.Error("INVALID_INPUT", backendMessage ?: "Email and password are required", 400)
            401 -> Result.Error("INVALID_CREDENTIALS", backendMessage ?: "Invalid email or password", 401)
            else -> Result.Error("HTTP_${e.code()}", backendMessage ?: e.message() ?: "Server error", e.code())
        }
    } catch (e: IOException) {
        Result.Error("NETWORK_ERROR", "No internet connection. Please try again.")
    } catch (e: Exception) {
        Result.Error("UNEXPECTED_ERROR", e.message ?: "An unexpected error occurred")
    }
}
