package com.crm.enhance_wellness.feature.staff.presentation.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.compose.ui.platform.LocalContext
import com.crm.enhance_wellness.core.navigation.Screen
import com.crm.enhance_wellness.feature.staff.presentation.screen.StaffApprovalsScreen
import com.crm.enhance_wellness.feature.staff.presentation.screen.StaffHistoryScreen
import com.crm.enhance_wellness.feature.staff.presentation.screen.StaffHomeScreen
import com.crm.enhance_wellness.feature.staff.presentation.screen.StaffRegularizationScreen
import com.crm.enhance_wellness.feature.staff.presentation.screen.StaffScaffold
import com.crm.enhance_wellness.feature.staff.presentation.screen.StaffTab
import com.crm.enhance_wellness.feature.staff.presentation.screen.StaffTeamScreen
import com.crm.enhance_wellness.feature.staff.presentation.screen.shareCsv
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHomeUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffMessage
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffRegularizationUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffReviewUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamEffect
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.viewmodel.StaffHistoryViewModel
import com.crm.enhance_wellness.feature.staff.presentation.viewmodel.StaffHomeViewModel
import com.crm.enhance_wellness.feature.staff.presentation.viewmodel.StaffRegularizationViewModel
import com.crm.enhance_wellness.feature.staff.presentation.viewmodel.StaffReviewViewModel
import com.crm.enhance_wellness.feature.staff.presentation.viewmodel.StaffTeamViewModel
import com.crm.enhance_wellness.feature.staff.presentation.viewmodel.StaffSessionNavEvent
import com.crm.enhance_wellness.feature.staff.presentation.viewmodel.StaffSessionViewModel

/** Routes that belong to the staff segment. Kept here so NavGraph.kt stays small. */
val STAFF_ROUTES: Set<String> = setOf(
    Screen.StaffHome.route,
    Screen.StaffHistory.route,
    Screen.StaffRegularize.route,
    Screen.StaffTeam.route,
    Screen.StaffApprovals.route,
)

private fun StaffTab.route(): String = when (this) {
    StaffTab.TODAY -> Screen.StaffHome.route
    StaffTab.HISTORY -> Screen.StaffHistory.route
    StaffTab.REQUESTS -> Screen.StaffRegularize.createRoute()
    StaffTab.TEAM -> Screen.StaffTeam.route
    StaffTab.APPROVALS -> Screen.StaffApprovals.route
}

/** Staff destinations, added to the app's single NavHost by [com.crm.enhance_wellness.core.navigation.WellnessNavGraph]. */
fun NavGraphBuilder.staffGraph(
    navController: NavHostController,
    clinicName: String,
    isDarkTheme: Boolean,
    onToggleDarkTheme: () -> Unit,
) {
    composable(Screen.StaffHome.route) {
        val vm: StaffHomeViewModel = hiltViewModel()
        val state by vm.uiState.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        ShowMessage(state.message, snackbar) { vm.onEvent(StaffHomeUiEvent.MessageShown) }
        StaffFrame(StaffTab.TODAY, navController, clinicName, isDarkTheme, onToggleDarkTheme, snackbar) { padding ->
            StaffHomeScreen(state = state, onEvent = vm::onEvent, modifier = padding)
        }
    }
    composable(Screen.StaffHistory.route) {
        val vm: StaffHistoryViewModel = hiltViewModel()
        val state by vm.uiState.collectAsStateWithLifecycle()
        StaffFrame(StaffTab.HISTORY, navController, clinicName, isDarkTheme, onToggleDarkTheme, remember { SnackbarHostState() }) { padding ->
            StaffHistoryScreen(
                state = state,
                onEvent = vm::onEvent,
                // "Edit" on a day opens the Requests tab's form already filled in for that day.
                onRequestCorrection = { record ->
                    navController.navigate(
                        Screen.StaffRegularize.createRoute(record?.date.orEmpty(), record?.clockInAt, record?.clockOutAt),
                    ) { launchSingleTop = true }
                },
                modifier = padding,
            )
        }
    }
    composable(
        route = Screen.StaffRegularize.route,
        arguments = listOf("date", "checkIn", "checkOut").map {
            navArgument(it) { type = NavType.StringType; defaultValue = "" }
        },
    ) {
        val vm: StaffRegularizationViewModel = hiltViewModel()
        val state by vm.uiState.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        ShowMessage(state.message, snackbar) { vm.onEvent(StaffRegularizationUiEvent.MessageShown) }
        StaffFrame(StaffTab.REQUESTS, navController, clinicName, isDarkTheme, onToggleDarkTheme, snackbar) { padding ->
            StaffRegularizationScreen(state = state, onEvent = vm::onEvent, modifier = padding)
        }
    }
    composable(Screen.StaffTeam.route) {
        val vm: StaffTeamViewModel = hiltViewModel()
        val state by vm.uiState.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        val context = LocalContext.current
        ShowMessage(state.message, snackbar) { vm.onEvent(StaffTeamUiEvent.MessageShown) }
        LaunchedEffect(Unit) {
            vm.effects.collect { effect ->
                when (effect) {
                    is StaffTeamEffect.ShareCsv -> shareCsv(context, effect)
                }
            }
        }
        StaffFrame(StaffTab.TEAM, navController, clinicName, isDarkTheme, onToggleDarkTheme, snackbar) { padding ->
            StaffTeamScreen(state = state, onEvent = vm::onEvent, modifier = padding)
        }
    }
    composable(Screen.StaffApprovals.route) {
        val vm: StaffReviewViewModel = hiltViewModel()
        val state by vm.uiState.collectAsStateWithLifecycle()
        val snackbar = remember { SnackbarHostState() }
        ShowMessage(state.message, snackbar) { vm.onEvent(StaffReviewUiEvent.MessageShown) }
        StaffFrame(StaffTab.APPROVALS, navController, clinicName, isDarkTheme, onToggleDarkTheme, snackbar) { padding ->
            StaffApprovalsScreen(state = state, onEvent = vm::onEvent, modifier = padding)
        }
    }
}

@Composable
private fun ShowMessage(message: StaffMessage?, snackbar: SnackbarHostState, onShown: () -> Unit) {
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message.text)
            onShown()
        }
    }
}

/** Wires the shared frame to navigation and sign-out; the screens inside stay stateless. */
@Composable
private fun StaffFrame(
    tab: StaffTab,
    navController: NavHostController,
    clinicName: String,
    isDarkTheme: Boolean,
    onToggleDarkTheme: () -> Unit,
    snackbar: SnackbarHostState,
    content: @Composable (androidx.compose.ui.Modifier) -> Unit,
) {
    val session: StaffSessionViewModel = hiltViewModel()
    val isLoggingOut by session.isLoggingOut.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        session.navigationEvent.collect { event ->
            when (event) {
                StaffSessionNavEvent.ToLogin -> navController.navigate(Screen.Login.route) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }
    val role by session.role.collectAsStateWithLifecycle()
    StaffScaffold(
        selectedTab = tab,
        role = role,
        clinicName = clinicName,
        isDarkTheme = isDarkTheme,
        isLoggingOut = isLoggingOut,
        snackbarHostState = snackbar,
        onTabSelected = { target ->
            if (target != tab) {
                navController.navigate(target.route()) {
                    popUpTo(Screen.StaffHome.route) { inclusive = target == StaffTab.TODAY }
                    launchSingleTop = true
                }
            }
        },
        onToggleDarkTheme = onToggleDarkTheme,
        onLogout = session::logout,
    ) { padding ->
        content(androidx.compose.ui.Modifier.padding(padding))
    }
}
