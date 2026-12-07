package com.ipdial.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipdial.data.model.AudioDeviceMode
import com.ipdial.data.model.CallDirection
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallState
import com.ipdial.data.model.CallTransport
import com.ipdial.data.model.DynamicIslandPolicy
import com.ipdial.data.model.DynamicIslandSettings
import com.ipdial.data.model.DynamicIslandStyle

@Composable
fun DynamicIslandPill(
    session: CallSession,
    settings: DynamicIslandSettings,
    resolvedName: String,
    audioDeviceMode: AudioDeviceMode = AudioDeviceMode.EARPIECE,
    expanded: Boolean = false,
    isPreview: Boolean = false,
    onToggleExpand: () -> Unit = {},
    onOpenCallUi: () -> Unit = {},
    onAnswer: () -> Unit = {},
    onDeclineOrEnd: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleSpeaker: () -> Unit = {},
    onDragDelta: ((Float, Float) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accentColor = Color(settings.accent.colorArgb)
    val isIncomingRinging = session.direction == CallDirection.INCOMING &&
        (session.state == CallState.INCOMING || session.state == CallState.EARLY)
    val isConnected = session.state == CallState.CONFIRMED
    val isHold = session.isOnHold

    val targetWidth = animateDpAsState(
        targetValue = if (expanded) settings.size.expandedWidthDp.dp else settings.size.collapsedWidthDp.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "islandWidth"
    )
    val targetRadius = animateDpAsState(
        targetValue = if (expanded) 26.dp else (settings.size.collapsedHeightDp / 2).dp,
        animationSpec = tween(220),
        label = "islandRadius"
    )
    val statusColor by animateColorAsState(
        targetValue = when {
            isIncomingRinging -> Color(0xFF10B981)
            isHold -> Color(0xFFF59E0B)
            session.isMuted -> Color(0xFFEF4444)
            else -> accentColor
        },
        animationSpec = tween(220),
        label = "islandStatusColor"
    )

    val containerAlpha = settings.opacity.coerceIn(
        DynamicIslandPolicy.MIN_OPACITY,
        DynamicIslandPolicy.MAX_OPACITY
    )
    val containerColor = when (settings.style) {
        DynamicIslandStyle.CLASSIC_PILL -> Color(0xFF0B0D12).copy(alpha = containerAlpha)
        DynamicIslandStyle.TRANSLUCENT_GLASS -> Color(0xFF141923).copy(alpha = (containerAlpha * 0.88f).coerceIn(0.55f, 0.96f))
        DynamicIslandStyle.ACCENT_GLOW -> Color(0xFF0C1017).copy(alpha = containerAlpha)
    }

    val borderStroke = when (settings.style) {
        DynamicIslandStyle.CLASSIC_PILL -> BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
        DynamicIslandStyle.TRANSLUCENT_GLASS -> BorderStroke(
            width = 1.25.dp,
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f))
            )
        )
        DynamicIslandStyle.ACCENT_GLOW -> BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.85f),
                    accentColor.copy(alpha = 0.35f),
                    accentColor.copy(alpha = 0.85f)
                )
            )
        )
    }

    val dragModifier = if (onDragDelta != null) {
        Modifier.pointerInput(onDragDelta, onDragEnd) {
            detectDragGestures(
                onDragEnd = { onDragEnd?.invoke() },
                onDragCancel = { onDragEnd?.invoke() }
            ) { change, dragAmount ->
                change.consume()
                onDragDelta(dragAmount.x, dragAmount.y)
            }
        }
    } else {
        Modifier
    }

    val shape = RoundedCornerShape(targetRadius.value)

    Surface(
        shape = shape,
        color = containerColor,
        contentColor = Color.White,
        border = borderStroke,
        shadowElevation = if (settings.style == DynamicIslandStyle.ACCENT_GLOW) 14.dp else 10.dp,
        modifier = modifier
            .width(targetWidth.value)
            .shadow(
                elevation = if (settings.style == DynamicIslandStyle.ACCENT_GLOW) 16.dp else 8.dp,
                shape = shape,
                ambientColor = if (settings.style == DynamicIslandStyle.ACCENT_GLOW) accentColor else Color.Black,
                spotColor = if (settings.style == DynamicIslandStyle.ACCENT_GLOW) accentColor else Color.Black
            )
            .animateContentSize(animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f))
            .then(dragModifier)
            .clip(shape)
            .clickable {
                if (settings.expandOnTap) {
                    onToggleExpand()
                } else {
                    onOpenCallUi()
                }
            }
            .testTag("dynamic_island_pill")
    ) {
        AnimatedContent(
            targetState = expanded,
            label = "islandContent"
        ) { isExpanded ->
            if (!isExpanded) {
                CollapsedIslandContent(
                    session = session,
                    settings = settings,
                    resolvedName = resolvedName,
                    statusColor = statusColor,
                    isIncomingRinging = isIncomingRinging,
                    isConnected = isConnected,
                    isPreview = isPreview
                )
            } else {
                ExpandedIslandContent(
                    session = session,
                    settings = settings,
                    resolvedName = resolvedName,
                    audioDeviceMode = audioDeviceMode,
                    statusColor = statusColor,
                    isIncomingRinging = isIncomingRinging,
                    isConnected = isConnected,
                    isPreview = isPreview,
                    onCollapse = onToggleExpand,
                    onOpenCallUi = onOpenCallUi,
                    onAnswer = onAnswer,
                    onDeclineOrEnd = onDeclineOrEnd,
                    onToggleMute = onToggleMute,
                    onToggleSpeaker = onToggleSpeaker
                )
            }
        }
    }
}

