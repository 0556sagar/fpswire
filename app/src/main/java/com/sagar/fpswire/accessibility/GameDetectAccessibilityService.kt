package com.sagar.fpswire.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.sagar.fpswire.data.storage.SessionStore
import com.sagar.fpswire.overlay.FpsOverlayService
import com.sagar.fpswire.overlay.LiveStats
import com.sagar.fpswire.overlay.OverlayConfig

class GameDetectAccessibilityService : AccessibilityService() {
    private var autoStarted = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingForegroundPackage: String? = null
    private val stopAfterForegroundSettles = Runnable {
        pendingForegroundPackage?.let(::applyForegroundPackage)
        pendingForegroundPackage = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return

        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        LiveStats.observedForegroundPackage.value = packageName

        val config = OverlayConfig.load(this)
        val homePackage = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
        )?.activityInfo?.packageName
        val configuredGame = SessionStore.loadProfiles(this).any { it.packageName == packageName }
        val platformGame = runCatching {
            packageManager.getApplicationInfo(packageName, 0).category ==
                android.content.pm.ApplicationInfo.CATEGORY_GAME
        }.getOrDefault(false)
        val isGame = configuredGame || platformGame
        val shouldRun = config.autoStart && Settings.canDrawOverlays(this) &&
            packageName != packageNameOfSelf() && packageName != homePackage && isGame

        if (shouldRun) {
            // A game launch is acted on immediately. Cancel a pending stop because
            // some games briefly switch windows while opening their renderer.
            mainHandler.removeCallbacks(stopAfterForegroundSettles)
            pendingForegroundPackage = null
            applyForegroundPackage(packageName)
        } else if (autoStarted) {
            // Ignore short-lived system/permission/IME windows. Stop only after the
            // foreground has settled outside the game.
            pendingForegroundPackage = packageName
            mainHandler.removeCallbacks(stopAfterForegroundSettles)
            mainHandler.postDelayed(stopAfterForegroundSettles, STOP_DEBOUNCE_MS)
        }
    }

    private fun packageNameOfSelf(): String = packageName

    private fun applyForegroundPackage(packageName: String) {
        val config = OverlayConfig.load(this)
        val homePackage = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
        )?.activityInfo?.packageName
        val configuredGame = SessionStore.loadProfiles(this).any { it.packageName == packageName }
        val platformGame = runCatching {
            packageManager.getApplicationInfo(packageName, 0).category ==
                android.content.pm.ApplicationInfo.CATEGORY_GAME
        }.getOrDefault(false)
        val isGame = configuredGame || platformGame
        val shouldRun = config.autoStart && Settings.canDrawOverlays(this) &&
            packageName != this.packageName && packageName != homePackage && isGame

        if (!shouldRun) {
            if (autoStarted) {
                stopService(Intent(this, FpsOverlayService::class.java))
                autoStarted = false
            }
            return
        }

        // If the user had already started the overlay manually, adopt it so it is
        // also stopped automatically when this game session ends.
        if (LiveStats.running.value) {
            autoStarted = true
            return
        }
        try {
            startForegroundService(Intent(this, FpsOverlayService::class.java))
            autoStarted = true
            LiveStats.startupError.value = null
        } catch (error: Exception) {
            autoStarted = false
            LiveStats.startupError.value =
                "Auto-start failed: ${error.message ?: error.javaClass.simpleName}"
        }
    }

    override fun onInterrupt() {
        mainHandler.removeCallbacks(stopAfterForegroundSettles)
        pendingForegroundPackage = null
        LiveStats.observedForegroundPackage.value = null
        if (autoStarted) {
            stopService(Intent(this, FpsOverlayService::class.java))
            autoStarted = false
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(stopAfterForegroundSettles)
        pendingForegroundPackage = null
        LiveStats.observedForegroundPackage.value = null
        if (autoStarted) {
            stopService(Intent(this, FpsOverlayService::class.java))
            autoStarted = false
        }
        super.onDestroy()
    }

    companion object {
        private const val STOP_DEBOUNCE_MS = 900L
    }
}
