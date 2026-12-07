package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.FpsMonitor
import com.example.model.AppDesignMode
import com.example.model.NavTab
import com.example.model.ThemeMode
import com.example.ui.components.DiagnosticConfirmationDialogs
import com.example.ui.screens.AppDetailSheet
import com.example.ui.screens.AppsMonitorScreen
import com.example.ui.screens.DeviceSpecsScreen
import com.example.ui.screens.DiagnosticsDashboardScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.theme.AppAnalysisTheme
import com.example.ui.theme.GlassAmbientBackdrop
import com.example.ui.theme.LocalReduceMotion
import com.example.ui.theme.liquidGlassFloatingSurface
import com.example.viewmodel.AppAnalysisViewModel
import com.example.viewmodel.MainUiState
import com.example.viewmodel.UiEffect
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch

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
    val coroutineScope = rememberCoroutineScope()

    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            pendingNotificationAction?.invoke()
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Notification permission denied — live monitor bar disabled")
            }
        }
        pendingNotificationAction = null
    }

    val openOverlaySettings = remember(context) {
        {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
            Unit
        }
    }

    val ensureNotificationThenRun: (() -> Unit) -> Unit = { action ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                action()
            } else {
                pendingNotificationAction = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            action()
        }
    }

    val handleToggleOverlayHud: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            viewModel.updateOverlayHudEnabled(false)
        } else if (!Settings.canDrawOverlays(context)) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Grant 'Display over other apps' permission, then re-enable HUD")
            }
            openOverlaySettings()
        } else {
            ensureNotificationThenRun {
                viewModel.updateOverlayHudEnabled(true)
            }
        }
    }

    val handleToggleLiveNotification: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            viewModel.updateLiveNotificationEnabled(false)
        } else {
            ensureNotificationThenRun {
                viewModel.updateLiveNotificationEnabled(true)
            }
        }
    }

    // Pause polling & Choreographer FPS sampling when app goes to background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    FpsMonitor.start()
                    viewModel.startPolling()
                    if (state.settings.overlayHudEnabled || state.settings.liveNotificationEnabled) {
                        viewModel.syncOverlayService()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.stopPolling()
                    if (!state.settings.overlayHudEnabled && !state.settings.liveNotificationEnabled) {
                        FpsMonitor.stop()
                    }
                }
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

    val designMode = state.settings.designMode

    AppAnalysisTheme(
        darkTheme = isDark,
        stylePreset = state.settings.stylePreset,
        designMode = designMode,
    ) {
        val reduceMotion = LocalReduceMotion.current

        GlassAmbientBackdrop {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                val renderTabContent: @Composable (Dp, Dp) -> Unit = { topExtra, bottomExtra ->
                    AnimatedContent(
                        targetState = state.currentTab,
                        transitionSpec = {
                            val duration = if (reduceMotion || designMode == AppDesignMode.LEGACY) 0 else 180
                            fadeIn(animationSpec = tween(duration)) togetherWith
                                fadeOut(animationSpec = tween(duration))
                        },
                        label = "tab_content",
                        modifier = Modifier.fillMaxSize(),
                    ) { targetTab ->
                        when (targetTab) {
                            NavTab.APPS -> AppsMonitorScreen(
                                telemetry = state.telemetry,
                                apps = state.visibleApps,
                                searchQuery = state.searchQuery,
                                sortMode = state.sortMode,
                                sortAscending = state.sortAscending,
                                compactMode = state.settings.compactMode,
                                useFahrenheit = state.settings.useFahrenheit,
                                rootEnabled = state.settings.rootEnabled,
                                isConnectingRoot = state.isConnectingRoot,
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
                                onConnectRoot = viewModel::connectRootAccess,
                                onForceStopApp = viewModel::requestSingleForceStop,
                                onKillApp = viewModel::requestSingleKill,
                                onBatchAction = viewModel::requestBatchAction,
                                onOpenUsageAccessSettings = {
                                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                                topBarExtraPadding = topExtra,
                                bottomBarExtraPadding = bottomExtra,
                                modifier = Modifier.fillMaxSize(),
                            )

                            NavTab.DIAGNOSTICS -> DiagnosticsDashboardScreen(
                                telemetry = state.telemetry,
                                allApps = state.allApps,
                                speedHistoryDownKbps = state.speedHistoryDownKbps,
                                speedHistoryUpKbps = state.speedHistoryUpKbps,
                                tempHistoryCelsius = state.tempHistoryCelsius,
                                isTestingPing = state.isTestingPing,
                                useFahrenheit = state.settings.useFahrenheit,
                                overlayHudEnabled = state.settings.overlayHudEnabled,
                                liveNotificationEnabled = state.settings.liveNotificationEnabled,
                                onToggleOverlayHud = handleToggleOverlayHud,
                                onToggleLiveNotification = handleToggleLiveNotification,
                                onRunLatencyTest = viewModel::runLatencyTest,
                                onExportReport = viewModel::shareDiagnosticReport,
                                topBarExtraPadding = topExtra,
                                bottomBarExtraPadding = bottomExtra,
                                modifier = Modifier.fillMaxSize(),
                            )

                            NavTab.SPECS -> DeviceSpecsScreen(
                                specs = state.deviceSpecs,
                                uptimeMs = state.telemetry.uptimeMs,
                                isRootAvailable = state.telemetry.isRootAvailable,
                                topBarExtraPadding = topExtra,
                                bottomBarExtraPadding = bottomExtra,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                if (designMode == AppDesignMode.MAXIMALIST) {
                    val contentBackdrop = rememberLayerBackdrop()
                    val statusTopPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val topBarExtra = statusTopPad + 68.dp
                    val bottomBarExtra = if (!useNavRail) navBottomPad + 88.dp else navBottomPad

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
                                modifier = Modifier.fillMaxHeight(),
                            ) {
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

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            // Scrolling content layer registered for real-time lens refraction under floating bars
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .layerBackdrop(contentBackdrop),
                            ) {
                                renderTabContent(topBarExtra, bottomBarExtra)
                            }

                            // Floating Liquid Glass TopAppBar
                            val topGlassTint = if (isDark) {
                                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.56f)
                            } else {
                                Color.White.copy(alpha = 0.68f)
                            }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .liquidGlassFloatingSurface(
                                        backdrop = contentBackdrop,
                                        shape = RoundedCornerShape(28.dp),
                                        surfaceTint = topGlassTint,
                                        refractionHeightDp = 12.dp,
                                        refractionAmountDp = 24.dp,
                                        blurRadiusDp = 20.dp,
                                    )
                                    .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = when (state.currentTab) {
                                        NavTab.APPS -> stringResource(R.string.app_name)
                                        NavTab.DIAGNOSTICS -> stringResource(R.string.nav_diagnostics)
                                        NavTab.SPECS -> stringResource(R.string.nav_specs)
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TopBarActionButtons(
                                    onShare = { viewModel.shareDiagnosticReport() },
                                    onRefresh = { viewModel.refreshNow() },
                                    onOpenSettings = { viewModel.setSettingsVisible(true) },
                                )
                            }

                            // Floating Liquid Glass Pill Bottom Bar
                            if (!useNavRail) {
                                val bottomGlassTint = if (isDark) {
                                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.60f)
                                } else {
                                    Color.White.copy(alpha = 0.72f)
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .liquidGlassFloatingSurface(
                                                backdrop = contentBackdrop,
                                                shape = RoundedCornerShape(32.dp),
                                                surfaceTint = bottomGlassTint,
                                                refractionHeightDp = 14.dp,
                                                refractionAmountDp = 28.dp,
                                                blurRadiusDp = 22.dp,
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                    ) {
                                        NavTab.entries.forEach { tab ->
                                            val selected = state.currentTab == tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { viewModel.selectTab(tab) },
                                                icon = { NavTabIcon(tab = tab, selected = selected) },
                                                label = { Text(navTabTitle(tab)) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.84f),
                                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                                ),
                                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                            )
                                        }
                                    }
                                }
                            }

                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = if (!useNavRail) 88.dp else 12.dp),
                            )
                        }
                    }
                } else {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        topBar = {
                            Column {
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
                                        TopBarActionButtons(
                                            onShare = { viewModel.shareDiagnosticReport() },
                                            onRefresh = { viewModel.refreshNow() },
                                            onOpenSettings = { viewModel.setSettingsVisible(true) },
                                        )
                                    },
                                )
                                if (designMode == AppDesignMode.MINIMALIST) {
                                    HorizontalDivider(
                                        thickness = 0.75.dp,
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                    )
                                }
                            }
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                when (designMode) {
                                    AppDesignMode.MINIMALIST -> {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column {
                                                HorizontalDivider(
                                                    thickness = 0.75.dp,
                                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                                )
                                                NavigationBar(
                                                    containerColor = MaterialTheme.colorScheme.surface,
                                                    tonalElevation = 0.dp,
                                                ) {
                                                    NavTab.entries.forEach { tab ->
                                                        val selected = state.currentTab == tab
                                                        NavigationBarItem(
                                                            selected = selected,
                                                            onClick = { viewModel.selectTab(tab) },
                                                            icon = { NavTabIcon(tab = tab, selected = selected) },
                                                            label = { Text(navTabTitle(tab)) },
                                                            colors = NavigationBarItemDefaults.colors(
                                                                indicatorColor = Color.Transparent,
                                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            ),
                                                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    AppDesignMode.LEGACY,
                                    AppDesignMode.MAXIMALIST -> {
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
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxHeight(),
                                ) {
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

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            ) {
                                renderTabContent(0.dp, 0.dp)
                            }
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
                        isConnectingRoot = state.isConnectingRoot,
                        canDrawOverlays = Settings.canDrawOverlays(context),
                        appFootprintMb = state.telemetry.appFootprintMb,
                        onDismiss = { viewModel.setSettingsVisible(false) },
                        onDesignModeChange = viewModel::updateDesignMode,
                        onThemeModeChange = viewModel::updateThemeMode,
                        onStylePresetChange = viewModel::updateStylePreset,
                        onCompactModeChange = viewModel::updateCompactMode,
                        onRefreshIntervalChange = viewModel::updateRefreshInterval,
                        onUseFahrenheitChange = viewModel::updateUseFahrenheit,
                        onOverlayHudChange = handleToggleOverlayHud,
                        onOpenOverlayPermission = openOverlaySettings,
                        onLiveNotificationChange = handleToggleLiveNotification,
                        onRootEnabledChange = viewModel::updateRootEnabled,
                        onShowSystemAppsChange = viewModel::updateShowSystemApps,
                        onConnectRoot = viewModel::connectRootAccess,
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
}

@Composable
private fun TopBarActionButtons(
    onShare: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onShare,
            modifier = Modifier.testTag("share_report_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = "Export diagnostic report",
            )
        }
        IconButton(
            onClick = onRefresh,
            modifier = Modifier.testTag("refresh_scan_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.cd_refresh),
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("open_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_settings),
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
