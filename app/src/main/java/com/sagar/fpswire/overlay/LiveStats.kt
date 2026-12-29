package com.sagar.fpswire.overlay

import com.sagar.fpswire.data.telemetry.TelemetrySnapshot
import kotlinx.coroutines.flow.MutableStateFlow

object LiveStats {
    val running = MutableStateFlow(false)
    /** Last reading taken while another app was in the foreground. */
    val lastGame = MutableStateFlow<TelemetrySnapshot?>(null)
    val history = MutableStateFlow<List<Float>>(emptyList())
    val backend = MutableStateFlow("Not started")
    val startupError = MutableStateFlow<String?>(null)
    val telemetryError = MutableStateFlow<String?>(null)
    /** Latest device-wide reading; this updates even when no game package is identified. */
    val deviceTelemetry = MutableStateFlow<TelemetrySnapshot?>(null)
    /** Foreground package observed by the user-enabled accessibility service. */
    val observedForegroundPackage = MutableStateFlow<String?>(null)
}
