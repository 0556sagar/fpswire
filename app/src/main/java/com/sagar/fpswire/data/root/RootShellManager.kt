package com.sagar.fpswire.data.root

import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object RootShellManager {
    suspend fun isRootAvailable(): Boolean = withContext(Dispatchers.IO) {
        runCatching { Shell.getShell().isRoot }.getOrDefault(false)
    }

    suspend fun exec(cmd: String): List<String> = withContext(Dispatchers.IO) {
        if (!isRootAvailable()) return@withContext emptyList()
        runCatching { Shell.cmd(cmd).exec().out }.getOrDefault(emptyList())
    }

    suspend fun readFile(path: String): String? = withContext(Dispatchers.IO) {
        exec("cat $path 2>/dev/null").firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
    }

    /**
     * Grants overlay, appends accessibility service without overwriting others,
     * and exempts app from battery optimization. Call only after user confirmation.
     */
    suspend fun grantRecommendedPermissions(packageName: String, accessibilityComponent: String) {
        exec("appops set $packageName SYSTEM_ALERT_WINDOW allow")
        exec("dumpsys deviceidle whitelist +$packageName")

        val current = exec("settings get secure enabled_accessibility_services")
            .firstOrNull()?.trim().orEmpty().let { if (it == "null") "" else it }

        val services = current.split(":").filter { it.isNotBlank() }.toMutableSet()
        if (services.add(accessibilityComponent)) {
            exec("settings put secure enabled_accessibility_services ${services.joinToString(":")}")
            exec("settings put secure accessibility_enabled 1")
        }
    }
}
