package com.ipdial.ui.screens.call

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ipdial.data.model.AudioDeviceMode
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallTransport
import com.ipdial.data.model.MultiCallState
import com.ipdial.ui.screens.clickableNoRipple
import com.ipdial.ui.theme.GlassBlurredButtonBackdrop
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode

@Composable
fun CallControls(
    session: CallSession,
    isActive: Boolean,
    onKeypad: () -> Unit,
    onMute: () -> Unit,
    onSpeaker: () -> Unit,
    onRecord: () -> Unit,
    onHold: () -> Unit = {},
    multiCallState: MultiCallState = MultiCallState(),
    onAddCall: () -> Unit = {},
    onMergeConference: () -> Unit = {},
    onSwapCalls: () -> Unit = {},
    onManageConference: () -> Unit = {},
    audioDeviceMode: AudioDeviceMode = AudioDeviceMode.EARPIECE,
    photoMode: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Row 1: Core audio & hold controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            val audioIcon = when (audioDeviceMode) {
                AudioDeviceMode.SPEAKER -> Icons.AutoMirrored.Filled.VolumeUp
                AudioDeviceMode.BLUETOOTH -> Icons.Default.Bluetooth
                else -> Icons.Default.PhoneInTalk
            }
            val audioLabel = when (audioDeviceMode) {
                AudioDeviceMode.SPEAKER -> "Speaker"
                AudioDeviceMode.BLUETOOTH -> "Bluetooth"
                else -> "Earpiece"
            }
            CallControlButton(
                icon = Icons.Default.Dialpad,
                label = "Keypad",
                modifier = Modifier.weight(1f),
                buttonTag = "call_keypad_button",
                photoMode = photoMode,
                onClick = onKeypad
            )
            CallControlButton(
                icon = if (session.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                label = if (session.isMuted) "Unmute" else "Mute",
                active = session.isMuted,
                activeColor = Color(0xFF35B978),
                modifier = Modifier.weight(1f),
                buttonTag = "call_mute_button",
                photoMode = photoMode,
                onClick = onMute
            )
            CallControlButton(
                icon = audioIcon,
                label = audioLabel,
                active = audioDeviceMode != AudioDeviceMode.EARPIECE,
                activeColor = Color(0xFF35B978),
                modifier = Modifier.weight(1f),
                buttonTag = "call_audio_button",
                photoMode = photoMode,
                onClick = onSpeaker
            )
            CallControlButton(
                icon = if (session.isOnHold) Icons.Default.PlayArrow else Icons.Default.Pause,
                label = if (session.isOnHold) "Resume" else "Hold",
                active = session.isOnHold,
                activeColor = Color(0xFFF59E0B),
                enabled = isActive && !multiCallState.isConference,
                modifier = Modifier.weight(1f),
                buttonTag = "call_hold_button",
                photoMode = photoMode,
                onClick = onHold
            )
        }

        // Row 2: Conference & multi-call controls (+ Record for SIP)
        val hasMultiCalls = multiCallState.participants.size >= 2 || multiCallState.isConference
        val canAddCall = isActive && (multiCallState.canAddCall || multiCallState.participants.size <= 1)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            CallControlButton(
                icon = Icons.Default.PersonAdd,
                label = "Add Call",
                enabled = canAddCall,
                active = false,
                activeColor = Color(0xFF35B978),
                modifier = Modifier.weight(1f),
                buttonTag = "call_add_call_button",
                photoMode = photoMode,
                onClick = onAddCall
            )

            when {
                multiCallState.canMergeConference -> {
                    CallControlButton(
                        icon = Icons.Default.CallMerge,
                        label = "Merge",
                        active = true,
                        activeColor = Color(0xFF35B978),
                        enabled = true,
                        modifier = Modifier.weight(1f),
                        buttonTag = "call_merge_conference_button",
                        photoMode = photoMode,
                        onClick = onMergeConference
                    )
                }
                multiCallState.isConference -> {
                    CallControlButton(
                        icon = Icons.Default.Groups,
                        label = "Conference",
                        active = true,
                        activeColor = Color(0xFF35B978),
                        enabled = true,
                        modifier = Modifier.weight(1f),
                        buttonTag = "call_conference_active_button",
                        photoMode = photoMode,
                        onClick = onManageConference
                    )
                }
                else -> {
                    CallControlButton(
                        icon = Icons.Default.CallMerge,
                        label = "Merge",
                        active = false,
                        activeColor = Color(0xFF35B978),
                        enabled = false,
                        modifier = Modifier.weight(1f),
                        buttonTag = "call_merge_conference_button",
                        photoMode = photoMode,
                        onClick = onMergeConference
                    )
                }
            }

            if (session.transport == CallTransport.SIM) {
                CallControlButton(
                    icon = Icons.Default.SwapCalls,
                    label = "Swap",
                    active = multiCallState.canSwapCalls,
                    activeColor = Color(0xFF3B82F6),
                    enabled = multiCallState.canSwapCalls,
                    modifier = Modifier.weight(1f),
                    buttonTag = "call_swap_calls_button",
                    photoMode = photoMode,
                    onClick = onSwapCalls
                )
                CallControlButton(
                    icon = Icons.Default.Groups,
                    label = if (hasMultiCalls) "Manage (${multiCallState.participants.size})" else "Manage",
                    active = hasMultiCalls,
                    activeColor = Color(0xFF35B978),
                    enabled = hasMultiCalls,
                    modifier = Modifier.weight(1f),
                    buttonTag = "call_manage_conference_button",
                    photoMode = photoMode,
                    onClick = onManageConference
                )
            } else {
                // On SIP, slot 3 handles Swap (when two unmerged calls exist) or Manage, and slot 4 keeps Record.
                if (multiCallState.canSwapCalls && !multiCallState.isConference) {
                    CallControlButton(
                        icon = Icons.Default.SwapCalls,
                        label = "Swap",
                        active = true,
                        activeColor = Color(0xFF3B82F6),
                        enabled = true,
                        modifier = Modifier.weight(1f),
                        buttonTag = "call_swap_calls_button",
                        photoMode = photoMode,
                        onClick = onSwapCalls
                    )
                } else {
                    CallControlButton(
                        icon = Icons.Default.Groups,
                        label = if (hasMultiCalls) "Manage (${multiCallState.participants.size})" else "Participants",
                        active = hasMultiCalls,
                        activeColor = Color(0xFF35B978),
                        enabled = hasMultiCalls,
                        modifier = Modifier.weight(1f),
                        buttonTag = "call_manage_conference_button",
                        photoMode = photoMode,
                        onClick = onManageConference
                    )
                }
                CallControlButton(
                    icon = Icons.Default.RadioButtonChecked,
                    label = when {
                        session.isRecording -> "Recording"
                        session.isRecordingPending -> "Will Record"
                        else -> "Record"
                    },
                    active = session.isRecording || session.isRecordingPending,
                    activeColor = Color(0xFFE05252),
                    enabled = true,
                    modifier = Modifier.weight(1f),
                    buttonTag = "call_record_button",
                    photoMode = photoMode,
                    onClick = onRecord
                )
            }
        }
    }
}

