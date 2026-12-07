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
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.PowerManager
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
import com.example.model.CapabilityTier
import com.example.model.CpuCoreInfo
import com.example.model.DeviceSpecsInfo
import com.example.model.OsThermalLevel
import com.example.model.RamBreakdownInfo
import com.example.model.ShizukuStatus
import com.example.model.SystemCapabilityEntry
import com.example.model.SystemTelemetry
import com.example.model.ThermalZoneInfo
import com.example.model.WifiDetailsInfo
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
    val shizukuManager: ShizukuManager = ShizukuManager(context),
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
            else -> "No su binary detected on device — running in Standard / Shizuku mode"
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

    fun scanSystemAndApps(
        useRoot: Boolean,
        useShizuku: Boolean,
        includeSystemApps: Boolean,
    ): Pair<SystemTelemetry, List<AppMetricEntry>> {
        val rootAvailable = if (useRoot) checkRootStatus() else false
        val shizukuStatus = shizukuManager.refreshStatus()
        val shizukuActive = useShizuku && shizukuStatus.isReady
        val usageGranted = isUsageStatsPermissionGranted()

        // 1. RAM Telemetry + /proc/meminfo breakdown
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalRam = memInfo.totalMem
        val freeRam = memInfo.availMem
        val ramBreakdown = readRamBreakdown(rootAvailable, shizukuActive, totalRam, freeRam)

        // 2. Storage Telemetry
        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorage = statFs.totalBytes
        val freeStorage = statFs.availableBytes

        // 3. Real-Time Internet Speed (Total Device via TrafficStats)
        val nowMs = System.currentTimeMillis()
        val elapsedSec = ((nowMs - lastNetSampleTimeMs).coerceAtLeast(250L)) / 1000.0
        val currentTotalRx = TrafficStats.getTotalRxBytes().takeIf { it >= 0L } ?: lastTotalRx
        val currentTotalTx = TrafficStats.getTotalTxBytes().takeIf { it >= 0L } ?: lastTotalTx
        val downBps = (((currentTotalRx - lastTotalRx).coerceAtLeast(0L)) / elapsedSec).toLong()
        val upBps = (((currentTotalTx - lastTotalTx).coerceAtLeast(0L)) / elapsedSec).toLong()
        lastTotalRx = currentTotalRx
        lastTotalTx = currentTotalTx
        lastNetSampleTimeMs = nowMs

        val (netType, linkDownKbps, signalDbm, wifiDetails) = readNetworkCapabilities()

        // 4. Battery, Thermal & CPU Telemetry
        val batteryHealth = readBatteryHealth(rootAvailable)
        val thermalZones = readThermalZones(rootAvailable, shizukuActive)
        val osThermalLevel = readOsThermalLevel()
        val cpuTemp = thermalZones.firstOrNull {
            it.name.contains("cpu", ignoreCase = true) ||
                it.name.contains("soc", ignoreCase = true) ||
                it.name.contains("tsens", ignoreCase = true) ||
                it.name.contains("ap", ignoreCase = true)
        }?.tempCelsius ?: thermalZones.maxOfOrNull { it.tempCelsius }

        val cpuUsage = readCpuUsagePercent(rootAvailable, shizukuActive)
        val cpuLoadAvg = readCpuLoadAverage(rootAvailable, shizukuActive)
        val cpuCores = readCpuCoreInfos()
        val cpuGovernor = cpuCores.firstOrNull { it.governor != "Unknown" && it.governor != "Protected" }?.governor ?: "schedutil"
        val cpuRestrictionNote = if (cpuUsage == null && !rootAvailable && !shizukuActive) {
            "Android 8+ SELinux restricts /proc/stat & /proc/loadavg for non-privileged apps. Connect Shizuku or Root for exact % load; per-core clocks remain live when readable."
        } else {
            null
        }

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

        // 6. Discover Apps
        refreshAppMetaCacheIfNeeded(rootAvailable, shizukuActive, usageLastTimeMap.keys)

        // 7. Per-App RAM (Root -> Shizuku -> ActivityManager)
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

        val privilegedRamKbByPkg = when {
            rootAvailable -> rootExecutor.readPerPackageRamKb()
            shizukuActive -> shizukuManager.readPerPackageRamKb()
            else -> emptyMap()
        }
        val ramKbByPkg = if (privilegedRamKbByPkg.isNotEmpty()) privilegedRamKbByPkg else amRamKbByPkg

        // 8. Refresh StorageStats & NetworkStats every 12 seconds
        if (usageGranted && (nowMs - lastStorageScanMs > 12_000L || storageStatsCache.isEmpty())) {
            lastStorageScanMs = nowMs
            refreshStorageStats(appMetaCache.keys)
            refresh24hNetworkStats()
        }

        val batteryShareByUid = when {
            rootAvailable -> rootExecutor.readBatteryShareByUid()
            shizukuActive -> shizukuManager.readBatteryShareByUid()
            else -> emptyMap()
        }

        // 9. Build AppMetricEntry list
        var totalAppsStorageEst = 0L
        var totalCacheEst = 0L
        var totalUidRx = 0L
        var totalUidTx = 0L
        val countedUidsForNet = HashSet<Int>()
        val entries = ArrayList<AppMetricEntry>(appMetaCache.size)

        for (meta in appMetaCache.values) {
            val storage = storageStatsCache[meta.packageName]
            val appBytes = storage?.appBytes ?: 0L
            val dataBytes = storage?.dataBytes ?: 0L
            val cacheBytes = storage?.cacheBytes ?: if (meta.packageName == context.packageName) {
                measureOwnCacheBytes()
            } else {
                0L
            }
            totalAppsStorageEst += appBytes + dataBytes
            totalCacheEst += cacheBytes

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
            if (countedUidsForNet.add(meta.uid)) {
                if (uidRx > 0L) totalUidRx += uidRx
                if (uidTx > 0L) totalUidTx += uidTx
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
                ramBytes > 0L && rootAvailable -> "Active (Root)"
                ramBytes > 0L && shizukuActive -> "Active (Shizuku)"
                ramBytes > 0L -> "Active"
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
            ramBreakdown = ramBreakdown,
            totalStorageBytes = totalStorage,
            freeStorageBytes = freeStorage,
            totalAppBytesEstimate = totalAppsStorageEst,
            totalCacheBytesEstimate = totalCacheEst,
            downloadBytesPerSec = downBps,
            uploadBytesPerSec = upBps,
            totalSessionRxBytes = (currentTotalRx - baselineRx).coerceAtLeast(0L),
            totalSessionTxBytes = (currentTotalTx - baselineTx).coerceAtLeast(0L),
            totalUidRxBytesEstimate = totalUidRx,
            totalUidTxBytesEstimate = totalUidTx,
            networkType = netType,
            linkDownstreamKbps = linkDownKbps,
            signalStrengthDbm = signalDbm,
            wifiDetails = wifiDetails,
            pingLatencyMs = lastPingLatencyMs,
            currentFps = fpsVal.coerceAtMost(targetHz.toInt().coerceAtLeast(60)),
            frameTimeMs = frameMs,
            targetRefreshRateHz = targetHz,
            cpuUsagePercent = cpuUsage,
            cpuLoadAverage = cpuLoadAvg,
            cpuCores = cpuCores,
            cpuGovernor = cpuGovernor,
            cpuRestrictionNote = cpuRestrictionNote,
            uptimeMs = SystemClock.elapsedRealtime(),
            cpuTempCelsius = cpuTemp,
            osThermalLevel = osThermalLevel,
            thermalZones = thermalZones,
            batteryHealth = batteryHealth,
            appFootprintMb = appFootprintMb,
            isRootAvailable = rootAvailable,
            shizukuStatus = shizukuStatus,
            isUsageStatsGranted = usageGranted,
            canDrawOverlays = canOverlay,
            lastScanTimestampMs = nowMs,
        )

        return telemetry to entries
    }

    private fun readProcMeminfoRaw(rootAvailable: Boolean, shizukuActive: Boolean): String? {
        val direct = runCatching {
            File("/proc/meminfo").takeIf { it.canRead() }?.readText()
        }.getOrNull()
        if (!direct.isNullOrBlank()) return direct
        if (rootAvailable) {
            val rooted = rootExecutor.readProtectedFile("/proc/meminfo")
            if (!rooted.isNullOrBlank()) return rooted
        }
        if (shizukuActive) {
            val shizuku = shizukuManager.readMemInfo()
            if (!shizuku.isNullOrBlank()) return shizuku
        }
        return null
    }

    private fun readRamBreakdown(
        rootAvailable: Boolean,
        shizukuActive: Boolean,
        totalRam: Long,
        freeRam: Long,
    ): RamBreakdownInfo {
        val raw = readProcMeminfoRaw(rootAvailable, shizukuActive).orEmpty()
        return SystemTelemetryParsers.parseProcMeminfo(
            raw = raw,
            fallbackTotalBytes = totalRam,
            fallbackAvailBytes = freeRam,
        )
    }

    private fun readOsThermalLevel(): OsThermalLevel {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return OsThermalLevel.UNKNOWN
        return runCatching {
            SystemTelemetryParsers.mapOsThermalStatus(pm.currentThermalStatus)
        }.getOrDefault(OsThermalLevel.UNKNOWN)
    }

    private fun readCpuCoreInfos(): List<CpuCoreInfo> {
        val count = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        return (0 until count).map { core ->
            val online = runCatching {
                val f = File("/sys/devices/system/cpu/cpu$core/online")
                if (!f.exists() || !f.canRead()) true else f.readText().trim() != "0"
            }.getOrDefault(true)
            val curMhz = readSysfsIntDirect("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq")?.div(1000)
            val minMhz = readSysfsIntDirect("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_min_freq")?.div(1000)
            val maxMhz = readSysfsIntDirect("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq")?.div(1000)
            val gov = runCatching {
                File("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_governor")
                    .takeIf { it.canRead() }?.readText()?.trim()
            }.getOrNull() ?: "Protected"

            CpuCoreInfo(
                coreIndex = core,
                isOnline = online,
                curMhz = curMhz,
                minMhz = minMhz,
                maxMhz = maxMhz,
                governor = gov,
            )
        }
    }

    private fun readSysfsIntDirect(path: String): Int? = runCatching {
        val f = File(path)
        if (f.canRead()) f.readText().trim().toIntOrNull() else null
    }.getOrNull()

    private fun readDefaultRefreshRateHz(): Float {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        return display?.mode?.refreshRate ?: display?.refreshRate ?: 60f
    }

    private fun refreshAppMetaCacheIfNeeded(
        rootAvailable: Boolean,
        shizukuActive: Boolean,
        usagePackages: Collection<String>,
    ) {
        val discoveredPackages = LinkedHashSet<String>()

        if (appMetaCache.isEmpty()) {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(launcherIntent, 0).forEach { info ->
                discoveredPackages.add(info.activityInfo.packageName)
            }
            packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN), 0).forEach { info ->
                discoveredPackages.add(info.activityInfo.packageName)
            }
        }

        activityManager.runningAppProcesses.orEmpty().forEach { proc ->
            proc.pkgList?.forEach { discoveredPackages.add(it) }
        }

        discoveredPackages.addAll(usagePackages)
        discoveredPackages.add(context.packageName)

        if (appMetaCache.size < 40) {
            when {
                rootAvailable -> {
                    val res = rootExecutor.execRoot("pm list packages", timeoutMs = 2500L)
                    if (res.success) {
                        res.output.lineSequence().forEach { line ->
                            val pkg = line.removePrefix("package:").trim()
                            if (pkg.isNotBlank()) discoveredPackages.add(pkg)
                        }
                    }
                }
                shizukuActive -> {
                    discoveredPackages.addAll(shizukuManager.listPackages())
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

    private data class NetworkReadResult(
        val type: String,
        val linkDownKbps: Int,
        val signalDbm: Int?,
        val wifiDetails: WifiDetailsInfo,
    )

    private fun readNetworkCapabilities(): NetworkReadResult {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkReadResult("Unknown", 0, null, WifiDetailsInfo())
        val network = cm.activeNetwork ?: return NetworkReadResult("Offline", 0, null, WifiDetailsInfo())
        val caps = cm.getNetworkCapabilities(network) ?: return NetworkReadResult("Offline", 0, null, WifiDetailsInfo())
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

        val wifiInfo = if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            val fromCaps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                caps.transportInfo as? WifiInfo
            } else {
                null
            }
            val info = fromCaps ?: runCatching {
                @Suppress("DEPRECATION")
                (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)?.connectionInfo
            }.getOrNull()
            if (info != null) {
                val cleanSsid = info.ssid
                    ?.trim('"')
                    ?.takeIf { it.isNotBlank() && !it.equals("<unknown ssid>", ignoreCase = true) }
                WifiDetailsInfo(
                    ssid = cleanSsid,
                    linkSpeedMbps = info.linkSpeed.takeIf { it > 0 },
                    frequencyMhz = info.frequency.takeIf { it > 0 },
                    rssiDbm = info.rssi.takeIf { it in -127..-1 } ?: signalDbm,
                )
            } else {
                WifiDetailsInfo(rssiDbm = signalDbm)
            }
        } else {
            WifiDetailsInfo()
        }

        return NetworkReadResult(
            type = type,
            linkDownKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
            signalDbm = signalDbm ?: wifiInfo.rssiDbm,
            wifiDetails = wifiInfo,
        )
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

    private fun readCpuUsagePercent(rootAvailable: Boolean, shizukuActive: Boolean): Float? {
        val statLine = try {
            File("/proc/stat").takeIf { it.canRead() }?.bufferedReader()?.use { it.readLine() }
        } catch (_: Throwable) {
            null
        } ?: if (rootAvailable) {
            rootExecutor.execRoot("head -n 1 /proc/stat", timeoutMs = 1000L).output
                .takeIf { it.startsWith("cpu") }
        } else if (shizukuActive) {
            shizukuManager.readProcStatHead()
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

    private fun readCpuLoadAverage(rootAvailable: Boolean, shizukuActive: Boolean): String {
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
        if (shizukuActive) {
            return shizukuManager.readLoadAvg().orEmpty()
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
            if (kotlin.math.abs(currentNowUa) > 10_000) currentNowUa / 1000 else currentNowUa
        } else {
            null
        }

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

    private fun readThermalZones(rootAvailable: Boolean, shizukuActive: Boolean): List<ThermalZoneInfo> {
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
                        val celsius = SystemTelemetryParsers.normalizeThermalReading(rawTemp)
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
                zones.addAll(SystemTelemetryParsers.parseThermalZonesOutput(out.output))
            }
        }

        if (zones.isEmpty() && shizukuActive) {
            val raw = shizukuManager.readThermalZonesOutput().orEmpty()
            zones.addAll(SystemTelemetryParsers.parseThermalZonesOutput(raw))
        }
        return zones
    }

    fun readDeviceSpecs(useRoot: Boolean, useShizuku: Boolean): DeviceSpecsInfo {
        val rootAvailable = if (useRoot) checkRootStatus() else false
        val shizukuActive = useShizuku && shizukuManager.refreshStatus().isReady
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
            readSysfsIntDirect("/sys/devices/system/cpu/cpu$core/cpufreq/scaling_cur_freq")?.div(1000)
        }

        val maxFreqKhz = (0 until cpuCores).maxOfOrNull { core ->
            readSysfsIntDirect("/sys/devices/system/cpu/cpu$core/cpufreq/cpuinfo_max_freq") ?: 0
        } ?: 0

        val governor = runCatching {
            File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")
                .takeIf { it.canRead() }?.readText()?.trim() ?: "schedutil"
        }.getOrDefault("Protected")

        val zramLabel = readZramSwapLabel(rootAvailable, shizukuActive)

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
        val hdrCaps = @Suppress("DEPRECATION") run {
            val types = display?.hdrCapabilities?.supportedHdrTypes ?: intArrayOf()
            if (types.isEmpty()) "SDR" else types.joinToString(", ") { hdrTypeName(it) }
        }

        val cameras = readCameraSpecs()
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val allSensorsList = sm?.getSensorList(Sensor.TYPE_ALL).orEmpty()
        val allSensorNames = allSensorsList.map { "${it.name} (${it.vendor})" }.distinct()

        val seLinux = when {
            rootAvailable -> rootExecutor.execRoot("getenforce", timeoutMs = 1000L).output.ifBlank { "Enforcing" }
            shizukuActive -> shizukuManager.getEnforceStatus() ?: "Enforcing"
            else -> runCatching {
                val f = File("/sys/fs/selinux/enforce")
                if (f.canRead()) {
                    if (f.readText().trim() == "1") "Enforcing" else "Permissive"
                } else {
                    "Enforcing (Protected)"
                }
            }.getOrDefault("Enforcing (Protected)")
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
            buildId = "${Build.DISPLAY} (${Build.ID})",
            securityPatch = Build.VERSION.SECURITY_PATCH,
            kernelVersion = System.getProperty("os.version") ?: "Unknown",
            seLinuxStatus = seLinux,
            cameras = cameras,
            sensorsCount = allSensorsList.size,
            keySensors = allSensorNames.take(8),
            allSensors = allSensorNames,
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

    private fun readZramSwapLabel(rootAvailable: Boolean, shizukuActive: Boolean): String {
        val raw = readProcMeminfoRaw(rootAvailable, shizukuActive) ?: return "Protected"
        val parsed = SystemTelemetryParsers.parseProcMeminfo(raw)
        return if (parsed.swapTotalBytes > 0L) {
            "${Formatters.formatBytes(parsed.swapUsedBytes)} / ${Formatters.formatBytes(parsed.swapTotalBytes)}"
        } else {
            "0 MB"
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

    // --- Privilege-Aware Maintenance Actions (Root -> Shizuku -> Android System) ---

    fun killBackgroundApp(packageName: String, useRoot: Boolean, useShizuku: Boolean): MaintenanceOutcome {
        return try {
            activityManager.killBackgroundProcesses(packageName)
            if (useRoot && checkRootStatus()) {
                val res = rootExecutor.killBackgroundPackage(packageName)
                if (res.success) {
                    return MaintenanceOutcome.Success("Killed background processes for $packageName (Root)")
                }
            }
            if (useShizuku && shizukuManager.status.value.isReady) {
                val res = shizukuManager.killBackgroundPackage(packageName)
                if (res.success) {
                    return MaintenanceOutcome.Success("Killed background processes for $packageName (Shizuku)")
                }
            }
            MaintenanceOutcome.Success("Sent background kill signal to $packageName")
        } catch (t: Throwable) {
            MaintenanceOutcome.Failure(t.message ?: "Failed to kill $packageName")
        }
    }

    fun forceStopApp(packageName: String, useRoot: Boolean, useShizuku: Boolean): MaintenanceOutcome {
        if (useRoot && checkRootStatus()) {
            val res = rootExecutor.forceStopPackage(packageName)
            if (res.success) {
                return MaintenanceOutcome.Success("Force stopped $packageName via Root")
            }
        }
        if (useShizuku && shizukuManager.status.value.isReady) {
            val res = shizukuManager.forceStopPackage(packageName)
            if (res.success) {
                return MaintenanceOutcome.Success("Force stopped $packageName via Shizuku")
            }
        }
        return MaintenanceOutcome.OpenAppSettings(
            packageName = packageName,
            reason = "Standard mode — opened system App Info to Force Stop $packageName",
        )
    }

    fun clearAppCache(packageName: String, useRoot: Boolean, useShizuku: Boolean): MaintenanceOutcome {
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
                return MaintenanceOutcome.Success("Cleared cache for $packageName via Root")
            }
        }
        if (useShizuku && shizukuManager.status.value.isReady) {
            val res = shizukuManager.clearAppCache(packageName)
            if (res.success) {
                storageStatsCache.remove(packageName)
                return MaintenanceOutcome.Success("Cleared cache for $packageName via Shizuku")
            }
        }
        return MaintenanceOutcome.OpenAppSettings(
            packageName = packageName,
            reason = "Standard mode — opened App Info to clear cache for $packageName",
        )
    }

    fun trimAllCachesWithPrivilege(useRoot: Boolean, useShizuku: Boolean): MaintenanceOutcome {
        if (useRoot && checkRootStatus()) {
            val res = rootExecutor.trimAllDeviceCaches()
            if (res.success) {
                storageStatsCache.clear()
                return MaintenanceOutcome.Success("Trimmed all app caches via Root (pm trim-caches)")
            }
        }
        if (useShizuku && shizukuManager.status.value.isReady) {
            val res = shizukuManager.trimAllCaches()
            if (res.success) {
                storageStatsCache.clear()
                return MaintenanceOutcome.Success("Trimmed all app caches via Shizuku (pm trim-caches)")
            }
        }
        return MaintenanceOutcome.Failure("Requires Root (su) or Shizuku bridge to run device-wide cache trim")
    }

    fun uninstallApp(packageName: String, useRoot: Boolean, useShizuku: Boolean): MaintenanceOutcome {
        if (packageName == context.packageName) {
            return MaintenanceOutcome.Failure("Cannot self-uninstall from inside App Analysis")
        }
        if (useRoot && checkRootStatus()) {
            val res = rootExecutor.uninstallPackage(packageName)
            if (res.success) {
                appMetaCache.remove(packageName)
                storageStatsCache.remove(packageName)
                return MaintenanceOutcome.Success("Uninstalled $packageName via Root")
            }
        }
        if (useShizuku && shizukuManager.status.value.isReady) {
            val res = shizukuManager.uninstallPackage(packageName)
            if (res.success) {
                appMetaCache.remove(packageName)
                storageStatsCache.remove(packageName)
                return MaintenanceOutcome.Success("Uninstalled $packageName via Shizuku")
            }
        }
        return MaintenanceOutcome.OpenUninstallIntent(packageName)
    }

    fun performQuickRamBoost(
        killablePackages: List<String>,
        protectedPackages: Set<String>,
        useRoot: Boolean,
        useShizuku: Boolean,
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
        val shizukuActive = !rootAvailable && useShizuku && shizukuManager.status.value.isReady

        if (rootAvailable) {
            rootExecutor.killAllBackgroundProcesses()
            rootExecutor.dropKernelCaches()
        } else if (shizukuActive) {
            targets.take(12).forEach { pkg ->
                shizukuManager.killBackgroundPackage(pkg)
            }
        }

        val afterMem = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(afterMem)
        val freedBytes = (afterMem.availMem - beforeMem.availMem).coerceAtLeast(0L)
        val modeSuffix = when {
            rootAvailable -> " (Root kernel trim)"
            shizukuActive -> " (Shizuku bridge)"
            else -> ""
        }
        return if (freedBytes > 0L) {
            "RAM Boost complete$modeSuffix: freed ${Formatters.formatBytes(freedBytes)} across $killedCount app(s)"
        } else {
            "RAM Boost sent kill signal$modeSuffix to $killedCount background app(s)"
        }
    }

    fun buildCapabilityMatrix(
        telemetry: SystemTelemetry,
        useRoot: Boolean,
        useShizuku: Boolean,
    ): List<SystemCapabilityEntry> {
        val rootLive = useRoot && telemetry.isRootAvailable
        val shizukuLive = useShizuku && telemetry.shizukuStatus.isReady
        val privilegedTier = when {
            rootLive -> CapabilityTier.ROOT
            shizukuLive -> CapabilityTier.SHIZUKU
            else -> null
        }

        return listOf(
            SystemCapabilityEntry(
                id = "usage_access",
                title = "Per-App Storage, Cache & 24h Network Stats",
                description = "Reads StorageStatsManager & NetworkStatsManager across installed packages.",
                activeTier = if (telemetry.isUsageStatsGranted) CapabilityTier.STANDARD else null,
                requiredTier = CapabilityTier.STANDARD,
                isReady = telemetry.isUsageStatsGranted,
                remediationActionLabel = if (telemetry.isUsageStatsGranted) null else "Grant Usage Access",
            ),
            SystemCapabilityEntry(
                id = "overlay_hud",
                title = "Floating Real-Time Overlay HUD",
                description = "Displays FPS, RAM pressure, net speed, and thermal stats above other apps.",
                activeTier = if (telemetry.canDrawOverlays) CapabilityTier.STANDARD else null,
                requiredTier = CapabilityTier.STANDARD,
                isReady = telemetry.canDrawOverlays,
                remediationActionLabel = if (telemetry.canDrawOverlays) null else "Grant Overlay",
            ),
            SystemCapabilityEntry(
                id = "shizuku_bridge",
                title = "Shizuku Shell Diagnostics & Control",
                description = "Direct force-stop, background kill, cache trim, dumpsys meminfo & batterystats without full root.",
                activeTier = if (shizukuLive) CapabilityTier.SHIZUKU else null,
                requiredTier = CapabilityTier.SHIZUKU,
                isReady = shizukuLive,
                remediationActionLabel = if (shizukuLive) null else "Connect Shizuku",
            ),
            SystemCapabilityEntry(
                id = "root_deep",
                title = "Root Superuser Kernel Access (su)",
                description = "Direct /proc/stat, sysfs battery design/cycle probes, SELinux inspection & page-cache drop.",
                activeTier = if (rootLive) CapabilityTier.ROOT else null,
                requiredTier = CapabilityTier.ROOT,
                isReady = rootLive,
                remediationActionLabel = if (rootLive) null else "Connect su",
            ),
            SystemCapabilityEntry(
                id = "direct_force_stop",
                title = "Direct Force-Stop & Device Cache Trim",
                description = "Uses Root (uid=0) first, falls back to Shizuku (uid=2000), or opens Android App Info safely.",
                activeTier = privilegedTier ?: CapabilityTier.STANDARD,
                requiredTier = CapabilityTier.SHIZUKU,
                isReady = privilegedTier != null,
                remediationActionLabel = if (privilegedTier == null) "Enable Shizuku / Root" else null,
            ),
        )
    }
}
