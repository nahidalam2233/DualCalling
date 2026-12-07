package com.ipdial.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ipdial.data.model.AudioDeviceMode
import com.ipdial.data.model.CallDirection
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallState
import com.ipdial.data.model.CallTransport
import com.ipdial.data.model.DynamicIslandAccent
import com.ipdial.data.model.DynamicIslandPolicy
import com.ipdial.data.model.DynamicIslandShowWhen
import com.ipdial.data.model.DynamicIslandSize
import com.ipdial.data.model.DynamicIslandStyle
import com.ipdial.service.DynamicIslandOverlayManager
import com.ipdial.ui.SipViewModel
import com.ipdial.ui.components.DynamicIslandPill
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode
import com.ipdial.ui.theme.glass
import com.ipdial.ui.theme.glassTopBar
import com.ipdial.ui.theme.glassTopBarColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DynamicIslandSettingsScreen(
    vm: SipViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val settings by vm.dynamicIslandSettings.collectAsState()
    val livePreviewRunning by DynamicIslandOverlayManager.isPreviewActive.collectAsState()

    var hasOverlayPermission by remember {
        mutableStateOf(DynamicIslandOverlayManager.hasOverlayPermission(context))
    }
    var previewExpanded by remember { mutableStateOf(false) }
    var previewIncomingMode by remember { mutableStateOf(false) }
    var previewMuted by remember { mutableStateOf(false) }
    var previewSpeaker by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = DynamicIslandOverlayManager.hasOverlayPermission(context)
                DynamicIslandOverlayManager.onPermissionChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val previewSession = remember(previewIncomingMode, previewMuted, previewSpeaker) {
        if (previewIncomingMode) {
            CallSession(
                callId = -99,
                remoteUri = "+880 1711-000000",
                remoteDisplayName = "Amina Rahman",
                direction = CallDirection.INCOMING,
                state = CallState.INCOMING,
                transport = CallTransport.SIM,
                lineLabel = "SIM 1"
            )
        } else {
            CallSession(
                callId = -99,
                remoteUri = "+880 1711-000000",
                remoteDisplayName = "Amina Rahman",
                direction = CallDirection.OUTGOING,
                state = CallState.CONFIRMED,
                durationSeconds = 85L,
                isMuted = previewMuted,
                isSpeaker = previewSpeaker,
                transport = CallTransport.SIP,
                lineLabel = "HD SIP"
            )
        }
    }

    val openOverlaySettings = {
        try {
            context.startActivity(DynamicIslandOverlayManager.createOverlayPermissionIntent(context))
        } catch (_: Throwable) {
            Toast.makeText(
                context,
                "Open Android Settings → Apps → DualCalling → Display over other apps",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val isGlass = LocalGlassMode.current != GlassMode.None

    Scaffold(
        containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Dynamic Island",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("dynamic_island_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Settings"
                        )
                    }
                },
                colors = glassTopBarColors(),
                modifier = Modifier.then(if (isGlass) Modifier.glassTopBar() else Modifier)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(if (isGlass) Color.Transparent else MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .padding(bottom = 80.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── Permission Status Card ──
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasOverlayPermission) {
                            Color(0xFF10B981).copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (hasOverlayPermission) Color(0xFF10B981).copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (hasOverlayPermission) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (hasOverlayPermission) Color(0xFF10B981) else MaterialTheme.colorScheme.error
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (hasOverlayPermission) {
                                        "Display Over Other Apps Allowed"
                                    } else {
                                        "Display Over Other Apps Required"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (hasOverlayPermission) {
                                        "Dynamic Island can float smoothly over other apps during calls."
                                    } else {
                                        "Grant overlay permission so DualCalling can float the interactive call pill on top of other apps."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!hasOverlayPermission) {
                            Button(
                                onClick = openOverlaySettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("dynamic_island_grant_permission_button")
                            ) {
                                Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Allow Display Over Other Apps")
                            }
                        }
                    }
                }

                // ── Live Interactive Preview Stage ──
                IslandSectionCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Live Preview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = !previewIncomingMode,
                                    onClick = { previewIncomingMode = false },
                                    label = { Text("Active") }
                                )
                                FilterChip(
                                    selected = previewIncomingMode,
                                    onClick = { previewIncomingMode = true },
                                    label = { Text("Incoming") }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 148.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF1E293B),
                                            Color(0xFF0F172A)
                                        )
                                    )
                                )
                                .padding(top = (12 + (settings.topMarginDp / 4)).dp, bottom = 14.dp, start = 10.dp, end = 10.dp),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            DynamicIslandPill(
                                session = previewSession,
                                settings = settings,
                                resolvedName = "Amina Rahman",
                                audioDeviceMode = if (previewSpeaker) AudioDeviceMode.SPEAKER else AudioDeviceMode.EARPIECE,
                                expanded = previewExpanded,
                                isPreview = true,
                                onToggleExpand = { previewExpanded = !previewExpanded },
                                onOpenCallUi = { previewExpanded = !previewExpanded },
                                onAnswer = {
                                    previewIncomingMode = false
                                    Toast.makeText(context, "Preview: Call answered", Toast.LENGTH_SHORT).show()
                                },
                                onDeclineOrEnd = {
                                    previewExpanded = false
                                    Toast.makeText(context, "Preview: Call ended", Toast.LENGTH_SHORT).show()
                                },
                                onToggleMute = { previewMuted = !previewMuted },
                                onToggleSpeaker = { previewSpeaker = !previewSpeaker }
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (!hasOverlayPermission) {
                                    openOverlaySettings()
                                } else if (livePreviewRunning) {
                                    vm.stopDynamicIslandLivePreview()
                                } else {
                                    vm.startDynamicIslandLivePreview()
                                    Toast.makeText(
                                        context,
                                        "Floating Dynamic Island active for 10s — drag it or switch apps to test!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("dynamic_island_test_overlay_button")
                        ) {
                            Icon(
                                imageVector = if (livePreviewRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (livePreviewRunning) "Stop Floating Overlay Preview"
                                else "Test Floating Island Over Apps"
                            )
                        }
                    }
                }

                // ── Enable Toggle ──
                IslandSectionCard(isGlass = isGlass) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!settings.enabled && !hasOverlayPermission) {
                                    vm.updateDynamicIslandSettings { it.copy(enabled = true) }
                                    openOverlaySettings()
                                } else {
                                    vm.updateDynamicIslandSettings { it.copy(enabled = !it.enabled) }
                                }
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Dynamic Island",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Show an interactive floating capsule for SIP & SIM calls",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = settings.enabled,
                            onCheckedChange = { checked ->
                                vm.updateDynamicIslandSettings { it.copy(enabled = checked) }
                                if (checked && !hasOverlayPermission) {
                                    openOverlaySettings()
                                }
                            },
                            modifier = Modifier.testTag("dynamic_island_enable_switch")
                        )
                    }
                }

                // ── Style & Size ──
                IslandSectionCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Style & Dimensions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Visual Style",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DynamicIslandStyle.entries.forEach { style ->
                                    val selected = settings.style == style
                                    FilterChip(
                                        selected = selected,
                                        onClick = { vm.updateDynamicIslandSettings { it.copy(style = style) } },
                                        label = { Text(style.label) },
                                        leadingIcon = if (selected) {
                                            { Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }
                                        } else null,
                                        modifier = Modifier.testTag("dynamic_island_style_${style.name.lowercase()}")
                                    )
                                }
                            }
                            Text(
                                text = settings.style.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Capsule Size",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DynamicIslandSize.entries.forEach { sizeOption ->
                                    val selected = settings.size == sizeOption
                                    Surface(
                                        onClick = { vm.updateDynamicIslandSettings { it.copy(size = sizeOption) } },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("dynamic_island_size_${sizeOption.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = sizeOption.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Accent Color",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DynamicIslandAccent.entries.forEach { accent ->
                                    val selected = settings.accent == accent
                                    val color = Color(accent.colorArgb)
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(color.copy(alpha = 0.2f))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) color else color.copy(alpha = 0.4f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                vm.updateDynamicIslandSettings { it.copy(accent = accent) }
                                            }
                                            .testTag("dynamic_island_accent_${accent.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(color),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = accent.label,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Position & Opacity ──
                IslandSectionCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Position & Transparency",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (settings.offsetXFraction != 0f || settings.offsetYDp != 0 || settings.topMarginDp != 10) {
                                OutlinedButton(
                                    onClick = { vm.resetDynamicIslandPosition() },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.CenterFocusStrong, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Center")
                                }
                            }
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Opacity", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${(settings.opacity * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = settings.opacity,
                                onValueChange = { next ->
                                    vm.updateDynamicIslandSettings { it.copy(opacity = next) }
                                },
                                valueRange = DynamicIslandPolicy.MIN_OPACITY..DynamicIslandPolicy.MAX_OPACITY,
                                modifier = Modifier.testTag("dynamic_island_opacity_slider")
                            )
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Top Margin (Status Bar Offset)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${settings.topMarginDp} dp",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = settings.topMarginDp.toFloat(),
                                onValueChange = { next ->
                                    vm.updateDynamicIslandSettings { it.copy(topMarginDp = next.roundToInt()) }
                                },
                                valueRange = DynamicIslandPolicy.MIN_TOP_MARGIN_DP.toFloat()..DynamicIslandPolicy.MAX_TOP_MARGIN_DP.toFloat(),
                                modifier = Modifier.testTag("dynamic_island_top_margin_slider")
                            )
                        }

                        Text(
                            text = "Tip: You can also drag the floating Dynamic Island anywhere with your finger during a call or preview.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // ── Display Behavior & Elements ──
                IslandSectionCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "When to Show",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        DynamicIslandShowWhen.entries.forEach { mode ->
                            val selected = settings.showWhen == mode
                            Surface(
                                onClick = { vm.updateDynamicIslandSettings { it.copy(showWhen = mode) } },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("dynamic_island_show_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = mode.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        Text(
                            text = "Pill Content & Interaction",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        IslandFeatureSwitchRow(
                            title = "Live Voice Waveform",
                            subtitle = "Animated voice bars while audio is active",
                            checked = settings.showWaveform,
                            onCheckedChange = { v -> vm.updateDynamicIslandSettings { it.copy(showWaveform = v) } }
                        )
                        IslandFeatureSwitchRow(
                            title = "Call Timer",
                            subtitle = "Show elapsed mm:ss duration on the right edge",
                            checked = settings.showTimer,
                            onCheckedChange = { v -> vm.updateDynamicIslandSettings { it.copy(showTimer = v) } }
                        )
                        IslandFeatureSwitchRow(
                            title = "SIM / SIP Badge",
                            subtitle = "Display which line is handling the call",
                            checked = settings.showLineBadge,
                            onCheckedChange = { v -> vm.updateDynamicIslandSettings { it.copy(showLineBadge = v) } }
                        )
                        IslandFeatureSwitchRow(
                            title = "Tap Pill to Expand",
                            subtitle = "Expand for quick Mute, Speaker & End buttons (when off, tapping opens full Call Screen)",
                            checked = settings.expandOnTap,
                            onCheckedChange = { v -> vm.updateDynamicIslandSettings { it.copy(expandOnTap = v) } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IslandSectionCard(
    isGlass: Boolean,
    content: @Composable () -> Unit
) {
    if (isGlass) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(20.dp))
        ) {
            content()
        }
    } else {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            content()
        }
    }
}

@Composable
private fun IslandFeatureSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
