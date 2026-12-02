package com.crm.enhance_wellness.core.navigation

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object Register : Screen("register")
    object Dashboard : Screen("dashboard")
    object BookAppointment : Screen("book_appointment?serviceId={serviceId}&membershipId={membershipId}") {
        fun createRoute(serviceId: Int? = null, membershipId: Int? = null) =
            "book_appointment?serviceId=${serviceId ?: ""}&membershipId=${membershipId ?: ""}"
    }
    object MyAppointments : Screen("my_appointments")
    object VisitHistory : Screen("visit_history")
    object Prescriptions : Screen("prescriptions")
    object PrescriptionPdf : Screen("prescription_pdf/{id}") {
        fun createRoute(id: Int) = "prescription_pdf/$id"
    }
    object PrescriptionAnalysis : Screen("prescription_analysis/{prescriptionId}?visitId={visitId}") {
        fun createRoute(prescriptionId: Int, visitId: Int?) =
            "prescription_analysis/$prescriptionId?visitId=${visitId ?: -1}"
    }
    object TreatmentPlans : Screen("treatment_plans")  // Phase 2
    object PrescriptionRequests : Screen("prescription_requests")
    object ConsentForms : Screen("consent_forms")       // Phase 2
    object ConsentFormPdf : Screen("consent_form_pdf/{id}?isSignature={isSignature}&signatureRequestId={signatureRequestId}") {
        fun createRoute(id: Int, isSignature: Boolean, signatureRequestId: Int?) =
            "consent_form_pdf/$id?isSignature=$isSignature&signatureRequestId=${signatureRequestId ?: -1}"
    }
    object Memberships : Screen("memberships")
    object Wallet : Screen("wallet")
    object GiftCards : Screen("gift_cards")
    object Loyalty : Screen("loyalty")                 // Phase 2
    object Profile : Screen("profile")
    object Notifications : Screen("notifications")
    object NotificationSettings : Screen("notification_settings")
    object CatalogTab : Screen("tab_catalog")
    object FinanceTab : Screen("tab_finance")
    object Waitlist : Screen("waitlist")

    // ── Staff segment (attendance-only experience) ───────────────────────────────
    object StaffHome : Screen("staff_home")
    object StaffHistory : Screen("staff_history")
    // Optional prefill (from a History row): the attendance date and the row's punch times
    // as epoch millis. Empty strings mean "blank form".
    object StaffRegularize : Screen("staff_regularize?date={date}&checkIn={checkIn}&checkOut={checkOut}") {
        fun createRoute(date: String = "", checkInAt: Long? = null, checkOutAt: Long? = null) =
            "staff_regularize?date=$date&checkIn=${checkInAt ?: ""}&checkOut=${checkOutAt ?: ""}"
    }
    // Managers and admins only.
    object StaffTeam : Screen("staff_team")
    // Admins only.
    object StaffApprovals : Screen("staff_approvals")
}
