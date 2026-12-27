package com.sagar.fpswire.accessibility

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

class GameDetectAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            currentForegroundPackage = pkg
        }
    }

    override fun onInterrupt() {}

    companion object {
        @Volatile
        var currentForegroundPackage: String? = null
    }
}
