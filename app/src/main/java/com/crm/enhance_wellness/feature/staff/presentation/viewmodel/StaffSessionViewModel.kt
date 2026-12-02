package com.crm.enhance_wellness.feature.staff.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crm.enhance_wellness.core.util.Result
import com.crm.enhance_wellness.feature.auth.domain.usecase.LogoutUseCase
import com.crm.enhance_wellness.feature.staff.domain.model.StaffRole
import com.crm.enhance_wellness.feature.staff.domain.usecase.GetStaffRoleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class StaffSessionNavEvent {
    object ToLogin : StaffSessionNavEvent()
}

/** Sign-out, shared by every staff screen's top bar. */
@HiltViewModel
class StaffSessionViewModel @Inject constructor(
    private val logoutUseCase: LogoutUseCase,
    private val getRole: GetStaffRoleUseCase,
) : ViewModel() {

    // Plain staff until the token has been read; managers and admins gain tabs a moment later.
    private val _role = MutableStateFlow(StaffRole.STAFF)
    val role: StateFlow<StaffRole> = _role.asStateFlow()

    init {
        viewModelScope.launch { (getRole() as? Result.Success)?.let { _role.value = it.data } }
    }

    private val _isLoggingOut = MutableStateFlow(false)
    val isLoggingOut: StateFlow<Boolean> = _isLoggingOut.asStateFlow()

    private val _navigationEvent = Channel<StaffSessionNavEvent>(Channel.BUFFERED)
    val navigationEvent = _navigationEvent.receiveAsFlow()

    fun logout() {
        if (_isLoggingOut.value) return
        viewModelScope.launch {
            _isLoggingOut.value = true
            logoutUseCase()
            _navigationEvent.send(StaffSessionNavEvent.ToLogin)
        }
    }
}
