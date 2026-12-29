package com.sagar.fpswire

import com.sagar.fpswire.data.telemetry.ForegroundAppParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForegroundAppParserTest {
    @Test
    fun parsesTopResumedActivityRecord() {
        val line = "topResumedActivity=ActivityRecord{abc u0 com.tencent.ig/com.epicgames.ue4.GameActivity t123}"
        assertEquals("com.tencent.ig", ForegroundAppParser.fromComponentLine(line))
    }

    @Test
    fun parsesWindowManagerCurrentFocus() {
        val line = "mCurrentFocus=Window{abc u0 com.pubg.krmobile/.MainActivity}"
        assertEquals("com.pubg.krmobile", ForegroundAppParser.fromComponentLine(line))
    }

    @Test
    fun parsesVendorResumedActivityWithoutWhitespaceAfterEquals() {
        assertEquals(
            "com.example.game",
            ForegroundAppParser.fromComponentLine("mResumedActivity=com.example.game/.GameActivity")
        )
    }

    @Test
    fun prefersAccessibilityForegroundOverStaleRootActivity() {
        assertEquals(
            "com.tencent.ig",
            ForegroundAppParser.resolveForeground("com.android.launcher", "com.tencent.ig")
        )
    }

    @Test
    fun fallsBackToRootForegroundWhenAccessibilityIsUnavailable() {
        assertEquals(
            "com.tencent.ig",
            ForegroundAppParser.resolveForeground("com.tencent.ig", null)
        )
    }

    @Test
    fun returnsNullWhenNoComponentIsPresent() {
        assertNull(ForegroundAppParser.fromComponentLine("mCurrentFocus=null"))
    }
}