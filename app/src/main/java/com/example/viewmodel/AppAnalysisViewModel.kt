package com.example.viewmodel

import android.app.Application
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MaintenanceOutcome
import com.example.data.SettingsStore
import com.example.data.SystemTelemetryRepository
import com.example.model.AppDesignMode
import com.example.model.AppMetricEntry
import com.example.model.AppStylePreset
import com.example.model.BatchActionType
import com.example.model.ConfirmDialogState
import com.example.model.DeviceSpecsInfo
import com.example.model.DiagnosticSettings
import com.example.model.NavTab
import com.example.model.SortFilterMode
import com.example.model.SystemTelemetry
import com.example.model.ThemeMode
import com.example.service.DiagnosticOverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiEffect {
    data class ShowMessage(val message: String) : UiEffect
    data class OpenAppSettings(val packageName: String) : UiEffect
    data class LaunchUninstall(val packageName: String) : UiEffect
    data class LaunchApp(val packageName: String) : UiEffect
    data class ShareText(val reportText: String) : UiEffect
}

data class MainUiState(
    val currentTab: NavTab = NavTab.APPS,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isTestingPing: Boolean = false,
    val isConnectingRoot: Boolean = false,
    val telemetry: SystemTelemetry = SystemTelemetry(),
    val allApps: List<AppMetricEntry> = emptyList(),
    val visibleApps: List<AppMetricEntry> = emptyList(),
    val searchQuery: String = "",
    val sortMode: SortFilterMode = SortFilterMode.ACTIVE_RAM,
    val sortAscending: Boolean = false,
    val selectedPackages: Set<String> = emptySet(),
    val isMultiSelectActive: Boolean = false,
    val inspectedApp: AppMetricEntry? = null,
    val confirmDialog: ConfirmDialogState? = null,
    val showSettingsSheet: Boolean = false,
    val showAboutSheet: Boolean = false,
    val showIntroOverlay: Boolean = false,
    val fpsStepDown: Boolean = false,
    val settings: DiagnosticSettings = DiagnosticSettings(),
    val deviceSpecs: DeviceSpecsInfo = DeviceSpecsInfo(),
    val speedHistoryDownKbps: List<Float> = emptyList(),
    val speedHistoryUpKbps: List<Float> = emptyList(),
    val tempHistoryCelsius: List<Float> = emptyList(),
)

class AppAnalysisViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SystemTelemetryRepository(application.applicationContext)
    private val settingsStore = SettingsStore(application.applicationContext)

    private val initialSettings = settingsStore.loadInitialBlocking()

    private val _uiState = MutableStateFlow(
        MainUiState(
            settings = initialSettings,
            showIntroOverlay = !initialSettings.hasSeenIntro,
        ),
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<UiEffect>(extraBufferCapacity = 16)
    val effects: SharedFlow<UiEffect> = _effects.asSharedFlow()

    private var pollingJob: Job? = null

    init {
        loadDeviceSpecs()
        startPolling()
    }

    fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch {
            while (isActive) {
                performScanOnce()
                delay(_uiState.value.settings.refreshIntervalMs)
            }
        }
    }

    fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun refreshNow() {
        viewModelScope.launch {
            performScanOnce()
        }
    }

    private suspend fun performScanOnce() {
        _uiState.update { it.copy(isRefreshing = true) }
        val settings = _uiState.value.settings
        val (telemetry, scannedApps) = withContext(Dispatchers.IO) {
            repository.scanSystemAndApps(
                useRoot = settings.rootEnabled,
                includeSystemApps = settings.showSystemApps,
            )
        }

        _uiState.update { state ->
            val filtered = applyFilterAndSort(
                apps = scannedApps,
                query = state.searchQuery,
                mode = state.sortMode,
                ascending = state.sortAscending,
            )
            val downHistory = (state.speedHistoryDownKbps + (telemetry.downloadBytesPerSec / 1024f)).takeLast(24)
            val upHistory = (state.speedHistoryUpKbps + (telemetry.uploadBytesPerSec / 1024f)).takeLast(24)
            val currentTemp = telemetry.cpuTempCelsius ?: telemetry.batteryHealth.temperatureCelsius
            val tempHist = if (currentTemp > 0f) (state.tempHistoryCelsius + currentTemp).takeLast(24) else state.tempHistoryCelsius
            val validSelection = state.selectedPackages.intersect(scannedApps.map { it.packageName }.toSet())
            val refreshedInspected = state.inspectedApp?.let { old ->
                scannedApps.firstOrNull { it.packageName == old.packageName }
            }
            val nextStepDown = when {
                !state.settings.adaptiveQualityEnabled -> false
                telemetry.currentFps in 1..41 -> true
                telemetry.currentFps >= 52 -> false
                else -> state.fpsStepDown
            }
            state.copy(
                isInitialLoading = false,
                isRefreshing = false,
                telemetry = telemetry,
                allApps = scannedApps,
                visibleApps = filtered,
                selectedPackages = validSelection,
                inspectedApp = refreshedInspected,
                speedHistoryDownKbps = downHistory,
                speedHistoryUpKbps = upHistory,
                tempHistoryCelsius = tempHist,
                fpsStepDown = nextStepDown,
            )
        }
    }

    fun loadDeviceSpecs() {
        viewModelScope.launch(Dispatchers.IO) {
            val specs = repository.readDeviceSpecs(_uiState.value.settings.rootEnabled)
            _uiState.update { it.copy(deviceSpecs = specs) }
        }
    }

    fun runLatencyTest() {
        if (_uiState.value.isTestingPing) return
        _uiState.update { it.copy(isTestingPing = true) }
        viewModelScope.launch {
            val latency = withContext(Dispatchers.IO) { repository.measureNetworkLatencyMs() }
            _uiState.update { state ->
                state.copy(
                    isTestingPing = false,
                    telemetry = state.telemetry.copy(pingLatencyMs = latency),
                )
            }
            _effects.tryEmit(
                UiEffect.ShowMessage(
                    if (latency != null) "Network ping: ${latency} ms (1.1.1.1)" else "Ping check failed — device offline or blocked",
                ),
            )
        }
    }

    fun shareDiagnosticReport() {
        val state = _uiState.value
        val report = repository.buildDiagnosticReportText(
            telemetry = state.telemetry,
            specs = state.deviceSpecs,
            apps = state.allApps,
            useFahrenheit = state.settings.useFahrenheit,
        )
        _effects.tryEmit(UiEffect.ShareText(report))
    }

    fun getAppIcon(packageName: String): ImageBitmap? = repository.iconCache.getIcon(packageName)

    fun selectTab(tab: NavTab) {
        _uiState.update { it.copy(currentTab = tab) }
        if (tab == NavTab.SPECS) {
            loadDeviceSpecs()
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                visibleApps = applyFilterAndSort(state.allApps, query, state.sortMode, state.sortAscending),
            )
        }
    }

    fun updateSortMode(mode: SortFilterMode) {
        _uiState.update { state ->
            state.copy(
                sortMode = mode,
                visibleApps = applyFilterAndSort(state.allApps, state.searchQuery, mode, state.sortAscending),
            )
        }
    }

    fun toggleSortDirection() {
        _uiState.update { state ->
            val nextAsc = !state.sortAscending
            state.copy(
                sortAscending = nextAsc,
                visibleApps = applyFilterAndSort(state.allApps, state.searchQuery, state.sortMode, nextAsc),
            )
        }
    }

    fun inspectApp(app: AppMetricEntry?) {
        _uiState.update { it.copy(inspectedApp = app) }
    }

    fun launchApp(packageName: String) {
        _effects.tryEmit(UiEffect.LaunchApp(packageName))
    }

    fun openAppInfoSettings(packageName: String) {
        _effects.tryEmit(UiEffect.OpenAppSettings(packageName))
    }

    fun toggleProtectedPackage(packageName: String) {
        val currentlyProtected = _uiState.value.settings.protectedPackages.contains(packageName)
        updateSettings { settings ->
            val updated = if (currentlyProtected) {
                settings.protectedPackages - packageName
            } else {
                settings.protectedPackages + packageName
            }
            settings.copy(protectedPackages = updated)
        }
        _effects.tryEmit(
            UiEffect.ShowMessage(
                if (currentlyProtected) "Removed protection for $packageName" else "Pinned & protected $packageName from RAM Boost",
            ),
        )
    }

    fun toggleMultiSelectMode(enabled: Boolean? = null) {
        _uiState.update { state ->
            val next = enabled ?: !state.isMultiSelectActive
            state.copy(
                isMultiSelectActive = next,
                selectedPackages = if (next) state.selectedPackages else emptySet(),
            )
        }
    }

    fun toggleAppSelection(packageName: String) {
        _uiState.update { state ->
            val updated = if (state.selectedPackages.contains(packageName)) {
                state.selectedPackages - packageName
            } else {
                state.selectedPackages + packageName
            }
            state.copy(
                isMultiSelectActive = updated.isNotEmpty() || state.isMultiSelectActive,
                selectedPackages = updated,
            )
        }
    }

    fun selectAllVisible() {
        _uiState.update { state ->
            state.copy(
                isMultiSelectActive = true,
                selectedPackages = state.visibleApps.map { it.packageName }.toSet(),
            )
        }
    }

    fun clearSelection() {
        _uiState.update {
            it.copy(
                selectedPackages = emptySet(),
                isMultiSelectActive = false,
            )
        }
    }

    // --- Confirmation Prompts ---

    fun requestSingleForceStop(app: AppMetricEntry) {
        _uiState.update { it.copy(confirmDialog = ConfirmDialogState.SingleForceStop(app)) }
    }

    fun requestSingleKill(app: AppMetricEntry) {
        _uiState.update { it.copy(confirmDialog = ConfirmDialogState.SingleKill(app)) }
    }

    fun requestSingleUninstall(app: AppMetricEntry) {
        _uiState.update {
            it.copy(
                inspectedApp = null,
                confirmDialog = ConfirmDialogState.TripleUninstall(apps = listOf(app), step = 1),
            )
        }
    }

    fun requestQuickRamBoost() {
        val state = _uiState.value
        val protected = state.settings.protectedPackages
        val killable = state.allApps.filter {
            it.isBackgroundInactive &&
                it.packageName != getApplication<Application>().packageName &&
                !protected.contains(it.packageName)
        }
        val reclaimBytes = killable.sumOf { it.ramBytes }
        _uiState.update {
            it.copy(
                confirmDialog = ConfirmDialogState.QuickRamBoost(
                    killableCount = killable.size,
                    reclaimableBytes = reclaimBytes,
                ),
            )
        }
    }

    fun requestBatchAction(action: BatchActionType) {
        val state = _uiState.value
        val selected = state.allApps.filter { state.selectedPackages.contains(it.packageName) }
        if (selected.isEmpty()) return

        val dialog = if (action == BatchActionType.UNINSTALL) {
            ConfirmDialogState.TripleUninstall(apps = selected, step = 1)
        } else {
            ConfirmDialogState.BatchConfirm(action = action, apps = selected)
        }
        _uiState.update { it.copy(confirmDialog = dialog) }
    }

    fun advanceTripleUninstallStep() {
        _uiState.update { state ->
            val current = state.confirmDialog as? ConfirmDialogState.TripleUninstall ?: return@update state
            if (current.step < 3) {
                state.copy(confirmDialog = current.copy(step = current.step + 1))
            } else {
                state
            }
        }
    }

    fun setTripleUninstallAcknowledgement(checked: Boolean) {
        _uiState.update { state ->
            val current = state.confirmDialog as? ConfirmDialogState.TripleUninstall ?: return@update state
            state.copy(confirmDialog = current.copy(acknowledgedFinalWarning = checked))
        }
    }

    fun dismissConfirmDialog() {
        _uiState.update { it.copy(confirmDialog = null) }
    }

    fun executeConfirmedDialog() {
        val dialog = _uiState.value.confirmDialog ?: return
        _uiState.update { it.copy(confirmDialog = null) }

        val useRoot = _uiState.value.settings.rootEnabled
        viewModelScope.launch {
            when (dialog) {
                is ConfirmDialogState.SingleForceStop -> {
                    val outcome = withContext(Dispatchers.IO) {
                        repository.forceStopApp(dialog.app.packageName, useRoot)
                    }
                    handleOutcome(outcome)
                }

                is ConfirmDialogState.SingleKill -> {
                    val outcome = withContext(Dispatchers.IO) {
                        repository.killBackgroundApp(dialog.app.packageName, useRoot)
                    }
                    handleOutcome(outcome)
                }

                is ConfirmDialogState.QuickRamBoost -> {
                    val state = _uiState.value
                    val killablePkgs = state.allApps
                        .filter { it.isBackgroundInactive || it.ramBytes > 0L }
                        .map { it.packageName }
                    val msg = withContext(Dispatchers.IO) {
                        repository.performQuickRamBoost(
                            killablePackages = killablePkgs,
                            protectedPackages = state.settings.protectedPackages,
                            useRoot = useRoot,
                        )
                    }
                    _effects.tryEmit(UiEffect.ShowMessage(msg))
                }

                is ConfirmDialogState.BatchConfirm -> {
                    executeBatch(dialog.action, dialog.apps, useRoot)
                    clearSelection()
                }

                is ConfirmDialogState.TripleUninstall -> {
                    if (dialog.step == 3 && dialog.acknowledgedFinalWarning) {
                        executeBatch(BatchActionType.UNINSTALL, dialog.apps, useRoot)
                        clearSelection()
                    }
                }
            }
            delay(350L)
            performScanOnce()
        }
    }

    private suspend fun executeBatch(
        action: BatchActionType,
        apps: List<AppMetricEntry>,
        useRoot: Boolean,
    ) {
        var successCount = 0
        var lastSettingsPkg: String? = null
        val uninstallPackages = mutableListOf<String>()

        withContext(Dispatchers.IO) {
            for (app in apps) {
                val outcome = when (action) {
                    BatchActionType.CLEAR_CACHE -> repository.clearAppCache(app.packageName, useRoot)
                    BatchActionType.CLEAR_RAM -> repository.killBackgroundApp(app.packageName, useRoot)
                    BatchActionType.FORCE_STOP -> repository.forceStopApp(app.packageName, useRoot)
                    BatchActionType.UNINSTALL -> repository.uninstallApp(app.packageName, useRoot)
                }
                when (outcome) {
                    is MaintenanceOutcome.Success -> successCount++
                    is MaintenanceOutcome.OpenAppSettings -> lastSettingsPkg = outcome.packageName
                    is MaintenanceOutcome.OpenUninstallIntent -> uninstallPackages.add(outcome.packageName)
                    is MaintenanceOutcome.Failure -> _effects.tryEmit(UiEffect.ShowMessage(outcome.message))
                }
            }
        }

        if (successCount > 0) {
            _effects.tryEmit(UiEffect.ShowMessage("${action.title}: completed for $successCount app(s)"))
        }
        if (lastSettingsPkg != null && successCount == 0) {
            _effects.tryEmit(
                UiEffect.ShowMessage("Root unavailable — opening App Info for manual ${action.title}"),
            )
            _effects.tryEmit(UiEffect.OpenAppSettings(lastSettingsPkg))
        }
        uninstallPackages.forEach { pkg ->
            _effects.tryEmit(UiEffect.LaunchUninstall(pkg))
        }
    }

    private fun handleOutcome(outcome: MaintenanceOutcome) {
        when (outcome) {
            is MaintenanceOutcome.Success -> _effects.tryEmit(UiEffect.ShowMessage(outcome.message))
            is MaintenanceOutcome.OpenAppSettings -> {
                _effects.tryEmit(UiEffect.ShowMessage(outcome.reason))
                _effects.tryEmit(UiEffect.OpenAppSettings(outcome.packageName))
            }
            is MaintenanceOutcome.OpenUninstallIntent -> _effects.tryEmit(UiEffect.LaunchUninstall(outcome.packageName))
            is MaintenanceOutcome.Failure -> _effects.tryEmit(UiEffect.ShowMessage(outcome.message))
        }
    }

    // --- Settings, Intro, About, Motion ---

    fun setSettingsVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = visible) }
    }

    fun setAboutVisible(visible: Boolean) {
        _uiState.update { it.copy(showAboutSheet = visible) }
    }

    fun dismissIntro() {
        _uiState.update { it.copy(showIntroOverlay = false) }
        if (!_uiState.value.settings.hasSeenIntro) {
            updateSettings { it.copy(hasSeenIntro = true) }
        }
    }

    fun replayIntro() {
        _uiState.update { it.copy(showSettingsSheet = false, showIntroOverlay = true) }
    }

    fun updateDesignMode(mode: AppDesignMode) {
        updateSettings { it.copy(designMode = mode) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        updateSettings { it.copy(themeMode = mode) }
    }

    fun updateStylePreset(preset: AppStylePreset) {
        updateSettings { it.copy(stylePreset = preset) }
    }

    fun updateCompactMode(compact: Boolean) {
        updateSettings { it.copy(compactMode = compact) }
    }

    fun updateRefreshInterval(ms: Long) {
        updateSettings { it.copy(refreshIntervalMs = ms) }
    }

    fun updateUseFahrenheit(useFahrenheit: Boolean) {
        updateSettings {
            val next = it.copy(useFahrenheit = useFahrenheit)
            syncOverlayService(next)
            next
        }
    }

    fun updateGyro3DEnabled(enabled: Boolean) {
        updateSettings { it.copy(gyro3DEnabled = enabled) }
    }

    fun updateReduceMotion(enabled: Boolean) {
        updateSettings { it.copy(reduceMotion = enabled) }
    }

    fun updateUseDynamicColor(enabled: Boolean) {
        updateSettings { it.copy(useDynamicColor = enabled) }
    }

    fun updateAdaptiveQualityEnabled(enabled: Boolean) {
        updateSettings { it.copy(adaptiveQualityEnabled = enabled) }
        if (!enabled) {
            _uiState.update { it.copy(fpsStepDown = false) }
        }
    }

    fun updateOverlayHudEnabled(enabled: Boolean) {
        updateSettings {
            val next = it.copy(overlayHudEnabled = enabled)
            syncOverlayService(next)
            next
        }
    }

    fun updateLiveNotificationEnabled(enabled: Boolean) {
        updateSettings {
            val next = it.copy(liveNotificationEnabled = enabled)
            syncOverlayService(next)
            next
        }
    }

    fun syncOverlayService(settings: DiagnosticSettings = _uiState.value.settings) {
        runCatching {
            DiagnosticOverlayService.syncServiceState(
                context = getApplication<Application>().applicationContext,
                showOverlay = settings.overlayHudEnabled,
                showNotification = settings.liveNotificationEnabled,
                useFahrenheit = settings.useFahrenheit,
            )
        }
    }

    fun updateRootEnabled(enabled: Boolean) {
        if (enabled) {
            connectRootAccess()
        } else {
            updateSettings { it.copy(rootEnabled = false) }
            refreshNow()
        }
    }

    fun connectRootAccess() {
        if (_uiState.value.isConnectingRoot) return
        _uiState.update { it.copy(isConnectingRoot = true) }
        viewModelScope.launch {
            val (granted, msg) = withContext(Dispatchers.IO) {
                repository.connectRootAccess()
            }
            updateSettings { it.copy(rootEnabled = granted) }
            _uiState.update { it.copy(isConnectingRoot = false) }
            _effects.tryEmit(UiEffect.ShowMessage(msg))
            if (granted) {
                performScanOnce()
                loadDeviceSpecs()
            }
        }
    }

    fun updateShowSystemApps(show: Boolean) {
        updateSettings { it.copy(showSystemApps = show) }
        refreshNow()
    }

    fun recheckRoot() {
        connectRootAccess()
    }

    private fun updateSettings(transform: (DiagnosticSettings) -> DiagnosticSettings) {
        val nextSettings = transform(_uiState.value.settings)
        _uiState.update { state ->
            state.copy(settings = nextSettings)
        }
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.save(nextSettings)
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.iconCache.clear()
        stopPolling()
    }

    companion object {
        fun applyFilterAndSort(
            apps: List<AppMetricEntry>,
            query: String,
            mode: SortFilterMode,
            ascending: Boolean = false,
        ): List<AppMetricEntry> {
            val q = query.trim().lowercase()
            val queryFiltered = if (q.isEmpty()) {
                apps
            } else {
                apps.filter {
                    it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                }
            }

            val base = when (mode) {
                SortFilterMode.ACTIVE_RAM -> {
                    queryFiltered
                        .filter { it.isActive }
                        .sortedWith(
                            compareByDescending<AppMetricEntry> { it.ramBytes }
                                .thenByDescending { it.netSpeedBytesPerSec }
                                .thenByDescending { it.lastTimeUsedMs }
                                .thenByDescending { it.totalDataBytes + it.cacheBytes },
                        )
                }
                SortFilterMode.INTERNET -> {
                    queryFiltered
                        .filter { it.isUsingInternet || it.totalDataBytes > 0L }
                        .sortedWith(
                            compareByDescending<AppMetricEntry> { it.netSpeedBytesPerSec }
                                .thenByDescending { it.totalDataBytes },
                        )
                }
                SortFilterMode.KILLABLE -> {
                    queryFiltered
                        .filter { it.isBackgroundInactive && (it.ramBytes > 0L || it.isActive) }
                        .sortedWith(
                            compareByDescending<AppMetricEntry> { it.ramBytes }
                                .thenByDescending { it.lastTimeUsedMs },
                        )
                }
                SortFilterMode.TOP_RAM -> {
                    queryFiltered
                        .filter { it.ramBytes > 0L || it.isActive }
                        .sortedWith(
                            compareByDescending<AppMetricEntry> { it.ramBytes }
                                .thenByDescending { it.lastTimeUsedMs },
                        )
                }
                SortFilterMode.CACHE -> {
                    queryFiltered
                        .filter { it.cacheBytes > 0L || it.isActive }
                        .sortedByDescending { it.cacheBytes }
                }
                SortFilterMode.STORAGE -> {
                    queryFiltered
                        .filter { it.totalStorageBytes > 0L || it.isActive }
                        .sortedByDescending { it.totalStorageBytes }
                }
                SortFilterMode.BATTERY -> {
                    queryFiltered
                        .filter { it.batterySharePercent > 0f || it.isActive }
                        .sortedWith(
                            compareByDescending<AppMetricEntry> { it.batterySharePercent }
                                .thenByDescending { it.ramBytes },
                        )
                }
            }
            return if (ascending) base.reversed() else base
        }
    }
}
