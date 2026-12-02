package com.crm.enhance_wellness.feature.staff.presentation.screen

import android.content.Context
import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.crm.enhance_wellness.core.ui.EmptyState
import com.crm.enhance_wellness.core.ui.ErrorState
import com.crm.enhance_wellness.core.ui.SectionLabel
import com.crm.enhance_wellness.core.ui.WellnessCard
import com.crm.enhance_wellness.feature.staff.domain.model.StaffSummary
import com.crm.enhance_wellness.feature.staff.domain.model.TeamSummary
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamEffect
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamUiState
import com.crm.enhance_wellness.feature.staff.presentation.util.AttendanceFormat
import java.io.File

/** Team tab (managers and admins): "All Staff — Selected Period" and payroll export. */
@Composable
fun StaffTeamScreen(
    state: StaffTeamUiState,
    onEvent: (StaffTeamUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showRangeDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "All Staff — Selected Period",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Team attendance totals and payroll records for this period.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showRangeDialog = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(rangeLabel(state.from, state.to), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onEvent(StaffTeamUiEvent.Export) },
                    enabled = !state.isExporting && state.summary != null,
                ) {
                    if (state.isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.size(6.dp))
                    Text("Payroll CSV", maxLines = 1)
                }
            }
        }
        when {
            state.isLoading -> CenteredProgress()
            state.error != null -> ErrorState(
                message = state.error,
                onRetry = { onEvent(StaffTeamUiEvent.Refresh) },
                modifier = Modifier.fillMaxSize(),
            )
            state.summary == null -> EmptyState(
                message = "No data yet",
                icon = Icons.Filled.Groups,
                modifier = Modifier.fillMaxSize().padding(32.dp),
            )
            else -> TeamContent(state.summary, state.from == state.to)
        }
    }

    if (showRangeDialog) {
        StaffDateRangeDialog(
            initialFrom = state.from,
            initialTo = state.to,
            latest = null,
            onDismiss = { showRangeDialog = false },
            onConfirm = { from, to ->
                showRangeDialog = false
                onEvent(StaffTeamUiEvent.RangeSelected(from, to))
            },
        )
    }
}

@Composable
private fun TeamContent(summary: TeamSummary, singleDay: Boolean) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "totals") {
            WellnessCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("Total", summary.totalRows.toString())
                        Stat("Absent", summary.absent.toString())
                        Stat("Present", summary.present.toString())
                        Stat("Early", summary.early.toString())
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat("On-Time", summary.onTime.toString())
                        Stat("Late", summary.late.toString())
                        Stat("Half-day", summary.halfDay.toString())
                        Stat("Total minutes", summary.totalMinutes.toString())
                    }
                }
            }
        }
        if (summary.staff.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = if (singleDay) "Nobody clocked in on this day." else "No attendance rows for the selected period.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        } else {
            item(key = "label") { SectionLabel("STAFF MEMBER · DAYS · MINUTES") }
            items(summary.staff, key = { it.userId }) { StaffRow(it) }
        }
    }
}

@Composable
private fun StaffRow(staff: StaffSummary) {
    WellnessCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(staff.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (!staff.name.isNullOrBlank() && !staff.email.isNullOrBlank()) {
                    Text(
                        text = staff.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Stat("Days", staff.days.toString())
            Stat("Minutes", staff.minutes.toString())
        }
    }
}

private fun rangeLabel(from: String, to: String): String =
    if (from.isBlank()) "Select dates" else "${AttendanceFormat.shortDay(from)} – ${AttendanceFormat.shortDay(to)}"

/**
 * Writes the CSV to the app cache and opens the system share sheet, so the manager can send
 * it to Drive, email or a payroll app. It is never saved to a public folder.
 */
fun shareCsv(context: Context, effect: StaffTeamEffect.ShareCsv) {
    val dir = File(context.cacheDir, "payroll").apply { mkdirs() }
    val file = File(dir, effect.fileName).apply { writeText(effect.content) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.wellness_pdfs", file)
    context.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND)
                .setType("text/csv")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, effect.fileName)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            "Export payroll CSV",
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
