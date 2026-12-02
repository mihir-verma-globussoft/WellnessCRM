package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewDecision
import com.crm.enhance_wellness.feature.staff.domain.model.ReviewFilter
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceContextUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetReviewRequestsUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.ReviewRegularizationUseCase
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffMessage
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffReviewUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffReviewUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Approvals tab for admins: review correction requests from staff. */
@HiltViewModel
class StaffReviewViewModel @Inject constructor(
    private val getRequests: GetReviewRequestsUseCase,
    private val review: ReviewRegularizationUseCase,
    private val getContext: GetAttendanceContextUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StaffReviewUiState())
    val uiState: StateFlow<StaffReviewUiState> = _uiState.asStateFlow()

    init {
        loadTimezone()
        load()
    }

    fun onEvent(event: StaffReviewUiEvent) {
        when (event) {
            StaffReviewUiEvent.Refresh -> load()
            is StaffReviewUiEvent.FilterChanged -> {
                _uiState.update { it.copy(filter = event.filter) }
                load()
            }
            is StaffReviewUiEvent.NoteChanged -> _uiState.update { it.copy(notes = it.notes + (event.id to event.text)) }
            is StaffReviewUiEvent.Decide -> decide(event.id, event.decision)
            StaffReviewUiEvent.MessageShown -> _uiState.update { it.copy(message = null) }
        }
    }

    // Requested times are shown in the clinic's zone. The context call can be slow, so the
    // list does not wait for it; the zone is filled in when it arrives.
    private fun loadTimezone() {
        viewModelScope.launch {
            (getContext() as? Result.Success)?.let { ctx -> _uiState.update { it.copy(timezone = ctx.data.timezone) } }
        }
    }

    private fun load() {
        val filter = _uiState.value.filter
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = getRequests(filter)) {
                is Result.Success -> _uiState.update { it.copy(isLoading = false, requests = result.data) }
                is Result.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }
                Result.Loading -> Unit
            }
        }
    }

    private fun decide(id: Int, decision: ReviewDecision) {
        val state = _uiState.value
        if (state.busyId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyId = id) }
            when (val result = review(id, decision, state.notes[id].orEmpty())) {
                is Result.Success -> _uiState.update { current ->
                    current.copy(
                        busyId = null,
                        // Pending list: a reviewed request leaves it. "All": it updates in place.
                        requests = if (current.filter == ReviewFilter.PENDING) {
                            current.requests.filterNot { it.request.id == id }
                        } else {
                            current.requests.map { if (it.request.id == id) it.copy(request = result.data) else it }
                        },
                        notes = current.notes - id,
                        message = StaffMessage(if (decision == ReviewDecision.APPROVE) "Request approved" else "Request rejected"),
                    )
                }
                is Result.Error -> _uiState.update {
                    it.copy(busyId = null, message = StaffMessage(result.message, isError = true))
                }
                Result.Loading -> Unit
            }
        }
    }
}
