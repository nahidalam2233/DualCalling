package com.ipdial.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ipdial.data.model.AudioDeviceMode
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallState
import com.ipdial.data.model.CallingBorderStyle
import com.ipdial.data.model.CallingScreenLabSettings
import com.ipdial.data.model.CallingScreenLayout
import com.ipdial.data.model.CallingTimerStyle
import com.ipdial.ui.SipViewModel
import com.ipdial.ui.components.ContactAvatar
import com.ipdial.ui.screens.call.AddCallBottomSheet
import com.ipdial.ui.screens.call.CallControls
import com.ipdial.ui.screens.call.ConferenceParticipantsBottomSheet
import com.ipdial.ui.screens.call.HdAudioBadge
import com.ipdial.ui.screens.call.InCallDialpad
import com.ipdial.ui.screens.call.MultiCallConferenceStrip
import com.ipdial.ui.screens.call.PulsingStateLabel
import com.ipdial.ui.screens.call.formatDuration
import com.ipdial.ui.theme.EndRed
import com.ipdial.ui.theme.GlassCallBackdrop
import com.ipdial.ui.theme.GlassBlurredSurfaceBackdrop
import com.ipdial.ui.theme.GlassColoredButtonBackdrop
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import android.util.Log

@Composable
fun CallScreen(
    vm: SipViewModel,
    session: CallSession,
    initialShowDialpad: Boolean = false,
    dialpadRequestTick: Int = 0
) {
    val liveCallSession by vm.callSession.collectAsState()
    val isEndingCall by vm.isEndingCall.collectAsState()
    val activeSession = liveCallSession ?: session
    val glassMode = LocalGlassMode.current
    val isGlass = glassMode != GlassMode.None

    if (activeSession.state == CallState.DISCONNECTED || activeSession.state == CallState.IDLE) {
        Log.d("CallScreen", "Call ended banner shown briefly for callId=${activeSession.callId}")
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Main).changes.forEach { it.consume() }
                        }
                    }
                }
        ) {
            if (isGlass) {
                GlassCallBackdrop(mode = glassMode)
            } else {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            }
        }
        return
    }

    val accounts by vm.accounts.collectAsState()
    val contacts by vm.contacts.collectAsState()
    val audioDeviceMode by vm.audioDeviceMode.collectAsState()
    val fullScreenPhotoEnabled by vm.fullScreenContactPhoto.collectAsState()
    val callingLab by vm.callingScreenLabSettings.collectAsState()
    val multiCallState by vm.multiCallState.collectAsState()

    var showAddCallSheet by remember { mutableStateOf(false) }
    var showParticipantsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(multiCallState.participants.size, multiCallState.isConference) {
        if (multiCallState.participants.size < 2 && !multiCallState.isConference) {
            showParticipantsSheet = false
        }
    }

    val account = accounts.firstOrNull { it.id == activeSession.accountId }
    val simLabel = activeSession.lineLabel.ifBlank { account?.displayName ?: "" }

    // Contact matching logic using pre-computed index with contacts fallback
    val contact = remember(activeSession.remoteUri, contacts) {
        val cleanNumber = vm.cleanUri(activeSession.remoteUri)
        val cleanedSessionUriDigits = cleanNumber.filter { it.isDigit() }
        if (cleanedSessionUriDigits.length < 3) {
            null
        } else {
            vm.findContactByNumber(cleanNumber, contacts)
        }
    }
    var fallbackContact by remember(activeSession.remoteUri) { mutableStateOf<com.ipdial.data.model.Contact?>(null) }
    LaunchedEffect(activeSession.remoteUri, contact) {
        if (contact == null) {
            val cleanNumber = vm.cleanUri(activeSession.remoteUri)
            if (cleanNumber.count { it.isDigit() } >= 3) {
                fallbackContact = vm.lookupDeviceContact(cleanNumber)
            }
        } else {
            fallbackContact = null
        }
    }
    val resolvedContact = contact ?: fallbackContact
    val displayName = resolvedContact?.name ?: vm.cleanDisplayName(activeSession.remoteDisplayName, activeSession.remoteUri)

    // Resolve the contact's hi-res photo for full-screen mode off the main
    // thread. Full-screen is used only when the setting is ON and a photo
    // exists; otherwise we keep the normal avatar display.
    val context = LocalContext.current
    var fullScreenPhotoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    LaunchedEffect(resolvedContact?.id, resolvedContact?.photoUri, fullScreenPhotoEnabled) {
        fullScreenPhotoUri = if (resolvedContact != null && fullScreenPhotoEnabled) {
            withContext(Dispatchers.IO) {
                com.ipdial.util.ContactPhotoUtil.resolveFullScreenUri(context, resolvedContact.id, resolvedContact.photoUri)
            }
        } else null
    }
    val showFullScreenPhoto = fullScreenPhotoEnabled && fullScreenPhotoUri != null

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current

    var showDialpad by remember(activeSession.callId) { mutableStateOf(initialShowDialpad) }
    LaunchedEffect(activeSession.callId, activeSession.state, showDialpad) {
        hideSoftKeyboard(context, view, focusManager, keyboardController)
    }
    LaunchedEffect(dialpadRequestTick) {
        if (dialpadRequestTick > 0) {
            showDialpad = true
        }
    }

    val computeElapsed: () -> Long = {
        com.ipdial.service.CallPresentationPolicy.computeElapsedSeconds(
            activeCallStartTimeMs = com.ipdial.service.activeCallStartTime,
            nowMs = System.currentTimeMillis()
        )
    }
    var elapsedSeconds by remember(activeSession.callId) { mutableLongStateOf(computeElapsed()) }

    val isActive = activeSession.state == CallState.CONFIRMED
    val hdBadgeLabel = com.ipdial.service.CallAudioQualityHelper.hdBadgeText(activeSession)

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // Check for Bluetooth devices when call is active
    LaunchedEffect(isActive) {
        if (isActive) {
            vm.updateBluetoothAvailability()
        }
    }

    val isImmersiveBackdrop = !showFullScreenPhoto && !isGlass && callingLab.layout == CallingScreenLayout.IMMERSIVE
    val useLightStageForeground = showFullScreenPhoto || isImmersiveBackdrop
    val textColor = if (useLightStageForeground) Color.White else MaterialTheme.colorScheme.onBackground
    val subtitleColor = if (useLightStageForeground) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant

    // Call timer — synced to activeCallStartTime so reopening CallActivity or rotating keeps exact duration.
    LaunchedEffect(activeSession.callId) {
        while (liveCallSession?.state != CallState.CONFIRMED) {
            delay(200)
            if (liveCallSession == null) return@LaunchedEffect
        }
        var fallbackStartMs = com.ipdial.service.activeCallStartTime
        if (fallbackStartMs <= 0L) {
            fallbackStartMs = System.currentTimeMillis()
        }
        while (liveCallSession?.state == CallState.CONFIRMED) {
            val anchor = com.ipdial.service.activeCallStartTime.takeIf { it > 0L } ?: fallbackStartMs
            elapsedSeconds = com.ipdial.service.CallPresentationPolicy.computeElapsedSeconds(
                activeCallStartTimeMs = anchor,
                nowMs = System.currentTimeMillis()
            )
            delay(500)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Pointer-blocking background layer: prevents taps on empty areas from reaching
        // back layers behind the call overlay, and uses heavily frosted GlassCallBackdrop
        // in Glass themes so underlying UI is never sharply visible.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Main).changes.forEach { it.consume() }
                        }
                    }
                }
        ) {
            if (showFullScreenPhoto) {
                val photoTransition = rememberInfiniteTransition(label = "fullscreenPhotoZoom")
                val photoScale by photoTransition.animateFloat(
                    initialValue = 1.0f,
                    targetValue = 1.06f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 5000, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "photoScale"
                )

                coil.compose.AsyncImage(
                    model = fullScreenPhotoUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = photoScale, scaleY = photoScale)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.65f),
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Black.copy(alpha = 0.82f)
                                )
                            )
                        )
                )
            } else if (isGlass) {
                GlassCallBackdrop(mode = glassMode)
            } else if (isImmersiveBackdrop) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF0E1B24),
                                    Color(0xFF142B34),
                                    Color(0xFF0A1219)
                                )
                            )
                        )
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            }
        }
        if (isLandscape) {
            // ── Landscape: two-pane layout. Header left, DTMF keypad / call
            // controls + end-call right, so the keypad stays usable on short,
            // wide screens and tablets.
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.85f)
                        .fillMaxHeight()
                        .padding(start = 16.dp, end = 8.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CallHeader(
                        displayName = displayName,
                        number = vm.cleanUri(activeSession.remoteUri),
                        simLabel = simLabel,
                        hdBadgeLabel = hdBadgeLabel,
                        isActive = isActive,
                        isOnHold = activeSession.isOnHold,
                        state = activeSession.state,
                        elapsedSeconds = elapsedSeconds,
                        audioDeviceMode = audioDeviceMode,
                        contactPhotoUri = resolvedContact?.photoUri,
                        avatarName = displayName,
                        textColor = textColor,
                        subtitleColor = subtitleColor,
                        photoMode = useLightStageForeground,
                        compact = true,
                        callingLab = callingLab
                    )
                    if (multiCallState.participants.size >= 2 || multiCallState.isConference) {
                        Spacer(Modifier.height(10.dp))
                        MultiCallConferenceStrip(
                            multiCallState = multiCallState,
                            photoMode = useLightStageForeground,
                            onMerge = { vm.mergeConference() },
                            onSwap = { vm.swapCalls() },
                            onManage = { showParticipantsSheet = true }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1.15f)
                        .fillMaxHeight()
                        .padding(start = 4.dp, end = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.weight(1f))
                    AnimatedContent(targetState = showDialpad, label = "dialpad_toggle_landscape") { showDp ->
                        if (showDp) {
                            InCallDialpad(vm = vm) {
                                showDialpad = false
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (isActive) {
                                    ManualCallVolumeBar(
                                        session = activeSession,
                                        audioDeviceMode = audioDeviceMode,
                                        photoMode = showFullScreenPhoto
                                    )
                                }
                                CallControls(
                                    session = activeSession,
                                    isActive = isActive,
                                    onKeypad = { showDialpad = true },
                                    onMute = { vm.toggleMute() },
                                    onSpeaker = { vm.cycleAudioDevice() },
                                    onRecord = { vm.toggleRecording() },
                                    onHold = { vm.toggleHold() },
                                    multiCallState = multiCallState,
                                    onAddCall = { showAddCallSheet = true },
                                    onMergeConference = { vm.mergeConference() },
                                    onSwapCalls = { vm.swapCalls() },
                                    onManageConference = { showParticipantsSheet = true },
                                    audioDeviceMode = audioDeviceMode,
                                    photoMode = showFullScreenPhoto
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    // Pill-shaped end-call action remains prominent without dominating the screen.
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .testTag("end_call_button")
                            .width(160.dp)
                            .height(60.dp)
                            .then(
                                if (isGlass) Modifier else Modifier.clip(RoundedCornerShape(30.dp)).background(EndRed)
                            )
                    ) {
                        if (isGlass) {
                            GlassColoredButtonBackdrop(
                                color = EndRed,
                                shape = RoundedCornerShape(30.dp),
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(30.dp))
                                .clickableNoRipple {
                                    if (isEndingCall) vm.forceEndCall() else vm.hangup()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(24.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (isEndingCall) "Ending…" else "End call", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
        } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(40.dp))
            CallHeader(
                displayName = displayName,
                number = vm.cleanUri(activeSession.remoteUri),
                simLabel = simLabel,
                hdBadgeLabel = hdBadgeLabel,
                isActive = isActive,
                isOnHold = activeSession.isOnHold,
                state = activeSession.state,
                elapsedSeconds = elapsedSeconds,
                audioDeviceMode = audioDeviceMode,
                contactPhotoUri = resolvedContact?.photoUri,
                avatarName = displayName,
                textColor = textColor,
                subtitleColor = subtitleColor,
                photoMode = useLightStageForeground,
                callingLab = callingLab
            )

            if (multiCallState.participants.size >= 2 || multiCallState.isConference) {
                Spacer(Modifier.height(10.dp))
                MultiCallConferenceStrip(
                    multiCallState = multiCallState,
                    photoMode = useLightStageForeground,
                    onMerge = { vm.mergeConference() },
                    onSwap = { vm.swapCalls() },
                    onManage = { showParticipantsSheet = true }
                )
            }

            Spacer(Modifier.weight(1f))

            // ── Call controls ─────────────────────────────────────────────
            AnimatedContent(targetState = showDialpad, label = "dialpad_toggle") { showDp ->
                if (showDp) {
                    InCallDialpad(vm = vm) {
                        showDialpad = false
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (isActive) {
                            ManualCallVolumeBar(
                                session = activeSession,
                                audioDeviceMode = audioDeviceMode,
                                photoMode = showFullScreenPhoto
                            )
                        }
                        CallControls(
                            session = activeSession,
                            isActive = isActive,
                            onKeypad = { showDialpad = true },
                            onMute = { vm.toggleMute() },
                            onSpeaker = { vm.cycleAudioDevice() },
                            onRecord = { vm.toggleRecording() },
                            onHold = { vm.toggleHold() },
                            multiCallState = multiCallState,
                            onAddCall = { showAddCallSheet = true },
                            onMergeConference = { vm.mergeConference() },
                            onSwapCalls = { vm.swapCalls() },
                            onManageConference = { showParticipantsSheet = true },
                            audioDeviceMode = audioDeviceMode,
                            photoMode = showFullScreenPhoto
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Pill-shaped end-call action remains prominent without dominating the screen.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
                    .testTag("end_call_button")
                    .width(160.dp)
                    .height(60.dp)
                    .then(
                        if (isGlass) Modifier else Modifier.clip(RoundedCornerShape(30.dp)).background(EndRed)
                    )
            ) {
                if (isGlass) {
                    GlassColoredButtonBackdrop(
                        color = EndRed,
                        shape = RoundedCornerShape(30.dp),
                        modifier = Modifier.matchParentSize()
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(30.dp))
                        .clickableNoRipple {
                            if (isEndingCall) vm.forceEndCall() else vm.hangup()
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isEndingCall) "Ending…" else "End call", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        }

        if (showAddCallSheet) {
            AddCallBottomSheet(
                contacts = contacts,
                isConferenceActive = multiCallState.isConference,
                onDismiss = { showAddCallSheet = false },
                onPlaceAddCall = { number, name ->
                    showAddCallSheet = false
                    vm.addCallToConference(number, name)
                }
            )
        }

        if (showParticipantsSheet) {
            ConferenceParticipantsBottomSheet(
                multiCallState = multiCallState,
                onDismiss = { showParticipantsSheet = false },
                onAddCall = { showAddCallSheet = true },
                onMergeConference = { vm.mergeConference() },
                onSwapCalls = { vm.swapCalls() },
                onFocusParticipant = { vm.focusConferenceParticipant(it) },
                onSeparateParticipant = { vm.separateConferenceParticipant(it) },
                onDisconnectParticipant = { vm.disconnectConferenceParticipant(it) }
            )
        }
    }
}

@Composable
private fun CallHeader(
    displayName: String,
    number: String,
    simLabel: String,
    hdBadgeLabel: String? = null,
    isActive: Boolean,
    isOnHold: Boolean = false,
    state: CallState,
    elapsedSeconds: Long,
    audioDeviceMode: AudioDeviceMode,
    contactPhotoUri: android.net.Uri?,
    avatarName: String,
    textColor: Color,
    subtitleColor: Color,
    photoMode: Boolean = false,
    compact: Boolean = false,
    callingLab: CallingScreenLabSettings = CallingScreenLabSettings()
) {
    val avatarSize = if (compact) 84.dp else 116.dp
    val ringFrameSize = if (compact) 112.dp else 152.dp
    val glowRingSize = if (compact) 96.dp else 132.dp
    val glowRingWidth = if (compact) 8.dp else 10.dp

    val transition = rememberInfiniteTransition(label = "avatar_glow")
    val glowScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "glow_scale"
    )
    val avatarColors = listOf(
        Color(0xFF1E6B3C), Color(0xFF1769AA), Color(0xFF8E4A9B), Color(0xFFB05A2B), Color(0xFF4E5D8A)
    )
    val avatarColor = avatarColors[(avatarName.hashCode() and Int.MAX_VALUE) % avatarColors.size]
    val routeLabel = when (audioDeviceMode) {
        AudioDeviceMode.SPEAKER -> "Speaker"
        AudioDeviceMode.BLUETOOTH -> "Bluetooth"
        AudioDeviceMode.EARPIECE -> "Earpiece"
    }

    // In full-screen photo mode, text shadow ensures legibility on any image or immersive backdrop.
    val textShadow = if (photoMode) Shadow(
        color = Color.Black.copy(alpha = 0.85f),
        offset = Offset(0f, 2f),
        blurRadius = 6f
    ) else null

    val avatarRingColor = when (callingLab.borderStyle) {
        CallingBorderStyle.ACCENT_GLOW -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        CallingBorderStyle.CRISP_OUTLINE -> Color.White
        CallingBorderStyle.NONE -> Color.Transparent
        CallingBorderStyle.SOFT -> Color.White.copy(alpha = 0.85f)
    }

    val headerContent: @Composable () -> Unit = {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (callingLab.showLineBadge && simLabel.isNotBlank()) {
                Text(
                    simLabel,
                    style = MaterialTheme.typography.labelLarge.copy(shadow = textShadow),
                    color = subtitleColor
                )
                Spacer(Modifier.height(4.dp))
            }

            val isGlass = LocalGlassMode.current != GlassMode.None
            val actualPhotoFullScreen = photoMode && callingLab.layout != CallingScreenLayout.IMMERSIVE
            if (!actualPhotoFullScreen) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(ringFrameSize)) {
                    if (isGlass || callingLab.borderStyle == CallingBorderStyle.ACCENT_GLOW) {
                        Box(
                            modifier = Modifier
                                .size(avatarSize + 20.dp)
                                .blur(18.dp, BlurredEdgeTreatment.Unbounded)
                                .background(
                                    (if (callingLab.borderStyle == CallingBorderStyle.ACCENT_GLOW) MaterialTheme.colorScheme.primary else avatarColor).copy(alpha = 0.36f),
                                    CircleShape
                                )
                        )
                    }
                    if (isActive) {
                        if (callingLab.borderStyle != CallingBorderStyle.NONE) {
                            Box(
                                modifier = Modifier
                                    .size(glowRingSize)
                                    .scale(glowScale)
                                    .border(
                                        glowRingWidth,
                                        (if (callingLab.borderStyle == CallingBorderStyle.ACCENT_GLOW) MaterialTheme.colorScheme.primary else Color(0xFF35B978)).copy(alpha = 0.22f),
                                        CircleShape
                                    )
                            )
                        }
                        if (callingLab.showWaveform) {
                            AudioWaveform(
                                modifier = Modifier.fillMaxWidth(),
                                color = Color(0xFF35B978).copy(alpha = 0.65f),
                                waveHeight = if (compact) 28.dp else 42.dp
                            )
                        }
                    } else {
                        RippleRings(ringFrameSize = ringFrameSize, innerSize = avatarSize)
                    }
                    ContactAvatar(
                        name = avatarName,
                        photoUri = contactPhotoUri,
                        size = avatarSize,
                        backgroundColor = avatarColor,
                        contentColor = Color.White,
                        modifier = if (callingLab.borderStyle == CallingBorderStyle.NONE) {
                            Modifier
                        } else {
                            Modifier.border(if (compact) 2.dp else 3.dp, avatarRingColor, CircleShape)
                        }
                    )
                }
                Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
            } else {
                Spacer(Modifier.height(if (compact) 12.dp else 24.dp))
            }

            Text(
                text = displayName,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    shadow = textShadow
                ),
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            if (number.isNotBlank() && displayName != number) {
                Text(
                    number,
                    style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
                    color = subtitleColor
                )
            }
            Spacer(Modifier.height(8.dp))
            if (isActive) {
                when (callingLab.timerStyle) {
                    CallingTimerStyle.LIVE_PILL -> {
                        Surface(
                            color = Color(0xFF1DB976).copy(alpha = 0.18f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color(0xFF1DB976).copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF21D07A))
                                )
                                Text(
                                    formatDuration(elapsedSeconds),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                        shadow = textShadow
                                    ),
                                    color = textColor
                                )
                            }
                        }
                    }
                    CallingTimerStyle.COMPACT_MONO -> {
                        Text(
                            formatDuration(elapsedSeconds),
                            style = (if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall).copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                shadow = textShadow
                            ),
                            color = textColor
                        )
                    }
                    CallingTimerStyle.STANDARD -> {
                        Text(
                            formatDuration(elapsedSeconds),
                            style = (if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium).copy(
                                fontWeight = FontWeight.Bold,
                                shadow = textShadow
                            ),
                            color = textColor
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (isOnHold) "On Hold  •  $routeLabel" else "Connected  •  $routeLabel",
                        style = MaterialTheme.typography.labelMedium.copy(shadow = textShadow),
                        color = subtitleColor
                    )
                    if (callingLab.showHdBadge && !hdBadgeLabel.isNullOrBlank()) {
                        HdAudioBadge(label = hdBadgeLabel, photoMode = photoMode)
                    }
                }
            } else {
                val hasHdBadge = callingLab.showHdBadge && !hdBadgeLabel.isNullOrBlank()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasHdBadge) {
                        HdAudioBadge(label = hdBadgeLabel!!, photoMode = photoMode)
                    }
                    PulsingStateLabel(
                        state = state,
                        showShadow = photoMode,
                        textColor = if (photoMode) Color.White else null,
                        showLeadingSpacer = !hasHdBadge
                    )
                }
            }
        }
    }

    val isGlassHeader = LocalGlassMode.current != GlassMode.None
    val cardBorder: BorderStroke? = when {
        callingLab.layout == CallingScreenLayout.MINIMAL -> null
        callingLab.borderStyle == CallingBorderStyle.NONE -> null
        callingLab.borderStyle == CallingBorderStyle.ACCENT_GLOW -> BorderStroke(1.8.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        callingLab.borderStyle == CallingBorderStyle.CRISP_OUTLINE -> BorderStroke(1.2.dp, (if (photoMode) Color.White else MaterialTheme.colorScheme.outline).copy(alpha = 0.6f))
        callingLab.borderStyle == CallingBorderStyle.SOFT && photoMode -> BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
        callingLab.borderStyle == CallingBorderStyle.SOFT -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        else -> null
    }
    if (isGlassHeader && callingLab.layout != CallingScreenLayout.MINIMAL) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            GlassBlurredSurfaceBackdrop(
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.matchParentSize(),
                alpha = if (photoMode) 0.44f else 0.66f,
                fillBlurRadius = 14.dp,
                edgeBlurRadius = 20.dp
            )
            if (photoMode) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .blur(10.dp, BlurredEdgeTreatment.Unbounded)
                        .background(Color.Black.copy(alpha = 0.36f), RoundedCornerShape(28.dp))
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = if (compact) 12.dp else 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                headerContent()
            }
        }
    } else if (callingLab.layout == CallingScreenLayout.MINIMAL) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = if (compact) 10.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            headerContent()
        }
    } else {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = when {
                callingLab.layout == CallingScreenLayout.IMMERSIVE && !isGlassHeader -> Color.White.copy(alpha = 0.08f)
                photoMode -> Color.Black.copy(alpha = 0.48f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
            },
            border = cardBorder,
            tonalElevation = if (photoMode || callingLab.layout == CallingScreenLayout.IMMERSIVE) 0.dp else 4.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = if (compact) 12.dp else 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                headerContent()
            }
        }
    }
}

