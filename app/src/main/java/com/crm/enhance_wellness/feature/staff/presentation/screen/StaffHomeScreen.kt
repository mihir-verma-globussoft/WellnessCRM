package com.crm.enhance_wellness.feature.staff.presentation.screen

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.crm.enhance_wellness.core.ui.ErrorState
import com.crm.enhance_wellness.core.ui.SectionLabel
import com.crm.enhance_wellness.core.ui.StatusChip
import com.crm.enhance_wellness.core.ui.WellnessCard
import com.crm.enhance_wellness.feature.staff.domain.model.WorkingSummary
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHomeUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHomeUiState
import com.crm.enhance_wellness.feature.staff.presentation.util.AttendanceFormat

/** Today tab: clinic-local date, today's punches and the clock in / out button. */
@Composable
fun StaffHomeScreen(
    state: StaffHomeUiState,
    onEvent: (StaffHomeUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasLocationPermission by remember { mutableStateOf(context.hasLocationPermission()) }

    // The user can grant or revoke location in system settings and come back.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasLocationPermission = context.hasLocationPermission()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        hasLocationPermission = grants.values.any { it }
        if (hasLocationPermission) {
            onEvent(StaffHomeUiEvent.LocationPermissionGranted)
            onEvent(StaffHomeUiEvent.Punch)
        } else {
            onEvent(StaffHomeUiEvent.LocationPermissionDenied)
        }
    }

    // Only ask for location when the backend will actually check it for this staff member.
    val onPunchClick = {
        if (state.geofenceEnabled && !hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            )
        } else {
            onEvent(StaffHomeUiEvent.Punch)
        }
    }

    when {
        state.isLoading -> CenteredProgress(modifier)
        state.error != null -> ErrorState(
            message = state.error,
            onRetry = { onEvent(StaffHomeUiEvent.Refresh) },
            modifier = modifier.fillMaxSize(),
        )
        else -> StaffHomeContent(
            state = state,
            showLocationBanner = state.geofenceEnabled && !hasLocationPermission,
            onPunchClick = onPunchClick,
            onOpenSettings = { context.openAppSettings() },
            modifier = modifier,
        )
    }
}

@Composable
private fun StaffHomeContent(
    state: StaffHomeUiState,
    showLocationBanner: Boolean,
    onPunchClick: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier,
) {
    val today = state.today
    // Until the clinic's context arrives, show the phone's date and zone; both are corrected on arrival.
    val zone = state.context?.timezone ?: java.time.ZoneId.systemDefault().id
    val date = state.context?.today ?: java.time.LocalDate.now().toString()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text(
                text = AttendanceFormat.day(date),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (state.context != null) "Clinic time · $zone" else "Loading clinic settings…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (showLocationBanner) {
            LocationBanner(denied = state.locationDenied, onOpenSettings = onOpenSettings)
        }

        WellnessCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionLabel("TODAY")
                    StatusChip(
                        status = when {
                            state.isDayComplete -> "Clocked out"
                            state.isClockedIn -> "Clocked in"
                            else -> "Not clocked in"
                        },
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    PunchTime("Clock in", AttendanceFormat.time(today?.clockInAt, zone))
                    PunchTime("Clock out", AttendanceFormat.time(today?.clockOutAt, zone))
                    if (state.isDayComplete) PunchTime("Worked", AttendanceFormat.duration(today?.totalMinutes))
                }
            }
        }

        // Same two actions as the web page; the one that does not apply is disabled.
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val canPunch = !state.isPunching && !state.isContextLoading
            PunchButton(
                label = "Punch In",
                icon = Icons.AutoMirrored.Filled.Login,
                enabled = canPunch && !state.isClockedIn && !state.isDayComplete,
                busy = state.isPunching && !state.isClockedIn,
                onClick = onPunchClick,
                modifier = Modifier.weight(1f),
            )
            PunchButton(
                label = "Punch Out",
                icon = Icons.AutoMirrored.Filled.Logout,
                enabled = canPunch && state.isClockedIn && !state.isDayComplete,
                busy = state.isPunching && state.isClockedIn,
                onClick = onPunchClick,
                modifier = Modifier.weight(1f),
            )
        }
        if (state.isDayComplete) {
            Text(
                text = "You're done for today. Missed or wrong punch? Request a correction from the Requests tab.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (state.geofenceEnabled) {
            Text(
                text = "Your location is checked against your clinic when you punch.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        WorkingSummaryCard(state.summary)
    }
}

@Composable
private fun PunchButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(56.dp),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(text = label, style = MaterialTheme.typography.titleSmall)
        }
    }
}

/** "Working Summary" from the web page: hours this month, over 30 days, and per day. */
@Composable
private fun WorkingSummaryCard(summary: WorkingSummary) {
    WellnessCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("WORKING SUMMARY")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                PunchTime("This month", AttendanceFormat.hours(summary.monthMinutes))
                PunchTime("Last 30 days", AttendanceFormat.hours(summary.last30DaysMinutes))
                PunchTime("Avg per day", AttendanceFormat.hours(summary.averageMinutesPerDay))
            }
        }
    }
}

@Composable
private fun PunchTime(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LocationBanner(denied: Boolean, onOpenSettings: () -> Unit) {
    WellnessCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (denied) "Location access is turned off" else "Location is needed to punch",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Your clinic checks where you are when you clock in or out. " +
                    "Allow location access to mark attendance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (denied) {
                OutlinedButton(onClick = onOpenSettings) { Text("Open settings") }
            }
        }
    }
}

@Composable
internal fun CenteredProgress(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
    }
}

private fun Context.hasLocationPermission(): Boolean =
    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
