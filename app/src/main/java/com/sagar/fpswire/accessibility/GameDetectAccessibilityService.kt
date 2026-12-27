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
        val pkg = event.packageName?.toString() ?: return
        if (!OverlayConfig.load(this).autoStart || !Settings.canDrawOverlays(this)) return
        val overlay = Intent(this, FpsOverlayService::class.java)
        val home = packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
        )?.activityInfo?.packageName
        if (!LiveStats.running.value && SessionStore.loadProfiles(this).any { it.packageName == pkg }) {
            autoStarted = runCatching { startForegroundService(overlay) }.isSuccess
        } else if (autoStarted && pkg == home) {
            stopService(overlay)
            autoStarted = false
        }
    }

    override fun onInterrupt() {}
}
