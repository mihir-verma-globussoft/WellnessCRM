package com.crm.enhance_wellness.feature.auth.domain.model

/** An organisation an email address can sign in to, offered when it exists in several tenants. */
data class TenantOption(
    val id: Int,
    val name: String,
    val slug: String?,
)
