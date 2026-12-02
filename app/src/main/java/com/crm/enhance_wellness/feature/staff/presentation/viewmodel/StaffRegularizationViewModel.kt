package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.staff.domain.model.RegularizationDraft
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetAttendanceContextUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetMyRegularizationsUseCase
import com.crm.enhance_wellness.feature.staff.domain.usecase.SubmitRegularizationUseCase
import com.crm.enhance_wellness.feature.staff.presentation.state.RegularizationFormState
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffMessage
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffRegularizationUiEvent
import com.crm.enhance_wellness.feature.staff.presentation.state.StaffRegularizationUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.crm.enhance_wellness.feature.staff.presentation.util.AttendanceFormat
import java.time.Instant
import java.time.format.DateTimeFormatter
import javax.inject.Inject

@HiltViewModel
class StaffRegularizationViewModel @Inject constructor(
    private val getContext: GetAttendanceContextUseCase,
    private val getRequests: GetMyRegularizationsUseCase,
    private val submit: SubmitRegularizationUseCase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    // Set when the screen was opened from a History row's "Edit": that day's date and punch
    // times (epoch millis), used once to prefill the form.
    private var pendingPrefill: Prefill? = Prefill.from(
        date = savedStateHandle.get<String>("date"),
        checkIn = savedStateHandle.get<String>("checkIn"),
        checkOut = savedStateHandle.get<String>("checkOut"),
    )

    private val _uiState = MutableStateFlow(StaffRegularizationUiState())
    val uiState: StateFlow<StaffRegularizationUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun onEvent(event: StaffRegularizationUiEvent) {
        when (event) {
            StaffRegularizationUiEvent.Refresh -> load()
            StaffRegularizationUiEvent.OpenForm -> _uiState.update {
                it.copy(form = RegularizationFormState(date = it.context?.today.orEmpty()))
            }
            StaffRegularizationUiEvent.CloseForm -> _uiState.update { it.copy(form = null) }
            is StaffRegularizationUiEvent.DateChanged -> editForm { it.copy(date = event.date) }
            is StaffRegularizationUiEvent.CheckInChanged -> editForm { it.copy(checkInTime = event.time) }
            is StaffRegularizationUiEvent.CheckOutChanged -> editForm { it.copy(checkOutTime = event.time) }
            is StaffRegularizationUiEvent.CheckOutNextDayChanged -> editForm { it.copy(checkOutNextDay = event.nextDay) }
            is StaffRegularizationUiEvent.ReasonChanged -> editForm { it.copy(reason = event.reason) }
            StaffRegularizationUiEvent.Submit -> submitForm()
            StaffRegularizationUiEvent.MessageShown -> _uiState.update { it.copy(message = null) }
        }
    }

    private fun editForm(change: (RegularizationFormState) -> RegularizationFormState) {
        _uiState.update { state ->
            state.form?.let { state.copy(form = change(it).copy(error = null)) } ?: state
        }
    }

    private fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val context = when (val result = getContext()) {
                is Result.Success -> result.data
                is Result.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = result.message) }
                    return@launch
                }
                Result.Loading -> return@launch
            }
            when (val result = getRequests()) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(isLoading = false, context = context, requests = result.data)
                    }
                    openPrefilledForm(context.timezone)
                }
                is Result.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }
                Result.Loading -> Unit
            }
        }
    }

    private fun openPrefilledForm(timezone: String) {
        val prefill = pendingPrefill ?: return
        pendingPrefill = null
        val zone = AttendanceFormat.zoneOf(timezone)
        fun local(millis: Long?, pattern: String) =
            millis?.let { DateTimeFormatter.ofPattern(pattern).withZone(zone).format(Instant.ofEpochMilli(it)) }
        val checkOutDay = local(prefill.checkOutAt, "yyyy-MM-dd")
        _uiState.update {
            it.copy(
                form = RegularizationFormState(
                    date = prefill.date,
                    checkInTime = local(prefill.checkInAt, "HH:mm").orEmpty(),
                    checkOutTime = local(prefill.checkOutAt, "HH:mm").orEmpty(),
                    checkOutNextDay = checkOutDay != null && checkOutDay > prefill.date,
                ),
            )
        }
    }

    private class Prefill(val date: String, val checkInAt: Long?, val checkOutAt: Long?) {
        companion object {
            fun from(date: String?, checkIn: String?, checkOut: String?): Prefill? =
                date?.takeIf { it.isNotBlank() }?.let { Prefill(it, checkIn?.toLongOrNull(), checkOut?.toLongOrNull()) }
        }
    }

    private fun submitForm() {
        val state = _uiState.value
        val form = state.form ?: return
        val today = state.context?.today ?: return
        if (state.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            val checkOutDate = if (form.checkOutNextDay) {
                runCatching { java.time.LocalDate.parse(form.date).plusDays(1).toString() }.getOrNull()
            } else null
            val draft = RegularizationDraft(form.date, form.checkInTime, form.checkOutTime, form.reason, checkOutDate)
            when (val result = submit(draft, today)) {
                is Result.Success -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        form = null,
                        requests = listOf(result.data) + it.requests,
                        message = StaffMessage("Request submitted"),
                    )
                }
                is Result.Error -> _uiState.update {
                    it.copy(isSubmitting = false, form = it.form?.copy(error = result.message))
                }
                Result.Loading -> Unit
            }
        }
    }
}
