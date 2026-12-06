package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.NavTab
import com.example.model.ThemeMode
import com.example.ui.components.DiagnosticConfirmationDialogs
import com.example.ui.screens.AppDetailSheet
import com.example.ui.screens.AppsMonitorScreen
import com.example.ui.screens.DeviceSpecsScreen
import com.example.ui.screens.DiagnosticsDashboardScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.theme.AppAnalysisTheme
import com.example.viewmodel.AppAnalysisViewModel
import com.example.viewmodel.UiEffect

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: AppAnalysisViewModel = viewModel()
            AppAnalysisRoot(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppAnalysisRoot(viewModel: AppAnalysisViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Pause real-time polling when app goes to background to keep RAM/battery minimal
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.startPolling()
                Lifecycle.Event.ON_STOP -> viewModel.stopPolling()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is UiEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                is UiEffect.OpenAppSettings -> {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", effect.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(intent) }
                }
                is UiEffect.LaunchUninstall -> {
                    val intent = Intent(Intent.ACTION_DELETE).apply {
                        data = Uri.fromParts("package", effect.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(intent) }
                }
                is UiEffect.LaunchApp -> {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(effect.packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (launchIntent != null) {
                        runCatching { context.startActivity(launchIntent) }
                    } else {
                        snackbarHostState.showSnackbar("No launcher activity for ${effect.packageName}")
                    }
                }
                is UiEffect.ShareText -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "App Analysis Diagnostic Report")
                        putExtra(Intent.EXTRA_TEXT, effect.reportText)
                    }
                    val chooser = Intent.createChooser(shareIntent, "Share Diagnostic Report").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { context.startActivity(chooser) }
                }
            }
        }
    }

    if (state.currentTab != NavTab.APPS) {
        BackHandler { viewModel.selectTab(NavTab.APPS) }
    }

    val isDark = when (state.settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    AppAnalysisTheme(
        darkTheme = isDark,
        stylePreset = state.settings.stylePreset,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = when (state.currentTab) {
                                    NavTab.APPS -> stringResource(R.string.app_name)
                                    NavTab.DIAGNOSTICS -> stringResource(R.string.nav_diagnostics)
                                    NavTab.SPECS -> stringResource(R.string.nav_specs)
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        actions = {
                            IconButton(
                                onClick = { viewModel.shareDiagnosticReport() },
                                modifier = Modifier.testTag("share_report_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Export diagnostic report",
                                )
                            }
                            IconButton(
                                onClick = { viewModel.refreshNow() },
                                modifier = Modifier.testTag("refresh_scan_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh),
                                )
                            }
                            IconButton(
                                onClick = { viewModel.setSettingsVisible(true) },
                                modifier = Modifier.testTag("open_settings_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = stringResource(R.string.cd_settings),
                                )
                            }
                        },
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar {
                            NavTab.entries.forEach { tab ->
                                val selected = state.currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { NavTabIcon(tab = tab, selected = selected) },
                                    label = { Text(navTabTitle(tab)) },
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavRail) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            NavTab.entries.forEach { tab ->
                                val selected = state.currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { NavTabIcon(tab = tab, selected = selected) },
                                    label = { Text(navTabTitle(tab)) },
                                    modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    when (state.currentTab) {
                        NavTab.APPS -> AppsMonitorScreen(
                            telemetry = state.telemetry,
                            apps = state.visibleApps,
                            searchQuery = state.searchQuery,
                            sortMode = state.sortMode,
                            sortAscending = state.sortAscending,
                            compactMode = state.settings.compactMode,
                            useFahrenheit = state.settings.useFahrenheit,
                            isMultiSelectActive = state.isMultiSelectActive,
                            selectedPackages = state.selectedPackages,
                            protectedPackages = state.settings.protectedPackages,
                            getAppIcon = { viewModel.getAppIcon(it) },
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onSortModeChange = viewModel::updateSortMode,
                            onToggleSortDirection = viewModel::toggleSortDirection,
                            onToggleMultiSelect = { viewModel.toggleMultiSelectMode() },
                            onSelectAll = viewModel::selectAllVisible,
                            onClearSelection = viewModel::clearSelection,
                            onToggleAppSelection = viewModel::toggleAppSelection,
                            onInspectApp = viewModel::inspectApp,
                            onQuickRamBoost = viewModel::requestQuickRamBoost,
                            onForceStopApp = viewModel::requestSingleForceStop,
                            onKillApp = viewModel::requestSingleKill,
                            onBatchAction = viewModel::requestBatchAction,
                            onOpenUsageAccessSettings = {
                                val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.weight(1f),
                        )

                        NavTab.DIAGNOSTICS -> DiagnosticsDashboardScreen(
                            telemetry = state.telemetry,
                            allApps = state.allApps,
                            speedHistoryDownKbps = state.speedHistoryDownKbps,
                            speedHistoryUpKbps = state.speedHistoryUpKbps,
                            tempHistoryCelsius = state.tempHistoryCelsius,
                            isTestingPing = state.isTestingPing,
                            useFahrenheit = state.settings.useFahrenheit,
                            onRunLatencyTest = viewModel::runLatencyTest,
                            onExportReport = viewModel::shareDiagnosticReport,
                            modifier = Modifier.weight(1f),
                        )

                        NavTab.SPECS -> DeviceSpecsScreen(
                            specs = state.deviceSpecs,
                            uptimeMs = state.telemetry.uptimeMs,
                            isRootAvailable = state.telemetry.isRootAvailable,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            state.inspectedApp?.let { app ->
                AppDetailSheet(
                    app = app,
                    iconBitmap = viewModel.getAppIcon(app.packageName),
                    isProtected = state.settings.protectedPackages.contains(app.packageName),
                    onDismiss = { viewModel.inspectApp(null) },
                    onToggleProtect = { viewModel.toggleProtectedPackage(app.packageName) },
                    onLaunchApp = { viewModel.launchApp(app.packageName) },
                    onOpenAppInfo = { viewModel.openAppInfoSettings(app.packageName) },
                    onKill = { viewModel.requestSingleKill(app) },
                    onForceStop = { viewModel.requestSingleForceStop(app) },
                    onUninstall = { viewModel.requestSingleUninstall(app) },
                )
            }

            if (state.showSettingsSheet) {
                SettingsSheet(
                    settings = state.settings,
                    isRootAvailable = state.telemetry.isRootAvailable,
                    appFootprintMb = state.telemetry.appFootprintMb,
                    onDismiss = { viewModel.setSettingsVisible(false) },
                    onThemeModeChange = viewModel::updateThemeMode,
                    onStylePresetChange = viewModel::updateStylePreset,
                    onCompactModeChange = viewModel::updateCompactMode,
                    onRefreshIntervalChange = viewModel::updateRefreshInterval,
                    onUseFahrenheitChange = viewModel::updateUseFahrenheit,
                    onRootEnabledChange = viewModel::updateRootEnabled,
                    onShowSystemAppsChange = viewModel::updateShowSystemApps,
                    onRecheckRoot = viewModel::recheckRoot,
                )
            }

            DiagnosticConfirmationDialogs(
                dialogState = state.confirmDialog,
                isRootAvailable = state.telemetry.isRootAvailable,
                onDismiss = viewModel::dismissConfirmDialog,
                onConfirmExecute = viewModel::executeConfirmedDialog,
                onAdvanceUninstallStep = viewModel::advanceTripleUninstallStep,
                onToggleUninstallAck = viewModel::setTripleUninstallAcknowledgement,
            )
        }
    }
}

@Composable
private fun NavTabIcon(tab: NavTab, selected: Boolean) {
    val icon = when (tab) {
        NavTab.APPS -> if (selected) Icons.Rounded.Memory else Icons.Outlined.Memory
        NavTab.DIAGNOSTICS -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
        NavTab.SPECS -> if (selected) Icons.Rounded.PhoneAndroid else Icons.Outlined.PhoneAndroid
    }
    Icon(imageVector = icon, contentDescription = navTabTitle(tab))
}

@Composable
private fun navTabTitle(tab: NavTab): String = when (tab) {
    NavTab.APPS -> stringResource(R.string.nav_processes)
    NavTab.DIAGNOSTICS -> stringResource(R.string.nav_diagnostics)
    NavTab.SPECS -> stringResource(R.string.nav_specs)
}
