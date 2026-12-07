package com.ipdial.service.sim

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.util.Log
import com.ipdial.AppState
import com.ipdial.data.model.AudioDeviceMode
import com.ipdial.data.model.AudioLabMath
import com.ipdial.data.model.AudioLabSettings
import com.ipdial.data.model.AudioOutputRoute
import com.ipdial.data.model.CallConferencePolicy
import com.ipdial.data.model.CallDirection
import com.ipdial.data.model.CallLogEntry
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallState
import com.ipdial.data.model.CallTransport
import com.ipdial.data.model.ConferenceParticipant
import com.ipdial.data.model.MultiCallState
import com.ipdial.data.repository.AccountRepository
import com.ipdial.data.repository.CallLogRepository
import com.ipdial.data.repository.ContactsRepository
import com.ipdial.service.CallPresentationPolicy
import com.ipdial.service.CallPresentationTracker
import com.ipdial.service.IncomingCallPresentationHelper
import com.ipdial.service.SipRingtonePlayer
import com.ipdial.service.SipWakeLockManager
import com.ipdial.service.activeCallStartTime
import com.ipdial.service.cancelIncomingNotification
import com.ipdial.service.createNotificationChannels
import com.ipdial.service.showCallNotificationStatic
import com.ipdial.service.showMissedCallNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * Manages active cellular SIM calls & conferences delivered by Telecom to [SimInCallService],
 * exposing unified [CallSession], [MultiCallState], and audio state for DualCalling's Compose UI.
 */
object SimCallManager {

    private const val TAG = "SimCallManager"
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val callIdSeq = AtomicInteger(10000)

    private data class SimCallMeta(
        val callId: Int,
        val callLogId: String,
        val startedAtMs: Long,
        @Volatile var confirmedAtMs: Long = 0L,
        @Volatile var wasConfirmed: Boolean = false,
        @Volatile var wasHdAudio: Boolean = false,
        @Volatile var loggedCallLogId: String? = null,
        @Volatile var resolvedContactName: String? = null,
        @Volatile var vibrated: Boolean = false,
        @Volatile var negotiatedCodec: String? = null,
        @Volatile var initialDirection: CallDirection = CallDirection.OUTGOING,
        @Volatile var initialNumber: String = "",
        @Volatile var initialLineLabel: String = "SIM"
    )

    @Volatile private var inCallService: InCallService? = null
    @Volatile private var activeCall: Call? = null
    private val trackedCalls = CopyOnWriteArrayList<Call>()
    private val trackedCallbacks = ConcurrentHashMap<Call, Call.Callback>()
    private val callMetaMap = ConcurrentHashMap<Call, SimCallMeta>()
    private val childResolvedNames = ConcurrentHashMap<String, String>()

    @Volatile private var ringtonePlayer: SipRingtonePlayer? = null
    @Volatile private var wakeLockManager: SipWakeLockManager? = null
    @Volatile private var appContext: Context? = null

    @Volatile private var supportedRouteMask: Int = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER

    @Volatile private var pendingOutgoingNumber: String = ""
    @Volatile private var pendingOutgoingHandle: PhoneAccountHandle? = null
    @Volatile private var pendingOutgoingAtMs: Long = 0L
    @Volatile private var pendingPreviewCanceled: Boolean = false
    private var pendingPreviewWatchdogJob: kotlinx.coroutines.Job? = null

    @Volatile private var audioLabSettings: AudioLabSettings = AudioLabSettings()
    @Volatile private var simEcEnabled: Boolean = true
    @Volatile private var simNsEnabled: Boolean = true
    @Volatile private var simAgcEnabled: Boolean = true
    @Volatile private var manualVolumeAdjustedInCall: Boolean = false
    @Volatile private var lastAppliedSimRoute: AudioOutputRoute? = null

    private val _callSession = MutableStateFlow<CallSession?>(null)
    val callSession: StateFlow<CallSession?> = _callSession.asStateFlow()

    private val _multiCallState = MutableStateFlow(MultiCallState())
    val multiCallState: StateFlow<MultiCallState> = _multiCallState.asStateFlow()

    private val _pendingAccountSelection = MutableStateFlow<PendingSimSelection?>(null)
    val pendingAccountSelection: StateFlow<PendingSimSelection?> = _pendingAccountSelection.asStateFlow()

    private val _audioDeviceMode = MutableStateFlow(AudioDeviceMode.EARPIECE)
    val audioDeviceMode: StateFlow<AudioDeviceMode> = _audioDeviceMode.asStateFlow()

    private val _hasBluetoothDevice = MutableStateFlow(false)
    val hasBluetoothDevice: StateFlow<Boolean> = _hasBluetoothDevice.asStateFlow()

    fun updateAudioLabSettings(settings: AudioLabSettings) {
        audioLabSettings = settings
        manualVolumeAdjustedInCall = false
        val ctx = appContext ?: return
        if (hasActiveCall() && _callSession.value?.state == CallState.CONFIRMED) {
            applyAudioLabToSimCall(ctx, lastAppliedSimRoute ?: resolveSimOutputRoute(null, ctx), forceVolume = true)
        }
    }

    fun updateMicProcessingSettings(ec: Boolean, ns: Boolean, agc: Boolean) {
        simEcEnabled = ec
        simNsEnabled = ns
        simAgcEnabled = agc
        val ctx = appContext ?: return
        if (hasActiveCall() && _callSession.value?.state == CallState.CONFIRMED) {
            applySimMicAudioHints(ctx)
        }
    }

    fun markManualVolumeAdjusted() {
        manualVolumeAdjustedInCall = true
    }

    fun hasActiveCall(): Boolean {
        val session = _callSession.value
        return (activeCall != null || trackedCalls.isNotEmpty()) &&
            session != null &&
            session.state != CallState.DISCONNECTED
    }

    fun recordPendingOutgoing(number: String, handle: PhoneAccountHandle) {
        pendingOutgoingNumber = number
        pendingOutgoingHandle = handle
        pendingOutgoingAtMs = System.currentTimeMillis()
        pendingPreviewCanceled = false
    }

    fun startPendingOutgoingPreview(
        ctx: Context,
        number: String,
        displayName: String,
        simLine: SimLine
    ) {
        if (activeCall != null || trackedCalls.isNotEmpty()) return
        pendingPreviewCanceled = false
        pendingPreviewWatchdogJob?.cancel()
        val callId = callIdSeq.incrementAndGet()
        val callLogId = UUID.randomUUID().toString()
        val previewSession = CallSession(
            callId = callId,
            accountId = simLine.id,
            remoteUri = number,
            remoteDisplayName = displayName.ifBlank { number },
            direction = CallDirection.OUTGOING,
            state = CallState.CALLING,
            isOnHold = false,
            callLogId = callLogId,
            startedAtMs = System.currentTimeMillis(),
            transport = CallTransport.SIM,
            lineLabel = simLine.label
        )
        _callSession.value = previewSession
        CallPresentationTracker.onCallStarted(
            session = previewSession,
            isMainActivityForeground = AppState.isMainActivityForeground
        )
        showCallNotificationStatic(
            context = ctx,
            callerName = previewSession.remoteDisplayName,
            callId = callId
        )
        pendingPreviewWatchdogJob = scope.launch {
            delay(8_000L)
            if (activeCall == null && trackedCalls.isEmpty() && _callSession.value?.callId == callId) {
                cancelPendingOutgoingPreview()
            }
        }
    }

