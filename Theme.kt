package com.geolock.ai.viewmodel

import android.app.Application
import android.content.Intent
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geolock.ai.data.model.*
import com.geolock.ai.repository.AuthRepository
import com.geolock.ai.repository.GeofenceRepository
import com.geolock.ai.repository.IntruderRepository
import com.geolock.ai.repository.LocationPatternRepository
import com.geolock.ai.services.LocationForegroundService
import com.geolock.ai.services.LockService
import com.geolock.ai.utils.GeofenceManager
import com.geolock.ai.utils.PinManager
import com.geolock.ai.utils.SecurePreferences
import com.geolock.ai.utils.SmartBehaviorEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

// ==================== AUTH VIEWMODEL ====================

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val securePrefs: SecurePreferences
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    val isAuthenticated: Boolean get() = authRepository.isAuthenticated

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authRepository.signIn(email, password)
            result.fold(
                onSuccess = { uid ->
                    securePrefs.saveString(SecurePreferences.KEY_USER_ID, uid)
                    _authState.value = AuthState.Success
                },
                onFailure = { e ->
                    _authState.value = AuthState.Error(e.message ?: "Sign in failed")
                }
            )
        }
    }

    fun register(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authRepository.register(email, password)
            result.fold(
                onSuccess = { uid ->
                    securePrefs.saveString(SecurePreferences.KEY_USER_ID, uid)
                    _authState.value = AuthState.Success
                },
                onFailure = { e ->
                    _authState.value = AuthState.Error(e.message ?: "Registration failed")
                }
            )
        }
    }

    fun signOut() {
        authRepository.signOut()
        securePrefs.saveString(SecurePreferences.KEY_USER_ID, "")
        _authState.value = AuthState.Idle
    }
}

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    object Success : AuthState()
    data class Error(val message: String) : AuthState()
}

