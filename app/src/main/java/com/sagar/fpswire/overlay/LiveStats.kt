package com.sagar.fpswire.overlay

import com.sagar.fpswire.data.telemetry.TelemetrySnapshot
import kotlinx.coroutines.flow.MutableStateFlow

object LiveStats {
    val running = MutableStateFlow(false)
    /** Last reading taken while another app was in the foreground. */
    val lastGame = MutableStateFlow<TelemetrySnapshot?>(null)
    val history = MutableStateFlow<List<Float>>(emptyList())
}
