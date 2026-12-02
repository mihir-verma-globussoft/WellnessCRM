package com.crm.enhance_wellness.feature.auth.presentation.state

import com.crm.enhance_wellness.feature.auth.domain.model.TenantOption

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val smsUnavailable: Boolean = false,
    val smsBannerDismissed: Boolean = false,
    // Non-empty while the user must choose which organisation to sign in to.
    val tenantOptions: List<TenantOption> = emptyList(),
)

sealed class LoginUiEvent {
    data class EmailChanged(val email: String) : LoginUiEvent()
    data class PasswordChanged(val password: String) : LoginUiEvent()
    object TogglePasswordVisibility : LoginUiEvent()
    object Submit : LoginUiEvent()
    object NavigateToRegister : LoginUiEvent()
    object DismissSmsBanner : LoginUiEvent()
    data class TenantSelected(val tenantId: Int) : LoginUiEvent()
    object DismissTenantPicker : LoginUiEvent()
}
