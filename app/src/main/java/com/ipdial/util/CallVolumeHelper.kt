package com.ipdial.util

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent

/**
 * Makes the hardware volume keys control the in-call (earpiece/speaker/Bluetooth)
 * volume once a call is connected, for SIP calls, SIM calls and conference calls.
 */
object CallVolumeHelper {

    /** True while Android is in a call audio mode (SIP: IN_COMMUNICATION, SIM: IN_CALL). */
    fun isCallAudioActive(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return am.mode == AudioManager.MODE_IN_COMMUNICATION || am.mode == AudioManager.MODE_IN_CALL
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
            am.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, direction, AudioManager.FLAG_SHOW_UI)
            true
        } catch (e: Exception) {
            false
        }
    }
}
