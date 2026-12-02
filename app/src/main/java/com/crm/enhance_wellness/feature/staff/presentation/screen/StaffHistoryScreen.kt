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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.crm.enhance_wellness.core.ui.EmptyState
import com.crm.enhance_wellness.core.ui.ErrorState
import com.crm.enhance_wellness.core.ui.SectionLabel
import com.crm.enhance_wellness.core.ui.WellnessCard
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRange
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceStats
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHistoryUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHistoryUiState
import com.crm.enhance_wellness.feature.staff.presentation.util.AttendanceFormat

/**
 * History tab: status counts, the list of days, and a correction request per day.
 * @param onRequestCorrection opens the Requests tab's form; [AttendanceRecord] prefills it
 * with that day, or null for a blank form.
 */
@Composable
fun StaffHistoryScreen(
    state: StaffHistoryUiState,
    onEvent: (StaffHistoryUiEvent) -> Unit,
    onRequestCorrection: (AttendanceRecord?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showRangeDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AttendanceRange.entries.forEach { range ->
                FilterChip(
                    selected = state.range == range,
                    onClick = {
                        if (range == AttendanceRange.CUSTOM) showRangeDialog = true
                        else onEvent(StaffHistoryUiEvent.RangeSelected(range))
                    },
                    label = { Text(range.label) },
                )
            }
        }
        when {
            state.isLoading -> CenteredProgress()
            state.error != null -> ErrorState(
                message = state.error,
                onRetry = { onEvent(StaffHistoryUiEvent.Refresh) },
                modifier = Modifier.fillMaxSize(),
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "overview") { OverviewCard(state) }
                if (state.records.isEmpty()) {
                    item(key = "empty") {
                        EmptyState(
                            message = "No attendance recorded for this period",
                            icon = Icons.Filled.EventBusy,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        )
                    }
                } else {
                    item(key = "request") {
                        OutlinedButton(
                            onClick = { onRequestCorrection(null) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(8.dp))
                            Text("Request correction")
                        }
                    }
                    items(state.records, key = { it.id }) { record ->
                        AttendanceRow(
                            record = record,
                            timezone = state.timezone,
                            onEdit = { onRequestCorrection(record) },
                        )
                    }
                }
            }
        }
    }

    if (showRangeDialog) {
        StaffDateRangeDialog(
            initialFrom = state.from,
            initialTo = state.to,
            latest = state.today.ifBlank { null },
            onDismiss = { showRangeDialog = false },
            onConfirm = { from, to ->
                showRangeDialog = false
                onEvent(StaffHistoryUiEvent.CustomRangeSelected(from, to))
            },
        )
    }
}

/** "My Attendance Overview": counts by status for the period on screen. */
@Composable
private fun OverviewCard(state: StaffHistoryUiState) {
    val stats: AttendanceStats = state.stats
    WellnessCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("MY ATTENDANCE OVERVIEW")
            if (state.from.isNotBlank()) {
                Text(
                    text = "${AttendanceFormat.day(state.from)} – ${AttendanceFormat.day(state.to)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("Present", stats.present.toString())
                Stat("Absent", stats.absent.toString())
                Stat("Late", stats.late.toString())
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat("Half-day", stats.halfDay.toString())
                Stat("Early", stats.early.toString())
                Stat("Total minutes", stats.totalMinutes.toString())
            }
        }
    }
}

@Composable
internal fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.widthIn(min = 72.dp)) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AttendanceRow(record: AttendanceRecord, timezone: String, onEdit: () -> Unit) {
    WellnessCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AttendanceFormat.day(record.date),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                AttendanceStatusBadge(record.status)
            }
            Spacer(Modifier.size(8.dp))
            Text(
                text = "${AttendanceFormat.time(record.clockInAt, timezone)}  →  " +
                    AttendanceFormat.time(record.clockOutAt, timezone),
                style = MaterialTheme.typography.bodyMedium,
            )
            val details = buildList {
                add("Total ${AttendanceFormat.duration(record.totalMinutes)}")
                if (record.clockInAt != null && record.clockOutAt == null) add("Not clocked out")
                add("Source: ${record.source}")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = details.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Edit")
                }
            }
        }
    }
}

/** Status pill using the same meaning as the web page: green present, amber half-day, red late. */
@Composable
internal fun AttendanceStatusBadge(status: String) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when (status.uppercase()) {
        "PRESENT" -> Color(0xFFE7F6ED) to Color(0xFF0A7A44)
        "HALF_DAY" -> scheme.primaryContainer to scheme.onPrimaryContainer
        "LATE" -> scheme.errorContainer to scheme.onErrorContainer
        "HOLIDAY" -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.surfaceContainerHigh to scheme.onSurfaceVariant
    }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = bg) {
        Text(
            text = status.replace('_', ' '),
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