    fun cancelPendingOutgoingPreview() {
        pendingPreviewWatchdogJob?.cancel()
        pendingPreviewWatchdogJob = null
        if (activeCall == null && trackedCalls.isEmpty()) {
            pendingPreviewCanceled = true
            _callSession.value = null
            _multiCallState.value = MultiCallState()
            appContext?.let { cancelIncomingNotification(it) }
            CallPresentationTracker.onCallEndedCleanup()
        }
    }

    fun selectPhoneAccount(handle: PhoneAccountHandle) {
        val call = activeCall
        _pendingAccountSelection.value = null
        if (call == null) return
        try {
            call.phoneAccountSelected(handle, false)
            val ctx = appContext
            if (ctx != null) {
                val resolvedLabel = SimPhoneAccountHelper.resolveLabelForHandle(ctx, handle)
                callMetaMap[call]?.initialLineLabel = resolvedLabel
                _callSession.value = _callSession.value?.copy(
                    accountId = handle.id,
                    lineLabel = resolvedLabel
                )
            }
        } catch (t: Throwable) {
            Log.e(TAG, "selectPhoneAccount failed: ${t.message}", t)
        }
    }

    fun cancelAccountSelection() {
        _pendingAccountSelection.value = null
        hangup()
    }

    fun onServiceBound(service: InCallService) {
        inCallService = service
        val ctx = service.applicationContext
        appContext = ctx
        try {
            createNotificationChannels(ctx)
        } catch (_: Throwable) {}
        if (ringtonePlayer == null) {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (am != null) {
                val repo = AccountRepository(ctx)
                ringtonePlayer = SipRingtonePlayer(ctx, am, repo)
            }
        }
    }

    fun onServiceUnbound(service: InCallService) {
        if (inCallService === service) {
            inCallService = null
        }
    }

    fun onCallAdded(service: InCallService, call: Call) {
        onServiceBound(service)
        val ctx = service.applicationContext
        val rawState = getTelecomState(call)
        val number = extractNumber(call)

        if (UssdHelper.isUssdCode(number) ||
            rawState == Call.STATE_DISCONNECTED ||
            rawState == Call.STATE_DISCONNECTING
        ) {
            Log.d(TAG, "Ignoring transient USSD/disconnected Telecom call: number=$number state=$rawState")
            if (trackedCalls.isEmpty()) cancelPendingOutgoingPreview()
            return
        }

        if (trackedCalls.any { it === call }) {
            handleStateUpdate(ctx, call, rawState)
            return
        }

        val direction = resolveDirection(call, rawState)
        if (pendingPreviewCanceled && trackedCalls.isEmpty() && direction == CallDirection.OUTGOING &&
            (System.currentTimeMillis() - pendingOutgoingAtMs) in 0L..5_000L
        ) {
            pendingPreviewCanceled = false
            try {
                call.disconnect()
            } catch (_: Throwable) {}
            return
        }
        pendingPreviewCanceled = false
        pendingPreviewWatchdogJob?.cancel()
        pendingPreviewWatchdogJob = null

        val existingPreview = _callSession.value?.takeIf {
            trackedCalls.isEmpty() &&
                activeCall == null &&
                it.transport == CallTransport.SIM &&
                it.direction == CallDirection.OUTGOING &&
                direction == CallDirection.OUTGOING
        }

        val isHd = com.ipdial.service.CallAudioQualityHelper.isTelecomHdAudio(call.details)
        val lineLabel = SimPhoneAccountHelper.resolveLabelForHandle(ctx, call.details?.accountHandle)
            .takeIf { it.isNotBlank() && it != "SIM" }
            ?: existingPreview?.lineLabel
            ?: SimPhoneAccountHelper.resolveLabelForHandle(ctx, call.details?.accountHandle)

        val meta = SimCallMeta(
            callId = existingPreview?.callId ?: callIdSeq.incrementAndGet(),
            callLogId = existingPreview?.callLogId ?: UUID.randomUUID().toString(),
            startedAtMs = existingPreview?.startedAtMs ?: System.currentTimeMillis(),
            wasHdAudio = isHd,
            negotiatedCodec = if (isHd) "HD Voice (VoLTE)" else null,
            initialDirection = direction,
            initialNumber = number.ifBlank { existingPreview?.remoteUri.orEmpty() },
            initialLineLabel = lineLabel
        )
        callMetaMap[call] = meta
        trackedCalls.add(call)

        if (activeCall == null ||
            rawState in listOf(
                Call.STATE_RINGING,
                Call.STATE_DIALING,
                Call.STATE_CONNECTING,
                Call.STATE_SELECT_PHONE_ACCOUNT,
                Call.STATE_ACTIVE
            )
        ) {
            activeCall = call
        }

        if (trackedCalls.size == 1) {
            manualVolumeAdjustedInCall = false
            lastAppliedSimRoute = null
            scope.launch {
                runCatching {
                    val repo = AccountRepository(ctx)
                    audioLabSettings = repo.audioLabSettings.first()
                    simEcEnabled = repo.globalEcEnabled.first()
                    simNsEnabled = repo.globalNsEnabled.first()
                    simAgcEnabled = repo.globalAgcEnabled.first()
                    if (hasActiveCall() && _callSession.value?.state == CallState.CONFIRMED) {
                        applyAudioLabToSimCall(ctx, lastAppliedSimRoute ?: resolveSimOutputRoute(null, ctx), forceVolume = false)
                    }
                }
            }
        }

        val callback = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                handleStateUpdate(ctx, call, state)
            }

