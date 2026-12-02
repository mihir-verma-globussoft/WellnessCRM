package com.crm.enhance_wellness.feature.staff.presentation.util

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Display formatting for attendance, always in the clinic's timezone rather than the phone's. */
object AttendanceFormat {

    private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val dayFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())

    fun zoneOf(timezone: String): ZoneId =
        try { ZoneId.of(timezone) } catch (_: DateTimeException) { ZoneId.systemDefault() }

    fun time(epochMillis: Long?, timezone: String): String =
        if (epochMillis == null) "—"
        else timeFormat.withZone(zoneOf(timezone)).format(Instant.ofEpochMilli(epochMillis))

    /** `2026-12-02` -> `Wed, 2 Dec 2026`. Falls back to the raw text if it is not a date. */
    fun day(isoDate: String): String =
        try { dayFormat.format(LocalDate.parse(isoDate)) } catch (_: DateTimeException) { isoDate }

    private val shortDayFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

    /** `2026-12-02` -> `2 Dec 2026`. */
    fun shortDay(isoDate: String): String =
        try { shortDayFormat.format(LocalDate.parse(isoDate)) } catch (_: DateTimeException) { isoDate }

    /** Totals as the web page shows them: always hours and minutes, 45 -> `0h 45m`. */
    fun hours(minutes: Int): String = "${minutes / 60}h ${minutes % 60}m"

    /** 510 -> `8h 30m`, 45 -> `45m`, null -> `—`. */
    fun duration(minutes: Int?): String = when {
        minutes == null -> "—"
        minutes < 60 -> "${minutes}m"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}