/**
 * Animated concentric circular ripples that expand outward from the avatar
 * while the call is in the dialing / ringing phase.
 */
@Composable
private fun RippleRings(ringFrameSize: androidx.compose.ui.unit.Dp = 152.dp, innerSize: androidx.compose.ui.unit.Dp = 116.dp) {
    val transition = rememberInfiniteTransition(label = "dialing_ripple")

    // Ring 1 — expands & fades, immediately followed by ring 2.
    val ring1Scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Restart),
        label = "ring1_scale"
    )
    val ring1Alpha by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Restart),
        label = "ring1_alpha"
    )
    val ring2Scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(tween(1600, delayMillis = 800), RepeatMode.Restart),
        label = "ring2_scale"
    )
    val ring2Alpha by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1600, delayMillis = 800), RepeatMode.Restart),
        label = "ring2_alpha"
    )

    // Two concentric rings expand outward from the avatar with a staggered delay
    // to create a continuous "ping" ripple effect.
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(ringFrameSize)) {
        RippleRing(scale = ring1Scale, alpha = ring1Alpha, ringColor = Color(0xFF35B978), size = innerSize)
        RippleRing(scale = ring2Scale, alpha = ring2Alpha, ringColor = Color(0xFF35B978), size = innerSize)
    }
}

