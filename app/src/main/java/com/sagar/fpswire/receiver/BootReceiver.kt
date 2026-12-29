package com.sagar.fpswire.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.sagar.fpswire.overlay.FpsOverlayService
import com.sagar.fpswire.overlay.LiveStats
import com.sagar.fpswire.overlay.OverlayConfig

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!OverlayConfig.load(context).startOnBoot || !Settings.canDrawOverlays(context)) return

        runCatching {
            context.startForegroundService(Intent(context, FpsOverlayService::class.java))
        }.onFailure { error ->
            LiveStats.startupError.value = "Boot start failed: ${error.message ?: error.javaClass.simpleName}"
        }
    }
}
