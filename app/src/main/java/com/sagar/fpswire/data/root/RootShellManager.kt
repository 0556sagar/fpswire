package com.sagar.fpswire.data.root

import android.content.pm.PackageManager
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference

object RootShellManager {
    private const val SHIZUKU_COMMAND_TIMEOUT_MS = 8_000L

    @Volatile
    var lastError: String? = null
        private set

    suspend fun isRootAvailable(): Boolean = withContext(Dispatchers.IO) {
        runCatching { Shell.getShell().isRoot }.getOrDefault(false)
    }

    suspend fun exec(cmd: String, reportExitFailure: Boolean = false): List<String> = withContext(Dispatchers.IO) {
        if (isRootAvailable()) {
            return@withContext try {
                val result = Shell.cmd(cmd).exec()
                if (reportExitFailure) {
                    lastError = if (result.code == 0) null else "Root telemetry command exited with code ${result.code}"
                }
                result.out
            } catch (error: Exception) {
                lastError = error.message ?: error.javaClass.simpleName
                emptyList()
            }
        }

        if (!isShizukuReady()) return@withContext emptyList()
        try {
            shizukuExec(cmd, reportExitFailure)
        } catch (error: Exception) {
            lastError = error.message ?: error.javaClass.simpleName
            emptyList()
        }
    }

    fun isShizukuReady(): Boolean = runCatching {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /**
     * Drain stdout on a reader thread before waiting for process exit. Waiting first can
     * deadlock when the child fills its stdout pipe. A hard timeout prevents a stuck
     * Shizuku command from freezing the telemetry polling coroutine indefinitely.
     */
    private fun shizukuExec(cmd: String, reportExitFailure: Boolean): List<String> {
        if (!isShizukuReady()) return emptyList()
        val process = Shizuku.newProcess(arrayOf("sh", "-c", "$cmd 2>/dev/null"), null, null)
        val output = StringBuilder()
        val readerFailure = AtomicReference<Throwable?>(null)
        val reader = Thread({
            try {
                process.inputStream.bufferedReader().useLines { sequence ->
                    sequence.forEach { line ->
                        synchronized(output) { output.append(line).append('\n') }
                    }
                }
            } catch (error: Throwable) {
                readerFailure.set(error)
            }
        }, "fpswire-shizuku-output").apply {
            isDaemon = true
            start()
        }

        return try {
            if (!process.waitFor(SHIZUKU_COMMAND_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                throw TimeoutException("Shizuku command timed out after ${SHIZUKU_COMMAND_TIMEOUT_MS / 1000}s")
            }
            reader.join(500L)
            if (reader.isAlive) throw IOException("Shizuku output stream did not close")
            readerFailure.get()?.let { throw IOException("Could not read Shizuku output", it) }
            val exitCode = process.exitValue()
            if (reportExitFailure) {
                lastError = if (exitCode == 0) null else "Shizuku telemetry command exited with code $exitCode"
            }
            synchronized(output) {
                output.toString().lineSequence().filter { it.isNotEmpty() }.toList()
            }
        } finally {
            if (process.isAlive) process.destroyForcibly()
            reader.interrupt()
            reader.join(250L)
        }
    }

    suspend fun readFile(path: String): String? = withContext(Dispatchers.IO) {
        exec("cat '${path.replace("'", "'\\''")}' 2>/dev/null")
            .firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
    }

    /**
     * Grants overlay, appends accessibility service without overwriting others,
     * and exempts app from battery optimization. Call only after user confirmation.
     */
    suspend fun grantRecommendedPermissions(packageName: String, accessibilityComponent: String) {
        val quotedPackage = "'" + packageName.replace("'", "'\\''") + "'"
        exec("appops set $quotedPackage SYSTEM_ALERT_WINDOW allow")
        exec("dumpsys deviceidle whitelist +$quotedPackage")

        val current = exec("settings get secure enabled_accessibility_services")
            .firstOrNull()?.trim().orEmpty().let { if (it == "null") "" else it }

        val services = current.split(":").filter { it.isNotBlank() }.toMutableSet()
        if (services.add(accessibilityComponent)) {
            val value = services.joinToString(":").replace("'", "'\\''")
            exec("settings put secure enabled_accessibility_services '$value'")
            exec("settings put secure accessibility_enabled 1")
        }
    }
}
