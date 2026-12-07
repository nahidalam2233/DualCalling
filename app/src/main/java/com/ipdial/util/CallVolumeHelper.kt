package com.ipdial.util

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent
import com.ipdial.data.model.AudioLabMath
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallTransport
import com.ipdial.service.SipAudioController
import com.ipdial.service.sim.SimCallManager

/**
 * Makes both hardware volume keys and in-call manual volume controls adjust the live
 * voice call volume once a call is connected, across SIP, cellular SIM, and Bluetooth routes.
 */
object CallVolumeHelper {

    data class VoiceVolumeSnapshot(
        val currentIndex: Int,
        val minIndex: Int,
        val maxIndex: Int,
        val fraction: Float
    ) {
        val percent: Int get() = (fraction * 100f).toInt().coerceIn(0, 100)
    }

    /** True while Android is in a call audio mode (SIP: IN_COMMUNICATION, SIM: IN_CALL). */
    fun isCallAudioActive(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.mode == AudioManager.MODE_IN_COMMUNICATION || am.mode == AudioManager.MODE_IN_CALL
    }

    private fun resolveVoiceStream(context: Context, isBluetooth: Boolean): Int {
        if (!isBluetooth) return AudioManager.STREAM_VOICE_CALL
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        @Suppress("DEPRECATION")
        val scoOn = try { am?.isBluetoothScoOn == true } catch (_: Throwable) { false }
        return if (scoOn) 6 /* STREAM_BLUETOOTH_SCO */ else AudioManager.STREAM_VOICE_CALL
    }

    fun readVoiceVolumeSnapshot(context: Context, isBluetooth: Boolean = false): VoiceVolumeSnapshot {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return VoiceVolumeSnapshot(currentIndex = 5, minIndex = 1, maxIndex = 7, fraction = 0.7f)
        val primaryStream = resolveVoiceStream(context, isBluetooth)
        val max = try {
            am.getStreamMaxVolume(primaryStream).coerceAtLeast(1)
        } catch (_: Throwable) {
            am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
        }
        val min = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                am.getStreamMinVolume(primaryStream).coerceIn(0, max)
            } else {
                0
            }
        } catch (_: Throwable) {
            0
        }
        val cur = try {
            am.getStreamVolume(primaryStream).coerceIn(min, max)
        } catch (_: Throwable) {
            am.getStreamVolume(AudioManager.STREAM_VOICE_CALL).coerceIn(min, max)
        }
        val fraction = AudioLabMath.voiceStreamIndexToFraction(cur, min, max)
        return VoiceVolumeSnapshot(
            currentIndex = cur,
            minIndex = min,
            maxIndex = max,
            fraction = fraction
        )
    }

    fun setManualCallVolumeFraction(
        context: Context,
        fraction: Float,
        session: CallSession?,
        isBluetooth: Boolean = false,
        showSystemUi: Boolean = false
    ): VoiceVolumeSnapshot {
        val clamped = fraction.coerceIn(0f, 1f)
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (am != null) {
            val stream = resolveVoiceStream(context, isBluetooth)
            val snap = readVoiceVolumeSnapshot(context, isBluetooth)
            val targetIdx = AudioLabMath.voiceVolumeFractionToStreamIndex(clamped, snap.minIndex, snap.maxIndex)
            val flags = if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0
            try {
                am.setStreamVolume(stream, targetIdx, flags)
            } catch (_: Throwable) {
                runCatching { am.setStreamVolume(AudioManager.STREAM_VOICE_CALL, targetIdx, flags) }
            }
            if (stream != AudioManager.STREAM_VOICE_CALL) {
                val vcMax = am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
                val vcMin = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { am.getStreamMinVolume(AudioManager.STREAM_VOICE_CALL) }.getOrDefault(0)
                } else 0
                val vcIdx = AudioLabMath.voiceVolumeFractionToStreamIndex(clamped, vcMin, vcMax)
                runCatching { am.setStreamVolume(AudioManager.STREAM_VOICE_CALL, vcIdx, 0) }
            }
        }
        if (session?.transport == CallTransport.SIM) {
            SimCallManager.markManualVolumeAdjusted()
        } else if (session?.transport == CallTransport.SIP) {
            SipAudioController.setCallVolume(AudioLabMath.manualFractionToSipRxFactor(clamped))
        }
        return readVoiceVolumeSnapshot(context, isBluetooth).copy(fraction = clamped)
    }

    fun stepManualCallVolume(
        context: Context,
        deltaSteps: Int,
        session: CallSession?,
        isBluetooth: Boolean = false
    ): VoiceVolumeSnapshot {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val snap = readVoiceVolumeSnapshot(context, isBluetooth)
        val targetIndex = (snap.currentIndex + deltaSteps).coerceIn(snap.minIndex, snap.maxIndex)
        val targetFraction = AudioLabMath.voiceStreamIndexToFraction(targetIndex, snap.minIndex, snap.maxIndex)
        if (am != null) {
            val stream = resolveVoiceStream(context, isBluetooth)
            runCatching {
                am.setStreamVolume(stream, targetIndex, AudioManager.FLAG_SHOW_UI)
            }.onFailure {
                val dir = if (deltaSteps >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                runCatching {
                    am.adjustSuggestedStreamVolume(dir, AudioManager.STREAM_VOICE_CALL, AudioManager.FLAG_SHOW_UI)
                }
            }
        }
        if (session?.transport == CallTransport.SIM) {
            SimCallManager.markManualVolumeAdjusted()
        } else if (session?.transport == CallTransport.SIP) {
            SipAudioController.setCallVolume(AudioLabMath.manualFractionToSipRxFactor(targetFraction))
        }
        return readVoiceVolumeSnapshot(context, isBluetooth)
    }

    /**
     * Raises or lowers the voice-call stream volume for VOLUME_UP / VOLUME_DOWN and shows
     * the system volume slider. Returns true when the key was handled.
     */
    fun adjustCallVolume(context: Context, keyCode: Int): Boolean {
        val direction = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> AudioManager.ADJUST_RAISE
            KeyEvent.KEYCODE_VOLUME_DOWN -> AudioManager.ADJUST_LOWER
            else -> return false
        }
        return try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            SimCallManager.markManualVolumeAdjusted()
            am.adjustSuggestedStreamVolume(
                direction,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.FLAG_SHOW_UI
            )
            true
        } catch (e: Exception) {
            try {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, direction, AudioManager.FLAG_SHOW_UI)
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
