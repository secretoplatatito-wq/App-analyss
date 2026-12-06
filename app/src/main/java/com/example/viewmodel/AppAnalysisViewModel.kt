package com.example.viewmodel

import android.app.Application
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MaintenanceOutcome
import com.example.data.SettingsStore
import com.example.data.SystemTelemetryRepository
import com.example.model.AppMetricEntry
import com.example.model.BatchActionType
import com.example.model.ConfirmDialogState
import com.example.model.DeviceSpecsInfo
import com.example.model.DiagnosticSettings
import com.example.model.NavTab
import com.example.model.SortFilterMode
import com.example.model.SystemTelemetry
import com.example.model.ThemeMode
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
}

data class MainUiState(
    val currentTab: NavTab = NavTab.APPS,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val telemetry: SystemTelemetry = SystemTelemetry(),
    val allApps: List<AppMetricEntry> = emptyList(),
    val visibleApps: List<AppMetricEntry> = emptyList(),
    val searchQuery: String = "",
    val sortMode: SortFilterMode = SortFilterMode.ACTIVE_RAM,
    val selectedPackages: Set<String> = emptySet(),
    val isMultiSelectActive: Boolean = false,
    val confirmDialog: ConfirmDialogState? = null,
    val showSettingsSheet: Boolean = false,
    val settings: DiagnosticSettings = DiagnosticSettings(),
    val deviceSpecs: DeviceSpecsInfo = DeviceSpecsInfo(),
    val speedHistoryDownKbps: List<Float> = emptyList(),
    val speedHistoryUpKbps: List<Float> = emptyList(),
)

class AppAnalysisViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SystemTelemetryRepository(application.applicationContext)
    private val settingsStore = SettingsStore(application.applicationContext)

    private val _uiState = MutableStateFlow(
        MainUiState(settings = settingsStore.load()),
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
            )
            val downHistory = (state.speedHistoryDownKbps + (telemetry.downloadBytesPerSec / 1024f)).takeLast(24)
            val upHistory = (state.speedHistoryUpKbps + (telemetry.uploadBytesPerSec / 1024f)).takeLast(24)
            val validSelection = state.selectedPackages.intersect(scannedApps.map { it.packageName }.toSet())
            state.copy(
                isInitialLoading = false,
                isRefreshing = false,
                telemetry = telemetry,
                allApps = scannedApps,
                visibleApps = filtered,
                selectedPackages = validSelection,
                speedHistoryDownKbps = downHistory,
                speedHistoryUpKbps = upHistory,
            )
        }
    }

    fun loadDeviceSpecs() {
        viewModelScope.launch(Dispatchers.IO) {
            val specs = repository.readDeviceSpecs(_uiState.value.settings.rootEnabled)
            _uiState.update { it.copy(deviceSpecs = specs) }
        }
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
                visibleApps = applyFilterAndSort(state.allApps, query, state.sortMode),
            )
        }
    }

    fun updateSortMode(mode: SortFilterMode) {
        _uiState.update { state ->
            state.copy(
                sortMode = mode,
                visibleApps = applyFilterAndSort(state.allApps, state.searchQuery, mode),
            )
        }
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

    // --- Settings ---

    fun setSettingsVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = visible) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        updateSettings { it.copy(themeMode = mode) }
    }

    fun updateRefreshInterval(ms: Long) {
        updateSettings { it.copy(refreshIntervalMs = ms) }
    }

    fun updateUseFahrenheit(useFahrenheit: Boolean) {
        updateSettings { it.copy(useFahrenheit = useFahrenheit) }
    }

    fun updateRootEnabled(enabled: Boolean) {
        updateSettings { it.copy(rootEnabled = enabled) }
        refreshNow()
    }

    fun updateShowSystemApps(show: Boolean) {
        updateSettings { it.copy(showSystemApps = show) }
        refreshNow()
    }

    fun recheckRoot() {
        viewModelScope.launch {
            val hasRoot = withContext(Dispatchers.IO) { repository.checkRootStatus(forceRefresh = true) }
            _effects.tryEmit(
                UiEffect.ShowMessage(
                    if (hasRoot) "Root access confirmed (uid=0)" else "Root binary/permission not detected",
                ),
            )
            performScanOnce()
        }
    }

    private fun updateSettings(transform: (DiagnosticSettings) -> DiagnosticSettings) {
        _uiState.update { state ->
            val next = transform(state.settings)
            settingsStore.save(next)
            state.copy(settings = next)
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
        ): List<AppMetricEntry> {
            val q = query.trim().lowercase()
            val queryFiltered = if (q.isEmpty()) {
                apps
            } else {
                apps.filter {
                    it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                }
            }

            return when (mode) {
                SortFilterMode.ACTIVE_RAM -> {
                    // Hide apps that are inactive or using 0 RAM ("if the app is inactive or not using any ram or fully off then dont show")
                    queryFiltered
                        .filter { it.isActive && it.ramBytes > 0L }
                        .sortedWith(
                            compareByDescending<AppMetricEntry> { it.ramBytes }
                                .thenByDescending { it.netSpeedBytesPerSec },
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
                SortFilterMode.TOP_RAM -> {
                    queryFiltered
                        .filter { it.ramBytes > 0L || it.isActive }
                        .sortedByDescending { it.ramBytes }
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
        }
    }
}
