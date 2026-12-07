package com.ipdial.service

import android.util.Log
import com.ipdial.data.model.AudioLabMath
import com.ipdial.data.model.AudioLabSettings
import com.ipdial.data.model.AudioOutputRoute
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallState
import com.ipdial.util.DeviceUtil
import kotlinx.coroutines.flow.MutableStateFlow
import org.pjsip.pjsua2.*

/**
 * Audio control for SIP calls.
 * Extracted from [SipEngine] — handles mute, speaker, volume, recording, DTMF, and hold.
 */
object SipAudioController {

    private const val TAG = "SipEngine"
    const val MIC_GAIN_REAL = 1.15f
    const val MIC_GAIN_EMULATOR = 2.5f

    /**
     * Fixed default PJSIP RX bridge gain applied at call start. Set to 4.2f (maps to
     * 1.4x via [callVolumeToPjsipLevel]) for crisp, clear speech without digital peak
     * clipping on wideband G.722 or loud voices, while native STREAM_VOICE_CALL volume
     * controls full output loudness via the hardware rocker.
     */
    const val DEFAULT_RX_VOLUME = 4.2f

    @Volatile
    private var audioLabSettings: AudioLabSettings = AudioLabSettings()

    @Volatile
    private var currentOutputRoute: AudioOutputRoute = AudioOutputRoute.EARPIECE

    fun updateAudioLabSettings(settings: AudioLabSettings) {
        audioLabSettings = settings
        reapplyAudioLabGainsToActiveCall()
    }

    fun updateActiveOutputRoute(route: AudioOutputRoute) {
        if (currentOutputRoute != route) {
            currentOutputRoute = route
            reapplyAudioLabGainsToActiveCall()
        }
    }

    fun resolveCurrentMicGain(): Float {
        val baseGain = if (DeviceUtil.isEmulator()) MIC_GAIN_EMULATOR else MIC_GAIN_REAL
        return AudioLabMath.effectiveMicGain(baseGain, audioLabSettings)
    }

    fun resolveCurrentRxPjsipLevel(baseFactor: Float = DEFAULT_RX_VOLUME): Float {
        val effectiveFactor = AudioLabMath.effectiveRxFactor(
            baseRxFactor = baseFactor,
            route = currentOutputRoute,
            settings = audioLabSettings
        )
        return callVolumeToPjsipLevel(effectiveFactor)
    }

    /** DTMF digits keyed while the call media was not yet ACTIVE (CALLING/EARLY or
     * re-INVITE unhold), flushed by [flushPendingDtmf] once the audio path is up. */
    private val pendingDtmfChars = java.util.Collections.synchronizedList(mutableListOf<Char>())

    // NOTE (verified 2026-09-23 on OPPO against sip.amarip.net gw 103.170.231.10):
    // The amarip/webvoice platform was previously routed through SIP INFO
    // (application/dtmf-relay). Live capture showed PJSIP retransmitting those
    // INFO requests forever — the gateway never answered them (no 200 OK, then
    // call died with 408 Request Timeout). So DTMF now uses RFC 2833 first with
    // SIP INFO only as a fallback when the telephone-event channel is missing,
    // exactly like every other provider.

    /**
     * Maps the app's 0..6 volume-bar scale to PJSIP's conference-bridge level,
     * where 1.0 = no adjustment, 0 = muted, 2.0 = amplified two times. Feeding
     * the raw 0..6 factor into the bridge would over-amp/clip outgoing audio.
     */
    fun callVolumeToPjsipLevel(factor: Float): Float = (factor / 3f).coerceIn(0f, 2f)

    fun reapplyAudioLabGainsToActiveCall() {
        val session = SipEngine._callSession.value ?: return
        if (session.callId < 0) return
        SipEngine.runOnPjsipThread {
            SipEngine.registerCurrentThreadEx()
            SipEngine.callMap[session.callId]?.let { call ->
                try {
                    val ci = call.info
                    val txGain = if (session.isMuted) 0f else resolveCurrentMicGain()
                    val rxLevel = resolveCurrentRxPjsipLevel(session.rxVolume)
                    for (i in 0 until ci.media.size.toInt()) {
                        val mi = ci.media.get(i)
                        if (mi.type == pjmedia_type.PJMEDIA_TYPE_AUDIO &&
                            mi.status == pjsua_call_media_status.PJSUA_CALL_MEDIA_ACTIVE) {
                            val aud = AudioMedia.typecastFromMedia(call.getMedia(mi.index.toLong()))
                            aud.adjustTxLevel(txGain)
                            aud.adjustRxLevel(rxLevel)
                        }
                    }
                } catch (e: Throwable) {
                    SipEngine.logEx("reapplyAudioLabGainsToActiveCall failed: ${e.message}", true)
                }
            }
        }
    }

