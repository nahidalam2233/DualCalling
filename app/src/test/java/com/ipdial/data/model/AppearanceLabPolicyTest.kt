package com.ipdial.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceLabPolicyTest {

    @Test
    fun clampedKeySize_scalesAndClampsWithinBounds() {
        assertEquals(57.2f, AppearanceLabPolicy.clampedKeySize(65f, DialPadKeySize.COMPACT), 0.01f)
        assertEquals(65.0f, AppearanceLabPolicy.clampedKeySize(65f, DialPadKeySize.STANDARD), 0.01f)
        assertEquals(72.8f, AppearanceLabPolicy.clampedKeySize(65f, DialPadKeySize.LARGE), 0.01f)
        assertEquals(40f, AppearanceLabPolicy.clampedKeySize(20f, DialPadKeySize.COMPACT), 0.01f)
        assertEquals(92f, AppearanceLabPolicy.clampedKeySize(90f, DialPadKeySize.LARGE), 0.01f)
    }

    @Test
    fun effectiveCornerDp_respectsStyleAndBounds() {
        assertEquals(10, AppearanceLabPolicy.effectiveCornerDp(UiCornerStyle.COMPACT))
        assertEquals(16, AppearanceLabPolicy.effectiveCornerDp(UiCornerStyle.BALANCED))
        assertEquals(24, AppearanceLabPolicy.effectiveCornerDp(UiCornerStyle.PILL))
        assertEquals(28, AppearanceLabPolicy.effectiveCornerDp(UiCornerStyle.PILL, cardOffsetDp = 12))
        assertEquals(4, AppearanceLabPolicy.effectiveCornerDp(UiCornerStyle.COMPACT, cardOffsetDp = -10))
    }

    @Test
    fun shouldShowDockedLabels_followsNavStyleAndToggle() {
        val floatingNoLabel = UiLabSettings(navBarStyle = UiNavBarStyle.FLOATING_PILL, showNavLabels = false)
        val floatingWithLabel = UiLabSettings(navBarStyle = UiNavBarStyle.FLOATING_PILL, showNavLabels = true)
        val dockedNoToggle = UiLabSettings(navBarStyle = UiNavBarStyle.DOCKED_BAR, showNavLabels = false)

        assertFalse(AppearanceLabPolicy.shouldShowDockedLabels(floatingNoLabel))
        assertTrue(AppearanceLabPolicy.shouldShowDockedLabels(floatingWithLabel))
        assertTrue(AppearanceLabPolicy.shouldShowDockedLabels(dockedNoToggle))
    }

    @Test
    fun defaultLabSettings_provideSafeConsistentDefaults() {
        val dialPad = DialPadLabSettings()
        assertEquals(DialPadKeySize.STANDARD, dialPad.keySize)
        assertEquals(DialPadKeyShape.MODEL_DEFAULT, dialPad.keyShape)
        assertTrue(dialPad.showSubLetters)

        val calling = CallingScreenLabSettings()
        assertEquals(CallingScreenLayout.CLASSIC, calling.layout)
        assertEquals(CallingTimerStyle.STANDARD, calling.timerStyle)
        assertEquals(CallingBorderStyle.SOFT, calling.borderStyle)
        assertTrue(calling.showWaveform)

        val ui = UiLabSettings()
        assertEquals(UiFontFamily.SYSTEM, ui.fontFamily)
        assertEquals(UiCornerStyle.BALANCED, ui.cornerStyle)
        assertEquals(UiNavBarStyle.FLOATING_PILL, ui.navBarStyle)
        assertEquals(AppLanguage.SYSTEM, ui.language)
    }
}