            override fun onDetailsChanged(call: Call, details: Call.Details?) {
                if (details == null) return
                val newNum = details.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() }?.let { android.net.Uri.decode(it) }
                    ?: callMetaMap[call]?.initialNumber
                    ?: ""
                if (UssdHelper.isUssdCode(newNum)) {
                    Log.d(TAG, "Ignoring transient USSD Telecom call updated in details: $newNum")
                    unregisterAndDropCall(call)
                    if (trackedCalls.isEmpty()) forceClear() else rebuildMultiCallState(ctx)
                    return
                }
                val isCallHd = com.ipdial.service.CallAudioQualityHelper.isTelecomHdAudio(details)
                callMetaMap[call]?.let { m ->
                    if (isCallHd) {
                        m.wasHdAudio = true
                        m.negotiatedCodec = "HD Voice (VoLTE)"
                    }
                    if (newNum.isNotBlank()) m.initialNumber = newNum
                    val lbl = SimPhoneAccountHelper.resolveLabelForHandle(ctx, details.accountHandle)
                    if (lbl.isNotBlank() && lbl != "SIM") m.initialLineLabel = lbl
                }
                val updated = rebuildMultiCallState(ctx)
                if (updated != null && CallPresentationPolicy.shouldKeepOngoingCallNotification(updated)) {
                    val isIncomingRinging = updated.direction == CallDirection.INCOMING &&
                        (updated.state == CallState.INCOMING || updated.state == CallState.EARLY)
                    if (!isIncomingRinging) {
                        showCallNotificationStatic(ctx, updated.remoteDisplayName, updated.callId)
                    }
                }
            }

            override fun onChildrenChanged(call: Call, children: MutableList<Call>?) {
                children?.forEach { child ->
                    val childNum = extractNumber(child)
                    if (childNum.isNotBlank() && !childResolvedNames.containsKey(childNum)) {
                        lookupContactForNumber(ctx, childNum)
                    }
                }
                rebuildMultiCallState(ctx)
            }

            override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>?) {
                rebuildMultiCallState(ctx)
            }
        }
        trackedCallbacks[call] = callback
        call.registerCallback(callback)

        if (number.isNotBlank()) {
            lookupContactForCall(ctx, call, number)
        }

        val session = rebuildMultiCallState(ctx)
        if (session != null && trackedCalls.size == 1) {
            CallPresentationTracker.onCallStarted(
                session = session,
                isMainActivityForeground = AppState.isMainActivityForeground
            )
        }

        handleStateUpdate(ctx, call, rawState)
    }

    private fun lookupContactForCall(ctx: Context, call: Call, number: String) {
        scope.launch {
            try {
                val contact = ContactsRepository(ctx).lookupDeviceContactByNumber(number)
                if (contact != null) {
                    callMetaMap[call]?.resolvedContactName = contact.name
                    childResolvedNames[number] = contact.name
                    val updated = rebuildMultiCallState(ctx)
                    if (updated != null && activeCall === call) {
                        val isIncomingRinging = updated.direction == CallDirection.INCOMING &&
                            (updated.state == CallState.INCOMING || updated.state == CallState.EARLY)
                        val shouldUpdateNotif = if (isIncomingRinging) {
                            IncomingCallPresentationHelper.shouldPresentIncomingOverLockScreen(AppState.isForeground, ctx)
                        } else {
                            CallPresentationPolicy.shouldKeepOngoingCallNotification(updated)
                        }
                        if (shouldUpdateNotif) {
                            showCallNotificationStatic(ctx, updated.remoteDisplayName, updated.callId)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Contact lookup failed for SIM call: ${e.message}")
            }
        }
    }

    private fun lookupContactForNumber(ctx: Context, number: String) {
        scope.launch {
            try {
                val contact = ContactsRepository(ctx).lookupDeviceContactByNumber(number)
                if (contact != null) {
                    childResolvedNames[number] = contact.name
                    rebuildMultiCallState(ctx)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun unregisterAndDropCall(call: Call) {
        trackedCallbacks.remove(call)?.let { cb ->
            try { call.unregisterCallback(cb) } catch (_: Throwable) {}
        }
        trackedCalls.remove(call)
    }

    fun onCallRemoved(service: InCallService, call: Call) {
        val ctx = service.applicationContext
        val wasTracked = trackedCalls.any { it === call }
        val meta = callMetaMap.remove(call)
        unregisterAndDropCall(call)

        if (activeCall === call) {
            activeCall = null
        }

        if (meta != null && call.parent == null && !isTelecomConferenceCall(call)) {
            val number = extractNumber(call).ifBlank { meta.initialNumber }
            val display = meta.resolvedContactName
                ?: call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
                ?: number
            val tempSession = CallSession(
                callId = meta.callId,
                accountId = call.details?.accountHandle?.id ?: "sim",
                remoteUri = number,
                remoteDisplayName = display,
                direction = meta.initialDirection,
                state = CallState.DISCONNECTED,
                callLogId = meta.callLogId,
                startedAtMs = meta.startedAtMs,
                transport = CallTransport.SIM,
                lineLabel = meta.initialLineLabel,
                isHdAudio = meta.wasHdAudio
            )
            persistCallLogIfNeeded(ctx, tempSession, call, meta)
        } else if (!wasTracked) {
            return
        }

        val liveRemaining = trackedCalls.filter { candidate ->
            val st = getTelecomState(candidate)
            st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING
        }

        if (liveRemaining.isNotEmpty()) {
            if (activeCall == null || trackedCalls.none { it === activeCall }) {
                activeCall = liveRemaining.firstOrNull { getTelecomState(it) == Call.STATE_ACTIVE }
                    ?: liveRemaining.first()
            }
            val updated = rebuildMultiCallState(ctx)
            if (updated != null && CallPresentationPolicy.shouldKeepOngoingCallNotification(updated)) {
                showCallNotificationStatic(ctx, updated.remoteDisplayName, updated.callId)
            }
            return
        }

        // Also scan service.calls for any surviving carrier call we weren't tracking yet.
        val externalRemaining = service.calls?.firstOrNull { candidate ->
            candidate !== call &&
                candidate.details?.accountHandle?.componentName?.packageName != ctx.packageName &&
                getTelecomState(candidate).let { st ->
                    st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING
                } &&
                !UssdHelper.isUssdCode(extractNumber(candidate))
        }
        if (externalRemaining != null) {
            onCallAdded(service, externalRemaining)
            return
        }

        val previousSession = _callSession.value
        ringtonePlayer?.stopRingtone()
        wakeLockManager?.releaseWakeLock()
        cancelIncomingNotification(ctx)
        activeCallStartTime = 0L
        _pendingAccountSelection.value = null
        _multiCallState.value = MultiCallState()
        _callSession.value = null
        _audioDeviceMode.value = AudioDeviceMode.EARPIECE
        CallPresentationTracker.onCallEndedCleanup(
            previousSession?.let { CallPresentationTracker.callKeyFor(it) }
        )
    }

    fun onBringToForeground(service: InCallService, showDialpad: Boolean) {
        onServiceBound(service)
        val ctx = service.applicationContext
        val liveCall = activeCall ?: trackedCalls.firstOrNull() ?: service.calls?.firstOrNull { candidate ->
            candidate.details?.accountHandle?.componentName?.packageName != ctx.packageName &&
                getTelecomState(candidate).let { st ->
                    st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING
                } &&
                !UssdHelper.isUssdCode(extractNumber(candidate))
        }?.also { onCallAdded(service, it) }

        val session = _callSession.value
        if (liveCall != null && session != null && session.state != CallState.DISCONNECTED && session.state != CallState.IDLE) {
            IncomingCallPresentationHelper.launchActiveCallUi(
                context = ctx,
                session = session,
                showDialpad = showDialpad
            )
        }
    }

    fun onScreenTurnedOn(context: Context) {
        val session = _callSession.value ?: return
        val isCallUiForeground = AppState.isCallActivityForeground ||
            (AppState.isMainActivityForeground && CallPresentationTracker.isCallHostedInMainActivity(session))
        if (CallPresentationPolicy.shouldLaunchCallUiOnScreenWake(
                hasActiveCall = hasActiveCall(),
                isCallActivityForeground = isCallUiForeground,
                isKeyguardLocked = IncomingCallPresentationHelper.isKeyguardLocked(context)
            )
        ) {
            IncomingCallPresentationHelper.launchActiveCallUi(
                context = context,
                session = session
            )
        }
    }

    fun onCallAudioStateChanged(audioState: CallAudioState?) {
        if (audioState == null) return
        supportedRouteMask = audioState.supportedRouteMask
        _hasBluetoothDevice.value = (supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH) != 0

        val mode = when {
            (audioState.route and CallAudioState.ROUTE_BLUETOOTH) != 0 -> AudioDeviceMode.BLUETOOTH
            (audioState.route and CallAudioState.ROUTE_SPEAKER) != 0 -> AudioDeviceMode.SPEAKER
            else -> AudioDeviceMode.EARPIECE
        }
        _audioDeviceMode.value = mode

        _callSession.value?.let { cur ->
            val updated = cur.copy(
                isMuted = audioState.isMuted,
                isSpeaker = mode == AudioDeviceMode.SPEAKER
            )
            _callSession.value = updated
            _multiCallState.value = _multiCallState.value.copy(
                participants = _multiCallState.value.participants.map { p ->
                    p.copy(isMuted = audioState.isMuted)
                }
            )
            appContext?.let { ctx ->
                updateWakeLocks(ctx, updated, mode)
                val newRoute = resolveSimOutputRoute(audioState, ctx)
                val routeChanged = newRoute != lastAppliedSimRoute
                lastAppliedSimRoute = newRoute
                if (routeChanged) {
                    manualVolumeAdjustedInCall = false
                }
                if (updated.state == CallState.CONFIRMED && routeChanged) {
                    applyAudioLabToSimCall(ctx, newRoute, forceVolume = false)
                }
            }
        }
    }

    // ── Multi-call & Telecom Conference Operations ───────────────────

    fun addSimCall(ctx: Context, rawNumber: String): Boolean {
        val cleanNum = SimPhoneAccountHelper.cleanTelNumber(rawNumber)
        if (cleanNum.isBlank()) return false

        // Put currently active non-holding call on hold before initiating the 2nd leg.
        trackedCalls.filter { getTelecomState(it) == Call.STATE_ACTIVE }.forEach { liveCall ->
            try {
                liveCall.hold()
            } catch (t: Throwable) {
                Log.w(TAG, "addSimCall hold active call failed: ${t.message}")
            }
        }

        val sims = try {
            SimPhoneAccountHelper.getAvailableSimLines(ctx)
        } catch (_: Throwable) {
            emptyList()
        }
        val currentHandle = activeCall?.details?.accountHandle
            ?: trackedCalls.firstOrNull()?.details?.accountHandle
        val matchedSim = sims.firstOrNull { it.handle == currentHandle } ?: sims.firstOrNull()
        if (matchedSim != null) {
            return SimPhoneAccountHelper.placeSimCall(ctx, cleanNum, matchedSim)
        }

        // Fallback via TelecomManager even if ReadPhoneState list was empty
        val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return false
        return try {
            val uri = android.net.Uri.fromParts("tel", cleanNum, null)
            val extras = android.os.Bundle().apply {
                if (currentHandle != null) putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, currentHandle)
            }
            @Suppress("MissingPermission")
            tm.placeCall(uri, extras)
            true
        } catch (t: Throwable) {
            Log.e(TAG, "addSimCall fallback placeCall failed: ${t.message}", t)
            false
        }
    }

    fun mergeConference() {
        val ctx = appContext
        val live = trackedCalls.filter {
            getTelecomState(it).let { st -> st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING }
        }
        if (live.isEmpty()) return

        // 1. Prefer Telecom call.conference(other) if conferenceableCalls is populated
        val holder = live.firstOrNull { it.conferenceableCalls.isNotEmpty() }
        if (holder != null) {
            val partner = holder.conferenceableCalls.firstOrNull()
            if (partner != null) {
                try {
                    holder.conference(partner)
                    if (ctx != null) rebuildMultiCallState(ctx)
                    return
                } catch (t: Throwable) {
                    Log.w(TAG, "call.conference(partner) failed: ${t.message}")
                }
            }
        }

        // 2. Telecom conference merge capability (CDMA/GSM IMS conference call)
        val mergeable = live.firstOrNull {
            it.details?.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) == true
        }
        if (mergeable != null) {
            try {
                mergeable.mergeConference()
                if (ctx != null) rebuildMultiCallState(ctx)
                return
            } catch (t: Throwable) {
                Log.w(TAG, "mergeConference() failed: ${t.message}")
            }
        }

        // 3. Direct pair fallback
        val first = activeCall ?: live.firstOrNull() ?: return
        val second = live.firstOrNull { it !== first } ?: return
        try {
            first.conference(second)
            if (ctx != null) rebuildMultiCallState(ctx)
        } catch (t: Throwable) {
            Log.w(TAG, "fallback first.conference(second) failed: ${t.message}")
        }
    }

    fun swapCalls() {
        val ctx = appContext
        val live = trackedCalls.filter {
            getTelecomState(it).let { st -> st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING }
        }
        if (live.isEmpty()) return

        val swappable = live.firstOrNull {
            it.details?.can(Call.Details.CAPABILITY_SWAP_CONFERENCE) == true
        }
        if (swappable != null) {
            try {
                swappable.swapConference()
                if (ctx != null) rebuildMultiCallState(ctx)
                return
            } catch (t: Throwable) {
                Log.w(TAG, "swapConference() failed: ${t.message}")
            }
        }

        val current = activeCall ?: live.firstOrNull()
        val other = live.firstOrNull { it !== current && getTelecomState(it) == Call.STATE_HOLDING }
            ?: live.firstOrNull { it !== current }
            ?: return
        try {
            if (current != null && getTelecomState(current) == Call.STATE_ACTIVE) {
                current.hold()
            }
            if (getTelecomState(other) == Call.STATE_HOLDING) {
                other.unhold()
            }
            activeCall = other
            if (ctx != null) rebuildMultiCallState(ctx)
        } catch (t: Throwable) {
            Log.w(TAG, "swapCalls failed: ${t.message}")
        }
    }

    fun focusParticipant(participantId: String) {
        val ctx = appContext
        val target = findCallByParticipantId(participantId) ?: return
        if (target.parent != null) {
            // Focus a child of a conference -> separate if supported
            separateParticipant(participantId)
            return
        }
        try {
            trackedCalls.filter { it !== target && getTelecomState(it) == Call.STATE_ACTIVE }.forEach { other ->
                try { other.hold() } catch (_: Throwable) {}
            }
            if (getTelecomState(target) == Call.STATE_HOLDING) {
                target.unhold()
            }
            activeCall = target
            if (ctx != null) rebuildMultiCallState(ctx)
        } catch (t: Throwable) {
            Log.w(TAG, "focusParticipant failed: ${t.message}")
        }
    }

    fun separateParticipant(participantId: String) {
        val ctx = appContext
        val target = findCallByParticipantId(participantId) ?: return
        try {
            if (target.details?.can(Call.Details.CAPABILITY_SEPARATE_FROM_CONFERENCE) == true) {
                target.splitFromConference()
                activeCall = target
                if (ctx != null) rebuildMultiCallState(ctx)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "separateParticipant failed: ${t.message}")
        }
    }

    fun disconnectParticipant(participantId: String) {
        val ctx = appContext
        val target = findCallByParticipantId(participantId) ?: return
        try {
            if (getTelecomState(target) == Call.STATE_RINGING) {
                target.reject(false, null)
            } else {
                target.disconnect()
            }
            if (ctx != null) rebuildMultiCallState(ctx)
        } catch (t: Throwable) {
            Log.w(TAG, "disconnectParticipant failed: ${t.message}")
        }
    }

    private fun findCallByParticipantId(id: String): Call? {
        for (c in trackedCalls) {
            if (participantKey(c) == id) return c
            for (child in c.children) {
                if (participantKey(child) == id) return child
            }
        }
        return null
    }

    private fun participantKey(call: Call): String = "sim_${System.identityHashCode(call)}"

    private fun isTelecomConferenceCall(call: Call): Boolean {
        val hasChild = call.children.isNotEmpty()
        val hasConfProp = call.details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true
        return hasChild || hasConfProp
    }

    private fun resolveCallDisplayName(ctx: Context, call: Call): String {
        val number = extractNumber(call)
        val metaName = callMetaMap[call]?.resolvedContactName?.takeIf { it.isNotBlank() }
        val cachedName = childResolvedNames[number]?.takeIf { it.isNotBlank() }
        val telecomName = call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
        return metaName ?: cachedName ?: telecomName ?: number.ifBlank { "Caller" }
    }

    private fun rebuildMultiCallState(ctx: Context): CallSession? {
        val liveTopLevel = trackedCalls.filter { call ->
            val st = getTelecomState(call)
            st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING
        }
        if (liveTopLevel.isEmpty()) {
            _multiCallState.value = MultiCallState()
            return _callSession.value
        }

        val confParent = liveTopLevel.firstOrNull { isTelecomConferenceCall(it) }
        val confChildren = confParent?.children?.filter { child ->
            val st = getTelecomState(child)
            st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING
        }.orEmpty()

        val childSet = confChildren.toHashSet()
        val nonChildTopLevel = liveTopLevel.filter { call ->
            call !in childSet
        }

        val focused = activeCall?.takeIf { it in liveTopLevel }
            ?: confParent
            ?: liveTopLevel.firstOrNull { getTelecomState(it) == Call.STATE_ACTIVE }
            ?: liveTopLevel.firstOrNull { getTelecomState(it) == Call.STATE_RINGING }
            ?: liveTopLevel.first()
        activeCall = focused

        val isMuted = _callSession.value?.isMuted ?: false
        val participants = mutableListOf<ConferenceParticipant>()

        if (confParent != null && confChildren.isNotEmpty()) {
            confChildren.forEachIndexed { idx, child ->
                val st = getTelecomState(child)
                val num = extractNumber(child)
                val name = resolveCallDisplayName(ctx, child)
                participants += ConferenceParticipant(
                    id = participantKey(child),
                    callId = System.identityHashCode(child),
                    displayName = name,
                    number = num,
                    state = mapTelecomState(st, CallDirection.OUTGOING),
                    isOnHold = st == Call.STATE_HOLDING,
                    isMuted = isMuted,
                    isPrimary = idx == 0,
                    isConferenceChild = true,
                    canDisconnect = true,
                    canSeparate = child.details?.can(Call.Details.CAPABILITY_SEPARATE_FROM_CONFERENCE) == true
                )
            }
            nonChildTopLevel.filter { it !== confParent }.forEach { extra ->
                val st = getTelecomState(extra)
                val num = extractNumber(extra)
                participants += ConferenceParticipant(
                    id = participantKey(extra),
                    callId = callMetaMap[extra]?.callId ?: System.identityHashCode(extra),
                    displayName = resolveCallDisplayName(ctx, extra),
                    number = num,
                    state = mapTelecomState(st, resolveDirection(extra, st)),
                    isOnHold = st == Call.STATE_HOLDING,
                    isMuted = isMuted,
                    isPrimary = extra === focused,
                    isConferenceChild = false,
                    canDisconnect = true,
                    canSeparate = false
                )
            }
        } else {
            nonChildTopLevel.forEach { call ->
                val st = getTelecomState(call)
                val num = extractNumber(call)
                val isConfFallback = call === confParent
                participants += ConferenceParticipant(
                    id = participantKey(call),
                    callId = callMetaMap[call]?.callId ?: System.identityHashCode(call),
                    displayName = if (isConfFallback) "Conference Call" else resolveCallDisplayName(ctx, call),
                    number = num,
                    state = mapTelecomState(st, resolveDirection(call, st)),
                    isOnHold = st == Call.STATE_HOLDING,
                    isMuted = isMuted,
                    isPrimary = call === focused,
                    isConferenceChild = isConfFallback,
                    canDisconnect = true,
                    canSeparate = false
                )
            }
        }

        val deduped = participants.distinctBy { it.id }
        val inConference = confParent != null && (confChildren.size >= 2 || deduped.size >= 2 || confParent.details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true)

        val canMergeByTelecom = liveTopLevel.any {
            it.conferenceableCalls.isNotEmpty() || (it.details?.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) == true)
        }
        val canMerge = canMergeByTelecom || CallConferencePolicy.canMergeCalls(deduped, inConference)

        val canSwapByTelecom = liveTopLevel.any {
            it.details?.can(Call.Details.CAPABILITY_SWAP_CONFERENCE) == true
        }
        val canSwap = canSwapByTelecom || (!inConference && deduped.count { it.state == CallState.CONFIRMED } >= 2)

        _multiCallState.value = MultiCallState(
            participants = deduped,
            isConference = inConference,
            canAddCall = deduped.any { it.state == CallState.CONFIRMED } && deduped.size < 5,
            canMergeConference = canMerge,
            canSwapCalls = canSwap
        )

        val focusedMeta = callMetaMap[focused]
        val focusedState = getTelecomState(focused)
        val focusedDirection = focusedMeta?.initialDirection ?: resolveDirection(focused, focusedState)
        val focusedMappedState = mapTelecomState(focusedState, focusedDirection)
        val isHd = com.ipdial.service.CallAudioQualityHelper.isTelecomHdAudio(focused.details) ||
            (focusedMeta?.wasHdAudio == true)
        val lineLabel = focusedMeta?.initialLineLabel
            ?.takeIf { it.isNotBlank() }
            ?: SimPhoneAccountHelper.resolveLabelForHandle(ctx, focused.details?.accountHandle)

        val displayTitle = if (inConference) {
            "Conference (${deduped.size.coerceAtLeast(2)})"
        } else {
            resolveCallDisplayName(ctx, focused)
        }
        val displayUri = if (inConference) {
            deduped.joinToString(", ") { it.displayName }
        } else {
            extractNumber(focused).ifBlank { focusedMeta?.initialNumber.orEmpty() }
        }

        val earliestStart = callMetaMap.values.minOfOrNull { it.startedAtMs }
            ?: focusedMeta?.startedAtMs
            ?: System.currentTimeMillis()

        val builtSession = CallSession(
            callId = focusedMeta?.callId ?: System.identityHashCode(focused),
            accountId = focused.details?.accountHandle?.id ?: "sim",
            remoteUri = displayUri,
            remoteDisplayName = displayTitle,
            direction = focusedDirection,
            state = focusedMappedState,
            isOnHold = focusedState == Call.STATE_HOLDING,
            isMuted = isMuted,
            isSpeaker = _audioDeviceMode.value == AudioDeviceMode.SPEAKER,
            negotiatedCodec = if (isHd) "HD Voice (VoLTE)" else focusedMeta?.negotiatedCodec,
            callLogId = focusedMeta?.callLogId ?: UUID.randomUUID().toString(),
            startedAtMs = earliestStart,
            transport = CallTransport.SIM,
            lineLabel = lineLabel,
            isHdAudio = isHd
        )
        _callSession.value = builtSession
        return builtSession
    }

    private fun handleStateUpdate(ctx: Context, call: Call, telecomState: Int) {
        val meta = callMetaMap[call]
        val direction = meta?.initialDirection ?: resolveDirection(call, telecomState)
        val isHd = com.ipdial.service.CallAudioQualityHelper.isTelecomHdAudio(call.details)
        if (meta != null && isHd) {
            meta.wasHdAudio = true
            meta.negotiatedCodec = "HD Voice (VoLTE)"
        }

        when (telecomState) {
            Call.STATE_ACTIVE -> {
                if (meta != null) {
                    meta.wasConfirmed = true
                    if (meta.confirmedAtMs == 0L) meta.confirmedAtMs = System.currentTimeMillis()
                }
                if (activeCallStartTime == 0L) {
                    activeCallStartTime = System.currentTimeMillis()
                }
            }
            Call.STATE_RINGING,
            Call.STATE_DIALING,
            Call.STATE_CONNECTING -> {
                if (call !== activeCall && telecomState != Call.STATE_HOLDING) {
                    activeCall = call
                }
            }
        }

        val updated = rebuildMultiCallState(ctx) ?: return

        when (telecomState) {
            Call.STATE_RINGING -> {
                _pendingAccountSelection.value = null
                getOrCreateWakeLockManager(ctx).acquireWakeLockForIncoming()
                ringtonePlayer?.playRingtone()
                if (IncomingCallPresentationHelper.shouldPresentIncomingOverLockScreen(AppState.isForeground, ctx)) {
                    showCallNotificationStatic(ctx, updated.remoteDisplayName, updated.callId)
                }
                IncomingCallPresentationHelper.launchCallActivityIfPolicyAllows(ctx, updated)
            }
            Call.STATE_SELECT_PHONE_ACCOUNT -> {
                ringtonePlayer?.stopRingtone()
                handleSelectPhoneAccountState(ctx, call, updated)
            }
            Call.STATE_NEW,
            Call.STATE_PULLING_CALL -> {
                if (direction == CallDirection.OUTGOING) {
                    ringtonePlayer?.stopRingtone()
                    presentOutgoingOrActiveCall(ctx, updated)
                }
            }
            Call.STATE_DIALING,
            Call.STATE_CONNECTING -> {
                _pendingAccountSelection.value = null
                ringtonePlayer?.stopRingtone()
                presentOutgoingOrActiveCall(ctx, updated)
            }
            Call.STATE_ACTIVE -> {
                _pendingAccountSelection.value = null
                ringtonePlayer?.stopRingtone()
                if (meta != null && !meta.vibrated) {
                    meta.vibrated = true
                    triggerConnectVibrationIfEnabled(ctx)
                }
                applyAudioLabToSimCall(ctx, lastAppliedSimRoute ?: resolveSimOutputRoute(null, ctx), forceVolume = false)
                presentOutgoingOrActiveCall(ctx, updated)
            }
            Call.STATE_HOLDING -> {
                ringtonePlayer?.stopRingtone()
                showCallNotificationStatic(ctx, updated.remoteDisplayName, updated.callId)
            }
            Call.STATE_DISCONNECTED,
            Call.STATE_DISCONNECTING -> {
                if (meta != null && call.parent == null && !isTelecomConferenceCall(call)) {
                    val number = extractNumber(call).ifBlank { meta.initialNumber }
                    val display = meta.resolvedContactName
                        ?: call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
                        ?: number
                    val logSession = updated.copy(
                        callId = meta.callId,
                        remoteUri = number,
                        remoteDisplayName = display,
                        direction = meta.initialDirection,
                        callLogId = meta.callLogId,
                        startedAtMs = meta.startedAtMs,
                        lineLabel = meta.initialLineLabel,
                        isHdAudio = meta.wasHdAudio
                    )
                    persistCallLogIfNeeded(ctx, logSession, call, meta)
                }
                unregisterAndDropCall(call)
                callMetaMap.remove(call)

                val remaining = trackedCalls.filter {
                    getTelecomState(it).let { st -> st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING }
                }
                if (remaining.isNotEmpty()) {
                    if (activeCall === call || activeCall == null) {
                        activeCall = remaining.firstOrNull { getTelecomState(it) == Call.STATE_ACTIVE }
                            ?: remaining.first()
                    }
                    rebuildMultiCallState(ctx)?.let { nextSession ->
                        showCallNotificationStatic(ctx, nextSession.remoteDisplayName, nextSession.callId)
                        updateWakeLocks(ctx, nextSession, _audioDeviceMode.value)
                    }
                } else {
                    _pendingAccountSelection.value = null
                    ringtonePlayer?.stopRingtone()
                    wakeLockManager?.releaseWakeLock()
                    cancelIncomingNotification(ctx)
                    CallPresentationTracker.onCallEndedCleanup(CallPresentationTracker.callKeyFor(updated))
                    activeCallStartTime = 0L
                    _multiCallState.value = MultiCallState()
                    val disconnectedCallId = updated.callId
                    scope.launch {
                        delay(220)
                        if (trackedCalls.isEmpty() && _callSession.value?.callId == disconnectedCallId) {
                            _callSession.value = null
                            activeCall = null
                        }
                    }
                }
                return
            }
        }
        updateWakeLocks(ctx, updated, _audioDeviceMode.value)
    }

    private fun presentOutgoingOrActiveCall(ctx: Context, session: CallSession) {
        IncomingCallPresentationHelper.launchCallActivityIfPolicyAllows(ctx, session)
        showCallNotificationStatic(
            context = ctx,
            callerName = session.remoteDisplayName,
            callId = session.callId
        )
    }

    private fun handleSelectPhoneAccountState(ctx: Context, call: Call, session: CallSession) {
        val now = System.currentTimeMillis()
        val recentPendingHandle = pendingOutgoingHandle?.takeIf {
            (now - pendingOutgoingAtMs) in 0L..10_000L
        }
        if (recentPendingHandle != null) {
            pendingOutgoingHandle = null
            pendingOutgoingAtMs = 0L
            selectPhoneAccount(recentPendingHandle)
            presentOutgoingOrActiveCall(ctx, session)
            return
        }

        val detailHandle = call.details?.accountHandle?.takeIf {
            it.componentName?.packageName != ctx.packageName
        }
        if (detailHandle != null) {
            selectPhoneAccount(detailHandle)
            presentOutgoingOrActiveCall(ctx, session)
            return
        }

        val sims = try {
            SimPhoneAccountHelper.getAvailableSimLines(ctx)
        } catch (_: Throwable) {
            emptyList()
        }
        val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        val systemDefaultHandle = try {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    ctx,
                    android.Manifest.permission.READ_PHONE_STATE
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                tm?.getDefaultOutgoingPhoneAccount(PhoneAccount.SCHEME_TEL)?.takeIf { defHandle ->
                    sims.any { it.handle == defHandle }
                }
            } else null
        } catch (_: Throwable) {
            null
        }

        val autoHandle = when {
            systemDefaultHandle != null -> systemDefaultHandle
            sims.size == 1 -> sims.single().handle
            else -> null
        }
        if (autoHandle != null) {
            selectPhoneAccount(autoHandle)
            presentOutgoingOrActiveCall(ctx, session)
            return
        }

        if (sims.isNotEmpty()) {
            _pendingAccountSelection.value = PendingSimSelection(
                callId = session.callId,
                number = session.remoteUri,
                displayName = session.remoteDisplayName,
                simLines = sims
            )
            val uiShown = IncomingCallPresentationHelper.launchActiveCallUi(
                context = ctx,
                session = session
            )
            if (uiShown) {
                CallPresentationTracker.markUiLaunchedForCall(session)
            }
            showCallNotificationStatic(ctx, session.remoteDisplayName, session.callId)
        } else {
            presentOutgoingOrActiveCall(ctx, session)
        }
    }

    private fun getOrCreateWakeLockManager(ctx: Context): SipWakeLockManager {
        return wakeLockManager ?: synchronized(this) {
            wakeLockManager ?: SipWakeLockManager(ctx.applicationContext).also { wakeLockManager = it }
        }
    }

    private fun updateWakeLocks(
        ctx: Context,
        session: CallSession?,
        audioMode: AudioDeviceMode = _audioDeviceMode.value
    ) {
        val wl = getOrCreateWakeLockManager(ctx)
        if (session == null || session.state == CallState.DISCONNECTED) {
            wl.releaseWakeLock()
            return
        }
        when (session.state) {
            CallState.INCOMING, CallState.EARLY -> {
                wl.acquireWakeLockForIncoming()
                wl.acquireWakeLock()
                wl.releaseProximityWakeLock()
            }
            CallState.CALLING, CallState.CONNECTING, CallState.CONFIRMED -> {
                wl.acquireWakeLock()
                if (shouldAcquireProximityWakeLock(session, audioMode, AppState.disableProximitySensor)) {
                    wl.acquireProximityWakeLock()
                } else {
                    wl.releaseProximityWakeLock()
                }
            }
            CallState.DISCONNECTED,
            CallState.IDLE -> {
                wl.releaseWakeLock()
            }
        }
    }

    internal fun shouldAcquireProximityWakeLock(
        session: CallSession?,
        audioMode: AudioDeviceMode,
        disableProximitySensor: Boolean
    ): Boolean {
        if (session == null || disableProximitySensor || session.isOnHold) return false
        return audioMode == AudioDeviceMode.EARPIECE && (
            session.state == CallState.CALLING ||
                session.state == CallState.CONNECTING ||
                session.state == CallState.CONFIRMED
            )
    }

    private fun persistCallLogIfNeeded(ctx: Context, session: CallSession, call: Call, meta: SimCallMeta) {
        if (UssdHelper.isUssdCode(session.remoteUri)) return
        if (meta.loggedCallLogId == session.callLogId) return
        meta.loggedCallLogId = session.callLogId

        val durationSec = if (meta.confirmedAtMs > 0L) {
            ((System.currentTimeMillis() - meta.confirmedAtMs) / 1000L).coerceAtLeast(0L)
        } else {
            0L
        }
        val missed = !meta.wasConfirmed && session.direction == CallDirection.INCOMING
        val cause = call.details?.disconnectCause
        val entry = CallLogEntry(
            id = session.callLogId,
            accountId = session.accountId,
            remoteUri = session.remoteUri,
            remoteDisplayName = session.remoteDisplayName,
            direction = session.direction,
            missed = missed,
            timestampMs = session.startedAtMs,
            durationSeconds = durationSec,
            disconnectCode = cause?.code,
            disconnectReason = cause?.reason?.toString(),
            transport = CallTransport.SIM,
            lineLabel = session.lineLabel.ifBlank { "SIM" },
            isHdAudio = meta.wasHdAudio || session.isHdAudio
        )

        scope.launch {
            try {
                CallLogRepository.getInstance(ctx).insert(entry)
                if (missed) {
                    showMissedCallNotification(ctx, session.remoteDisplayName, session.remoteUri)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to persist SIM call log: ${e.message}")
            }
        }
    }

    fun answerCall() {
        ringtonePlayer?.stopRingtone()
        try {
            val target = trackedCalls.firstOrNull { getTelecomState(it) == Call.STATE_RINGING } ?: activeCall
            target?.answer(VideoProfile.STATE_AUDIO_ONLY)
        } catch (e: Exception) {
            Log.e(TAG, "answerCall failed: ${e.message}")
        }
    }

    fun hangup() {
        ringtonePlayer?.stopRingtone()
        val live = trackedCalls.filter {
            getTelecomState(it).let { st -> st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING }
        }
        if (live.isEmpty() && activeCall == null) {
            cancelPendingOutgoingPreview()
            return
        }
        // If user hits main Hangup inside an active conference, disconnect the conference.
        val confCall = live.firstOrNull { isTelecomConferenceCall(it) }
        val target = confCall ?: activeCall ?: live.firstOrNull() ?: return
        val state = getTelecomState(target)
        try {
            if (state == Call.STATE_RINGING) {
                target.reject(false, null)
            } else {
                target.disconnect()
            }
        } catch (e: Exception) {
            Log.e(TAG, "hangup failed: ${e.message}")
        }
    }

    fun forceClear() {
        _pendingAccountSelection.value = null
        ringtonePlayer?.stopRingtone()
        wakeLockManager?.releaseWakeLock()
        appContext?.let { cancelIncomingNotification(it) }
        CallPresentationTracker.onCallEndedCleanup()
        activeCallStartTime = 0L
        trackedCalls.toList().forEach { unregisterAndDropCall(it) }
        callMetaMap.clear()
        childResolvedNames.clear()
        _multiCallState.value = MultiCallState()
        _callSession.value = null
        activeCall = null
    }

    fun toggleMute() {
        val nextMuted = !(_callSession.value?.isMuted ?: false)
        try {
            @Suppress("DEPRECATION")
            inCallService?.setMuted(nextMuted)
            _callSession.value = _callSession.value?.copy(isMuted = nextMuted)
            _multiCallState.value = _multiCallState.value.copy(
                participants = _multiCallState.value.participants.map { it.copy(isMuted = nextMuted) }
            )
        } catch (e: Exception) {
            Log.e(TAG, "toggleMute failed: ${e.message}")
        }
    }

    fun toggleHold() {
        val call = activeCall ?: trackedCalls.firstOrNull() ?: return
        val state = getTelecomState(call)
        try {
            if (state == Call.STATE_HOLDING) {
                call.unhold()
            } else {
                call.hold()
            }
        } catch (e: Exception) {
            Log.e(TAG, "toggleHold failed: ${e.message}")
        }
    }

    fun toggleSpeaker() {
        val currentlySpeaker = _audioDeviceMode.value == AudioDeviceMode.SPEAKER
        val targetRoute = if (currentlySpeaker) CallAudioState.ROUTE_EARPIECE else CallAudioState.ROUTE_SPEAKER
        setTelecomAudioRoute(targetRoute, if (currentlySpeaker) AudioDeviceMode.EARPIECE else AudioDeviceMode.SPEAKER)
    }

    fun cycleAudioDevice() {
        val btSupported = (supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH) != 0
        val current = _audioDeviceMode.value
        val next = when (current) {
            AudioDeviceMode.EARPIECE -> AudioDeviceMode.SPEAKER
            AudioDeviceMode.SPEAKER -> if (btSupported) AudioDeviceMode.BLUETOOTH else AudioDeviceMode.EARPIECE
            AudioDeviceMode.BLUETOOTH -> AudioDeviceMode.EARPIECE
        }
        val targetRoute = when (next) {
            AudioDeviceMode.SPEAKER -> CallAudioState.ROUTE_SPEAKER
            AudioDeviceMode.BLUETOOTH -> CallAudioState.ROUTE_BLUETOOTH
            AudioDeviceMode.EARPIECE -> CallAudioState.ROUTE_EARPIECE
        }
        setTelecomAudioRoute(targetRoute, next)
    }

    private fun setTelecomAudioRoute(route: Int, mode: AudioDeviceMode) {
        try {
            @Suppress("DEPRECATION")
            inCallService?.setAudioRoute(route)
            _audioDeviceMode.value = mode
            val updated = _callSession.value?.copy(isSpeaker = mode == AudioDeviceMode.SPEAKER)
            _callSession.value = updated
            appContext?.let { ctx ->
                updateWakeLocks(ctx, updated, mode)
                val targetAudioLabRoute = when (mode) {
                    AudioDeviceMode.BLUETOOTH -> AudioOutputRoute.BLUETOOTH
                    AudioDeviceMode.SPEAKER -> AudioOutputRoute.SPEAKER
                    AudioDeviceMode.EARPIECE -> resolveSimOutputRoute(null, ctx)
                }
                lastAppliedSimRoute = targetAudioLabRoute
                manualVolumeAdjustedInCall = false
                if (updated?.state == CallState.CONFIRMED) {
                    applyAudioLabToSimCall(ctx, targetAudioLabRoute, forceVolume = false)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "setTelecomAudioRoute($route) failed: ${e.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveSimOutputRoute(audioState: CallAudioState?, ctx: Context): AudioOutputRoute {
        val routeFlags = audioState?.route
        if (routeFlags != null) {
            if ((routeFlags and CallAudioState.ROUTE_BLUETOOTH) != 0) return AudioOutputRoute.BLUETOOTH
            if ((routeFlags and CallAudioState.ROUTE_SPEAKER) != 0) return AudioOutputRoute.SPEAKER
            if ((routeFlags and CallAudioState.ROUTE_WIRED_HEADSET) != 0) return AudioOutputRoute.HEADPHONES
        }
        return when (_audioDeviceMode.value) {
            AudioDeviceMode.BLUETOOTH -> AudioOutputRoute.BLUETOOTH
            AudioDeviceMode.SPEAKER -> AudioOutputRoute.SPEAKER
            AudioDeviceMode.EARPIECE -> {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                val hasWired = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && am != null) {
                    am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { dev ->
                        dev.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            dev.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            dev.type == android.media.AudioDeviceInfo.TYPE_USB_HEADSET
                    }
                } else {
                    try { am?.isWiredHeadsetOn == true } catch (_: Throwable) { false }
                }
                if (hasWired) AudioOutputRoute.HEADPHONES else AudioOutputRoute.EARPIECE
            }
        }
    }

    private fun applyAudioLabToSimCall(ctx: Context, route: AudioOutputRoute, forceVolume: Boolean) {
        lastAppliedSimRoute = route
        applySimMicAudioHints(ctx)
        if (manualVolumeAdjustedInCall && !forceVolume) return

        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val settings = audioLabSettings
        val routeDb = settings.dbForRoute(route)
        val stream = if (route == AudioOutputRoute.BLUETOOTH) {
            @Suppress("DEPRECATION")
            val scoOn = try { am.isBluetoothScoOn } catch (_: Throwable) { false }
            if (scoOn) 6 else AudioManager.STREAM_VOICE_CALL
        } else {
            AudioManager.STREAM_VOICE_CALL
        }
        try {
            val maxVol = am.getStreamMaxVolume(stream).coerceAtLeast(1)
            val minVol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { am.getStreamMinVolume(stream) }.getOrDefault(0)
            } else 0
            val target = AudioLabMath.simRouteDbToStreamIndex(routeDb, minVol, maxVol)
            am.setStreamVolume(stream, target, 0)
            if (stream != AudioManager.STREAM_VOICE_CALL) {
                val vcMax = am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
                val vcMin = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching { am.getStreamMinVolume(AudioManager.STREAM_VOICE_CALL) }.getOrDefault(0)
                } else 0
                am.setStreamVolume(
                    AudioManager.STREAM_VOICE_CALL,
                    AudioLabMath.simRouteDbToStreamIndex(routeDb, vcMin, vcMax),
                    0
                )
            }
            Log.d(TAG, "Applied Audio Lab to SIM call: route=$route db=$routeDb target=$target/$maxVol")
        } catch (t: Throwable) {
            Log.w(TAG, "applyAudioLabToSimCall failed: ${t.message}")
        }
    }

    private fun applySimMicAudioHints(ctx: Context) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            val ns = if (simNsEnabled) "on" else "off"
            val aec = if (simEcEnabled) "on" else "off"
            val agc = if (simAgcEnabled) "on" else "off"
            val boost = if (audioLabSettings.micGainDb >= 3) "high" else "normal"
            am.setParameters("noise_suppression=$ns;aec=$aec;agc=$agc;mic_gain_mode=$boost")
        }
    }

    fun sendDtmf(digit: Char) {
        val call = activeCall ?: trackedCalls.firstOrNull() ?: return
        try {
            call.playDtmfTone(digit)
            scope.launch {
                delay(180)
                try {
                    call.stopDtmfTone()
                } catch (_: Throwable) {}
            }
        } catch (e: Exception) {
            Log.e(TAG, "sendDtmf($digit) failed: ${e.message}")
        }
    }

    fun silenceRinger() {
        ringtonePlayer?.stopRingtone()
    }

    private fun triggerConnectVibrationIfEnabled(ctx: Context) {
        scope.launch {
            try {
                val repo = AccountRepository(ctx)
                val vibrate = repo.globalVibrate.first()
                val dnd = repo.dndEnabled.first()
                if (!vibrate || dnd) return@launch

                val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                } ?: return@launch
                if (!vibrator.hasVibrator()) return@launch
                val effect = VibrationEffect.createOneShot(120L, VibrationEffect.DEFAULT_AMPLITUDE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    vibrator.vibrate(
                        effect,
                        VibrationAttributes.createForUsage(VibrationAttributes.USAGE_COMMUNICATION_REQUEST)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(effect)
                }
            } catch (_: Throwable) {}
        }
    }

    private fun getTelecomState(call: Call): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details?.state ?: @Suppress("DEPRECATION") call.state
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
    }

    private fun resolveDirection(call: Call, state: Int): CallDirection {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (call.details?.callDirection) {
                Call.Details.DIRECTION_INCOMING -> return CallDirection.INCOMING
                Call.Details.DIRECTION_OUTGOING -> return CallDirection.OUTGOING
            }
        }
        return if (state == Call.STATE_RINGING) CallDirection.INCOMING else CallDirection.OUTGOING
    }

    private fun extractNumber(call: Call): String {
        val handle = call.details?.handle ?: return ""
        val raw = handle.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: handle.toString()
        return android.net.Uri.decode(raw)
    }

    private fun mapTelecomState(state: Int, direction: CallDirection): CallState {
        return when (state) {
            Call.STATE_RINGING -> CallState.INCOMING
            Call.STATE_DIALING,
            Call.STATE_SELECT_PHONE_ACCOUNT -> CallState.CALLING
            Call.STATE_CONNECTING -> CallState.CONNECTING
            Call.STATE_ACTIVE,
            Call.STATE_HOLDING -> CallState.CONFIRMED
            Call.STATE_DISCONNECTED,
            Call.STATE_DISCONNECTING -> CallState.DISCONNECTED
            else -> if (direction == CallDirection.INCOMING) CallState.INCOMING else CallState.CALLING
        }
    }
}
