package com.example.viewmodel

import android.app.Application
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SoundEffectsManager
import com.example.data.DiagnosticReportFormatter
import com.example.data.MaintenanceOutcome
import com.example.data.SettingsStore
import com.example.data.ShizukuManager
import com.example.data.SystemTelemetryRepository
import com.example.model.ActiveDiagnosticAlert
import com.example.model.AlertRuleConfig
import com.example.model.AlertSeverity
import com.example.model.AppDesignMode
import com.example.model.AppMetricEntry
import com.example.model.AppStylePreset
import com.example.model.BatchActionType
import com.example.model.ConfirmDialogState
import com.example.model.DashboardCardId
import com.example.model.DashboardDensity
import com.example.model.DeviceSpecsInfo
import com.example.model.DiagnosticSettings
import com.example.model.MonitoringProfile
import com.example.model.MotionProfile
import com.example.model.NavTab
import com.example.model.OsThermalLevel
import com.example.model.ReportExportConfig
import com.example.model.SortFilterMode
import com.example.model.SoundAssetState
import com.example.model.SoundCategory
import com.example.model.SoundSettings
import com.example.model.SystemCapabilityEntry
import com.example.model.SystemTelemetry
import com.example.model.ThemeMode
import com.example.service.DiagnosticOverlayService
import com.example.util.Formatters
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
    val showReportExportDialog: Boolean = false,
    val reportExportConfig: ReportExportConfig = ReportExportConfig(),
    val fpsStepDown: Boolean = false,
    val settings: DiagnosticSettings = DiagnosticSettings(),
    val deviceSpecs: DeviceSpecsInfo = DeviceSpecsInfo(),
    val speedHistoryDownKbps: List<Float> = emptyList(),
    val speedHistoryUpKbps: List<Float> = emptyList(),
    val tempHistoryCelsius: List<Float> = emptyList(),
    val batteryHistoryPercent: List<Float> = emptyList(),
    val activeAlerts: List<ActiveDiagnosticAlert> = emptyList(),
    val soundAssetStates: List<SoundAssetState> = emptyList(),
    val capabilityMatrix: List<SystemCapabilityEntry> = emptyList(),
)

class AppAnalysisViewModel(application: Application) : AndroidViewModel(application) {
    private val shizukuManager = ShizukuManager(application.applicationContext)
    private val repository = SystemTelemetryRepository(
        context = application.applicationContext,
        shizukuManager = shizukuManager,
    )
    private val settingsStore = SettingsStore(application.applicationContext)
    private val soundEffectsManager = SoundEffectsManager(application.applicationContext)

    private val initialSettings = settingsStore.loadInitialBlocking()

    private val _uiState = MutableStateFlow(
        MainUiState(
            settings = initialSettings,
            showIntroOverlay = !initialSettings.hasSeenIntro,
            soundAssetStates = soundEffectsManager.getAssetStates(),
        ),
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<UiEffect>(extraBufferCapacity = 16)
    val effects: SharedFlow<UiEffect> = _effects.asSharedFlow()

    private var pollingJob: Job? = null
    private val dismissedAlertCooldowns = HashMap<String, Long>()
    private var previousAlertIds = emptySet<String>()

    init {
        viewModelScope.launch {
            shizukuManager.status.collect { status ->
                val wasBound = _uiState.value.telemetry.shizukuStatus.isReady
                _uiState.update { state ->
                    val nextTelemetry = state.telemetry.copy(shizukuStatus = status)
                    state.copy(
                        telemetry = nextTelemetry,
                        capabilityMatrix = repository.buildCapabilityMatrix(
                            telemetry = nextTelemetry,
                            useRoot = state.settings.rootEnabled,
                            useShizuku = state.settings.shizukuEnabled,
                        ),
                    )
                }
                if (!wasBound && status.isReady) {
                    playPrivilegeCue()
                    loadDeviceSpecs()
                }
            }
        }
        loadDeviceSpecs()
        startPolling()
    }

    fun registerShizukuListeners() {
        shizukuManager.registerListeners()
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
        playActionCue(SoundEffectsManager.CUE_REFRESH)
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
                useShizuku = settings.shizukuEnabled,
                includeSystemApps = settings.showSystemApps,
            )
        }