@Composable
private fun CollapsedIslandContent(
    session: CallSession,
    settings: DynamicIslandSettings,
    resolvedName: String,
    statusColor: Color,
    isIncomingRinging: Boolean,
    isConnected: Boolean,
    isPreview: Boolean
) {
    val lineTag = rememberLineBadgeLabel(session)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(settings.size.collapsedHeightDp.dp)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(statusColor.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isIncomingRinging) Icons.Default.PhoneInTalk else Icons.Default.Call,
                contentDescription = "Active call",
                tint = statusColor,
                modifier = Modifier.size(14.dp)
            )
        }

        Spacer(Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = resolvedName.ifBlank { session.remoteUri }.ifBlank { "Active Call" },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (settings.showLineBadge && lineTag.isNotBlank()) {
                    Spacer(Modifier.width(5.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = lineTag,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1
                        )
                    }
                }
            }
            if (isPreview) {
                Text(
                    text = if (isIncomingRinging) "Tap to test answer" else "Floating preview",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1
                )
            }
        }

        if (settings.showWaveform && (isConnected || isIncomingRinging)) {
            Spacer(Modifier.width(6.dp))
            IslandAudioWaveform(
                color = statusColor,
                active = !session.isMuted && !session.isOnHold
            )
        }

        if (settings.showTimer) {
            Spacer(Modifier.width(7.dp))
            val rightLabel = when {
                isIncomingRinging -> "Ring"
                session.isOnHold -> "Hold"
                isConnected -> DynamicIslandPolicy.formatDurationMmSs(session.durationSeconds)
                else -> "Dial"
            }
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                ),
                color = statusColor,
                maxLines = 1
            )
        }

        if (settings.expandOnTap) {
            Spacer(Modifier.width(3.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Expand Dynamic Island",
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun ExpandedIslandContent(
    session: CallSession,
    settings: DynamicIslandSettings,
    resolvedName: String,
    audioDeviceMode: AudioDeviceMode,
    statusColor: Color,
    isIncomingRinging: Boolean,
    isConnected: Boolean,
    isPreview: Boolean,
    onCollapse: () -> Unit,
    onOpenCallUi: () -> Unit,
    onAnswer: () -> Unit,
    onDeclineOrEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit
) {
    val lineTag = rememberLineBadgeLabel(session)
    val statusText = when {
        isIncomingRinging -> "Incoming Call"
        session.isOnHold -> "On Hold"
        session.state == CallState.CONNECTING -> "Connecting…"
        isConnected -> if (settings.showTimer) {
            DynamicIslandPolicy.formatDurationMmSs(session.durationSeconds)
        } else {
            "Connected"
        }
        else -> "Calling…"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isIncomingRinging) Icons.Default.PhoneInTalk else Icons.Default.Call,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resolvedName.ifBlank { session.remoteUri }.ifBlank { "Active Call" },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isPreview) "$statusText • Preview" else statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = statusColor,
                        maxLines = 1
                    )
                    if (settings.showLineBadge && lineTag.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = lineTag,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1
                            )
                        }
                    }
                    if (settings.showWaveform && (isConnected || isIncomingRinging)) {
                        IslandAudioWaveform(
                            color = statusColor,
                            active = !session.isMuted && !session.isOnHold
                        )
                    }
                }
            }

            IconButton(
                onClick = onOpenCallUi,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("dynamic_island_open_call")
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInFull,
                    contentDescription = "Open full call screen",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("dynamic_island_collapse")
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Collapse Dynamic Island",
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (isIncomingRinging) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IslandActionPillButton(
                    label = "Decline",
                    icon = Icons.Default.CallEnd,
                    containerColor = Color(0xFFEF4444),
                    contentColor = Color.White,
                    onClick = onDeclineOrEnd,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dynamic_island_decline")
                )
                IslandActionPillButton(
                    label = "Answer",
                    icon = Icons.Default.Call,
                    containerColor = Color(0xFF10B981),
                    contentColor = Color.White,
                    onClick = onAnswer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dynamic_island_answer")
                )
            }
        } else {
            val isSpeakerOrBt = session.isSpeaker || audioDeviceMode != AudioDeviceMode.EARPIECE
            val speakerIcon = if (audioDeviceMode == AudioDeviceMode.BLUETOOTH) {
                Icons.Default.BluetoothAudio
            } else {
                Icons.AutoMirrored.Filled.VolumeUp
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IslandActionPillButton(
                    label = if (session.isMuted) "Muted" else "Mute",
                    icon = if (session.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                    containerColor = if (session.isMuted) Color.White else Color.White.copy(alpha = 0.14f),
                    contentColor = if (session.isMuted) Color(0xFF111827) else Color.White,
                    onClick = onToggleMute,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dynamic_island_mute")
                )
                IslandActionPillButton(
                    label = if (audioDeviceMode == AudioDeviceMode.BLUETOOTH) "BT" else "Speaker",
                    icon = speakerIcon,
                    containerColor = if (isSpeakerOrBt) statusColor else Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White,
                    onClick = onToggleSpeaker,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dynamic_island_speaker")
                )
                IslandActionPillButton(
                    label = "End",
                    icon = Icons.Default.CallEnd,
                    containerColor = Color(0xFFEF4444),
                    contentColor = Color.White,
                    onClick = onDeclineOrEnd,
                    modifier = Modifier
                        .weight(0.9f)
                        .testTag("dynamic_island_end")
                )
            }
        }
    }
}

@Composable
private fun IslandActionPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IslandAudioWaveform(
    color: Color,
    active: Boolean
) {
    val transition = rememberInfiniteTransition(label = "islandWaveform")
    val phase1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar1"
    )
    val phase2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar2"
    )
    val phase3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar3"
    )

    val levels = if (active) {
        listOf(phase1, phase2, phase3, (phase1 + phase2) * 0.5f)
    } else {
        listOf(0.28f, 0.28f, 0.28f, 0.28f)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier
            .height(14.dp)
            .alpha(if (active) 1f else 0.45f)
    ) {
        levels.forEach { level ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((14f * level.coerceIn(0.22f, 1f)).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

private fun rememberLineBadgeLabel(session: CallSession): String {
    val raw = session.lineLabel.trim()
    if (raw.isNotBlank()) {
        return raw.take(8)
    }
    return if (session.transport == CallTransport.SIM) "SIM" else "SIP"
}
