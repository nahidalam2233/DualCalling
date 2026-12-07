package com.ipdial.service

import com.ipdial.data.model.CallDirection
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallState
import com.ipdial.data.model.DynamicIslandPolicy
import com.ipdial.data.model.DynamicIslandSettings
import com.ipdial.data.model.DynamicIslandShowWhen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicIslandPolicyTest {

    private fun sampleSession(state: CallState) = CallSession(
        callId = 1,
        remoteUri = "01711000000",
        remoteDisplayName = "Test",
        direction = CallDirection.OUTGOING,
        state = state
    )

    @Test
    fun sanitize_clampsOpacityMarginsAndOffsetsToBounds() {
        val outOfRange = DynamicIslandSettings(
            opacity = 0.2f,
            topMarginDp = 150,
            offsetXFraction = -1.5f,
            offsetYDp = -999
        )
        val clampedLow = DynamicIslandPolicy.sanitize(outOfRange)
        assertEquals(DynamicIslandPolicy.MIN_OPACITY, clampedLow.opacity, 0.0001f)
        assertEquals(DynamicIslandPolicy.MAX_TOP_MARGIN_DP, clampedLow.topMarginDp)
        assertEquals(DynamicIslandPolicy.MIN_OFFSET_X_FRACTION, clampedLow.offsetXFraction, 0.0001f)
        assertEquals(DynamicIslandPolicy.MIN_OFFSET_Y_DP, clampedLow.offsetYDp)

        val tooHigh = DynamicIslandSettings(
            opacity = 2.0f,
            topMarginDp = -10,
            offsetXFraction = 2.0f,
            offsetYDp = 999
        )
        val clampedHigh = DynamicIslandPolicy.sanitize(tooHigh)
        assertEquals(DynamicIslandPolicy.MAX_OPACITY, clampedHigh.opacity, 0.0001f)
        assertEquals(DynamicIslandPolicy.MIN_TOP_MARGIN_DP, clampedHigh.topMarginDp)
        assertEquals(DynamicIslandPolicy.MAX_OFFSET_X_FRACTION, clampedHigh.offsetXFraction, 0.0001f)
        assertEquals(DynamicIslandPolicy.MAX_OFFSET_Y_DP, clampedHigh.offsetYDp)
    }

    @Test
    fun isSessionActive_reflectsCallStateCorrectly() {
        assertFalse(DynamicIslandPolicy.isSessionActive(null))
        assertFalse(DynamicIslandPolicy.isSessionActive(sampleSession(CallState.IDLE)))
        assertFalse(DynamicIslandPolicy.isSessionActive(sampleSession(CallState.DISCONNECTED)))
        assertTrue(DynamicIslandPolicy.isSessionActive(sampleSession(CallState.INCOMING)))
        assertTrue(DynamicIslandPolicy.isSessionActive(sampleSession(CallState.CALLING)))
        assertTrue(DynamicIslandPolicy.isSessionActive(sampleSession(CallState.CONFIRMED)))
    }

    @Test
    fun shouldShowOverlay_requiresPermissionAndHonorsPreviewAndShowModes() {
        val enabledOutside = DynamicIslandSettings(
            enabled = true,
            showWhen = DynamicIslandShowWhen.OUTSIDE_APP
        )
        val enabledAlways = DynamicIslandSettings(
            enabled = true,
            showWhen = DynamicIslandShowWhen.ALWAYS_ON_CALL
        )
        val disabled = DynamicIslandSettings(enabled = false)
        val activeCall = sampleSession(CallState.CONFIRMED)

        // Never shows without overlay permission, even in preview
        assertFalse(
            DynamicIslandPolicy.shouldShowOverlay(
                settings = enabledAlways,
                hasOverlayPermission = false,
                session = activeCall,
                isMainActivityForeground = false,
                isCallActivityForeground = false,
                isPreviewActive = true
            )
        )

        // Preview overrides enabled=false and no active call when permission granted
        assertTrue(
            DynamicIslandPolicy.shouldShowOverlay(
                settings = disabled,
                hasOverlayPermission = true,
                session = null,
                isMainActivityForeground = true,
                isCallActivityForeground = false,
                isPreviewActive = true
            )
        )

        // Disabled setting hides active calls
        assertFalse(
            DynamicIslandPolicy.shouldShowOverlay(
                settings = disabled,
                hasOverlayPermission = true,
                session = activeCall,
                isMainActivityForeground = false,
                isCallActivityForeground = false,
                isPreviewActive = false
            )
        )

        // OUTSIDE_APP shows only when neither MainActivity nor CallActivity is foregrounded
        assertFalse(
            DynamicIslandPolicy.shouldShowOverlay(
                settings = enabledOutside,
                hasOverlayPermission = true,
                session = activeCall,
                isMainActivityForeground = true,
                isCallActivityForeground = false,
                isPreviewActive = false
            )
        )
        assertTrue(
            DynamicIslandPolicy.shouldShowOverlay(
                settings = enabledOutside,
                hasOverlayPermission = true,
                session = activeCall,
                isMainActivityForeground = false,
                isCallActivityForeground = false,
                isPreviewActive = false
            )
        )

        // ALWAYS_ON_CALL shows inside MainActivity, but still yields to full-screen CallActivity
        assertTrue(
            DynamicIslandPolicy.shouldShowOverlay(
                settings = enabledAlways,
                hasOverlayPermission = true,
                session = activeCall,
                isMainActivityForeground = true,
                isCallActivityForeground = false,
                isPreviewActive = false
            )
        )
        assertFalse(
            DynamicIslandPolicy.shouldShowOverlay(
                settings = enabledAlways,
                hasOverlayPermission = true,
                session = activeCall,
                isMainActivityForeground = false,
                isCallActivityForeground = true,
                isPreviewActive = false
            )
        )
    }

    @Test
    fun formatDurationMmSs_formatsNegativeZeroAndMinuteRollover() {
        assertEquals("00:00", DynamicIslandPolicy.formatDurationMmSs(-5))
        assertEquals("00:09", DynamicIslandPolicy.formatDurationMmSs(9))
        assertEquals("02:05", DynamicIslandPolicy.formatDurationMmSs(125))
    }
}
