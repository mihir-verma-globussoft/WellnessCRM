package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.AttendanceRange
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceContextUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceHistoryUseCase
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHistoryUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffHistoryUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeParseException
import javax.inject.Inject

@HiltViewModel
class StaffHistoryViewModel @Inject constructor(
    private val getContext: GetAttendanceContextUseCase,
    private val getHistory: GetAttendanceHistoryUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StaffHistoryUiState())
    val uiState: StateFlow<StaffHistoryUiState> = _uiState.asStateFlow()

    // Today in the clinic's timezone. Date windows end on it, so it comes from the server
    // (the phone may be in another timezone, or have a wrong clock).
    private var today: LocalDate? = null
    private var customWindow: Pair<String, String>? = null

    init {
        load()
    }

    fun onEvent(event: StaffHistoryUiEvent) {
        when (event) {
            StaffHistoryUiEvent.Refresh -> load()
            is StaffHistoryUiEvent.RangeSelected -> {
                // "Custom" is picked through the date dialog, which sends CustomRangeSelected.
                if (event.range == AttendanceRange.CUSTOM) return
                customWindow = null
                _uiState.update { it.copy(range = event.range) }
                load()
            }
            is StaffHistoryUiEvent.CustomRangeSelected -> {
                customWindow = event.from to event.to
                _uiState.update { it.copy(range = AttendanceRange.CUSTOM) }
                load()
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val clinicToday = today ?: fetchToday() ?: return@launch
            val (from, to) = customWindow ?: _uiState.value.range.bounds(clinicToday)
            when (val result = getHistory(from, to)) {
                is Result.Success -> _uiState.update {
                    it.copy(isLoading = false, records = result.data, from = from, to = to)
                }
                is Result.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }
                Result.Loading -> Unit
            }
        }
    }

    private suspend fun fetchToday(): LocalDate? = when (val result = getContext()) {
        is Result.Success -> try {
            LocalDate.parse(result.data.today).also {
                today = it
                _uiState.update { state -> state.copy(timezone = result.data.timezone, today = result.data.today) }
            }
        } catch (_: DateTimeParseException) {
            _uiState.update { it.copy(isLoading = false, error = "Could not determine today's date") }
            null
        }
        is Result.Error -> {
            _uiState.update { it.copy(isLoading = false, error = result.message) }
            null
        }
        Result.Loading -> null
    }
}
