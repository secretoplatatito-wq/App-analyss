package com.example.service

import android.content.Context
import android.os.Process
import androidx.annotation.Keep
import com.example.IShizukuShellService
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

object ShizukuOpCode {
    const val READ_MEMINFO = 1
    const val READ_LOADAVG = 2
    const val READ_PROC_STAT = 3
    const val READ_THERMAL_ZONES = 4
    const val DUMPSYS_MEMINFO = 5
    const val DUMPSYS_BATTERYSTATS = 6
    const val FORCE_STOP_PACKAGE = 7
    const val KILL_BACKGROUND_PACKAGE = 8
    const val TRIM_ALL_CACHES = 9
    const val UNINSTALL_PACKAGE = 10
    const val GET_ENFORCE = 11
    const val LIST_PACKAGES = 12
    const val CLEAR_APP_CACHE = 13
}

/**
 * Shizuku UserService running in the Shizuku shell process (ADB uid=2000 or Root uid=0).
 * Only strictly allowlisted opcodes and validated package names may execute.
 */
class ShizukuShellUserService : IShizukuShellService.Stub {

    @Keep
    constructor()

    @Keep
    constructor(@Suppress("UNUSED_PARAMETER") context: Context)

    override fun destroy() {
        exitProcess(0)
    }

    override fun getUid(): Int = Process.myUid()

    override fun runAllowlistedCommand(opCode: Int, arg1: String?): String {
        val safeArg = arg1.orEmpty().trim()
        return when (opCode) {
            ShizukuOpCode.READ_MEMINFO -> runShell(arrayOf("cat", "/proc/meminfo"), 1500L)
            ShizukuOpCode.READ_LOADAVG -> runShell(arrayOf("cat", "/proc/loadavg"), 1200L)
            ShizukuOpCode.READ_PROC_STAT -> runShell(arrayOf("head", "-n", "1", "/proc/stat"), 1200L)
            ShizukuOpCode.READ_THERMAL_ZONES -> runShell(
                arrayOf(
                    "sh",
                    "-c",
                    "for z in /sys/class/thermal/thermal_zone*; do echo \"\$(cat \$z/type 2>/dev/null):\$(cat \$z/temp 2>/dev/null)\"; done",
                ),
                1800L,
            )
            ShizukuOpCode.DUMPSYS_MEMINFO -> runShell(arrayOf("dumpsys", "meminfo", "-s"), 3500L)
            ShizukuOpCode.DUMPSYS_BATTERYSTATS -> runShell(arrayOf("dumpsys", "batterystats", "--charged"), 3500L)
            ShizukuOpCode.FORCE_STOP_PACKAGE -> {
                val pkg = sanitizePackage(safeArg) ?: return "ERR:INVALID_PACKAGE"
                runShell(arrayOf("am", "force-stop", pkg), 3000L, includeStatusPrefix = true)
            }
            ShizukuOpCode.KILL_BACKGROUND_PACKAGE -> {
                val pkg = sanitizePackage(safeArg) ?: return "ERR:INVALID_PACKAGE"
                runShell(arrayOf("am", "kill", pkg), 2500L, includeStatusPrefix = true)
            }
            ShizukuOpCode.TRIM_ALL_CACHES -> runShell(
                arrayOf("pm", "trim-caches", "10737418240"),
                4500L,
                includeStatusPrefix = true,
            )
            ShizukuOpCode.UNINSTALL_PACKAGE -> {
                val pkg = sanitizePackage(safeArg) ?: return "ERR:INVALID_PACKAGE"
                runShell(arrayOf("pm", "uninstall", "--user", "0", pkg), 5000L, includeStatusPrefix = true)
            }
            ShizukuOpCode.GET_ENFORCE -> runShell(arrayOf("getenforce"), 1200L)
            ShizukuOpCode.LIST_PACKAGES -> runShell(arrayOf("pm", "list", "packages"), 2500L)
            ShizukuOpCode.CLEAR_APP_CACHE -> {
                val pkg = sanitizePackage(safeArg) ?: return "ERR:INVALID_PACKAGE"
                runShell(
                    arrayOf("pm", "clear", "--cache-only", pkg),
                    3500L,
                    includeStatusPrefix = true,
                )
            }
            else -> "ERR:UNKNOWN_OP"
        }
    }

    private fun runShell(
        cmd: Array<String>,
        timeoutMs: Long,
        includeStatusPrefix: Boolean = false,
    ): String {
        var proc: java.lang.Process? = null
        return try {
            proc = ProcessBuilder(*cmd)
                .redirectErrorStream(true)
                .start()
            val finished = proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                proc.destroyForcibly()
                return "ERR:TIMEOUT"
            }
            val output = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText().trim() }
            val code = proc.exitValue()
            if (includeStatusPrefix) {
                if (code == 0) "OK:$output" else "ERR($code):$output"
            } else {
                if (code == 0) output else ""
            }
        } catch (t: Throwable) {
            "ERR:${t.message.orEmpty()}"
        } finally {
            proc?.destroy()
        }
    }

    companion object {
        private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")

        fun sanitizePackage(pkg: String): String? {
            return if (PACKAGE_REGEX.matches(pkg)) pkg else null
        }
    }
}
