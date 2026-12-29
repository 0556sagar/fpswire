package com.sagar.fpswire

import com.sagar.fpswire.data.storage.SessionStore
import com.sagar.fpswire.overlay.OverlayStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionStorePresetTest {
    @Test
    fun preservesEveryOverlayPresetAcrossStorageNormalization() {
        OverlayStyle.values().forEach { style ->
            assertEquals(style.name, SessionStore.normalizeOverlayPreset(style.name))
        }
    }

    @Test
    fun unknownOrMissingPresetFallsBackToPill() {
        assertEquals(OverlayStyle.PILL.name, SessionStore.normalizeOverlayPreset("OLD_UNKNOWN_STYLE"))
        assertEquals(OverlayStyle.PILL.name, SessionStore.normalizeOverlayPreset(null))
    }
}