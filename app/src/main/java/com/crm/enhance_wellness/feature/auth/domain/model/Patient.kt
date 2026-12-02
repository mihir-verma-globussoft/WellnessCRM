package com.crm.enhance_wellness.feature.auth.domain.model

data class Patient(
    val userId: Int,
    val name: String,
    val email: String,
    // Despite the name, this is the result of any successful login. Staff accounts reuse it
    // so the existing login flow needs no parallel model; the segment says which they are.
    val segment: UserSegment = UserSegment.PATIENT,
)