    fun setMute(muted: Boolean) {
        SipEngine.runOnPjsipThread {
            SipEngine.registerCurrentThreadEx()
            val targetIds = if (SipEngine.isSipConferenceActive) {
                SipEngine.sipSessions.keys.toList()
            } else {
                listOfNotNull(SipEngine._callSession.value?.callId)
            }
            targetIds.forEach { callId ->
                SipEngine.callMap[callId]?.let { call ->
                    try {
                        val ci = call.info
                        for (i in 0 until ci.media.size.toInt()) {
                            val mi = ci.media.get(i)
                            if (mi.type == pjmedia_type.PJMEDIA_TYPE_AUDIO &&
                                mi.status == pjsua_call_media_status.PJSUA_CALL_MEDIA_ACTIVE) {
                                val aud = AudioMedia.typecastFromMedia(call.getMedia(mi.index.toLong()))
                                aud.adjustTxLevel(if (muted) 0f else resolveCurrentMicGain())
                            }
                        }
                        SipEngine.sipSessions[callId]?.let { cur ->
                            SipEngine.sipSessions[callId] = cur.copy(isMuted = muted)
                        }
                    } catch (e: Throwable) {
                        SipEngine.logEx("setMute failed: ${e.message}", true)
                    }
                }
            }
            SipEngine.syncSipMultiCallState()
        }
    }

    fun setSpeaker(enabled: Boolean) {
        SipEngine.logEx("setSpeaker: $enabled", false)
        SipEngine._callSession.value?.let { cur ->
            SipEngine.sipSessions[cur.callId]?.let { leg ->
                SipEngine.sipSessions[cur.callId] = leg.copy(isSpeaker = enabled)
            }
            SipEngine._callSession.value = cur.copy(isSpeaker = enabled)
        }
    }

    fun setCallVolume(factor: Float) {
        SipEngine.runOnPjsipThread {
            SipEngine.registerCurrentThreadEx()
            SipEngine.logEx("Adjusting call volume (listening) to factor: $factor", false)
            val level = resolveCurrentRxPjsipLevel(factor)
            val targetIds = if (SipEngine.isSipConferenceActive) {
                SipEngine.sipSessions.keys.toList()
            } else {
                listOfNotNull(SipEngine._callSession.value?.callId)
            }
            targetIds.forEach { callId ->
                SipEngine.sipSessions[callId]?.let { cur ->
                    SipEngine.sipSessions[callId] = cur.copy(rxVolume = factor)
                }
                SipEngine.callMap[callId]?.let { call ->
                    try {
                        val ci = call.info
                        for (i in 0 until ci.media.size.toInt()) {
                            val mi = ci.media.get(i)
                            if (mi.type == pjmedia_type.PJMEDIA_TYPE_AUDIO &&
                                mi.status == pjsua_call_media_status.PJSUA_CALL_MEDIA_ACTIVE) {
                                val aud = AudioMedia.typecastFromMedia(call.getMedia(mi.index.toLong()))
                                aud.adjustRxLevel(level)
                            }
                        }
                    } catch (e: Throwable) {
                        SipEngine.logEx("setCallVolume failed: ${e.message}", true)
                    }
                }
            }
            SipEngine.syncSipMultiCallState()
        }
    }

    fun startRecording(filePath: String) {
        SipEngine.startRecording(filePath)
        SipEngine._callSession.value = SipEngine._callSession.value?.copy(isRecording = true, isRecordingPending = false)
    }

    fun stopRecording() {
        SipEngine.stopRecording()
        SipEngine._callSession.value = SipEngine._callSession.value?.copy(isRecording = false, isRecordingPending = false)
    }

    /** Start recording as soon as the call becomes active, without interrupting dialing. */
    fun startRecordingWhenActive(filePath: String) {
        SipEngine._callSession.value = SipEngine._callSession.value?.copy(isRecordingPending = true)
        SipEngine.startRecordingWhenActive(filePath)
    }

    fun sendDtmf(digit: Char) {
        SipEngine.runOnPjsipThread {
            SipEngine.registerCurrentThreadEx()
            SipEngine._callSession.value?.let { session ->
                SipEngine.callMap[session.callId]?.let { call ->
                    // Send RFC2833 as soon as the invite is CONFIRMED.
                    // (v1.1.6.3 gated delivery on isCallMediaActive(), which can read a
                    // stale negative right after answer — keypresses then sat in the
                    // buffer forever and never reached the IVR.)
                    if (session.state == CallState.CONFIRMED && !session.isOnHold) {
                        if (!trySendDtmf(call, digit)) {
                            pendingDtmfChars.add(digit)
                        }
                    } else {
                        pendingDtmfChars.add(digit)
                        SipEngine.logEx("sendDtmf: call not CONFIRMED yet (state=${session.state}), buffering '$digit'", false)
                    }
                }
            }
        }
    }

