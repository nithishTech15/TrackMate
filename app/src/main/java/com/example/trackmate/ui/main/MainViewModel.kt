package com.example.trackmate.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.trackmate.data.local.SessionManager
import com.example.trackmate.data.model.LocationPoint
import com.example.trackmate.data.model.UserAccount
import com.example.trackmate.data.repository.AuthRepository
import com.example.trackmate.data.repository.LocationRepository
import com.example.trackmate.location.CaptureOutcome
import com.example.trackmate.location.LocationCaptureHelper
import com.example.trackmate.location.LocationTrackingScheduler
import com.example.trackmate.location.LocationTrackingWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class MainUiEvent {
    data class ShowMessage(val message: String) : MainUiEvent()
    data class OpenLocationOnMap(val point: LocationPoint) : MainUiEvent()
    data object NavigateToAuth : MainUiEvent()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = SessionManager(application)
    private val authRepository = AuthRepository(sessionManager)
    private val locationRepository = LocationRepository()

    private val _activeUser = MutableStateFlow<UserAccount?>(null)
    val activeUser: StateFlow<UserAccount?> = _activeUser.asStateFlow()

    private val _locations = MutableStateFlow<List<LocationPoint>>(emptyList())
    val locations: StateFlow<List<LocationPoint>> = _locations.asStateFlow()

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _isTrackingEnabled = MutableStateFlow(sessionManager.isBackgroundTrackingEnabled())
    val isTrackingEnabled: StateFlow<Boolean> = _isTrackingEnabled.asStateFlow()

    private val _events = MutableSharedFlow<MainUiEvent>()
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    private var locationsObserverJob: Job? = null

    init {
        loadActiveUser()
    }

    fun loadActiveUser() {
        val user = authRepository.getActiveUser()
        _activeUser.value = user
        if (user == null) {
            locationsObserverJob?.cancel()
            _locations.value = emptyList()
            viewModelScope.launch { _events.emit(MainUiEvent.NavigateToAuth) }
        } else {
            observeLocationsForUser(user.id)
        }
    }

    fun onAccountSwitched(user: UserAccount) {
        _activeUser.value = user
        observeLocationsForUser(user.id)
        viewModelScope.launch {
            _events.emit(MainUiEvent.ShowMessage("Switched to ${user.fullName}"))
        }
    }

    private fun observeLocationsForUser(userId: String) {
        locationsObserverJob?.cancel()
        locationsObserverJob = viewModelScope.launch {
            locationRepository.observeLocationsDescending(userId).collect { list ->
                _locations.value = list
            }
        }
    }

    fun setBackgroundTrackingEnabled(enabled: Boolean) {
        sessionManager.setBackgroundTrackingEnabled(enabled)
        _isTrackingEnabled.value = enabled
        val context = getApplication<Application>()
        if (enabled && LocationCaptureHelper.hasForegroundLocationPermission(context)) {
            LocationTrackingScheduler.schedulePeriodicTracking(context)
        } else {
            LocationTrackingScheduler.cancelPeriodicTracking(context)
        }
    }

    fun ensurePeriodicTrackingScheduledIfPermitted() {
        val context = getApplication<Application>()
        if (_activeUser.value != null &&
            _isTrackingEnabled.value &&
            LocationCaptureHelper.hasForegroundLocationPermission(context)
        ) {
            LocationTrackingScheduler.schedulePeriodicTracking(context)
        }
    }

    fun recordCurrentLocationNow() {
        val user = _activeUser.value ?: return
        if (_isCapturing.value) return

        viewModelScope.launch {
            _isCapturing.value = true
            val outcome = LocationCaptureHelper.captureAndSave(
                context = getApplication(),
                userId = user.id,
                source = LocationTrackingWorker.SOURCE_MANUAL,
                highAccuracy = true,
                repository = locationRepository
            )
            _isCapturing.value = false

            when (outcome) {
                is CaptureOutcome.Saved -> {
                    _events.emit(MainUiEvent.ShowMessage("Location saved to Realm"))
                }
                CaptureOutcome.PermissionMissing -> {
                    _events.emit(MainUiEvent.ShowMessage("Location permission is required to record"))
                }
                CaptureOutcome.LocationUnavailable -> {
                    _events.emit(MainUiEvent.ShowMessage("Could not get GPS fix. Make sure Location is turned on."))
                }
            }
        }
    }

    fun deleteLocation(locationId: String) {
        viewModelScope.launch {
            locationRepository.deleteLocation(locationId)
        }
    }

    fun onLocationItemClicked(point: LocationPoint) {
        viewModelScope.launch {
            _events.emit(MainUiEvent.OpenLocationOnMap(point))
        }
    }
}