@Composable
private fun RippleRing(scale: Float, alpha: Float, ringColor: Color, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .scale(scale)
            .border(3.dp, ringColor.copy(alpha = alpha), CircleShape)
    )
}

@Composable
private fun AudioWaveform(modifier: Modifier = Modifier, color: Color, waveHeight: androidx.compose.ui.unit.Dp = 42.dp) {
    val transition = rememberInfiniteTransition(label = "audio_waveform")
    Row(
        modifier = modifier.height(waveHeight),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(9) { index ->
            val fraction by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(700, delayMillis = index * 70),
                    RepeatMode.Reverse
                ),
                label = "wave_$index"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height((waveHeight.value * fraction).dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun ManualCallVolumeBar(
    session: CallSession,
    audioDeviceMode: AudioDeviceMode,
    photoMode: Boolean
) {
    val context = LocalContext.current
    val isBluetooth = audioDeviceMode == AudioDeviceMode.BLUETOOTH
    var volumeFraction by remember(session.callId, audioDeviceMode) {
        mutableFloatStateOf(com.ipdial.util.CallVolumeHelper.readVoiceVolumeSnapshot(context, isBluetooth).fraction)
    }

    LaunchedEffect(session.callId, audioDeviceMode) {
        volumeFraction = com.ipdial.util.CallVolumeHelper.readVoiceVolumeSnapshot(context, isBluetooth).fraction
    }

    DisposableEffect(context, isBluetooth, session.callId) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                if (intent?.action == "android.media.VOLUME_CHANGED_ACTION") {
                    volumeFraction = com.ipdial.util.CallVolumeHelper.readVoiceVolumeSnapshot(context, isBluetooth).fraction
                }
            }
        }
        val filter = android.content.IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        runCatching {
            androidx.core.content.ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val isGlass = LocalGlassMode.current != GlassMode.None
    val contentColor = if (photoMode) Color.White else MaterialTheme.colorScheme.onSurface
    val surfaceBg = when {
        photoMode -> Color.Black.copy(alpha = 0.45f)
        isGlass -> MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = surfaceBg,
        border = if (photoMode || isGlass) BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .testTag("call_manual_volume_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    val snap = com.ipdial.util.CallVolumeHelper.stepManualCallVolume(
                        context = context,
                        deltaSteps = -1,
                        session = session,
                        isBluetooth = isBluetooth
                    )
                    volumeFraction = snap.fraction
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("call_volume_down_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Decrease call volume",
                    tint = contentColor
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = null,
                tint = Color(0xFF35B978),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))

            Slider(
                value = volumeFraction,
                onValueChange = { next ->
                    volumeFraction = next
                    com.ipdial.util.CallVolumeHelper.setManualCallVolumeFraction(
                        context = context,
                        fraction = next,
                        session = session,
                        isBluetooth = isBluetooth,
                        showSystemUi = false
                    )
                },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF35B978),
                    activeTrackColor = Color(0xFF35B978),
                    inactiveTrackColor = contentColor.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("call_volume_slider")
            )

            Text(
                text = "${(volumeFraction * 100f).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            IconButton(
                onClick = {
                    val snap = com.ipdial.util.CallVolumeHelper.stepManualCallVolume(
                        context = context,
                        deltaSteps = +1,
                        session = session,
                        isBluetooth = isBluetooth
                    )
                    volumeFraction = snap.fraction
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("call_volume_up_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Increase call volume",
                    tint = contentColor
                )
            }
        }
    }
}
