package com.crm.enhance_wellness.feature.staff.presentation.screen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crm.enhance_wellness.core.ui.EmptyState
import com.crm.enhance_wellness.core.ui.ErrorState
import com.crm.enhance_wellness.core.ui.StatusChip
import com.crm.enhance_wellness.core.ui.WellnessCard
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationStatus
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewDecision
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewFilter
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewableRequest
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffReviewUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffReviewUiState
import com.crm.enhance_wellness.feature.staff.presentation.util.AttendanceFormat

/** Approvals tab (admins): approve or reject staff correction requests, with a reason. */
@Composable
fun StaffApprovalsScreen(
    state: StaffReviewUiState,
    onEvent: (StaffReviewUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Attendance Regularization Requests",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Approve or reject staff corrections with a reason. Approved times update the attendance record.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReviewFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { onEvent(StaffReviewUiEvent.FilterChanged(filter)) },
                        label = { Text(filter.label) },
                    )
                }
            }
        }
        when {
            state.isLoading -> CenteredProgress()
            state.error != null -> ErrorState(
                message = state.error,
                onRetry = { onEvent(StaffReviewUiEvent.Refresh) },
                modifier = Modifier.fillMaxSize(),
            )
            state.requests.isEmpty() -> EmptyState(
                message = if (state.filter == ReviewFilter.PENDING) "No attendance requests are waiting for review."
                else "No attendance requests found.",
                icon = Icons.Filled.AssignmentTurnedIn,
                modifier = Modifier.fillMaxSize().padding(32.dp),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.requests, key = { it.request.id }) { item ->
                    ReviewCard(
                        item = item,
                        timezone = state.timezone,
                        note = state.notes[item.request.id].orEmpty(),
                        isBusy = state.busyId == item.request.id,
                        anyBusy = state.busyId != null,
                        onEvent = onEvent,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(
    item: ReviewableRequest,
    timezone: String,
    note: String,
    isBusy: Boolean,
    anyBusy: Boolean,
    onEvent: (StaffReviewUiEvent) -> Unit,
) {
    val request = item.request
    // Times fall back to the phone's zone until the clinic's arrives; the label says which.
    val zone = timezone.ifBlank { java.time.ZoneId.systemDefault().id }
    WellnessCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.staffLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                StatusChip(status = request.status.name.lowercase())
            }
            Text(
                text = "${AttendanceFormat.day(request.date)}  ·  " +
                    "${AttendanceFormat.time(request.requestedCheckInAt, zone)}  →  " +
                    AttendanceFormat.time(request.requestedCheckOutAt, zone),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = request.reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            request.reviewNote?.takeIf { it.isNotBlank() }?.let {
                Text(text = "Reviewer note: $it", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
            if (request.status == RegularizationStatus.PENDING) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { onEvent(StaffReviewUiEvent.NoteChanged(request.id, it.take(MAX_NOTE))) },
                    label = { Text("Reason for this decision (required)") },
                    supportingText = { Text("${note.length}/$MAX_NOTE") },
                    modifier = Modifier.fillMaxWidth(),
                )
                val canDecide = note.isNotBlank() && !anyBusy
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { onEvent(StaffReviewUiEvent.Decide(request.id, ReviewDecision.APPROVE)) },
                        enabled = canDecide,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(if (isBusy) "Saving…" else "Approve")
                    }
                    OutlinedButton(
                        onClick = { onEvent(StaffReviewUiEvent.Decide(request.id, ReviewDecision.REJECT)) },
                        enabled = canDecide,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Reject")
                    }
                }
            }
        }
    }
}

private const val MAX_NOTE = 500
