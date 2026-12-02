package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRecord
import com.crm.enhance_wellness.feature.staff.domain.model.WorkingSummary
import com.crm.enhance_wellness.feature.staff.domain.usecase.ClockInUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.ClockOutUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceContextUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceHistoryUseCase
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHomeUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHomeUiState
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class StaffHomeViewModel @Inject constructor(
    private val getContext: GetAttendanceContextUseCase,
    private val getHistory: GetAttendanceHistoryUseCase,
    private val clockIn: ClockInUseCase,
    private val clockOut: ClockOutUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StaffHomeUiState())
    val uiState: StateFlow<StaffHomeUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun onEvent(event: StaffHomeUiEvent) {
        when (event) {
            StaffHomeUiEvent.Refresh -> load()
            StaffHomeUiEvent.Punch -> punch()
            StaffHomeUiEvent.LocationPermissionDenied -> _uiState.update { it.copy(locationDenied = true) }
            StaffHomeUiEvent.LocationPermissionGranted -> _uiState.update { it.copy(locationDenied = false) }
            StaffHomeUiEvent.MessageShown -> _uiState.update { it.copy(message = null) }
        }
    }

    // Rows fetched for a window around the device's date. Kept so today's row can be picked
    // again when the clinic's own date arrives (it can differ from the phone's near midnight).
    private var records: List<AttendanceRecord>? = null

    /**
     * `/context` is the slow call (tens of seconds on a busy server) and history is fast, but
     * history needs a date. So both start together: history covers the last month by the
     * phone's clock (enough for the Working Summary too), today's punches appear as soon as
     * it returns, and the clinic date and
     * geofence policy fill in when `/context` lands. Punching waits for the context.
     */
    private fun load() {
        _uiState.update { it.copy(isLoading = records == null, isContextLoading = true, error = null) }
        viewModelScope.launch {
            val phoneToday = LocalDate.now()
            val history = async { getHistory(phoneToday.minusDays(HISTORY_DAYS_BACK).toString(), phoneToday.plusDays(1).toString()) }
            val context = async { getContext() }

            when (val result = history.await()) {
                is Result.Success -> {
                    records = result.data
                    _uiState.update { showRecords(it, result.data, it.context?.today ?: phoneToday.toString()).copy(isLoading = false) }
                }
                is Result.Error -> _uiState.update {
                    it.copy(isLoading = false, isContextLoading = false, error = result.message)
                }
                Result.Loading -> Unit
            }
            when (val result = context.await()) {
                is Result.Success -> _uiState.update {
                    val withContext = it.copy(isContextLoading = false, context = result.data)
                    records?.let { rows -> showRecords(withContext, rows, result.data.today) } ?: withContext
                }
                is Result.Error -> _uiState.update {
                    it.copy(isLoading = false, isContextLoading = false, error = result.message)
                }
                Result.Loading -> Unit
            }
        }
    }

    private fun showRecords(
        state: StaffHomeUiState,
        rows: List<AttendanceRecord>,
        date: String,
    ): StaffHomeUiState = state.copy(
        today = rows.firstOrNull { it.date == date },
        summary = WorkingSummary.from(rows, date),
    )

    private fun punch() {
        val state = _uiState.value
        if (state.isPunching || state.context == null || state.isDayComplete) return
        val clockingOut = state.isClockedIn
        viewModelScope.launch {
            _uiState.update { it.copy(isPunching = true) }
            val result: Result<AttendanceRecord> = if (clockingOut) clockOut() else clockIn()
            when (result) {
                is Result.Success -> {
                    records = records.orEmpty().filterNot { it.id == result.data.id } + result.data
                    _uiState.update {
                        showRecords(it, records.orEmpty(), it.context?.today ?: result.data.date).copy(
                            isPunching = false,
                            today = result.data,
                            message = StaffMessage(if (clockingOut) "Clocked out" else "Clocked in"),
                        )
                    }
                }
                is Result.Error -> {
                    _uiState.update {
                        it.copy(isPunching = false, message = StaffMessage(result.message, isError = true))
                    }
                    // The server and the screen disagree (e.g. punched from the web app or a
                    // biometric device in the meantime), so re-read today instead of guessing.
                    if (result.code in OUT_OF_SYNC_CODES) load()
                }
                Result.Loading -> Unit
            }
        }
    }

    private companion object {
        const val HISTORY_DAYS_BACK = 31L
        val OUT_OF_SYNC_CODES = setOf("ALREADY_CLOCKED_IN", "ALREADY_CLOCKED_OUT", "NO_OPEN_CLOCK_IN")
    }
}
