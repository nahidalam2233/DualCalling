package com.ipdial.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipdial.data.model.AppLanguage
import com.ipdial.data.model.CallingBorderStyle
import com.ipdial.data.model.CallingScreenLabSettings
import com.ipdial.data.model.CallingScreenLayout
import com.ipdial.data.model.CallingTimerStyle
import com.ipdial.data.model.IncomingCallMode
import com.ipdial.ui.SipViewModel
import com.ipdial.ui.theme.EndRed
import com.ipdial.ui.theme.ForestGreen
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode
import com.ipdial.ui.theme.glass
import com.ipdial.ui.theme.glassTopBar
import com.ipdial.ui.theme.glassTopBarColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CallingScreenLabScreen(
    vm: SipViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lab by vm.callingScreenLabSettings.collectAsState()
    val incomingMode by vm.incomingCallMode.collectAsState()
    val fullScreenPhoto by vm.fullScreenContactPhoto.collectAsState()
    val uiLab by vm.uiLabSettings.collectAsState()
    val isBengali = uiLab.language == AppLanguage.BENGALI
    val isGlass = LocalGlassMode.current != GlassMode.None

    Scaffold(
        containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (isBengali) "কলিং স্ক্রিন ল্যাব" else "Calling Screen Lab") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("calling_screen_lab_back")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                    .widthIn(max = 620.dp)
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Interactive Stage Preview
                CallingScreenLivePreviewCard(
                    lab = lab,
                    incomingMode = incomingMode,
                    isGlass = isGlass
                )

                // 1. Call Screens
                LabSectionTitle(if (isBengali) "কল স্ক্রিন (CALL SCREENS)" else "CALL SCREENS")
                LabCard(isGlass = isGlass) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        CallingScreenLayout.entries.forEachIndexed { idx, layoutOption ->
                            LabChoiceRow(
                                icon = Icons.Default.GridView,
                                title = layoutOption.label,
                                subtitle = layoutOption.subtitle,
                                selected = lab.layout == layoutOption,
                                testTag = "calling_lab_layout_${layoutOption.name}",
                                onClick = {
                                    vm.updateCallingScreenLabSettings { it.copy(layout = layoutOption) }
                                }
                            )
                            if (idx < CallingScreenLayout.entries.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 60.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }

                LabCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Incoming Call Answer Style",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilterChip(
                                selected = incomingMode == IncomingCallMode.Slider,
                                onClick = { vm.setIncomingCallMode(context, IncomingCallMode.Slider) },
                                label = { Text("Swipe Slider") },
                                leadingIcon = {
                                    Icon(Icons.Default.SwipeRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("calling_lab_incoming_slider")
                            )
                            FilterChip(
                                selected = incomingMode == IncomingCallMode.Buttons,
                                onClick = { vm.setIncomingCallMode(context, IncomingCallMode.Buttons) },
                                label = { Text("Tap Buttons") },
                                leadingIcon = {
                                    Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.testTag("calling_lab_incoming_buttons")
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        LabToggleRow(
                            title = "Full-Screen Contact Photo",
                            subtitle = "Show caller's full-bleed photo behind call controls",
                            checked = fullScreenPhoto,
                            testTag = "calling_lab_fullscreen_photo",
                            onCheckedChange = { vm.setFullScreenContactPhoto(it) }
                        )
                    }
                }

                // 2. Timer
                LabSectionTitle(if (isBengali) "কল টাইমার (TIMER)" else "TIMER")
                LabCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Timer Display Style",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CallingTimerStyle.entries.forEach { timerOption ->
                                FilterChip(
                                    selected = lab.timerStyle == timerOption,
                                    onClick = { vm.updateCallingScreenLabSettings { it.copy(timerStyle = timerOption) } },
                                    label = { Text(timerOption.label) },
                                    modifier = Modifier.testTag("calling_lab_timer_${timerOption.name}")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        LabToggleRow(
                            title = "Show HD Codec Badge",
                            subtitle = "Display HD / Opus / EVS pill when HD voice is active",
                            checked = lab.showHdBadge,
                            testTag = "calling_lab_hd_badge",
                            onCheckedChange = { checked ->
                                vm.updateCallingScreenLabSettings { it.copy(showHdBadge = checked) }
                            }
                        )
                        LabToggleRow(
                            title = "Show Line / SIM Badge",
                            subtitle = "Display SIP account or SIM slot label at top of call screen",
                            checked = lab.showLineBadge,
                            testTag = "calling_lab_line_badge",
                            onCheckedChange = { checked ->
                                vm.updateCallingScreenLabSettings { it.copy(showLineBadge = checked) }
                            }
                        )
                    }
                }

                // 3. Border & Visuals
                LabSectionTitle(if (isBengali) "বর্ডার ও এফেক্ট (BORDER)" else "BORDER")
                LabCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Caller Card & Avatar Border",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CallingBorderStyle.entries.forEach { borderOption ->
                                FilterChip(
                                    selected = lab.borderStyle == borderOption,
                                    onClick = { vm.updateCallingScreenLabSettings { it.copy(borderStyle = borderOption) } },
                                    label = { Text(borderOption.label) },
                                    modifier = Modifier.testTag("calling_lab_border_${borderOption.name}")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        LabToggleRow(
                            title = "Live Audio Waveform Ring",
                            subtitle = "Animate equalizer bars behind caller avatar while speaking",
                            checked = lab.showWaveform,
                            testTag = "calling_lab_waveform",
                            onCheckedChange = { checked ->
                                vm.updateCallingScreenLabSettings { it.copy(showWaveform = checked) }
                            }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun CallingScreenLivePreviewCard(
    lab: CallingScreenLabSettings,
    incomingMode: IncomingCallMode,
    isGlass: Boolean
) {
    val cardShape = RoundedCornerShape(22.dp)
    val cardBorder: BorderStroke? = when (lab.borderStyle) {
        CallingBorderStyle.SOFT -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        CallingBorderStyle.ACCENT_GLOW -> BorderStroke(1.8.dp, ForestGreen.copy(alpha = 0.65f))
        CallingBorderStyle.CRISP_OUTLINE -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        CallingBorderStyle.NONE -> null
    }
    val stageBg = when (lab.layout) {
        CallingScreenLayout.IMMERSIVE -> Brush.verticalGradient(
            listOf(Color(0xFF0F2620), Color(0xFF101924))
        )
        CallingScreenLayout.MINIMAL -> Brush.verticalGradient(
            listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background)
        )
        CallingScreenLayout.CLASSIC -> Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                MaterialTheme.colorScheme.surface
            )
        )
    }
    val textColor = if (lab.layout == CallingScreenLayout.IMMERSIVE) Color.White else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (lab.layout == CallingScreenLayout.IMMERSIVE) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surface),
        border = cardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isGlass) Modifier.glass(cardShape) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(stageBg)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE CALL STAGE",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (lab.layout == CallingScreenLayout.IMMERSIVE) Color(0xFF34D399) else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${lab.layout.label} · ${incomingMode.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = subTextColor
                )
            }

            if (lab.showLineBadge) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = textColor.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = "SIM 1 · HD Voice",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ForestGreen)
                    .then(
                        when (lab.borderStyle) {
                            CallingBorderStyle.ACCENT_GLOW -> Modifier.border(3.dp, Color(0xFF34D399), CircleShape)
                            CallingBorderStyle.CRISP_OUTLINE -> Modifier.border(2.dp, Color.White, CircleShape)
                            CallingBorderStyle.SOFT -> Modifier.border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                            CallingBorderStyle.NONE -> Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("A", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }

            Text(
                text = "Arafat Rahman",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )

            when (lab.timerStyle) {
                CallingTimerStyle.STANDARD -> {
                    Text(
                        text = "02:18",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
                CallingTimerStyle.LIVE_PILL -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ForestGreen.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, ForestGreen.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF34D399)))
                            Text(
                                text = "02:18",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }
                }
                CallingTimerStyle.COMPACT_MONO -> {
                    Text(
                        text = "REC 02:18 · LIVE",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (lab.layout == CallingScreenLayout.IMMERSIVE) Color(0xFF34D399) else MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = CircleShape, color = textColor.copy(alpha = 0.12f), modifier = Modifier.size(36.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MicOff, contentDescription = null, tint = textColor, modifier = Modifier.size(16.dp))
                    }
                }
                Surface(shape = RoundedCornerShape(18.dp), color = EndRed, modifier = Modifier.height(36.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.CallEnd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("End", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (lab.showHdBadge) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "HD",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
