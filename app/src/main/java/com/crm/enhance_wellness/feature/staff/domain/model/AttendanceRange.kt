package com.crm.enhance_wellness.feature.staff.domain.model

import java.time.LocalDate

/** Date windows offered on the history screen. */
enum class AttendanceRange(val label: String) {
    LAST_7_DAYS("7 days"),
    LAST_30_DAYS("30 days"),
    THIS_MONTH("This month"),

    /** A user-chosen window; its dates live in the screen state, so [bounds] is not used. */
    CUSTOM("Custom");

    /** Inclusive `yyyy-MM-dd` bounds ending on [today], the clinic-local date. */
    fun bounds(today: LocalDate): Pair<String, String> {
        val from = when (this) {
            LAST_7_DAYS -> today.minusDays(6)
            LAST_30_DAYS -> today.minusDays(29)
            THIS_MONTH -> today.withDayOfMonth(1)
            CUSTOM -> today
        }
        return from.toString() to today.toString()
    }
}