        val windowSize = settings.monitoringProfile.historyWindowSize
        val nowMs = System.currentTimeMillis()
        val evaluatedAlerts = evaluateSmartAlerts(telemetry, settings, nowMs)
        val newAlertIds = evaluatedAlerts.map { it.id }.toSet()
        if ((newAlertIds - previousAlertIds).isNotEmpty()) {
            playAlertCue()
        }
        previousAlertIds = newAlertIds

        _uiState.update { state ->
            val filtered = applyFilterAndSort(
                apps = scannedApps,
                query = state.searchQuery,
                mode = state.sortMode,
                ascending = state.sortAscending,
            )
            val downHistory = (state.speedHistoryDownKbps + (telemetry.downloadBytesPerSec / 1024f)).takeLast(windowSize)
            val upHistory = (state.speedHistoryUpKbps + (telemetry.uploadBytesPerSec / 1024f)).takeLast(windowSize)
            val currentTemp = telemetry.cpuTempCelsius ?: telemetry.batteryHealth.temperatureCelsius
            val tempHist = if (currentTemp > 0f) {
                (state.tempHistoryCelsius + currentTemp).takeLast(windowSize)
            } else {
                state.tempHistoryCelsius.takeLast(windowSize)
            }
            val battHist = (state.batteryHistoryPercent + telemetry.batteryHealth.levelPercent.toFloat()).takeLast(windowSize)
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
            val capabilities = repository.buildCapabilityMatrix(
                telemetry = telemetry,
                useRoot = state.settings.rootEnabled,
                useShizuku = state.settings.shizukuEnabled,
            )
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
                batteryHistoryPercent = battHist,
                activeAlerts = evaluatedAlerts,
                fpsStepDown = nextStepDown,
                capabilityMatrix = capabilities,
            )
        }
    }

    private fun evaluateSmartAlerts(
        telemetry: SystemTelemetry,
        settings: DiagnosticSettings,
        nowMs: Long,
    ): List<ActiveDiagnosticAlert> {
        val rules = settings.alertRules
        if (!rules.enabled) return emptyList()
        val alerts = mutableListOf<ActiveDiagnosticAlert>()

        fun addIfNotSuppressed(id: String, title: String, detail: String, severity: AlertSeverity) {
            val suppressedUntil = dismissedAlertCooldowns[id] ?: 0L
            if (nowMs < suppressedUntil) return
            alerts += ActiveDiagnosticAlert(
                id = id,
                title = title,
                detail = detail,
                severity = severity,
                timestampMs = nowMs,
            )
        }

        if (telemetry.usedRamPercent >= rules.ramThresholdPercent) {
            addIfNotSuppressed(
                id = "ram_high",
                title = "High RAM Pressure (${telemetry.usedRamPercent.toInt()}%)",
                detail = "${Formatters.formatBytes(telemetry.freeRamBytes)} remaining. Consider Quick RAM Boost.",
                severity = AlertSeverity.WARNING,
            )
        }

        val primaryTemp = telemetry.cpuTempCelsius ?: telemetry.batteryHealth.temperatureCelsius
        if (primaryTemp >= rules.tempThresholdCelsius) {
            addIfNotSuppressed(
                id = "temp_high",
                title = "Elevated Thermal Load (${Formatters.formatTemperature(primaryTemp, settings.useFahrenheit)})",
                detail = "OS Thermal State: ${telemetry.osThermalLevel.label}",
                severity = if (primaryTemp >= rules.tempThresholdCelsius + 5) AlertSeverity.CRITICAL else AlertSeverity.WARNING,
            )
        }

        if (telemetry.osThermalLevel >= OsThermalLevel.SEVERE) {
            addIfNotSuppressed(
                id = "thermal_throttle",
                title = "System Thermal Throttling (${telemetry.osThermalLevel.label})",
                detail = "Android PowerManager reports active thermal mitigation.",
                severity = AlertSeverity.CRITICAL,
            )
        }

        val batt = telemetry.batteryHealth
        if (batt.levelPercent in 1..rules.lowBatteryThresholdPercent && !batt.isCharging) {
            addIfNotSuppressed(
                id = "battery_low",
                title = "Low Battery (${batt.levelPercent}%)",
                detail = "Switch to Battery-Conscious monitoring profile to save power.",
                severity = AlertSeverity.INFO,
            )
        }
        if (batt.healthPercent != null && batt.healthPercent <= rules.batteryHealthWarnPercent) {
            addIfNotSuppressed(
                id = "battery_health",
                title = "Battery Wear Detected (${batt.healthPercent}%)",
                detail = "Estimated full capacity is ${batt.currentFullCapacityMah ?: 0} mAh vs ${batt.designCapacityMah ?: 0} mAh design.",
                severity = AlertSeverity.WARNING,
            )
        }
        return alerts
    }

    fun dismissAlert(alertId: String) {
        dismissedAlertCooldowns[alertId] = System.currentTimeMillis() + 60_000L
        _uiState.update { state ->
            state.copy(activeAlerts = state.activeAlerts.filterNot { it.id == alertId })
        }
        playUiTap()
    }

    fun loadDeviceSpecs() {
        viewModelScope.launch(Dispatchers.IO) {
            val s = _uiState.value.settings
            val specs = repository.readDeviceSpecs(s.rootEnabled, s.shizukuEnabled)
            _uiState.update { it.copy(deviceSpecs = specs) }
        }
    }

    fun runLatencyTest() {
        if (_uiState.value.isTestingPing) return
        playUiTap()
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

    // --- Diagnostic Report Studio ---

    fun openReportExport() {
        playUiTap()
        _uiState.update { it.copy(showReportExportDialog = true) }
    }

    fun dismissReportExport() {
        _uiState.update { it.copy(showReportExportDialog = false) }
    }

    fun updateReportExportConfig(config: ReportExportConfig) {
        playUiTap()
        _uiState.update { it.copy(reportExportConfig = config) }
    }

    fun buildFormattedReport(): String {
        val state = _uiState.value
        return DiagnosticReportFormatter.format(
            telemetry = state.telemetry,
            specs = state.deviceSpecs,
            apps = state.allApps,
            config = state.reportExportConfig,
            useFahrenheit = state.settings.useFahrenheit,
        )
    }

    fun shareDiagnosticReport() {
        val report = buildFormattedReport()
        _uiState.update { it.copy(showReportExportDialog = false) }
        _effects.tryEmit(UiEffect.ShareText(report))
    }

    fun notifyMessage(message: String) {
        _effects.tryEmit(UiEffect.ShowMessage(message))
    }

    fun getAppIcon(packageName: String): ImageBitmap? = repository.iconCache.getIcon(packageName)

    fun selectTab(tab: NavTab) {
        if (_uiState.value.currentTab != tab) {
            playTabSwitch()
        }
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
        playUiTap()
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
            val updated = if (currentlyProtected) settings.protectedPackages - packageName else settings.protectedPackages + packageName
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
        _uiState.update { it.copy(selectedPackages = emptySet(), isMultiSelectActive = false) }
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
            if (current.step < 3) state.copy(confirmDialog = current.copy(step = current.step + 1)) else state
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

        val settings = _uiState.value.settings
        val useRoot = settings.rootEnabled
        val useShizuku = settings.shizukuEnabled

        viewModelScope.launch {
            when (dialog) {
                is ConfirmDialogState.SingleForceStop -> {
                    val outcome = withContext(Dispatchers.IO) {
                        repository.forceStopApp(dialog.app.packageName, useRoot, useShizuku)
                    }
                    handleOutcome(outcome)
                }

                is ConfirmDialogState.SingleKill -> {
                    val outcome = withContext(Dispatchers.IO) {
                        repository.killBackgroundApp(dialog.app.packageName, useRoot, useShizuku)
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
                            useShizuku = useShizuku,
                        )
                    }
                    playActionCue(SoundEffectsManager.CUE_BOOST)
                    _effects.tryEmit(UiEffect.ShowMessage(msg))
                }

                is ConfirmDialogState.BatchConfirm -> {
                    executeBatch(dialog.action, dialog.apps, useRoot, useShizuku)
                    clearSelection()
                }

                is ConfirmDialogState.TripleUninstall -> {
                    if (dialog.step == 3 && dialog.acknowledgedFinalWarning) {
                        executeBatch(BatchActionType.UNINSTALL, dialog.apps, useRoot, useShizuku)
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
        useShizuku: Boolean,
    ) {
        var successCount = 0
        var lastSettingsPkg: String? = null
        val uninstallPackages = mutableListOf<String>()

        withContext(Dispatchers.IO) {
            for (app in apps) {
                val outcome = when (action) {
                    BatchActionType.CLEAR_CACHE -> repository.clearAppCache(app.packageName, useRoot, useShizuku)
                    BatchActionType.CLEAR_RAM -> repository.killBackgroundApp(app.packageName, useRoot, useShizuku)
                    BatchActionType.FORCE_STOP -> repository.forceStopApp(app.packageName, useRoot, useShizuku)
                    BatchActionType.UNINSTALL -> repository.uninstallApp(app.packageName, useRoot, useShizuku)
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
            playActionCue(SoundEffectsManager.CUE_BOOST)
            _effects.tryEmit(UiEffect.ShowMessage("${action.title}: completed for $successCount app(s)"))
        }
        if (lastSettingsPkg != null && successCount == 0) {
            _effects.tryEmit(UiEffect.ShowMessage("Grant Root or Shizuku for silent ${action.title} — opening App Info"))
            _effects.tryEmit(UiEffect.OpenAppSettings(lastSettingsPkg))
        }
        uninstallPackages.forEach { pkg ->
            _effects.tryEmit(UiEffect.LaunchUninstall(pkg))
        }
    }

    private fun handleOutcome(outcome: MaintenanceOutcome) {
        when (outcome) {
            is MaintenanceOutcome.Success -> {
                playActionCue(SoundEffectsManager.CUE_BOOST)
                _effects.tryEmit(UiEffect.ShowMessage(outcome.message))
            }
            is MaintenanceOutcome.OpenAppSettings -> {
                _effects.tryEmit(UiEffect.ShowMessage(outcome.reason))
                _effects.tryEmit(UiEffect.OpenAppSettings(outcome.packageName))
            }
            is MaintenanceOutcome.OpenUninstallIntent -> _effects.tryEmit(UiEffect.LaunchUninstall(outcome.packageName))
            is MaintenanceOutcome.Failure -> _effects.tryEmit(UiEffect.ShowMessage(outcome.message))
        }
    }

    // --- Shizuku & Cache Trim ---

    fun updateShizukuEnabled(enabled: Boolean) {
        playUiTap()
        updateSettings { it.copy(shizukuEnabled = enabled) }
        if (enabled) {
            shizukuManager.registerListeners()
            shizukuManager.autoBindIfPermitted()
        } else {
            shizukuManager.unbindUserService()
        }
        refreshNow()
    }

    fun connectShizuku() {
        playUiTap()
        if (!_uiState.value.settings.shizukuEnabled) {
            updateSettings { it.copy(shizukuEnabled = true) }
        }
        shizukuManager.registerListeners()
        val status = shizukuManager.requestPermissionOrBind()
        _effects.tryEmit(UiEffect.ShowMessage(status.lastMessage))
    }

    fun disconnectShizuku() {
        playUiTap()
        shizukuManager.unbindUserService()
        _effects.tryEmit(UiEffect.ShowMessage("Unbound Shizuku UserService"))
    }

    fun trimAllCachesWithPrivilege() {
        val settings = _uiState.value.settings
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                repository.trimAllCachesWithPrivilege(settings.rootEnabled, settings.shizukuEnabled)
            }
            handleOutcome(outcome)
            performScanOnce()
        }
    }

    // --- Settings, Studio, Profiles, Sounds ---

    fun setSettingsVisible(visible: Boolean) {
        playUiTap()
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
        playUiTap()
        updateSettings { it.copy(designMode = mode) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        playUiTap()
        updateSettings { it.copy(themeMode = mode) }
    }

    fun updateStylePreset(preset: AppStylePreset) {
        playUiTap()
        updateSettings { it.copy(stylePreset = preset) }
    }

    fun updateCompactMode(compact: Boolean) {
        updateSettings { it.copy(compactMode = compact) }
    }

    fun updateRefreshInterval(ms: Long) {
        updateSettings { it.copy(refreshIntervalMs = ms) }
    }

    fun selectMonitoringProfile(profile: MonitoringProfile) {
        playUiTap()
        updateSettings {
            it.copy(
                monitoringProfile = profile,
                refreshIntervalMs = profile.defaultIntervalMs,
            )
        }
        _effects.tryEmit(UiEffect.ShowMessage("Profile: ${profile.label} (${profile.defaultIntervalMs / 1000f}s)"))
    }

    fun updateMotionProfile(profile: MotionProfile) {
        playUiTap()
        updateSettings { it.copy(motionProfile = profile) }
    }

    fun updateAnimationIntensity(intensity: Float) {
        updateSettings { it.copy(animationIntensity = intensity.coerceIn(0.5f, 1.4f)) }
    }

    fun updateGlassOpacity(opacity: Float) {
        updateSettings { it.copy(glassSurfaceOpacity = opacity.coerceIn(0.40f, 0.92f)) }
    }

    fun updateGlassBlur(blur: Float) {
        updateSettings { it.copy(glassBlurIntensity = blur.coerceIn(0.5f, 1.4f)) }
    }

    fun updateDashboardDensity(density: DashboardDensity) {
        playUiTap()
        updateSettings { it.copy(dashboardDensity = density) }
    }

    fun moveDashboardCard(cardId: DashboardCardId, delta: Int) {
        playUiTap()
        updateSettings { settings ->
            val list = settings.dashboardOrder.toMutableList()
            val idx = list.indexOf(cardId)
            val targetIdx = idx + delta
            if (idx >= 0 && targetIdx in list.indices) {
                list.removeAt(idx)
                list.add(targetIdx, cardId)
            }
            settings.copy(dashboardOrder = list)
        }
    }

    fun toggleDashboardCardVisible(cardId: DashboardCardId, visible: Boolean) {
        playUiTap()
        updateSettings { settings ->
            val nextHidden = if (visible) settings.hiddenDashboardCards - cardId else settings.hiddenDashboardCards + cardId
            settings.copy(hiddenDashboardCards = nextHidden)
        }
    }

    fun updateSoundSettings(soundSettings: SoundSettings) {
        updateSettings { it.copy(soundSettings = soundSettings) }
        if (soundSettings.enabled) {
            soundEffectsManager.play(SoundEffectsManager.CUE_TAP, SoundCategory.UI_TAP, soundSettings)
        }
    }

    fun updateAlertRules(alertRules: AlertRuleConfig) {
        updateSettings { it.copy(alertRules = alertRules) }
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
        if (!enabled) _uiState.update { it.copy(fpsStepDown = false) }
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
                playPrivilegeCue()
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

    fun playUiTap() {
        soundEffectsManager.play(SoundEffectsManager.CUE_TAP, SoundCategory.UI_TAP, _uiState.value.settings.soundSettings)
    }

    private fun playTabSwitch() {
        soundEffectsManager.play(SoundEffectsManager.CUE_TAB, SoundCategory.NAVIGATION, _uiState.value.settings.soundSettings)
    }

    private fun playActionCue(cueKey: String) {
        soundEffectsManager.play(cueKey, SoundCategory.TELEMETRY_ACTION, _uiState.value.settings.soundSettings)
    }

    private fun playPrivilegeCue() {
        soundEffectsManager.play(SoundEffectsManager.CUE_PRIVILEGE, SoundCategory.TELEMETRY_ACTION, _uiState.value.settings.soundSettings)
    }

    private fun playAlertCue() {
        soundEffectsManager.play(SoundEffectsManager.CUE_ALERT, SoundCategory.ALERT, _uiState.value.settings.soundSettings)
    }

    private fun updateSettings(transform: (DiagnosticSettings) -> DiagnosticSettings) {
        val nextSettings = transform(_uiState.value.settings)
        _uiState.update { state ->
            state.copy(
                settings = nextSettings,
                capabilityMatrix = repository.buildCapabilityMatrix(
                    telemetry = state.telemetry,
                    useRoot = nextSettings.rootEnabled,
                    useShizuku = nextSettings.shizukuEnabled,
                ),
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            settingsStore.save(nextSettings)
        }
    }

    override fun onCleared() {
        super.onCleared()
        shizukuManager.unregisterListeners()
        soundEffectsManager.release()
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
