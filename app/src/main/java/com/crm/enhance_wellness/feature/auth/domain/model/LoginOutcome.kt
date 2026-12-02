package com.crm.enhance_wellness.feature.auth.domain.model

/**
 * Result of a login attempt that did not fail. Needing to pick an organisation is a normal
 * branch, not an error: the same email and password can belong to accounts in several
 * clinics, and the backend refuses to guess which one is meant.
 */
sealed class LoginOutcome {
    data class SignedIn(val patient: Patient) : LoginOutcome()
    data class TenantSelectionRequired(val tenants: List<TenantOption>) : LoginOutcome()
}