// ==================== DASHBOARD VIEWMODEL ====================

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val geofenceRepository: GeofenceRepository,
    private val geofenceManager: GeofenceManager,
    private val securePrefs: SecurePreferences,
    private val application: Application
) : AndroidViewModel(application) {

    private val userId get() = securePrefs.getString(SecurePreferences.KEY_USER_ID) ?: ""

    val zones: StateFlow<List<GeofenceZone>> = flow {
        emitAll(geofenceRepository.getZones(userId))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lockState: StateFlow<LockState> = LockService.lockState

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    fun startLocationService() {
        val intent = LocationForegroundService.startIntent(application)
        application.startForegroundService(intent)
    }

    fun stopLocationService() {
        val intent = LocationForegroundService.stopIntent(application)
        application.startService(intent)
    }

    fun toggleZone(zone: GeofenceZone) {
        viewModelScope.launch {
            val newActive = !zone.isActive
            geofenceRepository.toggleZone(zone.id, newActive)
            if (newActive) {
                geofenceManager.addGeofence(zone)
            } else {
                geofenceManager.removeGeofences(listOf(zone.id))
            }
        }
    }

    fun deleteZone(zone: GeofenceZone) {
        viewModelScope.launch {
            geofenceManager.removeGeofences(listOf(zone.id))
            geofenceRepository.deleteZone(zone)
        }
    }

    fun setupAllGeofences() {
        viewModelScope.launch {
            val activeZones = geofenceRepository.getActiveZones(userId)
            geofenceManager.addGeofences(activeZones)
        }
    }
}

data class DashboardUiState(
    val isServiceRunning: Boolean = false,
    val currentLocationLat: Double? = null,
    val currentLocationLng: Double? = null,
    val activeZonesCount: Int = 0,
    val isAnomalyDetected: Boolean = false
)

// ==================== GEOFENCE ZONE VIEWMODEL ====================

@HiltViewModel
class GeofenceZoneViewModel @Inject constructor(
    private val geofenceRepository: GeofenceRepository,
    private val geofenceManager: GeofenceManager,
    private val securePrefs: SecurePreferences
) : ViewModel() {

    private val userId get() = securePrefs.getString(SecurePreferences.KEY_USER_ID) ?: ""

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    // Zone editor state
    private val _zoneEditor = MutableStateFlow(GeofenceZoneEditorState())
    val zoneEditor: StateFlow<GeofenceZoneEditorState> = _zoneEditor.asStateFlow()

    fun updateName(name: String) = _zoneEditor.update { it.copy(name = name) }
    fun updateDescription(desc: String) = _zoneEditor.update { it.copy(description = desc) }
    fun updateLatLng(lat: Double, lng: Double) = _zoneEditor.update { it.copy(lat = lat, lng = lng) }
    fun updateRadius(radius: Float) = _zoneEditor.update { it.copy(radius = radius) }
    fun updateLockType(type: LockType) = _zoneEditor.update { it.copy(lockType = type) }
    fun updateStartHour(hour: Int) = _zoneEditor.update { it.copy(startHour = hour) }
    fun updateEndHour(hour: Int) = _zoneEditor.update { it.copy(endHour = hour) }
    fun toggleDay(day: Int) = _zoneEditor.update {
        val days = if (day in it.enabledDays) it.enabledDays - day else it.enabledDays + day
        it.copy(enabledDays = days)
    }
    fun addLockedApp(pkg: String) = _zoneEditor.update {
        it.copy(lockedApps = it.lockedApps + pkg)
    }
    fun removeLockedApp(pkg: String) = _zoneEditor.update {
        it.copy(lockedApps = it.lockedApps - pkg)
    }

    fun loadZone(zoneId: String) {
        viewModelScope.launch {
            // Load existing zone for editing
            // Simplified: in real app fetch from DB
        }
    }

    fun saveZone() {
        viewModelScope.launch {
            val state = _zoneEditor.value
            if (state.name.isBlank()) {
                _saveState.value = SaveState.Error("Zone name cannot be empty")
                return@launch
            }
            if (state.lat == 0.0 && state.lng == 0.0) {
                _saveState.value = SaveState.Error("Please select a location on the map")
                return@launch
            }

            _saveState.value = SaveState.Loading
            val zone = GeofenceZone(
                userId = userId,
                name = state.name,
                description = state.description,
                latitude = state.lat,
                longitude = state.lng,
                radius = state.radius,
                lockType = state.lockType,
                startHour = state.startHour,
                endHour = state.endHour,
                enabledDays = state.enabledDays.toList(),
                lockedApps = state.lockedApps.toList()
            )

            val result = geofenceRepository.saveZone(zone)
            result.fold(
                onSuccess = {
                    geofenceManager.addGeofence(zone)
                    _saveState.value = SaveState.Success
                },
                onFailure = {
                    _saveState.value = SaveState.Error(it.message ?: "Failed to save zone")
                }
            )
        }
    }
}

data class GeofenceZoneEditorState(
    val name: String = "",
    val description: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val radius: Float = 100f,
    val lockType: LockType = LockType.OVERLAY,
    val startHour: Int = -1,
    val endHour: Int = -1,
    val enabledDays: Set<Int> = setOf(1,2,3,4,5,6,7),
    val lockedApps: Set<String> = emptySet()
)

sealed class SaveState {
    object Idle : SaveState()
    object Loading : SaveState()
    object Success : SaveState()
    data class Error(val message: String) : SaveState()
}

// ==================== LOCK VIEWMODEL ====================

@HiltViewModel
class LockViewModel @Inject constructor(
    private val pinManager: PinManager,
    private val intruderRepository: IntruderRepository,
    private val securePrefs: SecurePreferences
) : ViewModel() {

    private val _unlockState = MutableStateFlow<UnlockState>(UnlockState.Locked)
    val unlockState: StateFlow<UnlockState> = _unlockState.asStateFlow()

    val failedAttempts: Int get() = LockService.getLockState().failedAttempts

    fun verifyPin(pin: String) {
        if (pinManager.verifyPin(pin)) {
            LockService.resetFailedAttempts()
            _unlockState.value = UnlockState.Unlocked
        } else {
            LockService.incrementFailedAttempts()
            val attempts = LockService.getLockState().failedAttempts
            _unlockState.value = UnlockState.WrongPin(attempts)
            if (attempts >= 3) {
                _unlockState.value = UnlockState.MaxAttemptsReached
            }
        }
    }

    fun onBiometricSuccess() {
        LockService.resetFailedAttempts()
        _unlockState.value = UnlockState.Unlocked
    }

    fun saveIntruderLog(log: IntruderLog) {
        viewModelScope.launch {
            intruderRepository.saveLog(log)
        }
    }

    fun hasPinSet(): Boolean = pinManager.hasPinSet()

    fun setPin(pin: String) = pinManager.setPin(pin)
}

sealed class UnlockState {
    object Locked : UnlockState()
    object Unlocked : UnlockState()
    data class WrongPin(val attempts: Int) : UnlockState()
    object MaxAttemptsReached : UnlockState()
}

// ==================== SETTINGS VIEWMODEL ====================

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val pinManager: PinManager,
    private val securePrefs: SecurePreferences,
    private val intruderRepository: IntruderRepository
) : ViewModel() {

    val intruderLogs = intruderRepository.getAllLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _settings = MutableStateFlow(SettingsState())
    val settings: StateFlow<SettingsState> = _settings.asStateFlow()

    init {
        loadSettings()
    }

    private fun loadSettings() {
        _settings.value = SettingsState(
            biometricEnabled = securePrefs.getBoolean(SecurePreferences.KEY_BIOMETRIC_ENABLED, true),
            intruderDetectionEnabled = securePrefs.getBoolean(SecurePreferences.KEY_INTRUDER_DETECTION, true),
            hasPinSet = pinManager.hasPinSet()
        )
    }

    fun toggleBiometric(enabled: Boolean) {
        securePrefs.saveBoolean(SecurePreferences.KEY_BIOMETRIC_ENABLED, enabled)
        _settings.update { it.copy(biometricEnabled = enabled) }
    }

    fun toggleIntruderDetection(enabled: Boolean) {
        securePrefs.saveBoolean(SecurePreferences.KEY_INTRUDER_DETECTION, enabled)
        _settings.update { it.copy(intruderDetectionEnabled = enabled) }
    }

    fun setPin(pin: String) {
        pinManager.setPin(pin)
        _settings.update { it.copy(hasPinSet = true) }
    }

    fun clearPin() {
        pinManager.clearPin()
        _settings.update { it.copy(hasPinSet = false) }
    }

    fun clearIntruderLogs() {
        viewModelScope.launch {
            intruderRepository.clearAllLogs()
        }
    }
}

data class SettingsState(
    val biometricEnabled: Boolean = true,
    val intruderDetectionEnabled: Boolean = true,
    val hasPinSet: Boolean = false,
    val focusModeEnabled: Boolean = false,
    val darkModeEnabled: Boolean = false
)
