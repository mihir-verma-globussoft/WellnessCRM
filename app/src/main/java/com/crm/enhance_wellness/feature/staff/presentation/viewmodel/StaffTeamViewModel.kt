package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetTeamSummaryUseCase
import com.crm.enhance_wellness.feature.staff.domain.util.PayrollCsv
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffMessage
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamEffect
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffTeamUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** "All Staff" tab for managers and admins: period totals, per-staff table, payroll CSV. */
@HiltViewModel
class StaffTeamViewModel @Inject constructor(
    private val getSummary: GetTeamSummaryUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        // Same default window as the web page: the last 30 days up to today.
        LocalDate.now().let { StaffTeamUiState(from = it.minusDays(DEFAULT_DAYS).toString(), to = it.toString()) },
    )
    val uiState: StateFlow<StaffTeamUiState> = _uiState.asStateFlow()

    private val _effects = Channel<StaffTeamEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        load()
    }

    fun onEvent(event: StaffTeamUiEvent) {
        when (event) {
            StaffTeamUiEvent.Refresh -> load()
            is StaffTeamUiEvent.RangeSelected -> {
                _uiState.update { it.copy(from = event.from, to = event.to) }
                load()
            }
            StaffTeamUiEvent.Export -> export()
            StaffTeamUiEvent.MessageShown -> _uiState.update { it.copy(message = null) }
        }
    }

    private fun load() {
        val (from, to) = _uiState.value.let { it.from to it.to }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = getSummary(from, to)) {
                is Result.Success -> _uiState.update { it.copy(isLoading = false, summary = result.data) }
                is Result.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }
                Result.Loading -> Unit
            }
        }
    }

    private fun export() {
        val state = _uiState.value
        if (state.isExporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            // Re-read the period so the file never reflects a stale screen.
            when (val result = getSummary(state.from, state.to)) {
                is Result.Success -> {
                    _effects.send(StaffTeamEffect.ShareCsv(PayrollCsv.fileName(state.from, state.to), PayrollCsv.build(result.data)))
                    _uiState.update {
                        it.copy(
                            isExporting = false,
                            summary = result.data,
                            message = StaffMessage("Payroll CSV ready (${result.data.staff.size} rows)"),
                        )
                    }
                }
                is Result.Error -> _uiState.update {
                    it.copy(isExporting = false, message = StaffMessage(result.message, isError = true))
                }
                Result.Loading -> Unit
            }
        }
    }

    private companion object {
        const val DEFAULT_DAYS = 30L
    }
}
