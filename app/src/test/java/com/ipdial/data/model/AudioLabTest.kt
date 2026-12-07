package com.ipdial.data.model

import com.ipdial.service.SipAudioController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioLabTest {

    @Test
    fun applyOutputPreset_setsExpectedPerRouteDbValues() {
        val initial = AudioLabSettings()
        val high = AudioLabMath.applyOutputPreset(initial, AudioOutputPreset.HIGH)

        assertEquals(AudioOutputPreset.HIGH, high.outputPreset)
        assertEquals(4, high.earpieceDb)
        assertEquals(8, high.speakerDb)
        assertEquals(3, high.bluetoothDb)
        assertEquals(4, high.headphonesDb)

        val low = AudioLabMath.applyOutputPreset(high, AudioOutputPreset.LOW)
        assertEquals(AudioOutputPreset.LOW, low.outputPreset)
        assertEquals(0, low.earpieceDb)
        assertEquals(1, low.speakerDb)
        assertEquals(0, low.bluetoothDb)
        assertEquals(0, low.headphonesDb)
    }

    @Test
    fun updateRouteDb_switchesToManualAndClampsWithinBounds() {
        val high = AudioLabMath.applyOutputPreset(AudioLabSettings(), AudioOutputPreset.HIGH)
        val incremented = AudioLabMath.updateRouteDb(high, AudioOutputRoute.SPEAKER, +10)

        assertEquals(AudioOutputPreset.MANUAL, incremented.outputPreset)
        assertEquals(AudioLabMath.MAX_OUTPUT_DB, incremented.speakerDb)

        val decremented = AudioLabMath.updateRouteDb(incremented, AudioOutputRoute.EARPIECE, -20)
        assertEquals(AudioLabMath.MIN_OUTPUT_DB, decremented.earpieceDb)
    }

    @Test
    fun resetRouteToAuto_restoresAutoPresetOnceAllRoutesMatchAuto() {
        val custom = AudioLabSettings(
            outputPreset = AudioOutputPreset.MANUAL,
            earpieceDb = 7,
            speakerDb = 5,
            bluetoothDb = 2,
            headphonesDb = 2,
        )
        val restored = AudioLabMath.resetRouteToAuto(custom, AudioOutputRoute.EARPIECE)

        assertEquals(2, restored.earpieceDb)
        assertEquals(AudioOutputPreset.AUTO, restored.outputPreset)
    }

    @Test
    fun effectiveGains_scaleMonotonicallyAndStaySafe() {
        val quiet = AudioLabSettings(micGainDb = -6, speakerDb = -6)
        val boosted = AudioLabSettings(micGainDb = 6, speakerDb = 8)

        val quietMic = AudioLabMath.effectiveMicGain(SipAudioController.MIC_GAIN_REAL, quiet)
        val boostedMic = AudioLabMath.effectiveMicGain(SipAudioController.MIC_GAIN_REAL, boosted)
        assertTrue(boostedMic > quietMic)
        assertTrue(quietMic >= 0.25f && boostedMic <= 3.0f)

        val quietRx = AudioLabMath.effectiveRxFactor(
            SipAudioController.DEFAULT_RX_VOLUME,
            AudioOutputRoute.SPEAKER,
            quiet
        )
        val boostedRx = AudioLabMath.effectiveRxFactor(
            SipAudioController.DEFAULT_RX_VOLUME,
            AudioOutputRoute.SPEAKER,
            boosted
        )
        assertTrue(boostedRx > quietRx)
        assertTrue(quietRx >= 0.5f && boostedRx <= 6.0f)
    }

    @Test
    fun formatDb_prefixesPositiveValuesWithPlusSign() {
        assertEquals("+4 dB", AudioLabMath.formatDb(4))
        assertEquals("0 dB", AudioLabMath.formatDb(0))
        assertEquals("-3 dB", AudioLabMath.formatDb(-3))
    }

    @Test
    fun simRouteDbToStreamIndex_scalesMonotonicallyAndNeverMutesAudibleFloor() {
        val min = 0
        val max = 10
        val lowIndex = AudioLabMath.simRouteDbToStreamIndex(AudioLabMath.MIN_OUTPUT_DB, min, max)
        val autoIndex = AudioLabMath.simRouteDbToStreamIndex(2, min, max)
        val highIndex = AudioLabMath.simRouteDbToStreamIndex(AudioLabMath.MAX_OUTPUT_DB, min, max)

        assertTrue(lowIndex >= 1)
        assertTrue(autoIndex >= lowIndex)
        assertTrue(highIndex >= autoIndex)
        assertEquals(max, highIndex)
    }

    @Test
    fun manualVolumeFractionConversions_roundTripAndScaleSipRx() {
        assertEquals(1, AudioLabMath.voiceVolumeFractionToStreamIndex(0f, 1, 7))
        assertEquals(4, AudioLabMath.voiceVolumeFractionToStreamIndex(0.5f, 1, 7))
        assertEquals(7, AudioLabMath.voiceVolumeFractionToStreamIndex(1f, 1, 7))

        assertEquals(0f, AudioLabMath.voiceStreamIndexToFraction(1, 1, 7), 0.001f)
        assertEquals(0.5f, AudioLabMath.voiceStreamIndexToFraction(4, 1, 7), 0.001f)
        assertEquals(1f, AudioLabMath.voiceStreamIndexToFraction(7, 1, 7), 0.001f)

        val quiet = AudioLabMath.manualFractionToSipRxFactor(0f)
        val mid = AudioLabMath.manualFractionToSipRxFactor(0.65f)
        val max = AudioLabMath.manualFractionToSipRxFactor(1f)
        assertTrue(quiet >= 0.35f)
        assertEquals(4.2f, mid, 0.01f)
        assertEquals(6.0f, max, 0.01f)
    }
}
