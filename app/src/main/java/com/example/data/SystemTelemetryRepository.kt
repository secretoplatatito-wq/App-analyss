package com.example.data

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import com.example.model.AppMetricEntry
import com.example.model.BatteryHealthInfo
import com.example.model.CameraSpecInfo
import com.example.model.DeviceSpecsInfo
import com.example.model.SystemTelemetry
import com.example.model.ThermalZoneInfo
import com.example.util.Formatters
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import kotlin.math.roundToInt

sealed interface MaintenanceOutcome {
    data class Success(val message: String) : MaintenanceOutcome
    data class OpenAppSettings(val packageName: String, val reason: String) : MaintenanceOutcome
    data class OpenUninstallIntent(val packageName: String) : MaintenanceOutcome
    data class Failure(val message: String) : MaintenanceOutcome
}

class SystemTelemetryRepository(
    private val context: Context,
    private val rootExecutor: RootShellExecutor = RootShellExecutor(),
) {
    private val packageManager = context.packageManager
    private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val iconCache = AppIconCache(packageManager)

    private data class CachedAppMeta(
        val packageName: String,
        val appName: String,
        val uid: Int,
        val isSystemApp: Boolean,
        val versionName: String,
        val versionCode: Long,
        val targetSdk: Int,
        val minSdk: Int,
        val firstInstallTimeMs: Long,
        val lastUpdateTimeMs: Long,
    )

    private data class CachedStorageStats(
        val appBytes: Long,
        val dataBytes: Long,
        val cacheBytes: Long,
    )

    private val appMetaCache = HashMap<String, CachedAppMeta>()
    private val storageStatsCache = HashMap<String, CachedStorageStats>()
    private val uidData24hCache = HashMap<Int, Long>()

    private var lastTotalRx = TrafficStats.getTotalRxBytes().takeIf { it >= 0L } ?: 0L
    private var lastTotalTx = TrafficStats.getTotalTxBytes().takeIf { it >= 0L } ?: 0L
    private var baselineRx = lastTotalRx
    private var baselineTx = lastTotalTx
    private var lastNetSampleTimeMs = System.currentTimeMillis()
    private val lastUidRxMap = HashMap<Int, Long>()
    private val lastUidTxMap = HashMap<Int, Long>()
    private var lastStorageScanMs = 0L
    private var cachedRootAvailable: Boolean? = null
    private var lastCpuTotalTime = 0L
    private var lastCpuIdleTime = 0L
    private var lastPingLatencyMs: Int? = null

    fun checkRootStatus(forceRefresh: Boolean = false): Boolean {
        if (!forceRefresh && cachedRootAvailable != null) {
            return cachedRootAvailable == true
        }
        val available = if (rootExecutor.hasSuBinary()) {
            rootExecutor.checkRootAccess()
        } else {
            false
        }
        cachedRootAvailable = available
        return available
    }

    fun connectRootAccess(): Pair<Boolean, String> {
        val result = rootExecutor.connectRootAccess()
        val granted = result.success && result.output.contains("uid=0")
        cachedRootAvailable = granted
        val msg = when {
            granted -> "Connected to su root (uid=0)"
            rootExecutor.hasSuBinary() -> "su prompt denied or timed out — grant Root for App Analysis in Magisk / KernelSU / APatch"
            else -> "No su binary detected on device — running in Standard non-root mode"
        }
        return granted to msg
    }

    fun isUsageStatsPermissionGranted(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun scanSystemAndApps(useRoot: Boolean, includeSystemApps: Boolean): Pair<SystemTelemetry, List<AppMetricEntry>> {
        val rootAvailable = if (useRoot) checkRootStatus() else false
        val usageGranted = isUsageStatsPermissionGranted()

        // 1. RAM Telemetry
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalRam = memInfo.totalMem
        val freeRam = memInfo.availMem

        // 2. Storage Telemetry
        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorage = statFs.totalBytes
        val freeStorage = statFs.availableBytes

        // 3. Real-Time Internet Speed
        val nowMs = System.currentTimeMillis()
        val elapsedSec = ((nowMs - lastNetSampleTimeMs).coerceAtLeast(250L)) / 1000.0
        val currentTotalRx = TrafficStats.getTotalRxBytes().takeIf { it >= 0L } ?: lastTotalRx
        val currentTotalTx = TrafficStats.getTotalTxBytes().takeIf { it >= 0L } ?: lastTotalTx
        val downBps = (((currentTotalRx - lastTotalRx).coerceAtLeast(0L)) / elapsedSec).toLong()
        val upBps = (((currentTotalTx - lastTotalTx).coerceAtLeast(0L)) / elapsedSec).toLong()
        lastTotalRx = currentTotalRx
        lastTotalTx = currentTotalTx
        lastNetSampleTimeMs = nowMs

        val (netType, linkDownKbps, signalDbm) = readNetworkCapabilities()

        // 4. Battery, Thermal & CPU Telemetry
        val batteryHealth = readBatteryHealth(rootAvailable)
        val thermalZones = readThermalZones(rootAvailable)
        val cpuTemp = thermalZones.firstOrNull {
            it.name.contains("cpu", ignoreCase = true) ||
                it.name.contains("soc", ignoreCase = true) ||
                it.name.contains("tsens", ignoreCase = true) ||
                it.name.contains("ap", ignoreCase = true)
        }?.tempCelsius ?: thermalZones.maxOfOrNull { it.tempCelsius }
        val cpuUsage = readCpuUsagePercent(rootAvailable)
        val cpuLoadAvg = readCpuLoadAverage(rootAvailable)

        // 5. Recent UsageStats (active apps when Usage Access granted)
        val usageLastTimeMap = HashMap<String, Long>()
        val recentlyUsedPkgs = HashSet<String>()
        if (usageGranted) {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                nowMs - 24L * 60 * 60 * 1000L,
                nowMs,
            )
            stats?.forEach { us ->
                val prev = usageLastTimeMap[us.packageName] ?: 0L
                if (us.lastTimeUsed > prev) {
                    usageLastTimeMap[us.packageName] = us.lastTimeUsed
                }
                if (us.lastTimeUsed >= nowMs - 2L * 60 * 60 * 1000L) {
                    recentlyUsedPkgs.add(us.packageName)
                }
            }
        }

        // 6. Discover Apps (Launcher + Running + UsageStats + optional Root)
        refreshAppMetaCacheIfNeeded(rootAvailable, usageLastTimeMap.keys)

        // 7. Per-App RAM (Root dumpsys meminfo or ActivityManager running processes)
        val pidsByPkg = HashMap<String, MutableList<Int>>()
        val amRamKbByPkg = HashMap<String, Long>()
        val backgroundInactivePkgs = HashSet<String>()
        val importanceByPkg = HashMap<String, Int>()

        val runningProcs = activityManager.runningAppProcesses.orEmpty()
        if (runningProcs.isNotEmpty()) {
            val pids = runningProcs.map { it.pid }.toIntArray()
            val procMemInfos = try {
                activityManager.getProcessMemoryInfo(pids)
            } catch (_: Throwable) {
                null
            }
            runningProcs.forEachIndexed { idx, proc ->
                val pssKb = procMemInfos?.getOrNull(idx)?.totalPss?.toLong() ?: 0L
                val isBg = proc.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
                proc.pkgList?.forEach { pkg ->
                    pidsByPkg.getOrPut(pkg) { mutableListOf() }.add(proc.pid)
                    if (pssKb > 0L) {
                        amRamKbByPkg[pkg] = (amRamKbByPkg[pkg] ?: 0L) + pssKb
                    }
                    if (isBg) {
                        backgroundInactivePkgs.add(pkg)
                    }
                    val existingImp = importanceByPkg[pkg]
                    if (existingImp == null || proc.importance < existingImp) {
                        importanceByPkg[pkg] = proc.importance
                    }
                }
            }
        }

        val rootRamKbByPkg = if (rootAvailable) rootExecutor.readPerPackageRamKb() else emptyMap()
        val ramKbByPkg = if (rootRamKbByPkg.isNotEmpty()) rootRamKbByPkg else amRamKbByPkg

        // 8. Refresh StorageStats & NetworkStats every 12 seconds to stay ultra-lightweight
        if (usageGranted && (nowMs - lastStorageScanMs > 12_000L || storageStatsCache.isEmpty())) {
            lastStorageScanMs = nowMs
            refreshStorageStats(appMetaCache.keys)
            refresh24hNetworkStats()
        }

        val batteryShareByUid = if (rootAvailable) rootExecutor.readBatteryShareByUid() else emptyMap()

        // 9. Build AppMetricEntry list
        val entries = ArrayList<AppMetricEntry>(appMetaCache.size)
        for (meta in appMetaCache.values) {
            if (!includeSystemApps && meta.isSystemApp && meta.packageName != context.packageName) {
                continue
            }

            val ramKb = ramKbByPkg[meta.packageName] ?: 0L
            val ramBytes = ramKb * 1024L
            val pids = pidsByPkg[meta.packageName].orEmpty()
            val lastUsedMs = usageLastTimeMap[meta.packageName] ?: 0L
            val isStopped = try {
                val flags = packageManager.getApplicationInfo(meta.packageName, 0).flags
                (flags and ApplicationInfo.FLAG_STOPPED) != 0
            } catch (_: Throwable) {
                false
            }
            val isVeryRecent = lastUsedMs >= nowMs - 10L * 60 * 1000L
            val isActive = ramBytes > 0L || pids.isNotEmpty() || recentlyUsedPkgs.contains(meta.packageName) || !isStopped

            val ramPercent = if (totalRam > 0L && ramBytes > 0L) {
                ((ramBytes.toFloat() / totalRam.toFloat()) * 100f).coerceIn(0f, 100f)
            } else {
                0f
            }

            // Per-UID TrafficStats delta
            val uidRx = TrafficStats.getUidRxBytes(meta.uid)
            val uidTx = TrafficStats.getUidTxBytes(meta.uid)
            var uidRxRate = 0L
            var uidTxRate = 0L
            if (uidRx >= 0L) {
                val prev = lastUidRxMap[meta.uid]
                if (prev != null) {
                    uidRxRate = (((uidRx - prev).coerceAtLeast(0L)) / elapsedSec).toLong()
                }
                lastUidRxMap[meta.uid] = uidRx
            }
            if (uidTx >= 0L) {
                val prev = lastUidTxMap[meta.uid]
                if (prev != null) {
                    uidTxRate = (((uidTx - prev).coerceAtLeast(0L)) / elapsedSec).toLong()
                }
                lastUidTxMap[meta.uid] = uidTx
            }

            val storage = storageStatsCache[meta.packageName]
            val appBytes = storage?.appBytes ?: 0L
            val dataBytes = storage?.dataBytes ?: 0L
            val cacheBytes = storage?.cacheBytes ?: if (meta.packageName == context.packageName) {
                measureOwnCacheBytes()
            } else {
                0L
            }

            val totalNet24h = uidData24hCache[meta.uid] ?: (
                if (uidRx >= 0L && uidTx >= 0L) uidRx + uidTx else 0L
                )

            val batteryShare = batteryShareByUid[meta.uid] ?: 0f

            val impCode = importanceByPkg[meta.packageName]
            val impLabel = when {
                !isActive -> "Stopped"
                impCode != null && impCode <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "Foreground"
                impCode != null && impCode <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "Service"
                impCode != null && impCode <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "Visible"
                impCode != null && impCode >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "Cached"
                impCode != null -> "Background"
                ramBytes > 0L -> "Active (Root)"
                isVeryRecent -> "Active"
                recentlyUsedPkgs.contains(meta.packageName) -> "Recent"
                else -> "Awake"
            }

            entries.add(
                AppMetricEntry(
                    packageName = meta.packageName,
                    appName = meta.appName,
                    uid = meta.uid,
                    isSystemApp = meta.isSystemApp,
                    isActive = isActive,
                    isBackgroundInactive = backgroundInactivePkgs.contains(meta.packageName) ||
                        (isActive && !isVeryRecent && impCode == null),
                    importanceLabel = impLabel,
                    ramBytes = ramBytes,
                    ramPercent = ramPercent,
                    netRxBytesPerSec = uidRxRate,
                    netTxBytesPerSec = uidTxRate,
                    totalDataBytes = totalNet24h,
                    cacheBytes = cacheBytes,
                    appSizeBytes = appBytes,
                    dataSizeBytes = dataBytes,
                    batterySharePercent = batteryShare,
                    pidList = pids,
                    lastTimeUsedMs = lastUsedMs,
                    versionName = meta.versionName,
                    versionCode = meta.versionCode,
                    targetSdk = meta.targetSdk,
                    minSdk = meta.minSdk,
                    firstInstallTimeMs = meta.firstInstallTimeMs,
                    lastUpdateTimeMs = meta.lastUpdateTimeMs,
                ),
            )
        }

        val appFootprintMb = measureSelfFootprintMb()
        val (fpsVal, frameMs) = FpsMonitor.snapshot()
        val targetHz = readDefaultRefreshRateHz()
        val canOverlay = Settings.canDrawOverlays(context)

        val telemetry = SystemTelemetry(
            totalRamBytes = totalRam,
            freeRamBytes = freeRam,
            totalStorageBytes = totalStorage,
            freeStorageBytes = freeStorage,
            downloadBytesPerSec = downBps,
            uploadBytesPerSec = upBps,
            totalSessionRxBytes = (currentTotalRx - baselineRx).coerceAtLeast(0L),
            totalSessionTxBytes = (currentTotalTx - baselineTx).coerceAtLeast(0L),
            networkType = netType,
            linkDownstreamKbps = linkDownKbps,
            signalStrengthDbm = signalDbm,
            pingLatencyMs = lastPingLatencyMs,
            currentFps = fpsVal.coerceAtMost(targetHz.toInt().coerceAtLeast(60)),
            frameTimeMs = frameMs,
            targetRefreshRateHz = targetHz,
            cpuUsagePercent = cpuUsage,
            cpuLoadAverage = cpuLoadAvg,
            uptimeMs = SystemClock.elapsedRealtime(),
            cpuTempCelsius = cpuTemp,
            thermalZones = thermalZones,
            batteryHealth = batteryHealth,
            appFootprintMb = appFootprintMb,
            isRootAvailable = rootAvailable,
            isUsageStatsGranted = usageGranted,
            canDrawOverlays = canOverlay,
            lastScanTimestampMs = nowMs,
        )

        return telemetry to entries
    }

    private fun readDefaultRefreshRateHz(): Float {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        return display?.mode?.refreshRate ?: display?.refreshRate ?: 60f
    }

    private fun refreshAppMetaCacheIfNeeded(
        rootAvailable: Boolean,
        usagePackages: Collection<String>,
    ) {
        val discoveredPackages = LinkedHashSet<String>()

        if (appMetaCache.isEmpty()) {
            // Launcher-visible apps (works Android 11-17 with <queries>)
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(launcherIntent, 0).forEach { info ->
                discoveredPackages.add(info.activityInfo.packageName)
            }
            // Any MAIN activity packages
            packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN), 0).forEach { info ->
                discoveredPackages.add(info.activityInfo.packageName)
            }
        }

        // Running processes
        activityManager.runningAppProcesses.orEmpty().forEach { proc ->
            proc.pkgList?.forEach { discoveredPackages.add(it) }
        }

        // UsageStats packages
        discoveredPackages.addAll(usagePackages)

        // Always include self
        discoveredPackages.add(context.packageName)

        // If rooted, also enumerate all installed packages via pm list packages
        if (rootAvailable && appMetaCache.size < 40) {
            val res = rootExecutor.execRoot("pm list packages", timeoutMs = 2500L)
            if (res.success) {
                res.output.lineSequence().forEach { line ->
                    val pkg = line.removePrefix("package:").trim()
                    if (pkg.isNotBlank()) discoveredPackages.add(pkg)
                }
            }
        }

        for (pkg in discoveredPackages) {
            if (appMetaCache.containsKey(pkg)) continue
            try {
                val appInfo = packageManager.getApplicationInfo(pkg, 0)
                val pkgInfo = packageManager.getPackageInfo(pkg, 0)
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                val label = packageManager.getApplicationLabel(appInfo).toString().ifBlank { pkg }
                val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode.toLong()
                }
                val minSdkVal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo.minSdkVersion else 0
                appMetaCache[pkg] = CachedAppMeta(
                    packageName = pkg,
                    appName = label,
                    uid = appInfo.uid,
                    isSystemApp = isSystem,
                    versionName = pkgInfo.versionName.orEmpty(),
                    versionCode = vCode,
                    targetSdk = appInfo.targetSdkVersion,
                    minSdk = minSdkVal,
                    firstInstallTimeMs = pkgInfo.firstInstallTime,
                    lastUpdateTimeMs = pkgInfo.lastUpdateTime,
                )
            } catch (_: Throwable) {
                // Package inaccessible
            }
        }
    }

    private fun refreshStorageStats(packages: Collection<String>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager ?: return
        val userHandle = Process.myUserHandle()
        for (pkg in packages) {
            try {
                val stats = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, pkg, userHandle)
                storageStatsCache[pkg] = CachedStorageStats(
                    appBytes = stats.appBytes,
                    dataBytes = stats.dataBytes,
                    cacheBytes = stats.cacheBytes,
                )
            } catch (_: Throwable) {
                // Skip inaccessible packages
            }
        }
    }

    private fun refresh24hNetworkStats() {
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager ?: return
        val endMs = System.currentTimeMillis()
        val startMs = endMs - 24L * 60L * 60L * 1000L
        uidData24hCache.clear()

        val transports = listOf(
            NetworkCapabilities.TRANSPORT_WIFI,
            NetworkCapabilities.TRANSPORT_CELLULAR,
        )
        for (transport in transports) {
            try {
                val summary = nsm.querySummary(transport, null, startMs, endMs)
                val bucket = NetworkStats.Bucket()
                while (summary.hasNextBucket()) {
                    summary.getNextBucket(bucket)
                    val total = bucket.rxBytes + bucket.txBytes
                    if (total > 0L) {
                        uidData24hCache[bucket.uid] = (uidData24hCache[bucket.uid] ?: 0L) + total
                    }
                }
                summary.close()
            } catch (_: Throwable) {
                // Permission or transport unavailable
            }
        }
    }

    private fun readNetworkCapabilities(): Triple<String, Int, Int?> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return Triple("Unknown", 0, null)
        val network = cm.activeNetwork ?: return Triple("Offline", 0, null)
        val caps = cm.getNetworkCapabilities(network) ?: return Triple("Offline", 0, null)
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        val signalDbm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            caps.signalStrength.takeIf { it != Int.MIN_VALUE && it < 0 }
        } else {
            null
        }
        return Triple(type, caps.linkDownstreamBandwidthKbps.coerceAtLeast(0), signalDbm)
    }

    fun measureNetworkLatencyMs(): Int? {
        val latency = try {
            val start = SystemClock.elapsedRealtime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress("1.1.1.1", 443), 1200)
            }
            (SystemClock.elapsedRealtime() - start).toInt().coerceAtLeast(1)
        } catch (_: Throwable) {
            null
        }
        lastPingLatencyMs = latency
        return latency
    }

    private fun readCpuUsagePercent(rootAvailable: Boolean): Float? {
        val statLine = try {
            File("/proc/stat").takeIf { it.canRead() }?.bufferedReader()?.use { it.readLine() }
        } catch (_: Throwable) {
            null
        } ?: if (rootAvailable) {
            rootExecutor.execRoot("head -n 1 /proc/stat", timeoutMs = 1000L).output
                .takeIf { it.startsWith("cpu") }
        } else {
            null
        }

        if (statLine.isNullOrBlank()) return null
        val parts = statLine.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (parts.size < 4) return null

        val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
        val total = parts.sum()
        val diffTotal = total - lastCpuTotalTime
        val diffIdle = idle - lastCpuIdleTime
        lastCpuTotalTime = total
        lastCpuIdleTime = idle
        if (diffTotal <= 0L || diffTotal == total) return null
        return (((diffTotal - diffIdle).toFloat() / diffTotal.toFloat()) * 100f).coerceIn(0f, 100f)
    }

    private fun readCpuLoadAverage(rootAvailable: Boolean): String {
        try {
            val f = File("/proc/loadavg")
            if (f.canRead()) {
                return f.readText().trim().split(' ').take(3).joinToString(" · ")
            }
        } catch (_: Throwable) {
        }
        if (rootAvailable) {
            return rootExecutor.readCpuLoadAverage().orEmpty()
        }
        return ""
    }

    private fun readBatteryHealth(rootAvailable: Boolean): BatteryHealthInfo {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 0

        val statusInt = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val statusLabel = when (statusInt) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }

        val healthInt = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val healthLabel = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Good"
        }

        val pluggedInt = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val pluggedType = when (pluggedInt) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f
        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty().ifBlank { "Li-ion" }

        var cycleCount: Int? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            intent?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)?.takeIf { it >= 0 }
        } else {
            null
        }

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val currentNowUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = if (currentNowUa != null && currentNowUa != Int.MIN_VALUE) {
            // Normalize µA vs mA across chipsets
            if (kotlin.math.abs(currentNowUa) > 10_000) currentNowUa / 1000 else currentNowUa
        } else {
            null
        }

        // Sysfs battery capacity / cycle_count (direct or via root)
        if (cycleCount == null) {
            cycleCount = readSysfsInt("/sys/class/power_supply/battery/cycle_count", rootAvailable)
        }
        val chargeFullRaw = readSysfsInt("/sys/class/power_supply/battery/charge_full", rootAvailable)
        val chargeFullDesignRaw = readSysfsInt("/sys/class/power_supply/battery/charge_full_design", rootAvailable)

        val currentFullMah = chargeFullRaw?.let { if (it > 100_000) it / 1000 else it }
        val designMah = chargeFullDesignRaw?.let { if (it > 100_000) it / 1000 else it }
        val healthPct = if (currentFullMah != null && designMah != null && designMah > 0) {
            ((currentFullMah.toFloat() / designMah.toFloat()) * 100f).roundToInt().coerceIn(1, 100)
        } else {
            null
        }

        val wattage = if (currentMa != null && voltageMv > 0) {
            (voltageMv / 1000f) * (kotlin.math.abs(currentMa) / 1000f)
        } else {
            null
        }

        return BatteryHealthInfo(
            levelPercent = pct,
            statusLabel = statusLabel,
            healthLabel = healthLabel,
            healthPercent = healthPct,
            cycleCount = cycleCount,
            designCapacityMah = designMah,
            currentFullCapacityMah = currentFullMah,
            voltageMv = voltageMv,
            currentMa = currentMa,
            wattageWatts = wattage,
            temperatureCelsius = tempC,
            isCharging = statusInt == BatteryManager.BATTERY_STATUS_CHARGING || statusInt == BatteryManager.BATTERY_STATUS_FULL,
            pluggedType = pluggedType,
            technology = tech,
        )
    }

    private fun readSysfsInt(path: String, rootAvailable: Boolean): Int? {
        try {
            val file = File(path)
            if (file.exists() && file.canRead()) {
                return file.readText().trim().toIntOrNull()
            }
        } catch (_: Throwable) {
        }
        if (rootAvailable) {
            return rootExecutor.readProtectedFile(path)?.trim()?.toIntOrNull()
        }
        return null
    }

    private fun readThermalZones(rootAvailable: Boolean): List<ThermalZoneInfo> {
        val zones = mutableListOf<ThermalZoneInfo>()
        try {
            val thermalDir = File("/sys/class/thermal")
            val dirs = thermalDir.listFiles { f -> f.name.startsWith("thermal_zone") }
            if (dirs != null) {
                for (zoneDir in dirs.sortedBy { it.name }.take(12)) {
                    val typeFile = File(zoneDir, "type")
                    val tempFile = File(zoneDir, "temp")
                    val name = if (typeFile.canRead()) typeFile.readText().trim() else zoneDir.name
                    val rawTemp = if (tempFile.canRead()) tempFile.readText().trim().toFloatOrNull() else null
                    if (rawTemp != null && rawTemp > 0f) {
                        val celsius = when {
                            rawTemp > 1000f -> rawTemp / 1000f
                            rawTemp > 150f -> rawTemp / 10f
                            else -> rawTemp
                        }
                        if (celsius in 5f..120f) {
                            zones.add(ThermalZoneInfo(name = name, tempCelsius = celsius))
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        if (zones.isEmpty() && rootAvailable) {
            val out = rootExecutor.execRoot(
                "for z in /sys/class/thermal/thermal_zone*; do echo \"\$(cat \$z/type 2>/dev/null):\$(cat \$z/temp 2>/dev/null)\"; done",
                timeoutMs = 1500L,
            )
            if (out.success) {
                out.output.lineSequence().take(12).forEach { line ->
                    val parts = line.split(':')
                    if (parts.size == 2) {
                        val rawTemp = parts[1].trim().toFloatOrNull() ?: return@forEach
                        val celsius = when {
                            rawTemp > 1000f -> rawTemp / 1000f
                            rawTemp > 150f -> rawTemp / 10f
                            else -> rawTemp
                        }
                        if (celsius in 5f..120f) {
                            zones.add(ThermalZoneInfo(name = parts[0].trim().ifBlank { "Zone" }, tempCelsius = celsius))
                        }
                    }
                }
            }
        }
        return zones
    }

    fun readDeviceSpecs(useRoot: Boolean): DeviceSpecsInfo {
        val rootAvailable = if (useRoot) checkRootStatus() else false
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val statFs = StatFs(Environment.getDataDirectory().path)

        val socMfg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MANUFACTURER.takeIf { it != Build.UNKNOWN }.orEmpty()
        } else {
            ""
        }
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it != Build.UNKNOWN }.orEmpty()
        } else {
            ""
        }

        val cpuCores = Runtime.getRuntime().availableProcessors()
        val cpuFreqs = (0 until cpuCores).mapNotNull { core ->
            val path = "/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq"
            val khz = try {
                File(path).takeIf { it.canRead() }?.readText()?.trim()?.toIntOrNull()
            } catch (_: Throwable) {
                null
            }
            khz?.div(1000)
        }

        val maxFreqKhz = (0 until cpuCores).maxOfOrNull { core ->
            val path = "/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq"
            try {
                File(path).takeIf { it.canRead() }?.readText()?.trim()?.toIntOrNull() ?: 0
            } catch (_: Throwable) {
                0
            }
        } ?: 0

        val governor = try {
            File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")
                .takeIf { it.canRead() }?.readText()?.trim() ?: "schedutil"
        } catch (_: Throwable) {
            "N/A"
        }

        val zramLabel = readZramSwapLabel()

        // Display metrics via DisplayManager (safe with non-visual Application Context on Android 11+)
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display: Display? = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: run {
                @Suppress("DEPRECATION")
                (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
            }
        val dm = DisplayMetrics()
        if (display != null) {
            @Suppress("DEPRECATION")
            display.getRealMetrics(dm)
        }
        val fallbackDm = context.resources.displayMetrics
        val mode = display?.mode
        val widthPx = mode?.physicalWidth?.takeIf { it > 0 }
            ?: dm.widthPixels.takeIf { it > 0 }
            ?: fallbackDm.widthPixels
        val heightPx = mode?.physicalHeight?.takeIf { it > 0 }
            ?: dm.heightPixels.takeIf { it > 0 }
            ?: fallbackDm.heightPixels
        val dpi = dm.densityDpi.takeIf { it > 0 } ?: fallbackDm.densityDpi
        val refreshRate = mode?.refreshRate ?: display?.refreshRate ?: 60f
        val hdrCaps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            @Suppress("DEPRECATION")
            val types = display?.hdrCapabilities?.supportedHdrTypes ?: intArrayOf()
            if (types.isEmpty()) "SDR" else types.joinToString(", ") { hdrTypeName(it) }
        } else {
            "SDR"
        }

        // Cameras
        val cameras = readCameraSpecs()

        // Sensors
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val allSensors = sm?.getSensorList(Sensor.TYPE_ALL).orEmpty()

        val seLinux = if (rootAvailable) {
            rootExecutor.execRoot("getenforce", timeoutMs = 1000L).output.ifBlank { "Enforcing" }
        } else {
            try {
                val f = File("/sys/fs/selinux/enforce")
                if (f.canRead()) {
                    if (f.readText().trim() == "1") "Enforcing" else "Permissive"
                } else {
                    "Enforcing (Protected)"
                }
            } catch (_: Throwable) {
                "Enforcing (Protected)"
            }
        }

        return DeviceSpecsInfo(
            deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            board = Build.BOARD,
            hardware = Build.HARDWARE,
            socManufacturer = socMfg.ifBlank { Build.HARDWARE },
            socModel = socModel.ifBlank { Build.BOARD },
            abis = Build.SUPPORTED_ABIS.joinToString(", "),
            cpuCores = cpuCores,
            cpuFrequenciesMhz = cpuFreqs,
            cpuMaxMhz = maxFreqKhz / 1000,
            cpuGovernor = governor,
            glEsVersion = activityManager.deviceConfigurationInfo?.glEsVersion ?: "3.2",
            totalRamLabel = Formatters.formatBytes(memInfo.totalMem),
            zramSwapLabel = zramLabel,
            internalStorageLabel = "${Formatters.formatBytes(statFs.availableBytes)} free / ${Formatters.formatBytes(statFs.totalBytes)}",
            displayResolution = "$widthPx × $heightPx px",
            displayDpi = "$dpi dpi",
            refreshRateHz = refreshRate,
            hdrCapabilities = hdrCaps,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "N/A",
            kernelVersion = System.getProperty("os.version") ?: "Unknown",
            seLinuxStatus = seLinux,
            cameras = cameras,
            sensorsCount = allSensors.size,
            keySensors = allSensors.take(8).map { it.name },
        )
    }

    private fun readCameraSpecs(): List<CameraSpecInfo> {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return emptyList()
        return try {
            cm.cameraIdList.mapNotNull { id ->
                try {
                    val chars = cm.getCameraCharacteristics(id)
                    val facing = when (chars.get(CameraCharacteristics.LENS_FACING)) {
                        CameraCharacteristics.LENS_FACING_BACK -> "Rear Camera"
                        CameraCharacteristics.LENS_FACING_FRONT -> "Front Camera"
                        CameraCharacteristics.LENS_FACING_EXTERNAL -> "External Camera"
                        else -> "Camera"
                    }
                    val pixelArray = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
                    val mp = if (pixelArray != null) {
                        val mpVal = (pixelArray.width.toDouble() * pixelArray.height.toDouble()) / 1_000_000.0
                        String.format(Locale.US, "%.1f MP", mpVal)
                    } else {
                        "Unknown"
                    }
                    val res = if (pixelArray != null) "${pixelArray.width}×${pixelArray.height}" else "Unknown"
                    val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                        ?.joinToString(", ") { "f/${String.format(Locale.US, "%.1f", it)}" } ?: "N/A"
                    val focals = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                        ?.joinToString(", ") { "${String.format(Locale.US, "%.1f", it)}mm" } ?: "N/A"
                    val level = when (chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "Legacy"
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "Limited"
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "Full"
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "Level 3"
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "External"
                        else -> "Standard"
                    }
                    val flash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

                    CameraSpecInfo(
                        id = id,
                        facing = facing,
                        megapixels = mp,
                        resolution = res,
                        apertures = apertures,
                        focalLengths = focals,
                        hardwareLevel = level,
                        hasFlash = flash,
                    )
                } catch (_: Throwable) {
                    null
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun readZramSwapLabel(): String {
        return try {
            val lines = File("/proc/meminfo").takeIf { it.canRead() }?.readLines() ?: return "Protected"
            val swapTotalLine = lines.firstOrNull { it.startsWith("SwapTotal:") } ?: return "0 MB"
            val kb = swapTotalLine.filter { it.isDigit() }.toLongOrNull() ?: 0L
            com.example.util.Formatters.formatBytes(kb * 1024L)
        } catch (_: Throwable) {
            "Protected"
        }
    }

    private fun hdrTypeName(type: Int): String = when (type) {
        1 -> "Dolby Vision"
        2 -> "HDR10"
        3 -> "HLG"
        4 -> "HDR10+"
        else -> "HDR"
    }

    private fun measureOwnCacheBytes(): Long {
        fun dirSize(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        return dirSize(context.cacheDir) + dirSize(context.codeCacheDir)
    }

    private fun measureSelfFootprintMb(): Float {
        val javaUsed = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
        val nativeUsed = Debug.getNativeHeapAllocatedSize()
        return ((javaUsed + nativeUsed) / (1024f * 1024f))
    }

    // --- Maintenance Actions ---

    fun killBackgroundApp(packageName: String, useRoot: Boolean): MaintenanceOutcome {
        return try {
            activityManager.killBackgroundProcesses(packageName)
            if (useRoot && checkRootStatus()) {
                val res = rootExecutor.killBackgroundPackage(packageName)
                if (res.success) {
                    return MaintenanceOutcome.Success("Killed background processes for $packageName")
                }
            }
            MaintenanceOutcome.Success("Sent background kill signal to $packageName")
        } catch (t: Throwable) {
            MaintenanceOutcome.Failure(t.message ?: "Failed to kill $packageName")
        }
    }

    fun forceStopApp(packageName: String, useRoot: Boolean): MaintenanceOutcome {
        if (useRoot && checkRootStatus()) {
            val res = rootExecutor.forceStopPackage(packageName)
            if (res.success) {
                return MaintenanceOutcome.Success("Force stopped $packageName via root")
            }
        }
        return MaintenanceOutcome.OpenAppSettings(
            packageName = packageName,
            reason = "Root not active — opened system App Info to Force Stop $packageName",
        )
    }

    fun clearAppCache(packageName: String, useRoot: Boolean): MaintenanceOutcome {
        if (packageName == context.packageName) {
            context.cacheDir?.deleteRecursively()
            context.codeCacheDir?.deleteRecursively()
            storageStatsCache.remove(packageName)
            return MaintenanceOutcome.Success("Cleared App Analysis cache")
        }
        if (useRoot && checkRootStatus()) {
            val res = rootExecutor.clearAppCache(packageName)
            if (res.success) {
                storageStatsCache.remove(packageName)
                return MaintenanceOutcome.Success("Cleared cache for $packageName via root")
            }
        }
        return MaintenanceOutcome.OpenAppSettings(
            packageName = packageName,
            reason = "Root not active — opened App Info to clear cache for $packageName",
        )
    }

    fun uninstallApp(packageName: String, useRoot: Boolean): MaintenanceOutcome {
        if (packageName == context.packageName) {
            return MaintenanceOutcome.Failure("Cannot self-uninstall from inside App Analysis")
        }
        if (useRoot && checkRootStatus()) {
            val res = rootExecutor.uninstallPackage(packageName)
            if (res.success) {
                appMetaCache.remove(packageName)
                storageStatsCache.remove(packageName)
                return MaintenanceOutcome.Success("Uninstalled $packageName via root")
            }
        }
        return MaintenanceOutcome.OpenUninstallIntent(packageName)
    }

    fun performQuickRamBoost(
        killablePackages: List<String>,
        protectedPackages: Set<String>,
        useRoot: Boolean,
    ): String {
        val beforeMem = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(beforeMem)
        val targets = killablePackages.filter { it != context.packageName && !protectedPackages.contains(it) }
        var killedCount = 0

        targets.forEach { pkg ->
            try {
                activityManager.killBackgroundProcesses(pkg)
                killedCount++
            } catch (_: Throwable) {
            }
        }

        val rootAvailable = useRoot && checkRootStatus()
        if (rootAvailable) {
            rootExecutor.killAllBackgroundProcesses()
            rootExecutor.dropKernelCaches()
        }

        val afterMem = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(afterMem)
        val freedBytes = (afterMem.availMem - beforeMem.availMem).coerceAtLeast(0L)
        return if (freedBytes > 0L) {
            "RAM Boost complete: freed ${Formatters.formatBytes(freedBytes)} across $killedCount app(s)"
        } else {
            "RAM Boost sent kill signal to $killedCount background app(s)"
        }
    }

    fun buildDiagnosticReportText(
        telemetry: SystemTelemetry,
        specs: DeviceSpecsInfo,
        apps: List<AppMetricEntry>,
        useFahrenheit: Boolean,
    ): String {
        val topRamApps = apps.sortedByDescending { it.ramBytes }.take(5)
        return buildString {
            appendLine("=== App Analysis Diagnostic Report ===")
            appendLine("Device: ${specs.deviceName} (Android ${specs.androidVersion} / API ${specs.apiLevel})")
            appendLine("SoC: ${specs.socManufacturer} ${specs.socModel} (${specs.cpuCores} cores, max ${specs.cpuMaxMhz} MHz)")
            appendLine("RAM: ${Formatters.formatBytes(telemetry.freeRamBytes)} free / ${Formatters.formatBytes(telemetry.totalRamBytes)} (${Formatters.formatPercent(telemetry.usedRamPercent)} used)")
            appendLine("Storage: ${Formatters.formatBytes(telemetry.freeStorageBytes)} free / ${Formatters.formatBytes(telemetry.totalStorageBytes)}")
            appendLine("Battery: ${telemetry.batteryHealth.levelPercent}% · Health ${telemetry.batteryHealth.healthPercent?.let { "$it%" } ?: telemetry.batteryHealth.healthLabel} · Cycles: ${telemetry.batteryHealth.cycleCount ?: "N/A"}")
            appendLine("Temperature: ${Formatters.formatTemperature(telemetry.cpuTempCelsius ?: telemetry.batteryHealth.temperatureCelsius, useFahrenheit)}")
            appendLine("Network: ${telemetry.networkType} · Down ${Formatters.formatSpeed(telemetry.downloadBytesPerSec)} · Up ${Formatters.formatSpeed(telemetry.uploadBytesPerSec)}")
            appendLine("Root: ${if (telemetry.isRootAvailable) "Active (uid=0)" else "Standard"} · App Footprint: ${String.format(Locale.US, "%.1f MB", telemetry.appFootprintMb)}")
            appendLine()
            appendLine("Top RAM Consumers:")
            topRamApps.forEachIndexed { i, app ->
                appendLine("${i + 1}. ${app.appName} (${app.packageName}) - ${Formatters.formatBytes(app.ramBytes)} (${Formatters.formatPercent(app.ramPercent)})")
            }
        }
    }
}
