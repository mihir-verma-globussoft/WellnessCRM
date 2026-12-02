package com.crm.enhance_wellness.feature.staff.presentation.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crm.enhance_wellness.core.ui.EmptyState
import com.crm.enhance_wellness.core.ui.ErrorState
import com.crm.enhance_wellness.core.ui.StatusChip
import com.crm.enhance_wellness.core.ui.WellnessCard
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationRequest
import com.crm.enhance_wellness.feature.staff.presentation.state.RegularizationFormState
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffRegularizationUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffRegularizationUiState
import com.crm.enhance_wellness.feature.staff.presentation.util.AttendanceFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Requests tab: the staff member's correction requests and a form to raise a new one. */
@Composable
fun StaffRegularizationScreen(
    state: StaffRegularizationUiState,
    onEvent: (StaffRegularizationUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        state.isLoading -> CenteredProgress(modifier)
        state.error != null -> ErrorState(
            message = state.error,
            onRetry = { onEvent(StaffRegularizationUiEvent.Refresh) },
            modifier = modifier.fillMaxSize(),
        )
        else -> RequestsContent(state, onEvent, modifier)
    }

    state.form?.let { form ->
        RegularizationFormDialog(
            form = form,
            today = state.context?.today.orEmpty(),
            isSubmitting = state.isSubmitting,
            onEvent = onEvent,
        )
    }
}

@Composable
private fun RequestsContent(
    state: StaffRegularizationUiState,
    onEvent: (StaffRegularizationUiEvent) -> Unit,
    modifier: Modifier,
) {
    val timezone = state.context?.timezone.orEmpty()
    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(
                onClick = { onEvent(StaffRegularizationUiEvent.OpenForm) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Request a correction")
            }
            Text(
                text = "For a missed or wrong punch. Your manager reviews each request.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.requests.isEmpty()) {
            EmptyState(
                message = "No correction requests yet",
                icon = Icons.Filled.AssignmentTurnedIn,
                modifier = Modifier.fillMaxSize().padding(32.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.requests, key = { it.id }) { request ->
                    RequestRow(request, timezone)
                }
            }
        }
    }
}

@Composable
private fun RequestRow(request: RegularizationRequest, timezone: String) {
    WellnessCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AttendanceFormat.day(request.date),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                StatusChip(status = request.status.name.lowercase())
            }
            Text(
                text = "${AttendanceFormat.time(request.requestedCheckInAt, timezone)}  →  " +
                    AttendanceFormat.time(request.requestedCheckOutAt, timezone),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = request.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            request.reviewNote?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = "Reviewer: $it",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RegularizationFormDialog(
    form: RegularizationFormState,
    today: String,
    isSubmitting: Boolean,
    onEvent: (StaffRegularizationUiEvent) -> Unit,
) {
    var picker by remember { mutableStateOf<Picker?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onEvent(StaffRegularizationUiEvent.CloseForm) },
        title = { Text("Request a correction") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PickerField("Date", AttendanceFormat.day(form.date).takeIf { form.date.isNotBlank() }.orEmpty()) {
                    picker = Picker.DATE
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PickerField("Check-in", form.checkInTime, Modifier.weight(1f)) { picker = Picker.CHECK_IN }
                    PickerField("Check-out", form.checkOutTime, Modifier.weight(1f)) { picker = Picker.CHECK_OUT }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Check-out is the next day (overnight shift)",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    Switch(
                        checked = form.checkOutNextDay,
                        onCheckedChange = { onEvent(StaffRegularizationUiEvent.CheckOutNextDayChanged(it)) },
                    )
                }
                OutlinedTextField(
                    value = form.reason,
                    onValueChange = { onEvent(StaffRegularizationUiEvent.ReasonChanged(it)) },
                    label = { Text("Reason") },
                    supportingText = { Text("${form.reason.length}/500") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                form.error?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    text = "Times are in your clinic's timezone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onEvent(StaffRegularizationUiEvent.Submit) }, enabled = !isSubmitting) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Submit")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(StaffRegularizationUiEvent.CloseForm) }, enabled = !isSubmitting) {
                Text("Cancel")
            }
        },
    )

    when (picker) {
        Picker.DATE -> {
            val latest = runCatching { LocalDate.parse(today) }.getOrNull()
            val state = rememberDatePickerState(
                initialSelectedDateMillis = runCatching { LocalDate.parse(form.date) }.getOrNull()?.toUtcMillis(),
                selectableDates = object : SelectableDates {
                    // Today or earlier only, judged in the clinic's calendar.
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        latest == null || !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC)
                            .toLocalDate().isAfter(latest)
                },
            )
            DatePickerDialog(
                onDismissRequest = { picker = null },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let {
                            onEvent(
                                StaffRegularizationUiEvent.DateChanged(
                                    Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString(),
                                ),
                            )
                        }
                        picker = null
                    }) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { picker = null }) { Text("Cancel") } },
            ) { DatePicker(state = state) }
        }
        Picker.CHECK_IN -> TimeDialog(
            initial = form.checkInTime.ifBlank { "09:00" },
            onDismiss = { picker = null },
            onConfirm = { onEvent(StaffRegularizationUiEvent.CheckInChanged(it)); picker = null },
        )
        Picker.CHECK_OUT -> TimeDialog(
            initial = form.checkOutTime.ifBlank { "18:00" },
            onDismiss = { picker = null },
            onConfirm = { onEvent(StaffRegularizationUiEvent.CheckOutChanged(it)); picker = null },
        )
        null -> Unit
    }
}

private enum class Picker { DATE, CHECK_IN, CHECK_OUT }

/** A read-only field that opens a picker when tapped, so times can't be mistyped. */
@Composable
private fun PickerField(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    // A disabled text field swallows clicks, so the tap is handled on a wrapper instead.
    Column(modifier = modifier.clickable(onClick = onClick)) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            label = { Text(label) },
            readOnly = true,
            enabled = false,
            modifier = Modifier.fillMaxWidth(),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val (hour, minute) = initial.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 9) to (it.getOrNull(1)?.toIntOrNull() ?: 0) }
    val state = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm("%02d:%02d".format(state.hour, state.minute)) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
