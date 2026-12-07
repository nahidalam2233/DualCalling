package com.ipdial.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import com.ipdial.data.model.AudioLabMath
import com.ipdial.data.model.AudioOutputRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

object AudioLabAudioHelper {

    sealed class TestToneResult {
        data object Completed : TestToneResult()
        data class RouteUnavailable(val message: String) : TestToneResult()
        data class Error(val message: String) : TestToneResult()
    }

    @Volatile
    private var activeTrack: AudioTrack? = null

    fun stopTestTone() {
        val track = activeTrack
        activeTrack = null
        if (track != null) {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.flush()
                track.stop()
            }
            runCatching { track.release() }
        }
    }

    fun isRouteConnected(context: Context, route: AudioOutputRoute): Boolean {
        if (route == AudioOutputRoute.EARPIECE || route == AudioOutputRoute.SPEAKER) return true
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return when (route) {
            AudioOutputRoute.BLUETOOTH -> outputs.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            }
            AudioOutputRoute.HEADPHONES -> outputs.any {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET)
            }
            AudioOutputRoute.EARPIECE, AudioOutputRoute.SPEAKER -> true
        }
    }

    suspend fun playTestTone(
        context: Context,
        route: AudioOutputRoute,
        gainDb: Int
    ): TestToneResult = withContext(Dispatchers.Default) {
        stopTestTone()

        if (!isRouteConnected(context, route)) {
            val msg = when (route) {
                AudioOutputRoute.BLUETOOTH -> "No Bluetooth audio device connected"
                AudioOutputRoute.HEADPHONES -> "No wired or USB headphones connected"
                else -> "${route.label} unavailable"
            }
            return@withContext TestToneResult.RouteUnavailable(msg)
        }

        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return@withContext TestToneResult.Error("Audio service unavailable")

        val hasLiveCall = SipEngine.callSession.value != null
        val prevMode = am.mode
        @Suppress("DEPRECATION")
        val prevSpeaker = am.isSpeakerphoneOn
        val prevCommDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.communicationDevice }.getOrNull()
        } else null

        var track: AudioTrack? = null
        try {
            if (!hasLiveCall) {
                applyRouteForTest(am, route)
            }

            val sampleRate = 16000
            val durationMs = 1100
            val totalSamples = (sampleRate * durationMs) / 1000
            val pcm = ShortArray(totalSamples)

            // Scale base amplitude safely by dB gain so +12 dB hits near full scale without hard clipping
            val baseAmplitude = 0.24f
            val linearGain = AudioLabMath.dbToLinearMultiplier(gainDb)
            val amplitude = (baseAmplitude * linearGain).coerceIn(0.05f, 0.92f)

            // Play a pleasant 3-note voice-band chime (523Hz C5 -> 659Hz E5 -> 784Hz G5)
            val notes = doubleArrayOf(523.25, 659.25, 783.99)
            val samplesPerNote = totalSamples / notes.size
            for (i in 0 until totalSamples) {
                val noteIdx = (i / samplesPerNote).coerceAtMost(notes.lastIndex)
                val localIdx = i - noteIdx * samplesPerNote
                val fadeSamples = 180
                val fadeIn = (localIdx.toFloat() / fadeSamples).coerceIn(0f, 1f)
                val fadeOut = ((samplesPerNote - localIdx).toFloat() / fadeSamples).coerceIn(0f, 1f)
                val envelope = minOf(fadeIn, fadeOut)
                val t = i.toDouble() / sampleRate
                val sample = sin(2.0 * PI * notes[noteIdx] * t)
                pcm[i] = (sample * amplitude * envelope * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }

            val attrs = AudioAttributes.Builder()
                .setUsage(
                    if (route == AudioOutputRoute.SPEAKER || route == AudioOutputRoute.EARPIECE) {
                        AudioAttributes.USAGE_VOICE_COMMUNICATION
                    } else {
                        AudioAttributes.USAGE_VOICE_COMMUNICATION
                    }
                )
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(pcm.size * 2)

            track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBufBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !hasLiveCall) {
                findPreferredDevice(am, route)?.let { dev ->
                    runCatching { track.preferredDevice = dev }
                }
            }

            activeTrack = track
            track.write(pcm, 0, pcm.size)
            track.play()

            val stepMs = 40L
            var elapsed = 0L
            while (elapsed < durationMs + 120 && isActive && activeTrack === track) {
                kotlinx.coroutines.delay(stepMs)
                elapsed += stepMs
            }

            TestToneResult.Completed
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            TestToneResult.Error(t.message ?: "Could not play test tone")
        } finally {
            if (activeTrack === track) {
                activeTrack = null
            }
            if (track != null) {
                runCatching {
                    if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                    track.release()
                }
            }
            if (!hasLiveCall) {
                restoreAudioRoute(am, prevMode, prevSpeaker, prevCommDevice)
            }
        }
    }

    private fun findPreferredDevice(am: AudioManager, route: AudioOutputRoute): AudioDeviceInfo? {
        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return when (route) {
            AudioOutputRoute.EARPIECE -> devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
            AudioOutputRoute.SPEAKER -> devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            AudioOutputRoute.BLUETOOTH -> devices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
            }
            AudioOutputRoute.HEADPHONES -> devices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET)
            }
        }
    }

    private fun applyRouteForTest(am: AudioManager, route: AudioOutputRoute) {
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = (route == AudioOutputRoute.SPEAKER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val devices = am.availableCommunicationDevices
            val target = when (route) {
                AudioOutputRoute.SPEAKER -> devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                AudioOutputRoute.EARPIECE -> devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                AudioOutputRoute.BLUETOOTH -> devices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                }
                AudioOutputRoute.HEADPHONES -> devices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
            }
            if (target != null) {
                runCatching { am.setCommunicationDevice(target) }
            }
        }
    }

    private fun restoreAudioRoute(
        am: AudioManager,
        prevMode: Int,
        prevSpeaker: Boolean,
        prevCommDevice: AudioDeviceInfo?
    ) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (prevCommDevice != null) {
                    am.setCommunicationDevice(prevCommDevice)
                } else {
                    am.clearCommunicationDevice()
                }
            }
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = prevSpeaker
            am.mode = prevMode
        }
    }
}
