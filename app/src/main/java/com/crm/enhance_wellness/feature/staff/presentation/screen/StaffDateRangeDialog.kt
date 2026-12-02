package com.crm.enhance_wellness.feature.staff.presentation.screen

import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Picks an inclusive `yyyy-MM-dd` date range. Used by History and Team, which both need a
 * window beyond the presets. Dates after [latest] (when given) cannot be chosen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffDateRangeDialog(
    initialFrom: String,
    initialTo: String,
    latest: String?,
    onDismiss: () -> Unit,
    onConfirm: (from: String, to: String) -> Unit,
) {
    val latestDate = latest?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialFrom.toUtcMillis(),
        initialSelectedEndDateMillis = initialTo.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                latestDate == null || !utcTimeMillis.toLocalDate().isAfter(latestDate)
        },
    )
    val start = state.selectedStartDateMillis
    val end = state.selectedEndDateMillis
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = start != null,
                // A single tapped day is a one-day range.
                onClick = { if (start != null) onConfirm(start.toLocalDate().toString(), (end ?: start).toLocalDate().toString()) },
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DateRangePicker(state = state) }
}

private fun String.toUtcMillis(): Long? =
    runCatching { LocalDate.parse(this).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
