package com.crm.enhance_wellness.feature.staff.presentation.screen

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.crm.enhance_wellness.feature.staff.domain.model.StaffRole

/** The three staff destinations, shown as bottom tabs. */
enum class StaffTab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Filled.AccessTime),
    HISTORY("History", Icons.Filled.History),
    REQUESTS("Requests", Icons.AutoMirrored.Filled.ListAlt),
    TEAM("Team", Icons.Filled.Groups),
    APPROVALS("Approvals", Icons.Filled.TaskAlt);

    companion object {
        /** Everyone gets their own three; managers add Team, admins add Approvals too. */
        fun forRole(role: StaffRole): List<StaffTab> = buildList {
            add(TODAY); add(HISTORY); add(REQUESTS)
            if (role.canViewTeam) add(TEAM)
            if (role.canReviewRequests) add(APPROVALS)
        }
    }
}

/**
 * Frame shared by every staff screen: clinic name, theme toggle and sign-out up top, the
 * three tabs below. There is deliberately no patient chrome (call-clinic, notifications).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffScaffold(
    selectedTab: StaffTab,
    role: StaffRole,
    clinicName: String,
    isDarkTheme: Boolean,
    isLoggingOut: Boolean,
    snackbarHostState: SnackbarHostState,
    onTabSelected: (StaffTab) -> Unit,
    onToggleDarkTheme: () -> Unit,
    onLogout: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = clinicName.ifBlank { "Wellness" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                actions = {
                    IconButton(onClick = onToggleDarkTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                            contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                        )
                    }
                    IconButton(onClick = onLogout, enabled = !isLoggingOut) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = "Log out")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            NavigationBar {
                StaffTab.forRole(role).forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selectedTab,
                        onClick = { onTabSelected(tab) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        content = content,
    )
}
