package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActionResult
import com.example.data.model.AppScreen
import com.example.data.model.AppSettings
import com.example.data.model.AuthResult
import com.example.data.model.CameraEvent
import com.example.data.model.CameraItem
import com.example.data.model.CameraKind
import com.example.data.model.CameraSourceType
import com.example.data.model.CustomStreamEntry
import com.example.data.model.EventFilter
import com.example.data.model.GridLayoutMode
import com.example.data.model.MainTab
import com.example.data.model.SnapshotInterval
import com.example.data.storage.PreferencesRepository
import com.example.data.storage.StreamUrlValidator
import com.example.data.network.RingRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class AuthDialogState(
    val isVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isResendingCode: Boolean = false,
    val requiresTwoFactor: Boolean = false,
    val preferredMode: Int = 0, // 0 = Email Sign-In, 1 = Refresh Token
    val twoFactorPrompt: String = "",
    val tsvState: String? = null,
    val phoneMasked: String? = null,
    val resendCooldownSecs: Int = 0,
    val statusNote: String? = null,
    val errorMessage: String? = null,
    val pendingEmail: String = "",
    val pendingPassword: String = "",
)

data class StreamEditorState(
    val isVisible: Boolean = false,
    val editingId: String? = null,
    val initialName: String = "",
    val initialUrl: String = "",
    val initialRoom: String = "",
    val linkedRingDeviceId: Long? = null,
)

data class MainUiState(
    val currentTab: MainTab = MainTab.CAMERAS,
    val currentScreen: AppScreen = AppScreen.Home,
    val isRingConnected: Boolean = false,
    val connectedEmail: String = "",
    val ringDevices: List<CameraItem> = emptyList(),
    val customStreams: List<CustomStreamEntry> = emptyList(),
    val cameras: List<CameraItem> = emptyList(),
    val events: List<CameraEvent> = emptyList(),
    val eventFilter: EventFilter = EventFilter.ALL,
    val settings: AppSettings = AppSettings(),
    val isRefreshingCameras: Boolean = false,
    val isLoadingEvents: Boolean = false,
    val isLoadingClip: Boolean = false,
    val deviceActionBusyIds: Set<String> = emptySet(),
    val snapshotEpoch: Long = System.currentTimeMillis() / 1000L,
    val statusBannerMessage: String? = null,
    val snackbarMessage: String? = null,
    val authDialog: AuthDialogState = AuthDialogState(),
    val streamEditor: StreamEditorState = StreamEditorState(),
    val showSetupGuide: Boolean = false,
    val pendingSirenCamera: CameraItem? = null,
) {
    val filteredEvents: List<CameraEvent>
        get() = when (eventFilter) {
            EventFilter.ALL -> events
            EventFilter.MOTION -> events.filter { it.isMotion }
            EventFilter.DING -> events.filter { it.isDing }
            EventFilter.ANSWERED -> events.filter { it.answered }
        }
}

