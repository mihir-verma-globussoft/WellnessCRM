package com.crm.enhance_wellness.feature.auth.data.repository

import com.crm.enhance_wellness.BuildConfig
import com.crm.enhance_wellness.core.network.WellnessApiService
import com.crm.enhance_wellness.core.storage.DataStoreManager
import com.crm.enhance_wellness.core.storage.EncryptedPrefsManager
import com.crm.enhance_wellness.feature.auth.data.mapper.toDomain
import com.crm.enhance_wellness.feature.auth.data.mapper.toPatient
import com.crm.enhance_wellness.feature.auth.data.remote.dto.CheckEmailRequestDto
import com.crm.enhance_wellness.feature.auth.data.remote.dto.EmailOtpRequestDto
import com.crm.enhance_wellness.feature.auth.data.remote.dto.EmailOtpVerifyRequestDto
import com.crm.enhance_wellness.feature.auth.domain.model.EmailAlreadyRegisteredException
import com.crm.enhance_wellness.feature.auth.data.remote.dto.LoginRequestDto
import com.crm.enhance_wellness.feature.auth.data.remote.dto.RegisterRequestDto
import com.crm.enhance_wellness.feature.auth.data.remote.dto.TenantSummaryDto
import com.crm.enhance_wellness.feature.auth.domain.model.Patient
import com.crm.enhance_wellness.feature.auth.domain.model.PatientPermissions
import com.crm.enhance_wellness.feature.auth.domain.model.TenantBranding
import com.crm.enhance_wellness.feature.auth.domain.model.TenantOption
import com.crm.enhance_wellness.feature.auth.domain.model.TenantSelectionRequiredException
import com.crm.enhance_wellness.feature.auth.domain.model.UserSegment
import com.crm.enhance_wellness.feature.auth.domain.repository.AuthRepository
import okhttp3.Cache
import org.json.JSONObject
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val api: WellnessApiService,
    private val dataStore: DataStoreManager,
    private val encryptedPrefs: EncryptedPrefsManager,
    private val httpCache: Cache,
) : AuthRepository {

    override suspend fun getTenantBranding(slug: String): TenantBranding {
        val response = api.getTenantBranding(slug)
        if (!response.isSuccessful) throw HttpException(response)
        return response.body()!!.tenant.toDomain()
    }

    override suspend fun login(email: String, password: String, tenantId: Int?): Patient {
        val response = api.login(LoginRequestDto(email = email, password = password, loginTenantId = tenantId))
        if (!response.isSuccessful) {
            if (response.code() == HTTP_CONFLICT) {
                parseTenantChoices(response.errorBody()?.string())?.let {
                    throw TenantSelectionRequiredException(it)
                }
            }
            throw HttpException(response)
        }
        val body = response.body()!!
        val patient = body.toPatient()
        // Segment before token: observers treat "token present" as "signed in", and a missing
        // segment reads as PATIENT, so the other order briefly made a staff session look like
        // a patient and fired patient-only calls that 403.
        dataStore.saveUserSegment(patient.segment.name)
        dataStore.saveToken(body.token)
        applyTenantFromAuthResponse(body.tenant)
        encryptedPrefs.saveUserInfo(patient.userId, patient.name, patient.email)
        // Staff accounts have no Patient row, so GET /portal/me would 403 for them.
        if (patient.segment == UserSegment.PATIENT) fetchAndSavePatientId()
        return patient
    }

    override suspend fun sendRegisterOtp(email: String) {
        val check = api.checkEmail(CheckEmailRequestDto(email, resolveRegistrationTenantId()))
        if (!check.isSuccessful) throw HttpException(check)
        if (check.body()?.exists == true) throw EmailAlreadyRegisteredException()
        val sent = api.requestEmailOtp(EmailOtpRequestDto(email))
        if (!sent.isSuccessful) throw HttpException(sent)
    }

    override suspend fun register(email: String, password: String, name: String, otp: String): Patient {
        val verify = api.verifyEmailOtp(EmailOtpVerifyRequestDto(email, otp))
        if (!verify.isSuccessful) throw HttpException(verify)
        val token = verify.body()?.verificationToken ?: throw HttpException(verify)
        val response = api.registerCustomer(
            RegisterRequestDto(
                email = email,
                password = password,
                name = name,
                registrationTenantId = resolveRegistrationTenantId(),
                verificationToken = token,
            )
        )
        if (!response.isSuccessful) throw HttpException(response)
        val body = response.body()!!
        val patient = body.toPatient()
        dataStore.saveUserSegment(UserSegment.PATIENT.name)
        dataStore.saveToken(body.token)
        applyTenantFromAuthResponse(body.tenant)
        encryptedPrefs.saveUserInfo(patient.userId, patient.name, patient.email)
        fetchAndSavePatientId()
        return patient
    }

    /**
     * Overwrite the branding Splash guessed from [BuildConfig.TENANT_SLUG] with the tenant
     * the account actually belongs to.
     *
     * Splash has to resolve branding before anyone has logged in, so it can only use the
     * build's configured slug. For a patient whose clinic differs from that slug, the
     * result was the wrong clinic name and colour on every screen. Login/register is the
     * first point at which the real tenant is known, so it wins here.
     */
    private suspend fun applyTenantFromAuthResponse(tenant: TenantSummaryDto?) {
        val branding = tenant?.toDomain() ?: return
        dataStore.saveTenantBranding(
            brandColor = branding.brandColor ?: DEFAULT_BRAND_COLOR,
            clinicName = branding.name,
            logoUrl = branding.logoUrl,
        )
        dataStore.saveTenantId(branding.id)
    }

    /**
     * Registration happens before any tenant is known for the user, so it must use the
     * tenant this build is configured for. Prefer the id Splash resolved from
     * [BuildConfig.TENANT_SLUG] over [BuildConfig.TENANT_ID]: the two are set independently
     * in build.gradle.kts and can drift, and the slug is the one that was actually verified
     * against the backend.
     */
    // Registration always targets tenant 1, per backend requirement.
    private fun resolveRegistrationTenantId(): Int = 1

    // GET /portal/me after login to cache the patient-row ID.
    // Required for loyalty/{patientId}, patients/{patientId}/wallet, etc.
    // Non-fatal: if it fails the patientId will be fetched lazily when first needed.
    private suspend fun fetchAndSavePatientId() {
        runCatching { api.getProfile() }
            .getOrNull()
            ?.body()
            ?.id
            ?.let { encryptedPrefs.savePatientId(it) }
    }

    override suspend fun logout() {
        dataStore.clearAll()
        encryptedPrefs.clear()
        // The catalogue HTTP cache is keyed by URL, not by account. Without this, signing
        // in as a patient of a different tenant on the same device could serve the previous
        // tenant's services and plans until the entries aged out.
        runCatching { httpCache.evictAll() }
    }

    override suspend fun hasValidToken(): Boolean = dataStore.getToken() != null

    override suspend fun getPatientPermissions(): PatientPermissions {
        val response = api.getPatientPermissions()
        if (!response.isSuccessful) throw HttpException(response)
        return PatientPermissions(response.body()!!.permissions.toSet())
    }

    override suspend fun isSmsAvailable(): Boolean {
        return runCatching { api.getPortalHealth() }
            .getOrNull()
            ?.body()
            ?.smsConfigured
            ?: true
    }

    /**
     * The 409 body for an email that exists in several tenants:
     * `{ "code": "TENANT_SELECTION_REQUIRED", "tenants": [{ "id", "name", "slug" }] }`.
     * Returns null for any other 409 so it is reported as an ordinary HTTP error.
     */
    private fun parseTenantChoices(rawBody: String?): List<TenantOption>? = runCatching {
        val json = JSONObject(rawBody ?: return null)
        if (json.optString("code") != "TENANT_SELECTION_REQUIRED") return null
        val array = json.getJSONArray("tenants")
        (0 until array.length()).map { i ->
            val item = array.getJSONObject(i)
            TenantOption(
                id = item.getInt("id"),
                name = item.optString("name").ifBlank { "Organization ${item.getInt("id")}" },
                slug = item.optString("slug").takeIf { it.isNotBlank() && it != "null" },
            )
        }
    }.getOrNull()?.takeIf { it.isNotEmpty() }

    private companion object {
        const val DEFAULT_BRAND_COLOR = "#8A6D23"
        const val HTTP_CONFLICT = 409
    }
}
