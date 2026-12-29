package com.sagar.fpswire.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.sagar.fpswire.data.storage.SessionStore
import com.sagar.fpswire.overlay.FpsOverlayService
import com.sagar.fpswire.overlay.LiveStats
import com.sagar.fpswire.overlay.OverlayConfig

class GameDetectAccessibilityService : AccessibilityService() {
    private var autoStarted = false

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        // Track foreground apps through Android's public accessibility event API.
        LiveStats.observedForegroundPackage.value = packageName
        val config = OverlayConfig.load(this)
        val canDrawOverlay = Settings.canDrawOverlays(this)
        val homePackage = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
        )?.activityInfo?.packageName
        val configuredGame = SessionStore.loadProfiles(this).any { it.packageName == packageName }
        val platformGame = runCatching {
            packageManager.getApplicationInfo(packageName, 0).category == android.content.pm.ApplicationInfo.CATEGORY_GAME
        }.getOrDefault(false)
        // Profiles are an explicit override, but Android game-category apps must also
        // auto-detect without requiring the user to add them manually first.
        val isGame = configuredGame || platformGame
        val leavingAutoStartedGame = autoStarted &&
            (!config.autoStart || !canDrawOverlay || packageName == homePackage || !isGame)

        if (leavingAutoStartedGame) {
            stopService(Intent(this, FpsOverlayService::class.java))
            autoStarted = false
        }

        if (!config.autoStart || !canDrawOverlay || packageName == homePackage || !isGame) return
        if (!LiveStats.running.value) {
            autoStarted = try {
                startForegroundService(Intent(this, FpsOverlayService::class.java))
                LiveStats.startupError.value = null
                true
            } catch (error: Exception) {
                LiveStats.startupError.value = "Auto-start failed: ${error.message ?: error.javaClass.simpleName}"
                false
            }
        }
    }

    override fun onInterrupt() {
        LiveStats.observedForegroundPackage.value = null
        if (autoStarted) {
            stopService(Intent(this, FpsOverlayService::class.java))
            autoStarted = false
        }
    }

    override fun onDestroy() {
        LiveStats.observedForegroundPackage.value = null
        if (autoStarted) {
            stopService(Intent(this, FpsOverlayService::class.java))
            autoStarted = false
        }
        super.onDestroy()
    }
}