class RingViewModel(
    private val ringRepository: RingRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MainUiState(
            isRingConnected = ringRepository.hasSession(),
            connectedEmail = ringRepository.currentSession()?.email.orEmpty(),
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        startSnapshotTicker()
        if (ringRepository.hasSession()) {
            refreshAll()
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            combine(
                preferencesRepository.settingsFlow,
                preferencesRepository.customStreamsFlow,
            ) { settings, streams -> settings to streams }
                .collect { (settings, streams) ->
                    _uiState.update { state ->
                        val merged = mergeCameras(state.ringDevices, streams)
                        state.copy(
                            settings = settings,
                            customStreams = streams,
                            cameras = merged,
                        )
                    }
                }
        }
    }

    private fun startSnapshotTicker() {
        viewModelScope.launch {
            while (true) {
                val intervalSec = _uiState.value.settings.snapshotInterval.seconds
                if (intervalSec > 0 && _uiState.value.isRingConnected) {
                    delay(intervalSec * 1000L)
                    if (_uiState.value.currentScreen is AppScreen.Home &&
                        _uiState.value.currentTab == MainTab.CAMERAS ||
                        _uiState.value.currentScreen is AppScreen.LivePlayer
                    ) {
                        _uiState.update { it.copy(snapshotEpoch = System.currentTimeMillis() / 1000L) }
                    }
                } else {
                    delay(2000L)
                }
            }
        }
    }

    private fun mergeCameras(
        ringDevices: List<CameraItem>,
        customStreams: List<CustomStreamEntry>,
    ): List<CameraItem> {
        val linkedByRingId = customStreams
            .filter { it.linkedRingDeviceId != null }
            .associateBy { it.linkedRingDeviceId!! }

        val enrichedRing = ringDevices.map { device ->
            val linked = device.ringDeviceId?.let { linkedByRingId[it] }
            if (linked != null) {
                device.copy(
                    liveStreamUrl = linked.streamUrl,
                    streamProtocol = StreamUrlValidator.detectProtocol(linked.streamUrl),
                    roomLabel = linked.roomLabel.ifBlank { device.roomLabel },
                )
            } else {
                device
            }
        }

        val standalone = customStreams
            .filter { it.linkedRingDeviceId == null || ringDevices.none { d -> d.ringDeviceId == it.linkedRingDeviceId } }
            .map { entry ->
                CameraItem(
                    id = "stream_${entry.id}",
                    name = entry.name,
                    kind = CameraKind.RTSP_BRIDGE,
                    sourceType = CameraSourceType.CUSTOM_STREAM,
                    roomLabel = entry.roomLabel,
                    liveStreamUrl = entry.streamUrl,
                    streamProtocol = StreamUrlValidator.detectProtocol(entry.streamUrl),
                    isOnline = true,
                )
            }

        return enrichedRing + standalone
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(currentTab = tab, currentScreen = AppScreen.Home) }
        if (tab == MainTab.EVENTS && _uiState.value.isRingConnected && _uiState.value.events.isEmpty()) {
            loadEvents()
        }
    }

    fun openCameraPlayer(cameraId: String) {
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.LivePlayer(cameraId),
                snapshotEpoch = System.currentTimeMillis() / 1000L,
            )
        }
    }

    fun navigateToAdjacentCamera(currentCameraId: String, step: Int) {
        val list = _uiState.value.cameras
        if (list.size <= 1) return
        val idx = list.indexOfFirst { it.id == currentCameraId }
        if (idx < 0) return
        val nextIdx = (idx + step + list.size) % list.size
        openCameraPlayer(list[nextIdx].id)
    }

    fun navigateBack() {
        _uiState.update { state ->
            when (state.currentScreen) {
                is AppScreen.ClipPlayer -> state.copy(currentScreen = AppScreen.Home)
                is AppScreen.LivePlayer -> state.copy(currentScreen = AppScreen.Home)
                AppScreen.Home -> state
            }
        }
    }

    fun refreshAll(triggerSnapshotCapture: Boolean = false) {
        if (!_uiState.value.isRingConnected) {
            _uiState.update { it.copy(snapshotEpoch = System.currentTimeMillis() / 1000L) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingCameras = true, statusBannerMessage = null) }
            if (triggerSnapshotCapture) {
                ringRepository.requestSnapshotRefresh()
            }
            when (val res = ringRepository.fetchDevices()) {
                is ActionResult.Success -> {
                    _uiState.update { state ->
                        val merged = mergeCameras(res.data, state.customStreams)
                        state.copy(
                            ringDevices = res.data,
                            cameras = merged,
                            isRefreshingCameras = false,
                            snapshotEpoch = System.currentTimeMillis() / 1000L,
                            statusBannerMessage = null,
                        )
                    }
                    loadEvents()
                }

                is ActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isRefreshingCameras = false,
                            statusBannerMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    fun refreshSnapshotsNow() {
        viewModelScope.launch {
            if (_uiState.value.isRingConnected) {
                ringRepository.requestSnapshotRefresh()
            }
            _uiState.update {
                it.copy(
                    snapshotEpoch = System.currentTimeMillis() / 1000L,
                    snackbarMessage = "Snapshots refreshed",
                )
            }
        }
    }

    fun loadEvents() {
        if (!_uiState.value.isRingConnected) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingEvents = true) }
            when (val res = ringRepository.fetchEventHistory(limit = 30)) {
                is ActionResult.Success -> {
                    _uiState.update {
                        it.copy(events = res.data, isLoadingEvents = false)
                    }
                }

                is ActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingEvents = false,
                            snackbarMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    fun setEventFilter(filter: EventFilter) {
        _uiState.update { it.copy(eventFilter = filter) }
    }

    fun playEventClip(event: CameraEvent) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingClip = true) }
            when (val res = ringRepository.fetchRecordingPlaybackUrl(event.dingId)) {
                is ActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingClip = false,
                            currentScreen = AppScreen.ClipPlayer(event, res.data),
                        )
                    }
                }

                is ActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingClip = false,
                            snackbarMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    fun playLatestClipForCamera(camera: CameraItem) {
        val matching = _uiState.value.events.firstOrNull {
            it.cameraId == camera.id && it.hasRecording
        } ?: _uiState.value.events.firstOrNull { it.cameraId == camera.id }

        if (matching != null) {
            playEventClip(matching)
        } else {
            _uiState.update {
                it.copy(snackbarMessage = "No recent Ring clip found for ${camera.name}.")
            }
        }
    }

    fun toggleFloodlight(camera: CameraItem) {
        val deviceId = camera.ringDeviceId ?: return
        if (_uiState.value.deviceActionBusyIds.contains(camera.id)) return
        viewModelScope.launch {
            _uiState.update { it.copy(deviceActionBusyIds = it.deviceActionBusyIds + camera.id) }
            val nextState = !camera.lightOn
            when (val res = ringRepository.setFloodlight(deviceId, nextState)) {
                is ActionResult.Success -> {
                    _uiState.update { state ->
                        val updatedRing = state.ringDevices.map {
                            if (it.id == camera.id) it.copy(lightOn = nextState) else it
                        }
                        state.copy(
                            ringDevices = updatedRing,
                            cameras = mergeCameras(updatedRing, state.customStreams),
                            deviceActionBusyIds = state.deviceActionBusyIds - camera.id,
                            snackbarMessage = "${camera.name} floodlight turned ${if (nextState) "on" else "off"}",
                        )
                    }
                }

                is ActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            deviceActionBusyIds = it.deviceActionBusyIds - camera.id,
                            snackbarMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    fun requestSirenToggle(camera: CameraItem) {
        if (camera.sirenOn) {
            executeSirenToggle(camera, turnOn = false)
        } else {
            _uiState.update { it.copy(pendingSirenCamera = camera) }
        }
    }

    fun dismissSirenDialog() {
        _uiState.update { it.copy(pendingSirenCamera = null) }
    }

    fun confirmSirenActivation() {
        val camera = _uiState.value.pendingSirenCamera ?: return
        _uiState.update { it.copy(pendingSirenCamera = null) }
        executeSirenToggle(camera, turnOn = true)
    }

    private fun executeSirenToggle(camera: CameraItem, turnOn: Boolean) {
        val deviceId = camera.ringDeviceId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(deviceActionBusyIds = it.deviceActionBusyIds + camera.id) }
            when (val res = ringRepository.setSiren(deviceId, turnOn)) {
                is ActionResult.Success -> {
                    _uiState.update { state ->
                        val updatedRing = state.ringDevices.map {
                            if (it.id == camera.id) it.copy(sirenOn = turnOn) else it
                        }
                        state.copy(
                            ringDevices = updatedRing,
                            cameras = mergeCameras(updatedRing, state.customStreams),
                            deviceActionBusyIds = state.deviceActionBusyIds - camera.id,
                            snackbarMessage = "${camera.name} siren turned ${if (turnOn) "on" else "off"}",
                        )
                    }
                }

                is ActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            deviceActionBusyIds = it.deviceActionBusyIds - camera.id,
                            snackbarMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    // --- Ring Sign-In Dialog ---

    private var resendTimerJob: kotlinx.coroutines.Job? = null

    fun openSignInDialog() {
        resendTimerJob?.cancel()
        _uiState.update { it.copy(authDialog = AuthDialogState(isVisible = true)) }
    }

    fun dismissSignInDialog() {
        resendTimerJob?.cancel()
        _uiState.update { it.copy(authDialog = AuthDialogState(isVisible = false)) }
    }

    fun setAuthMode(mode: Int) {
        _uiState.update {
            it.copy(
                authDialog = it.authDialog.copy(
                    preferredMode = mode,
                    errorMessage = null,
                    statusNote = null,
                )
            )
        }
    }

    fun backToCredentialsFromTwoFactor() {
        resendTimerJob?.cancel()
        _uiState.update {
            it.copy(
                authDialog = it.authDialog.copy(
                    requiresTwoFactor = false,
                    preferredMode = 0,
                    twoFactorPrompt = "",
                    tsvState = null,
                    phoneMasked = null,
                    resendCooldownSecs = 0,
                    statusNote = null,
                    errorMessage = null,
                )
            )
        }
    }

    fun switchToRefreshTokenTab() {
        resendTimerJob?.cancel()
        _uiState.update {
            it.copy(
                authDialog = it.authDialog.copy(
                    requiresTwoFactor = false,
                    preferredMode = 1,
                    resendCooldownSecs = 0,
                    statusNote = null,
                    errorMessage = null,
                )
            )
        }
    }

    fun clearAuthError() {
        _uiState.update {
            it.copy(authDialog = it.authDialog.copy(errorMessage = null))
        }
    }

    fun submitRingPasswordLogin(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.update {
                it.copy(authDialog = it.authDialog.copy(errorMessage = "Enter both email and password."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    authDialog = it.authDialog.copy(
                        isLoading = true,
                        errorMessage = null,
                        statusNote = null,
                        pendingEmail = email.trim(),
                        pendingPassword = password,
                    )
                )
            }
            handleAuthResult(ringRepository.loginWithPassword(email.trim(), password))
        }
    }

    fun resendRingTwoFactorCode() {
        val current = _uiState.value.authDialog
        if (current.isLoading || current.isResendingCode || current.resendCooldownSecs > 0) return
        if (current.pendingEmail.isBlank() || current.pendingPassword.isBlank()) {
            backToCredentialsFromTwoFactor()
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    authDialog = it.authDialog.copy(
                        isResendingCode = true,
                        errorMessage = null,
                        statusNote = null,
                    )
                )
            }
            val result = ringRepository.loginWithPassword(
                email = current.pendingEmail,
                password = current.pendingPassword,
            )
            handleAuthResult(result, isResend = true)
        }
    }

    fun submitRingTwoFactorCode(code: String) {
        val current = _uiState.value.authDialog
        if (code.isBlank()) {
            _uiState.update {
                it.copy(authDialog = it.authDialog.copy(errorMessage = "Enter the verification code."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    authDialog = it.authDialog.copy(
                        isLoading = true,
                        errorMessage = null,
                        statusNote = null,
                    )
                )
            }
            handleAuthResult(
                ringRepository.loginWithPassword(
                    email = current.pendingEmail,
                    password = current.pendingPassword,
                    twoFactorCode = code.trim(),
                )
            )
        }
    }

    fun submitRingRefreshToken(refreshToken: String, label: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(authDialog = it.authDialog.copy(isLoading = true, errorMessage = null, statusNote = null))
            }
            handleAuthResult(ringRepository.loginWithRefreshToken(refreshToken, label))
        }
    }

    private fun startResendCooldown(seconds: Int) {
        resendTimerJob?.cancel()
        if (seconds <= 0) return
        resendTimerJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                _uiState.update {
                    it.copy(authDialog = it.authDialog.copy(resendCooldownSecs = remaining))
                }
                delay(1000L)
                remaining--
            }
            _uiState.update {
                it.copy(authDialog = it.authDialog.copy(resendCooldownSecs = 0))
            }
        }
    }

    private fun handleAuthResult(result: AuthResult, isResend: Boolean = false) {
        when (result) {
            is AuthResult.Success -> {
                resendTimerJob?.cancel()
                _uiState.update {
                    it.copy(
                        isRingConnected = true,
                        connectedEmail = result.session.email,
                        authDialog = AuthDialogState(isVisible = false),
                        snackbarMessage = "Connected to Ring account",
                        statusBannerMessage = null,
                    )
                }
                refreshAll()
            }

            is AuthResult.TwoFactorRequired -> {
                _uiState.update {
                    it.copy(
                        authDialog = it.authDialog.copy(
                            isLoading = false,
                            isResendingCode = false,
                            requiresTwoFactor = true,
                            twoFactorPrompt = result.prompt,
                            tsvState = result.tsvState,
                            phoneMasked = result.phoneMasked,
                            statusNote = if (isResend) {
                                "Requested a fresh verification code from Ring."
                            } else {
                                null
                            },
                            errorMessage = null,
                        )
                    )
                }
                startResendCooldown(result.nextTimeInSecs)
            }

            is AuthResult.Error -> {
                _uiState.update {
                    it.copy(
                        authDialog = it.authDialog.copy(
                            isLoading = false,
                            isResendingCode = false,
                            errorMessage = result.message,
                        )
                    )
                }
            }
        }
    }

    fun disconnectRingAccount() {
        ringRepository.signOut()
        _uiState.update { state ->
            state.copy(
                isRingConnected = false,
                connectedEmail = "",
                ringDevices = emptyList(),
                events = emptyList(),
                cameras = mergeCameras(emptyList(), state.customStreams),
                statusBannerMessage = null,
                snackbarMessage = "Ring account disconnected & encrypted token removed",
            )
        }
    }

    // --- Custom RTSP / HLS Streams ---

    fun openAddStreamDialog() {
        _uiState.update { it.copy(streamEditor = StreamEditorState(isVisible = true)) }
    }

    fun openEditStreamDialog(entry: CustomStreamEntry) {
        _uiState.update {
            it.copy(
                streamEditor = StreamEditorState(
                    isVisible = true,
                    editingId = entry.id,
                    initialName = entry.name,
                    initialUrl = entry.streamUrl,
                    initialRoom = entry.roomLabel,
                    linkedRingDeviceId = entry.linkedRingDeviceId,
                )
            )
        }
    }

    fun openLinkStreamForRingCamera(camera: CameraItem) {
        val existing = _uiState.value.customStreams.firstOrNull {
            it.linkedRingDeviceId == camera.ringDeviceId
        }
        _uiState.update {
            it.copy(
                streamEditor = StreamEditorState(
                    isVisible = true,
                    editingId = existing?.id,
                    initialName = existing?.name ?: camera.name,
                    initialUrl = existing?.streamUrl ?: camera.liveStreamUrl.orEmpty(),
                    initialRoom = existing?.roomLabel ?: camera.roomLabel,
                    linkedRingDeviceId = camera.ringDeviceId,
                )
            )
        }
    }

    fun dismissStreamEditor() {
        _uiState.update { it.copy(streamEditor = StreamEditorState(isVisible = false)) }
    }

    fun saveCustomStream(
        name: String,
        url: String,
        room: String,
        linkedRingDeviceId: Long?,
    ) {
        val editor = _uiState.value.streamEditor
        val entry = CustomStreamEntry(
            id = editor.editingId ?: UUID.randomUUID().toString(),
            name = name.trim(),
            streamUrl = url.trim(),
            roomLabel = room.trim(),
            linkedRingDeviceId = linkedRingDeviceId,
        )
        viewModelScope.launch {
            preferencesRepository.saveStream(entry)
            _uiState.update {
                it.copy(
                    streamEditor = StreamEditorState(isVisible = false),
                    snackbarMessage = if (linkedRingDeviceId != null) {
                        "Live stream linked to ${entry.name}"
                    } else {
                        "Saved stream ${entry.name}"
                    },
                )
            }
        }
    }

    fun deleteCustomStream(streamId: String) {
        viewModelScope.launch {
            preferencesRepository.deleteStream(streamId)
            _uiState.update { it.copy(snackbarMessage = "Stream removed") }
        }
    }

    // --- Settings ---

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateSettings { it.copy(keepScreenOn = enabled) }
        }
    }

    fun setStartMuted(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateSettings { it.copy(startMuted = enabled) }
        }
    }

    fun setForceRtspTcp(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateSettings { it.copy(forceRtspTcp = enabled) }
        }
    }

    fun setSnapshotInterval(interval: SnapshotInterval) {
        viewModelScope.launch {
            preferencesRepository.updateSettings { it.copy(snapshotInterval = interval) }
        }
    }

    fun setLayoutMode(mode: GridLayoutMode) {
        viewModelScope.launch {
            preferencesRepository.updateSettings { it.copy(layoutMode = mode) }
        }
    }

    fun cycleLayoutMode() {
        val values = GridLayoutMode.entries
        val next = values[(_uiState.value.settings.layoutMode.ordinal + 1) % values.size]
        setLayoutMode(next)
    }

    fun setSetupGuideVisible(visible: Boolean) {
        _uiState.update { it.copy(showSetupGuide = visible) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    class Factory(
        private val ringRepository: RingRepository,
        private val preferencesRepository: PreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return RingViewModel(ringRepository, preferencesRepository) as T
        }
    }
}
