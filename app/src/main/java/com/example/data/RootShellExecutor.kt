package com.example.data

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class RootCommandResult(
    val success: Boolean,
    val output: String,
    val exitCode: Int = -1,
)

class RootShellExecutor {

    private val suPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/vendor/bin/su",
        "/su/bin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
    )

    fun hasSuBinary(): Boolean {
        if (suPaths.any { File(it).exists() }) return true
        return try {
            val proc = ProcessBuilder("which", "su").redirectErrorStream(true).start()
            val ok = proc.waitFor(1000L, TimeUnit.MILLISECONDS) && proc.exitValue() == 0
            val out = if (ok) BufferedReader(InputStreamReader(proc.inputStream)).use { it.readText().trim() } else ""
            proc.destroy()
            out.isNotBlank()
        } catch (_: Throwable) {
            false
        }
    }

    fun checkRootAccess(): Boolean {
        return try {
            val result = execRoot("id", timeoutMs = 2500L)
            result.success && result.output.contains("uid=0")
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Interactive root connection: triggers the su binary (`su -c id`) with a 12-second timeout
     * so Magisk / KernelSU / APatch superuser dialogs have plenty of time for user approval.
     */
    fun connectRootAccess(): RootCommandResult {
        return execRoot("id", timeoutMs = 12_000L)
    }

    fun execRoot(command: String, timeoutMs: Long = 2500L): RootCommandResult {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()

            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return RootCommandResult(success = false, output = "Timed out", exitCode = -1)
            }

            val output = BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                reader.readText().trim()
            }
            val code = process.exitValue()
            RootCommandResult(success = code == 0, output = output, exitCode = code)
        } catch (t: Throwable) {
            RootCommandResult(success = false, output = t.message.orEmpty(), exitCode = -1)
        } finally {
            process?.destroy()
        }
    }

    fun forceStopPackage(packageName: String): RootCommandResult {
        val safePkg = sanitizePackageName(packageName) ?: return RootCommandResult(false, "Invalid package")
        return execRoot("am force-stop $safePkg")
    }

    fun killBackgroundPackage(packageName: String): RootCommandResult {
        val safePkg = sanitizePackageName(packageName) ?: return RootCommandResult(false, "Invalid package")
        return execRoot("am kill $safePkg")
    }

    fun clearAppCache(packageName: String): RootCommandResult {
        val safePkg = sanitizePackageName(packageName) ?: return RootCommandResult(false, "Invalid package")
        return execRoot("rm -rf /data/data/$safePkg/cache/* /data/data/$safePkg/code_cache/* /data/user/0/$safePkg/cache/* /data/user/0/$safePkg/code_cache/*")
    }

    fun uninstallPackage(packageName: String): RootCommandResult {
        val safePkg = sanitizePackageName(packageName) ?: return RootCommandResult(false, "Invalid package")
        val primary = execRoot("pm uninstall $safePkg", timeoutMs = 5000L)
        if (primary.success) return primary
        return execRoot("pm uninstall --user 0 $safePkg", timeoutMs = 5000L)
    }

    fun killAllBackgroundProcesses(): RootCommandResult {
        return execRoot("am kill-all", timeoutMs = 2500L)
    }

    fun dropKernelCaches(): RootCommandResult {
        return execRoot("sync && echo 3 > /proc/sys/vm/drop_caches", timeoutMs = 2500L)
    }

    fun trimAllDeviceCaches(): RootCommandResult {
        return execRoot("pm trim-caches 10737418240", timeoutMs = 4000L)
    }

    fun readProtectedFile(path: String): String? {
        val res = execRoot("cat $path", timeoutMs = 1200L)
        return if (res.success && res.output.isNotBlank()) res.output else null
    }

    fun readCpuLoadAverage(): String? {
        return readProtectedFile("/proc/loadavg")?.split(' ')?.take(3)?.joinToString(" · ")
    }

    /**
     * Parses `dumpsys meminfo` Total PSS section for exact per-process RAM on rooted devices.
     * Example lines inside "Total PSS by process:":
     *   142,320K: com.android.chrome (pid 4122 / activities)
     */
    fun readPerPackageRamKb(): Map<String, Long> {
        val res = execRoot("dumpsys meminfo -s", timeoutMs = 3000L)
        val raw = if (res.success && res.output.isNotBlank()) {
            res.output
        } else {
            val full = execRoot("dumpsys meminfo", timeoutMs = 3500L)
            if (!full.success) return emptyMap()
            full.output
        }
        return parseDumpsysMeminfoOutput(raw)
    }

    /**
     * Parses per-UID estimated battery drain from `dumpsys batterystats`.
     */
    fun readBatteryShareByUid(): Map<Int, Float> {
        val res = execRoot("dumpsys batterystats --charged", timeoutMs = 3000L)
        if (!res.success || res.output.isBlank()) return emptyMap()
        return parseBatteryStatsOutput(res.output)
    }

    companion object {
        private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")

        fun sanitizePackageName(pkg: String): String? {
            return if (PACKAGE_REGEX.matches(pkg)) pkg else null
        }

        fun parseDumpsysMeminfoOutput(output: String): Map<String, Long> {
            val result = HashMap<String, Long>()
            var inPssSection = false
            val lineRegex = Regex("""^\s*([\d,]+)K:\s+([a-zA-Z0-9._:]+)""")

            for (line in output.lineSequence()) {
                if (line.contains("Total PSS by process", ignoreCase = true)) {
                    inPssSection = true
                    continue
                }
                if (inPssSection && line.isBlank()) {
                    break
                }
                if (inPssSection) {
                    val match = lineRegex.find(line) ?: continue
                    val kb = match.groupValues[1].replace(",", "").toLongOrNull() ?: continue
                    val procName = match.groupValues[2].substringBefore(':')
                    if (procName.contains('.')) {
                        result[procName] = (result[procName] ?: 0L) + kb
                    }
                }
            }
            return result
        }

        fun parseBatteryStatsOutput(output: String): Map<Int, Float> {
            val map = HashMap<Int, Float>()
            val regex = Regex("""^\s*Uid\s+([0-9a-zA-Z_]+):\s+([0-9]+(?:\.[0-9]+)?)\s*\(""", RegexOption.MULTILINE)
            for (match in regex.findAll(output)) {
                val uidToken = match.groupValues[1]
                val mah = match.groupValues[2].toFloatOrNull() ?: continue
                val uid = parseAndroidUidToken(uidToken) ?: continue
                map[uid] = (map[uid] ?: 0f) + mah
            }
            val total = map.values.sum()
            if (total <= 0f) return emptyMap()
            return map.mapValues { (_, v) -> ((v / total) * 100f).coerceIn(0f, 100f) }
        }

        fun parseAndroidUidToken(token: String): Int? {
            token.toIntOrNull()?.let { return it }
            // Formats like u0a123 -> 10123
            val appMatch = Regex("^u(\\d+)a(\\d+)$").find(token)
            if (appMatch != null) {
                val user = appMatch.groupValues[1].toIntOrNull() ?: 0
                val appId = appMatch.groupValues[2].toIntOrNull() ?: return null
                return user * 100000 + 10000 + appId
            }
            return null
        }
    }
}
