package com.crm.enhance_wellness.feature.auth.domain.model

/**
 * Which experience a signed-in account gets.
 *
 * The backend's `userType` decides it: `CUSTOMER` accounts have a Patient row and use the
 * patient portal; every other account type (STAFF, OWNER, ...) is clinic staff and gets the
 * attendance-only experience. Staff accounts have no Patient row, so every patient-portal call
 * would 403 for them.
 */
enum class UserSegment {
    PATIENT,
    STAFF;

    companion object {
        private const val CUSTOMER_USER_TYPE = "CUSTOMER"

        fun fromUserType(userType: String?): UserSegment =
            if (userType.equals(CUSTOMER_USER_TYPE, ignoreCase = true)) PATIENT else STAFF

        /**
         * Parse a stored value. A missing or unrecognised value means PATIENT: sessions saved
         * before the staff segment existed only ever belonged to patients.
         */
        fun fromStored(value: String?): UserSegment =
            entries.firstOrNull { it.name == value } ?: PATIENT
    }
}
