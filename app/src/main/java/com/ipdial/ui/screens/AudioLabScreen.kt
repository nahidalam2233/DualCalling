package com.ipdial.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowRight
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipdial.data.model.AudioLabMath
import com.ipdial.data.model.AudioOutputPreset
import com.ipdial.data.model.AudioOutputRoute
import com.ipdial.data.model.CodecProfile
import com.ipdial.data.model.MicProfilePreset
import com.ipdial.data.model.PreferredCodec
import com.ipdial.service.AudioLabAudioHelper
import com.ipdial.ui.SipViewModel
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode
import com.ipdial.ui.theme.glass
import com.ipdial.ui.theme.glassTopBar
import com.ipdial.ui.theme.glassTopBarColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioLabScreen(
    vm: SipViewModel,
    onBack: () -> Unit,
    onNavigateToCodecs: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val audioLab by vm.audioLabSettings.collectAsState()
    val accounts by vm.accounts.collectAsState()
    val activeAccount by vm.activeAccount.collectAsState()
    val ecEnabled by vm.globalEcEnabled.collectAsState()
    val nsEnabled by vm.globalNsEnabled.collectAsState()
    val agcEnabled by vm.globalAgcEnabled.collectAsState()

    var callVoiceExpanded by remember { mutableStateOf(true) }
    var callVolumeExpanded by remember { mutableStateOf(true) }
    var showMicSheet by remember { mutableStateOf(false) }
    var testingRoute by remember { mutableStateOf<AudioOutputRoute?>(null) }
    var testJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            testJob?.cancel()
            AudioLabAudioHelper.stopTestTone()
        }
    }

    fun toggleTestTone(route: AudioOutputRoute) {
        if (testingRoute == route) {
            testJob?.cancel()
            AudioLabAudioHelper.stopTestTone()
            testingRoute = null
            return
        }
        testJob?.cancel()
        AudioLabAudioHelper.stopTestTone()
        testingRoute = route
        testJob = scope.launch {
            val result = AudioLabAudioHelper.playTestTone(
                context = context,
                route = route,
                gainDb = audioLab.dbForRoute(route)
            )
            if (testingRoute == route) {
                testingRoute = null
            }
            when (result) {
                is AudioLabAudioHelper.TestToneResult.RouteUnavailable -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                }
                is AudioLabAudioHelper.TestToneResult.Error -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                }
                AudioLabAudioHelper.TestToneResult.Completed -> Unit
            }
        }
    }

    val enabledAccounts = remember(accounts) { accounts.filter { it.isEnabled } }
    val primaryAcct = activeAccount ?: enabledAccounts.firstOrNull()
    val audioQualitySummary = remember(primaryAcct, enabledAccounts) {
        if (primaryAcct == null) {
            "Voice clarity for SIP & Internet calls. Now: Auto — best your server supports (G.722 > G.711 > G.729)."
        } else {
            val profile = CodecProfile.matching(primaryAcct)
            val profileTitle = profile?.title ?: (primaryAcct.codec?.let { "${it.name} preferred" } ?: "Auto")
            val codecChain = primaryAcct.enabledCodecs
                .sortedBy {
                    when (it) {
                        PreferredCodec.G722 -> 0
                        PreferredCodec.Speex -> 1
                        PreferredCodec.G711A -> 2
                        PreferredCodec.G711U -> 3
                        PreferredCodec.G729 -> 4
                        PreferredCodec.ILBC -> 5
                        PreferredCodec.GSM -> 6
                    }
                }
                .take(3)
                .joinToString(" > ") {
                    when (it) {
                        PreferredCodec.G722 -> "G.722"
                        PreferredCodec.G711A -> "G.711A"
                        PreferredCodec.G711U -> "G.711U"
                        PreferredCodec.G729 -> "G.729"
                        PreferredCodec.Speex -> "Speex"
                        PreferredCodec.GSM -> "GSM"
                        PreferredCodec.ILBC -> "iLBC"
                    }
                }
            val serverScope = when {
                enabledAccounts.size > 1 -> "Ticked codecs apply across ${enabledAccounts.size} SIP accounts."
                else -> "Configured for ${primaryAcct.displayName}."
            }
            "Voice clarity for Internet, SIP & SIM calls. Now: $profileTitle ($codecChain). $serverScope"
        }
    }

    val micSummary = remember(audioLab.micPreset, audioLab.micGainDb, ecEnabled, nsEnabled, agcEnabled) {
        val activeFeatures = buildList {
            if (audioLab.micGainDb != 0) add("gain ${AudioLabMath.formatDb(audioLab.micGainDb)}")
            if (agcEnabled) add("auto gain")
            if (ecEnabled) add("echo cancel")
            if (nsEnabled) add("noise filter")
        }
        val featureText = if (activeFeatures.isEmpty()) "natural voice pickup" else activeFeatures.joinToString(", ")
        val modeNote = if (audioLab.micPreset == MicProfilePreset.AUTO) "Auto is recommended." else "${audioLab.micPreset.label} active."
        "How your voice is picked up for Internet & SIM calls: $featureText. $modeNote"
    }

    val isGlass = LocalGlassMode.current != GlassMode.None
    val badgeTint = Color(0xFF607D8B)

    Scaffold(
        containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("audio_lab_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Settings",
                            tint = MaterialTheme.colorScheme.primary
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
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 84.dp)
            ) {
                Text(
                    text = "Audio Lab",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
                )

                // ── Section 1: CALL VOICE ──
                AudioLabSectionHeader(
                    title = "CALL VOICE",
                    expanded = callVoiceExpanded,
                    onClick = { callVoiceExpanded = !callVoiceExpanded }
                )
                AnimatedVisibility(visible = callVoiceExpanded) {
                    AudioLabGroupCard(isGlass = isGlass) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AudioLabVoiceRow(
                                badgeContent = {
                                    Text(
                                        text = "HD",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                },
                                badgeColor = badgeTint,
                                title = "Audio quality",
                                subtitle = audioQualitySummary,
                                actionTestTag = "audio_lab_audio_quality_change",
                                onActionClick = onNavigateToCodecs
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(start = 74.dp, end = 16.dp)
                            )
                            AudioLabVoiceRow(
                                badgeContent = {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                badgeColor = badgeTint,
                                title = "Microphone",
                                subtitle = micSummary,
                                actionTestTag = "audio_lab_microphone_change",
                                onActionClick = { showMicSheet = true }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                // ── Section 2: CALL VOLUME ──
                AudioLabSectionHeader(
                    title = "CALL VOLUME",
                    expanded = callVolumeExpanded,
                    onClick = { callVolumeExpanded = !callVolumeExpanded }
                )
                AnimatedVisibility(visible = callVolumeExpanded) {
                    AudioLabGroupCard(isGlass = isGlass) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(badgeTint),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Call output level (dB)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Applied to both SIP & SIM calls. Auto: smart level per output. Manual: set each output yourself (tap a value for Auto, ▶ tests it)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 18.sp
                                    )
                                }
                            }

                            // Preset Segmented Row: Auto | Low | Medium | High | Manual
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AudioOutputPreset.entries.forEach { preset ->
                                    val selected = audioLab.outputPreset == preset
                                    Surface(
                                        onClick = { vm.selectAudioLabOutputPreset(preset) },
                                        shape = RoundedCornerShape(50),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        border = if (selected) null else BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 40.dp)
                                            .testTag("audio_lab_preset_${preset.name.lowercase()}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = preset.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // 2x2 Grid: Earpiece / Loudspeaker / Bluetooth / Headphones
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutputGainCard(
                                        route = AudioOutputRoute.EARPIECE,
                                        icon = Icons.Default.Hearing,
                                        iconTint = Color(0xFFE0A840),
                                        gainDb = audioLab.earpieceDb,
                                        isTesting = testingRoute == AudioOutputRoute.EARPIECE,
                                        onTestClick = { toggleTestTone(AudioOutputRoute.EARPIECE) },
                                        onDecrement = { vm.adjustAudioLabOutputDb(AudioOutputRoute.EARPIECE, -1) },
                                        onIncrement = { vm.adjustAudioLabOutputDb(AudioOutputRoute.EARPIECE, +1) },
                                        onResetAuto = {
                                            vm.resetAudioLabOutputToAuto(AudioOutputRoute.EARPIECE)
                                            Toast.makeText(context, "Earpiece reset to Auto", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutputGainCard(
                                        route = AudioOutputRoute.SPEAKER,
                                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                                        iconTint = badgeTint,
                                        gainDb = audioLab.speakerDb,
                                        isTesting = testingRoute == AudioOutputRoute.SPEAKER,
                                        onTestClick = { toggleTestTone(AudioOutputRoute.SPEAKER) },
                                        onDecrement = { vm.adjustAudioLabOutputDb(AudioOutputRoute.SPEAKER, -1) },
                                        onIncrement = { vm.adjustAudioLabOutputDb(AudioOutputRoute.SPEAKER, +1) },
                                        onResetAuto = {
                                            vm.resetAudioLabOutputToAuto(AudioOutputRoute.SPEAKER)
                                            Toast.makeText(context, "Loudspeaker reset to Auto", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutputGainCard(
                                        route = AudioOutputRoute.BLUETOOTH,
                                        icon = Icons.Default.Bluetooth,
                                        iconTint = Color(0xFF42A5F5),
                                        gainDb = audioLab.bluetoothDb,
                                        isTesting = testingRoute == AudioOutputRoute.BLUETOOTH,
                                        onTestClick = { toggleTestTone(AudioOutputRoute.BLUETOOTH) },
                                        onDecrement = { vm.adjustAudioLabOutputDb(AudioOutputRoute.BLUETOOTH, -1) },
                                        onIncrement = { vm.adjustAudioLabOutputDb(AudioOutputRoute.BLUETOOTH, +1) },
                                        onResetAuto = {
                                            vm.resetAudioLabOutputToAuto(AudioOutputRoute.BLUETOOTH)
                                            Toast.makeText(context, "Bluetooth reset to Auto", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutputGainCard(
                                        route = AudioOutputRoute.HEADPHONES,
                                        icon = Icons.Default.Headphones,
                                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        gainDb = audioLab.headphonesDb,
                                        isTesting = testingRoute == AudioOutputRoute.HEADPHONES,
                                        onTestClick = { toggleTestTone(AudioOutputRoute.HEADPHONES) },
                                        onDecrement = { vm.adjustAudioLabOutputDb(AudioOutputRoute.HEADPHONES, -1) },
                                        onIncrement = { vm.adjustAudioLabOutputDb(AudioOutputRoute.HEADPHONES, +1) },
                                        onResetAuto = {
                                            vm.resetAudioLabOutputToAuto(AudioOutputRoute.HEADPHONES)
                                            Toast.makeText(context, "Headphones reset to Auto", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMicSheet) {
        MicrophoneSettingsSheet(
            preset = audioLab.micPreset,
            micGainDb = audioLab.micGainDb,
            ecEnabled = ecEnabled,
            nsEnabled = nsEnabled,
            agcEnabled = agcEnabled,
            onSelectPreset = { vm.selectMicProfilePreset(it) },
            onGainChange = { vm.setMicGainDb(it) },
            onEcChange = { vm.setGlobalEcEnabled(context, it) },
            onNsChange = { vm.setGlobalNsEnabled(context, it) },
            onAgcChange = { vm.setGlobalAgcEnabled(context, it) },
            onDismiss = { showMicSheet = false }
        )
    }
}

@Composable
private fun AudioLabSectionHeader(
    title: String,
    expanded: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (expanded) Icons.Default.ArrowDropDown else Icons.Default.ArrowRight,
            contentDescription = if (expanded) "Collapse $title" else "Expand $title",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                letterSpacing = 1.1.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun AudioLabGroupCard(
    isGlass: Boolean,
    content: @Composable () -> Unit
) {
    if (isGlass) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(22.dp))
        ) {
            content()
        }
    } else {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            content()
        }
    }
}

@Composable
private fun AudioLabVoiceRow(
    badgeContent: @Composable () -> Unit,
    badgeColor: Color,
    title: String,
    subtitle: String,
    actionTestTag: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onActionClick() }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center
        ) {
            badgeContent()
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        TextButton(
            onClick = onActionClick,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(actionTestTag)
        ) {
            Text(
                text = "Change",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun OutputGainCard(
    route: AudioOutputRoute,
    icon: ImageVector,
    iconTint: Color,
    gainDb: Int,
    isTesting: Boolean,
    onTestClick: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onResetAuto: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = route.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onTestClick,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("audio_lab_play_${route.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = if (isTesting) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isTesting) "Stop ${route.label} test" else "Test ${route.label}",
                        tint = if (isTesting) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onDecrement,
                    enabled = gainDb > AudioLabMath.MIN_OUTPUT_DB,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("audio_lab_dec_${route.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease ${route.label} dB",
                            tint = if (gainDb > AudioLabMath.MIN_OUTPUT_DB) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = AudioLabMath.formatDb(gainDb),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onResetAuto() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("audio_lab_val_${route.name.lowercase()}")
                )

                Surface(
                    onClick = onIncrement,
                    enabled = gainDb < AudioLabMath.MAX_OUTPUT_DB,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("audio_lab_inc_${route.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase ${route.label} dB",
                            tint = if (gainDb < AudioLabMath.MAX_OUTPUT_DB) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MicrophoneSettingsSheet(
    preset: MicProfilePreset,
    micGainDb: Int,
    ecEnabled: Boolean,
    nsEnabled: Boolean,
    agcEnabled: Boolean,
    onSelectPreset: (MicProfilePreset) -> Unit,
    onGainChange: (Int) -> Unit,
    onEcChange: (Boolean) -> Unit,
    onNsChange: (Boolean) -> Unit,
    onAgcChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Microphone Pickup",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Adjust how loudly and cleanly your voice is captured on SIP calls.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MicProfilePreset.entries.forEach { item ->
                    val selected = preset == item
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPreset(item) },
                        label = {
                            Text(
                                text = when (item) {
                                    MicProfilePreset.AUTO -> "Auto"
                                    MicProfilePreset.BOOSTED -> "Boost"
                                    MicProfilePreset.NATURAL -> "Natural"
                                    MicProfilePreset.MANUAL -> "Manual"
                                },
                                maxLines = 1
                            )
                        },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Microphone loudness boost",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = AudioLabMath.formatDb(micGainDb),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = micGainDb.toFloat(),
                    onValueChange = { onGainChange(it.roundToInt()) },
                    valueRange = AudioLabMath.MIN_MIC_DB.toFloat()..AudioLabMath.MAX_MIC_DB.toFloat(),
                    steps = AudioLabMath.MAX_MIC_DB - AudioLabMath.MIN_MIC_DB - 1
                )
            }

            HorizontalDivider()

            MicToggleRow(
                title = "Auto Gain Control",
                subtitle = "Automatically balances your voice volume",
                checked = agcEnabled,
                onCheckedChange = onAgcChange
            )
            MicToggleRow(
                title = "Echo Cancellation",
                subtitle = "Prevents callers from hearing their voice echo",
                checked = ecEnabled,
                onCheckedChange = onEcChange
            )
            MicToggleRow(
                title = "Noise Suppression",
                subtitle = "Filters wind, fan, and street noise",
                checked = nsEnabled,
                onCheckedChange = onNsChange
            )

            if (ecEnabled || nsEnabled) {
                Text(
                    text = "Tip: If callers report a muted mic on some devices, switch Microphone to Natural or turn off Noise/Echo toggles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MicToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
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