@Composable
fun CallControlButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    buttonTag: String? = null,
    photoMode: Boolean = false,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "control_pulse_$label")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "control_alpha"
    )
    val glassMode = LocalGlassMode.current
    val isGlass = glassMode != GlassMode.None
    val defaultTint = when {
        photoMode -> Color.White
        isGlass -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(60.dp)
                .then(if (buttonTag != null) Modifier.testTag(buttonTag) else Modifier)
        ) {
            if (isGlass) {
                GlassBlurredButtonBackdrop(
                    shape = CircleShape,
                    modifier = Modifier.matchParentSize(),
                    alpha = if (photoMode) 0.48f else 0.64f,
                    tintColor = activeColor,
                    isActive = active && enabled,
                    activeTintAlpha = if (label == "Recording") pulse * 0.40f else 0.26f,
                    fillBlurRadius = 11.dp,
                    edgeBlurRadius = 16.dp,
                    rimBlurRadius = 3.dp
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .then(
                        if (!isGlass) {
                            Modifier.background(
                                when {
                                    !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    active -> activeColor.copy(alpha = if (label == "Recording") pulse else 0.18f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                        } else Modifier
                    )
                    .then(if (enabled) Modifier.clickableNoRipple { onClick() } else Modifier)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = when {
                        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                        active -> activeColor
                        else -> defaultTint
                    },
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = when {
                photoMode -> Color.White.copy(alpha = if (enabled) 0.92f else 0.45f)
                enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            }
        )
    }
}
