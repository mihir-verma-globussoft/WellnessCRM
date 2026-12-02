package com.crm.enhance_wellness.feature.auth.domain.model

/** Thrown by the repository when login matches accounts in more than one tenant. */
class TenantSelectionRequiredException(val tenants: List<TenantOption>) :
    Exception("Select the organization you want to access")