    /**
     * Delivers a single digit automatically: RFC 4733/2833 telephone-event RTP
     * (PJSIP `dialDtmf`) by default, falling back to an in-dialog SIP INFO request
     * (`application/dtmf-relay` body, `Signal=<digit>`) when the telephone-event
     * channel is unavailable. Returns true when the digit was accepted for sending.
     */
    private fun trySendDtmf(call: Call, digit: Char): Boolean {
        return try {
            call.dialDtmf(digit.toString())
            true
        } catch (fallbackCause: Throwable) {
            SipEngine.logEx("sendDtmf: RFC2833 unavailable (${fallbackCause.message}) — switching to SIP INFO for '$digit'", true)
            try {
                sendSipInfoDtmf(call, digit)
                true
            } catch (e: Throwable) {
                SipEngine.logEx("sendDtmf failed for '$digit': ${e.message} (buffering for retry)", true)
                false
            }
        }
    }

    /**
     * Sends a single digit as an in-dialog SIP INFO request using the classic
     * `application/dtmf-relay` body (`Signal=<digit>`). Widely understood by
     * call-through/PBX gateways (Asterisk, most VAS platforms) that do not
     * interpret RFC 2833 telephone-event RTP.
     */
    private fun sendSipInfoDtmf(call: Call, digit: Char) {
        val prm = CallSendRequestParam().apply { method = "INFO" }
        prm.txOption = SipTxOption().apply {
            contentType = "application/dtmf-relay"
            msgBody = "Signal=$digit\r\nDuration=160"
        }
        call.sendRequest(prm)
    }

    /** Whether the call's audio stream is ACTIVE and can carry DTMF (RFC2833). */
    private fun isCallMediaActive(call: Call): Boolean {
        return try {
            val ci = call.info
            for (i in 0 until ci.media.size.toInt()) {
                val mi = ci.media.get(i)
                if (mi.type == pjmedia_type.PJMEDIA_TYPE_AUDIO &&
                    mi.status == pjsua_call_media_status.PJSUA_CALL_MEDIA_ACTIVE) {
                    return true
                }
            }
            false
        } catch (e: Throwable) {
            SipEngine.logEx("isCallMediaActive failed: ${e.message}", true)
            false
        }
    }

    /**
     * Sends any DTMF digits that were buffered while the call media was not yet
     * ACTIVE (e.g. digits keyed during the CALLING/EARLY phase). Safe to call
     * whenever the audio path is (re)established; it is a no-op when there is no
     * active media or nothing is buffered.
     *
     * Digits are removed from the buffer one-at-a-time ONLY after PJSIP reports a
     * successful send. If a digit fails, the remaining (and failed) digits stay
     * buffered so the next flush retries them instead of losing the key press.
     */
    fun flushPendingDtmf() {
        SipEngine.runOnPjsipThread {
            SipEngine.registerCurrentThreadEx()
            SipEngine._callSession.value?.let { session ->
                SipEngine.callMap[session.callId]?.let { call ->
                    if (session.state != CallState.CONFIRMED && !isCallMediaActive(call)) return@let
                    if (pendingDtmfChars.isEmpty()) return@let
                    SipEngine.logEx("flushPendingDtmf: sending buffered digits ${pendingDtmfChars.joinToString("")}", false)
                    val iterator = pendingDtmfChars.iterator()
                    while (iterator.hasNext()) {
                        val d = iterator.next()
                        // Digits are removed one-at-a-time ONLY after a successful
                        // send. If a digit fails, the remaining (and failed) digits
                        // stay buffered so the next flush retries them instead of
                        // losing the key press.
                        if (trySendDtmf(call, d)) iterator.remove()
                    }
                }
            }
        }
    }

    /** Drops any buffered DTMF digits (call ended / new call about to start). */
    fun clearPendingDtmf() {
        pendingDtmfChars.clear()
    }

    fun holdCall(onHold: Boolean) {
        SipEngine.runOnPjsipThread {
            SipEngine.registerCurrentThreadEx()
            val targetIds = if (SipEngine.isSipConferenceActive) {
                SipEngine.sipSessions.keys.toList()
            } else {
                listOfNotNull(SipEngine._callSession.value?.callId)
            }
            targetIds.forEach { callId ->
                val session = SipEngine.sipSessions[callId] ?: SipEngine._callSession.value ?: return@forEach
                SipEngine.callMap[callId]?.let { call ->
                    try {
                        val prm = CallOpParam()
                        if (onHold) {
                            call.setHold(prm)
                            SipEngine.sipSessions[callId] = session.copy(isOnHold = true)
                        } else {
                            call.reinvite(prm)
                            SipEngine.sipSessions[callId] = session.copy(isOnHold = false)
                            SipEngine.forceAudioDevicesForCall()
                            SipEngine.forceEcForCallAudio()
                            SipEngine.reconnectAudioPathForCall(callId)
                        }
                    } catch (e: Throwable) {
                        SipEngine.logEx("holdCall failed: ${e.message}", true)
                    }
                }
            }
            SipEngine.syncSipMultiCallState()
        }
    }
}
