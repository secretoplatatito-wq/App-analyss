package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.example.BuildConfig
import com.example.IShizukuShellService
import com.example.model.ShizukuStatus
import com.example.service.ShizukuOpCode
import com.example.service.ShizukuShellUserService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rikka.shizuku.Shizuku

class ShizukuManager(private val context: Context) {

    private val _status = MutableStateFlow(ShizukuStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var shellService: IShizukuShellService? = null

    @Volatile
    private var isBindingInProgress = false

    @Volatile
    private var listenersRegistered = false

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName(context.packageName, ShizukuShellUserService::class.java.name),
    )
        .daemon(false)
        .processNameSuffix("shizuku_shell")
        .debuggable(BuildConfig.DEBUG)
        .version(BuildConfig.VERSION_CODE)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isBindingInProgress = false
            val stub = IShizukuShellService.Stub.asInterface(service)
            shellService = stub
            val uid = runCatching { stub.uid }.getOrNull()
            refreshStatus(
                customMessage = when (uid) {
                    0 -> "Shizuku shell connected with Root privilege (uid=0)"
                    2000 -> "Shizuku shell connected with ADB privilege (uid=2000)"
                    else -> "Shizuku UserService connected (uid=${uid ?: "?"})"
                },
                resolvedUid = uid,
            )
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBindingInProgress = false
            shellService = null
            refreshStatus(customMessage = "Shizuku UserService disconnected")
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus(customMessage = "Shizuku binder active")
        autoBindIfPermitted()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        isBindingInProgress = false
        shellService = null
        refreshStatus(customMessage = "Shizuku service stopped or binder died")
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_PERMISSION_REQUEST_CODE) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            if (granted) {
                bindUserService()
                refreshStatus(customMessage = "Shizuku permission granted — binding UserService...")
            } else {
                refreshStatus(customMessage = "Shizuku permission denied by user")
            }
        }
    }

    fun registerListeners() {
        if (listenersRegistered) return
        listenersRegistered = true
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
        autoBindIfPermitted()
    }

    fun unregisterListeners() {
        if (!listenersRegistered) return
        listenersRegistered = false
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
        unbindUserService()
    }

    fun autoBindIfPermitted() {
        if (!isShizukuBinderAlive()) return
        if (hasPermission() && shellService == null && !isBindingInProgress) {
            bindUserService()
        }
    }

    fun requestPermissionOrBind(): ShizukuStatus {
        val installed = isShizukuAppInstalled()
        if (!installed) {
            return refreshStatus(
                customMessage = "Shizuku app (moe.shizuku.privileged.api) is not installed on this device.",
            )
        }
        if (!isShizukuBinderAlive()) {
            return refreshStatus(
                customMessage = "Shizuku is installed but not running. Start Shizuku via Wireless Debugging or ADB.",
            )
        }
        if (!hasPermission()) {
            val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
            if (preV11) {
                return refreshStatus(customMessage = "Legacy Shizuku pre-v11 is unsupported; update Shizuku.")
            }
            val shouldShowRationale = runCatching { Shizuku.shouldShowRequestPermissionRationale() }.getOrDefault(false)
            runCatching {
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            }
            return refreshStatus(
                customMessage = if (shouldShowRationale) {
                    "Approve Shizuku access in the Shizuku manager dialog"
                } else {
                    "Requested Shizuku authorization prompt..."
                },
            )
        }
        if (shellService == null) {
            bindUserService()
            return refreshStatus(customMessage = "Binding App Analysis Shizuku UserService...")
        }
        return refreshStatus(customMessage = "Shizuku shell bridge active and bound")
    }

    fun bindUserService() {
        if (!isShizukuBinderAlive() || !hasPermission() || shellService != null || isBindingInProgress) return
        isBindingInProgress = true
        runCatching {
            Shizuku.bindUserService(userServiceArgs, serviceConnection)
        }.onFailure { err ->
            isBindingInProgress = false
            refreshStatus(customMessage = "Shizuku bind failed: ${err.message ?: "Unknown error"}")
        }
    }

    fun unbindUserService() {
        isBindingInProgress = false
        if (shellService != null) {
            runCatching {
                Shizuku.unbindUserService(userServiceArgs, serviceConnection, true)
            }
            shellService = null
        }
        refreshStatus()
    }

    fun refreshStatus(customMessage: String? = null, resolvedUid: Int? = null): ShizukuStatus {
        val installed = isShizukuAppInstalled()
        val alive = isShizukuBinderAlive()
        val permitted = alive && hasPermission()
        val uid = resolvedUid ?: runCatching { shellService?.uid }.getOrNull()
        val bound = alive && permitted && shellService != null && uid != null

        val privilegeLabel = when {
            !installed -> "Not Installed"
            !alive -> "Service Stopped"
            !permitted -> "Permission Needed"
            !bound -> "Binding..."
            uid == 0 -> "Shizuku Root (uid=0)"
            uid == 2000 -> "Shizuku ADB (uid=2000)"
            else -> "Shizuku Shell (uid=$uid)"
        }

        val defaultMessage = when {
            !installed -> "Install Shizuku to unlock elevated telemetry & control without full root."
            !alive -> "Open Shizuku and start its service via Wireless Debugging or USB ADB."
            !permitted -> "Tap Connect Shizuku to grant diagnostic bridge permission."
            !bound -> "Shizuku permission granted — binding UserService..."
            else -> "Shizuku bridge live ($privilegeLabel)"
        }

        val next = ShizukuStatus(
            isInstalled = installed,
            isBinderAlive = alive,
            isPermissionGranted = permitted,
            isServiceBound = bound,
            shellUid = uid,
            privilegeLabel = privilegeLabel,
            lastMessage = customMessage ?: defaultMessage,
        )
        _status.value = next
        return next
    }

    fun isShizukuAppInstalled(): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)
    }

    fun isShizukuBinderAlive(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean = runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    private fun runOp(opCode: Int, arg1: String = ""): String? {
        val service = shellService ?: return null
        return runCatching { service.runAllowlistedCommand(opCode, arg1) }.getOrNull()
    }

    fun readMemInfo(): String? = runOp(ShizukuOpCode.READ_MEMINFO)?.takeIf { it.isNotBlank() && !it.startsWith("ERR:") }

    fun readLoadAvg(): String? = runOp(ShizukuOpCode.READ_LOADAVG)
        ?.takeIf { it.isNotBlank() && !it.startsWith("ERR:") }
        ?.trim()
        ?.split(' ')
        ?.take(3)
        ?.joinToString(" · ")

    fun readProcStatHead(): String? = runOp(ShizukuOpCode.READ_PROC_STAT)
        ?.takeIf { it.startsWith("cpu") }

    fun readThermalZonesOutput(): String? = runOp(ShizukuOpCode.READ_THERMAL_ZONES)
        ?.takeIf { it.isNotBlank() && !it.startsWith("ERR:") }

    fun readPerPackageRamKb(): Map<String, Long> {
        val out = runOp(ShizukuOpCode.DUMPSYS_MEMINFO) ?: return emptyMap()
        if (out.isBlank() || out.startsWith("ERR:")) return emptyMap()
        return RootShellExecutor.parseDumpsysMeminfoOutput(out)
    }

    fun readBatteryShareByUid(): Map<Int, Float> {
        val out = runOp(ShizukuOpCode.DUMPSYS_BATTERYSTATS) ?: return emptyMap()
        if (out.isBlank() || out.startsWith("ERR:")) return emptyMap()
        return RootShellExecutor.parseBatteryStatsOutput(out)
    }

    fun getEnforceStatus(): String? = runOp(ShizukuOpCode.GET_ENFORCE)
        ?.takeIf { it.isNotBlank() && !it.startsWith("ERR:") }

    fun listPackages(): List<String> {
        val out = runOp(ShizukuOpCode.LIST_PACKAGES) ?: return emptyList()
        if (out.isBlank() || out.startsWith("ERR:")) return emptyList()
        return out.lineSequence()
            .map { it.removePrefix("package:").trim() }
            .filter { it.isNotBlank() }
            .toList()
    }

    fun forceStopPackage(pkg: String): RootCommandResult {
        val safe = RootShellExecutor.sanitizePackageName(pkg) ?: return RootCommandResult(false, "Invalid package")
        val raw = runOp(ShizukuOpCode.FORCE_STOP_PACKAGE, safe) ?: return RootCommandResult(false, "Shizuku not bound")
        return parseStatusResult(raw)
    }

    fun killBackgroundPackage(pkg: String): RootCommandResult {
        val safe = RootShellExecutor.sanitizePackageName(pkg) ?: return RootCommandResult(false, "Invalid package")
        val raw = runOp(ShizukuOpCode.KILL_BACKGROUND_PACKAGE, safe) ?: return RootCommandResult(false, "Shizuku not bound")
        return parseStatusResult(raw)
    }

    fun clearAppCache(pkg: String): RootCommandResult {
        val safe = RootShellExecutor.sanitizePackageName(pkg) ?: return RootCommandResult(false, "Invalid package")
        val raw = runOp(ShizukuOpCode.CLEAR_APP_CACHE, safe) ?: return RootCommandResult(false, "Shizuku not bound")
        return parseStatusResult(raw)
    }

    fun trimAllCaches(): RootCommandResult {
        val raw = runOp(ShizukuOpCode.TRIM_ALL_CACHES) ?: return RootCommandResult(false, "Shizuku not bound")
        return parseStatusResult(raw)
    }

    fun uninstallPackage(pkg: String): RootCommandResult {
        val safe = RootShellExecutor.sanitizePackageName(pkg) ?: return RootCommandResult(false, "Invalid package")
        val raw = runOp(ShizukuOpCode.UNINSTALL_PACKAGE, safe) ?: return RootCommandResult(false, "Shizuku not bound")
        return parseStatusResult(raw)
    }

    private fun parseStatusResult(raw: String): RootCommandResult {
        return when {
            raw.startsWith("OK:") -> RootCommandResult(true, raw.removePrefix("OK:").trim(), 0)
            else -> RootCommandResult(false, raw.trim(), -1)
        }
    }

    companion object {
        const val SHIZUKU_PERMISSION_REQUEST_CODE = 2048
    }
}
