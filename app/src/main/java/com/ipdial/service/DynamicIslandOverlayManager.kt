package com.ipdial.service

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ipdial.AppState
import com.ipdial.data.model.AudioDeviceMode
import com.ipdial.data.model.CallDirection
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallState
import com.ipdial.data.model.CallTransport
import com.ipdial.data.model.DynamicIslandPolicy
import com.ipdial.data.model.DynamicIslandSettings
import com.ipdial.data.repository.AccountRepository
import com.ipdial.data.repository.ContactsRepository
import com.ipdial.service.sim.SimCallManager
import com.ipdial.ui.components.DynamicIslandPill
import com.ipdial.ui.screens.cleanDisplayName
import com.ipdial.ui.theme.IPDialTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Manages the system-wide Dynamic Island floating pill overlay (`TYPE_APPLICATION_OVERLAY`)
 * across both SIP and cellular SIM calls, plus interactive live preview over other apps.
 */
object DynamicIslandOverlayManager {

    private const val TAG = "DynamicIslandOverlay"

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())

    @Volatile
    private var initialized = false
    private lateinit var appContext: Context
    private lateinit var accountRepo: AccountRepository
    private lateinit var contactsRepo: ContactsRepository
    private var windowManager: WindowManager? = null

    private var overlayView: ComposeView? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val _settings = MutableStateFlow(DynamicIslandSettings())
    private val _activeSession = MutableStateFlow<CallSession?>(null)
    private val _resolvedName = MutableStateFlow("")
    private val _expanded = MutableStateFlow(false)
    private val _isPreviewActive = MutableStateFlow(false)
    val isPreviewActive: StateFlow<Boolean> = _isPreviewActive.asStateFlow()

    private val _previewMuted = MutableStateFlow(false)
    private val _previewSpeaker = MutableStateFlow(false)
    private val _previewDurationSec = MutableStateFlow(14L)
    private var previewJob: Job? = null
    private var contactLookupJob: Job? = null
    private var lastLookedUpUri: String? = null
    private var lastAppliedSettings: DynamicIslandSettings? = null

    fun hasOverlayPermission(context: Context): Boolean {
        return try {
            Settings.canDrawOverlays(context)
        } catch (_: Throwable) {
            false
        }
    }

    fun createOverlayPermissionIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        appContext = context.applicationContext
        accountRepo = AccountRepository(appContext)
        contactsRepo = ContactsRepository(appContext)
        windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager

        scope.launch {
            accountRepo.dynamicIslandSettings.collect { settings ->
                _settings.value = settings
                syncOverlay()
            }
        }

        scope.launch {
            combine(
                SipEngine.callSession,
                SimCallManager.callSession,
                AppState.visibilityTick,
                _isPreviewActive,
                _previewDurationSec
            ) { sip, sim, _, previewActive, previewDur ->
                val liveSip = sip?.takeIf { DynamicIslandPolicy.isSessionActive(it) }
                val liveSim = sim?.takeIf { DynamicIslandPolicy.isSessionActive(it) }
                val chosen = liveSip ?: liveSim
                if (chosen != null) {
                    chosen
                } else if (previewActive) {
                    buildPreviewSession(previewDur)
                } else {
                    null
                }
            }.collect { session ->
                _activeSession.value = session
                resolveContactNameIfNeeded(session)
                syncOverlay()
            }
        }
    }

    fun onPermissionChanged() {
        if (!initialized) return
        syncOverlay()
    }

    fun startLivePreview(durationMs: Long = 10_000L) {
        if (!initialized || !hasOverlayPermission(appContext)) return
        previewJob?.cancel()
        _previewMuted.value = false
        _previewSpeaker.value = false
        _previewDurationSec.value = 14L
        _expanded.value = false
        _isPreviewActive.value = true
        syncOverlay()
        previewJob = scope.launch {
            val started = System.currentTimeMillis()
            while (System.currentTimeMillis() - started < durationMs && _isPreviewActive.value) {
                delay(1000L)
                _previewDurationSec.value += 1L
            }
            _isPreviewActive.value = false
            syncOverlay()
        }
    }

    fun stopLivePreview() {
        previewJob?.cancel()
        previewJob = null
        _isPreviewActive.value = false
        syncOverlay()
    }

    private fun buildPreviewSession(durationSec: Long): CallSession {
        return CallSession(
            callId = -99,
            accountId = "preview",
            remoteUri = "+880 1711-000000",
            remoteDisplayName = "DualCalling Preview",
            direction = CallDirection.OUTGOING,
            state = CallState.CONFIRMED,
            durationSeconds = durationSec,
            isMuted = _previewMuted.value,
            isSpeaker = _previewSpeaker.value,
            transport = CallTransport.SIP,
            lineLabel = "HD SIP"
        )
    }

    private fun resolveContactNameIfNeeded(session: CallSession?) {
        if (session == null) {
            lastLookedUpUri = null
            _resolvedName.value = ""
            return
        }
        val cleanDefault = cleanDisplayName(session.remoteDisplayName, session.remoteUri)
        _resolvedName.value = cleanDefault
        val uri = session.remoteUri.trim()
        if (uri.isBlank() || uri == lastLookedUpUri || session.callId == -99) return
        lastLookedUpUri = uri
        contactLookupJob?.cancel()
        contactLookupJob = scope.launch(Dispatchers.IO) {
            val contact = runCatching { contactsRepo.lookupDeviceContactByNumber(uri) }.getOrNull()
            if (contact != null && contact.name.isNotBlank() && _activeSession.value?.callId == session.callId) {
                _resolvedName.value = contact.name
            }
        }
    }

    private fun syncOverlay() {
        if (!initialized) return
        val settings = _settings.value
        val session = _activeSession.value
        val shouldShow = DynamicIslandPolicy.shouldShowOverlay(
            settings = settings,
            hasOverlayPermission = hasOverlayPermission(appContext),
            session = session,
            isMainActivityForeground = AppState.isMainActivityForeground,
            isCallActivityForeground = AppState.isCallActivityForeground,
            isPreviewActive = _isPreviewActive.value
        )

        if (!shouldShow) {
            _expanded.value = false
            detachOverlay()
            return
        }

        if (overlayView == null) {
            attachOverlay(settings)
        } else if (lastAppliedSettings != settings) {
            updateOverlayPosition(settings)
        }
    }

    private fun attachOverlay(settings: DynamicIslandSettings) {
        val wm = windowManager ?: return
        if (overlayView != null) return

        val density = appContext.resources.displayMetrics.density
        val screenWidthPx = appContext.resources.displayMetrics.widthPixels

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = (settings.offsetXFraction * screenWidthPx).roundToInt()
            y = ((settings.topMarginDp + settings.offsetYDp) * density).roundToInt()
        }

        val owner = OverlayLifecycleOwner()
        owner.onCreate()
        owner.onStart()
        owner.onResume()

        val view = ComposeView(appContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                val liveSettings by _settings.collectAsState()
                val liveSession by _activeSession.collectAsState()
                val liveName by _resolvedName.collectAsState()
                val expanded by _expanded.collectAsState()
                val previewMode by _isPreviewActive.collectAsState()
                val previewMuted by _previewMuted.collectAsState()
                val previewSpeaker by _previewSpeaker.collectAsState()
                val simAudioMode by SimCallManager.audioDeviceMode.collectAsState()

                val themeMode = AppState.cachedThemeMode ?: com.ipdial.data.model.ThemeMode.System
                val fontMult = AppState.cachedFontMultiplier ?: 1.0f

                val sessionToRender = liveSession?.let { s ->
                    if (s.callId == -99) {
                        s.copy(isMuted = previewMuted, isSpeaker = previewSpeaker)
                    } else {
                        s
                    }
                } ?: return@setContent

                val effectiveAudioMode = when {
                    sessionToRender.callId == -99 -> {
                        if (previewSpeaker) AudioDeviceMode.SPEAKER else AudioDeviceMode.EARPIECE
                    }
                    sessionToRender.transport == CallTransport.SIM -> simAudioMode
                    sessionToRender.isSpeaker -> AudioDeviceMode.SPEAKER
                    else -> AudioDeviceMode.EARPIECE
                }

                IPDialTheme(themeMode = themeMode, fontMultiplier = fontMult) {
                    DynamicIslandPill(
                        session = sessionToRender,
                        settings = liveSettings,
                        resolvedName = liveName,
                        audioDeviceMode = effectiveAudioMode,
                        expanded = expanded,
                        isPreview = previewMode && sessionToRender.callId == -99,
                        onToggleExpand = { _expanded.value = !_expanded.value },
                        onOpenCallUi = { handleOpenCallUi(sessionToRender) },
                        onAnswer = { handleAnswer(sessionToRender) },
                        onDeclineOrEnd = { handleDeclineOrEnd(sessionToRender) },
                        onToggleMute = { handleToggleMute(sessionToRender) },
                        onToggleSpeaker = { handleToggleSpeaker(sessionToRender) },
                        onDragDelta = { dx, dy -> handleDragDelta(dx, dy) },
                        onDragEnd = { persistDraggedOffset() }
                    )
                }
            }
        }

        try {
            wm.addView(view, params)
            overlayView = view
            overlayLifecycleOwner = owner
            layoutParams = params
            lastAppliedSettings = settings
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to attach Dynamic Island overlay: ${e.message}", e)
            owner.onDestroy()
        }
    }

    private fun updateOverlayPosition(settings: DynamicIslandSettings) {
        val wm = windowManager ?: return
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val density = appContext.resources.displayMetrics.density
        val screenWidthPx = appContext.resources.displayMetrics.widthPixels

        params.x = (settings.offsetXFraction * screenWidthPx).roundToInt()
        params.y = ((settings.topMarginDp + settings.offsetYDp) * density).roundToInt()
        lastAppliedSettings = settings
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun handleDragDelta(dx: Float, dy: Float) {
        val wm = windowManager ?: return
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val density = appContext.resources.displayMetrics.density
        val screenWidthPx = appContext.resources.displayMetrics.widthPixels.coerceAtLeast(1)

        val maxOffsetX = (screenWidthPx * DynamicIslandPolicy.MAX_OFFSET_X_FRACTION).roundToInt()
        val minOffsetY = ((_settings.value.topMarginDp + DynamicIslandPolicy.MIN_OFFSET_Y_DP) * density).roundToInt()
        val maxOffsetY = ((_settings.value.topMarginDp + DynamicIslandPolicy.MAX_OFFSET_Y_DP) * density).roundToInt()

        params.x = (params.x + dx.roundToInt()).coerceIn(-maxOffsetX, maxOffsetX)
        params.y = (params.y + dy.roundToInt()).coerceIn(minOffsetY, maxOffsetY)
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun persistDraggedOffset() {
        val params = layoutParams ?: return
        val density = appContext.resources.displayMetrics.density.coerceAtLeast(1f)
        val screenWidthPx = appContext.resources.displayMetrics.widthPixels.coerceAtLeast(1)

        val nextXFraction = (params.x.toFloat() / screenWidthPx.toFloat())
            .coerceIn(DynamicIslandPolicy.MIN_OFFSET_X_FRACTION, DynamicIslandPolicy.MAX_OFFSET_X_FRACTION)
        val totalYDps = (params.y / density).roundToInt()
        val nextOffsetY = (totalYDps - _settings.value.topMarginDp)
            .coerceIn(DynamicIslandPolicy.MIN_OFFSET_Y_DP, DynamicIslandPolicy.MAX_OFFSET_Y_DP)

        val updated = DynamicIslandPolicy.sanitize(
            _settings.value.copy(
                offsetXFraction = nextXFraction,
                offsetYDp = nextOffsetY
            )
        )
        _settings.value = updated
        lastAppliedSettings = updated
        scope.launch(Dispatchers.IO) {
            accountRepo.saveDynamicIslandSettings(updated)
        }
    }

    private fun detachOverlay() {
        val wm = windowManager
        val view = overlayView
        val owner = overlayLifecycleOwner
        overlayView = null
        overlayLifecycleOwner = null
        layoutParams = null
        lastAppliedSettings = null

        if (view != null && wm != null) {
            runCatching { wm.removeViewImmediate(view) }
        }
        if (owner != null) {
            runCatching {
                owner.onPause()
                owner.onStop()
                owner.onDestroy()
            }
        }
    }

    private fun handleOpenCallUi(session: CallSession) {
        if (session.callId == -99) {
            stopLivePreview()
            return
        }
        IncomingCallPresentationHelper.launchActiveCallUi(appContext, session)
    }

    private fun handleAnswer(session: CallSession) {
        if (session.callId == -99) return
        if (session.transport == CallTransport.SIM) {
            SimCallManager.answerCall()
        } else {
            SipEngine.answerCall(session.callId)
        }
    }

    private fun handleDeclineOrEnd(session: CallSession) {
        if (session.callId == -99) {
            stopLivePreview()
            return
        }
        if (session.transport == CallTransport.SIM) {
            SimCallManager.hangup()
        } else {
            val cause = CallHangupResolver.resolveDisconnectCause(session)
            scope.launch(Dispatchers.IO) {
                SipEngine.hangupCall(session.callId)
                if (session.callId != -1) {
                    launch(Dispatchers.Main) {
                        SipConnectionService.disconnectCall(session.callId, cause)
                    }
                }
            }
        }
    }

    private fun handleToggleMute(session: CallSession) {
        if (session.callId == -99) {
            _previewMuted.value = !_previewMuted.value
            return
        }
        if (session.transport == CallTransport.SIM) {
            SimCallManager.toggleMute()
        } else {
            SipAudioController.setMute(!session.isMuted)
        }
    }

    private fun handleToggleSpeaker(session: CallSession) {
        if (session.callId == -99) {
            _previewSpeaker.value = !_previewSpeaker.value
            return
        }
        if (session.transport == CallTransport.SIM) {
            SimCallManager.toggleSpeaker()
        } else {
            val nextSpeaker = !session.isSpeaker
            SipAudioController.setSpeaker(nextSpeaker)
            if (nextSpeaker) {
                SipEngine.audioRouter?.routeAudioToSpeaker(true)
            } else {
                SipEngine.audioRouter?.routeAudioToEarpiece()
            }
        }
    }

    private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        override val viewModelStore: ViewModelStore = ViewModelStore()

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        fun onCreate() {
            savedStateController.performRestore(Bundle())
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        }

        fun onStart() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }

        fun onResume() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }

        fun onPause() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }

        fun onStop() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }

        fun onDestroy() {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            viewModelStore.clear()
        }
    }
}
