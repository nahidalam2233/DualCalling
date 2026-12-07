package com.ipdial.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.AlignHorizontalLeft
import androidx.compose.material.icons.automirrored.filled.AlignHorizontalRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.GridOn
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipdial.data.model.AppLanguage
import com.ipdial.data.model.DialPadCallButtonStyle
import com.ipdial.data.model.DialPadKeyShape
import com.ipdial.data.model.DialPadKeySize
import com.ipdial.data.model.DialPadLabSettings
import com.ipdial.data.model.DialPadPressEffect
import com.ipdial.data.model.KeypadDesign
import com.ipdial.ui.SipViewModel
import com.ipdial.ui.theme.ForestGreen
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode
import com.ipdial.ui.theme.glass
import com.ipdial.ui.theme.glassTopBar
import com.ipdial.ui.theme.glassTopBarColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DialPadLabScreen(
    vm: SipViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val keypadDesign by vm.keypadDesign.collectAsState()
    val lab by vm.dialPadLabSettings.collectAsState()
    val dialpadVibrate by vm.dialpadVibrate.collectAsState()
    val dialpadBeep by vm.dialpadBeep.collectAsState()
    val uiLab by vm.uiLabSettings.collectAsState()
    val isBengali = uiLab.language == AppLanguage.BENGALI
    val isGlass = LocalGlassMode.current != GlassMode.None

    Scaffold(
        containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (isBengali) "ডায়াল প্যাড ল্যাব" else "Dial Pad Lab") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("dial_pad_lab_back")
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
                // Live Miniature Preview Stage
                DialPadLivePreviewCard(
                    design = keypadDesign,
                    lab = lab,
                    isGlass = isGlass
                )

                // 1. Model
                LabSectionTitle(if (isBengali) "মডেল (MODEL)" else "MODEL")
                LabCard(isGlass = isGlass) {
                    val models = listOf(
                        Triple(KeypadDesign.Rounded, "Rounded", Icons.Default.Dialpad to "Floating circular keys"),
                        Triple(KeypadDesign.Grid, "Grid", Icons.Default.GridOn to "Classic flat divider grid"),
                        Triple(KeypadDesign.Ring, "Ring", Icons.Default.DonutLarge to "Rotary dial with center call"),
                        Triple(KeypadDesign.OneHandLeft, "One Hand Left", Icons.AutoMirrored.Filled.AlignHorizontalLeft to "Compact left-thumb layout"),
                        Triple(KeypadDesign.OneHandRight, "One Hand Right", Icons.AutoMirrored.Filled.AlignHorizontalRight to "Compact right-thumb layout"),
                    )
                    models.forEachIndexed { idx, (design, label, iconDesc) ->
                        val selected = keypadDesign == design
                        LabChoiceRow(
                            icon = iconDesc.first,
                            title = label,
                            subtitle = iconDesc.second,
                            selected = selected,
                            testTag = "dial_lab_model_${design.name}",
                            onClick = { vm.setKeypadDesign(context, design) }
                        )
                        if (idx < models.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 60.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                        }
                    }
                }

                // 2. Keys
                LabSectionTitle(if (isBengali) "কী কাস্টমাইজেশন (KEYS)" else "KEYS")
                LabCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Key Size",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DialPadKeySize.entries.forEach { sizeOption ->
                                FilterChip(
                                    selected = lab.keySize == sizeOption,
                                    onClick = { vm.updateDialPadLabSettings { it.copy(keySize = sizeOption) } },
                                    label = { Text(sizeOption.label) },
                                    modifier = Modifier.testTag("dial_lab_key_size_${sizeOption.name}")
                                )
                            }
                        }

                        Text(
                            text = "Key Shape",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DialPadKeyShape.entries.forEach { shapeOption ->
                                FilterChip(
                                    selected = lab.keyShape == shapeOption,
                                    onClick = { vm.updateDialPadLabSettings { it.copy(keyShape = shapeOption) } },
                                    label = { Text(shapeOption.label) },
                                    modifier = Modifier.testTag("dial_lab_key_shape_${shapeOption.name}")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        LabToggleRow(
                            title = "Show ABC Sub-Letters",
                            subtitle = "Display alphabet hints under digits 2–9",
                            checked = lab.showSubLetters,
                            testTag = "dial_lab_show_letters",
                            onCheckedChange = { checked ->
                                vm.updateDialPadLabSettings { it.copy(showSubLetters = checked) }
                            }
                        )
                        LabToggleRow(
                            title = "Speed Dial Indicators",
                            subtitle = "Show subtle dot on keys assigned to speed dial",
                            checked = lab.showSpeedDialBadge,
                            testTag = "dial_lab_speed_dots",
                            onCheckedChange = { checked ->
                                vm.updateDialPadLabSettings { it.copy(showSpeedDialBadge = checked) }
                            }
                        )
                    }
                }

                // 3. Buttons
                LabSectionTitle(if (isBengali) "কল বাটন (BUTTONS)" else "BUTTONS")
                LabCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Call Button Style",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DialPadCallButtonStyle.entries.forEach { btnStyle ->
                                FilterChip(
                                    selected = lab.callButtonStyle == btnStyle,
                                    onClick = { vm.updateDialPadLabSettings { it.copy(callButtonStyle = btnStyle) } },
                                    label = { Text(btnStyle.label) },
                                    modifier = Modifier.testTag("dial_lab_call_btn_${btnStyle.name}")
                                )
                            }
                        }
                    }
                }

                // 4. Effects
                LabSectionTitle(if (isBengali) "ইফেক্ট ও সাউন্ড (EFFECTS)" else "EFFECTS")
                LabCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Key Press Animation",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DialPadPressEffect.entries.forEach { effect ->
                                FilterChip(
                                    selected = lab.pressEffect == effect,
                                    onClick = { vm.updateDialPadLabSettings { it.copy(pressEffect = effect) } },
                                    label = { Text(effect.label) },
                                    modifier = Modifier.testTag("dial_lab_effect_${effect.name}")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        LabToggleRow(
                            title = "Vibrate on Keypress",
                            subtitle = "Tactile haptic pulse on each digit tap",
                            checked = dialpadVibrate,
                            testTag = "dial_lab_vibrate",
                            onCheckedChange = { vm.setDialpadVibrate(it) }
                        )
                        LabToggleRow(
                            title = "Dialpad DTMF Beeps",
                            subtitle = "Play crisp DTMF tone when tapping keys",
                            checked = dialpadBeep,
                            testTag = "dial_lab_beeps",
                            onCheckedChange = { vm.setDialpadBeep(it) }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun DialPadLivePreviewCard(
    design: KeypadDesign,
    lab: DialPadLabSettings,
    isGlass: Boolean
) {
    val previewShape = RoundedCornerShape(22.dp)
    val keyCorner = when (lab.keyShape) {
        DialPadKeyShape.CIRCLE -> 50
        DialPadKeyShape.SQUIRCLE -> 28
        DialPadKeyShape.PILL -> 38
        DialPadKeyShape.MODEL_DEFAULT -> when (design) {
            KeypadDesign.Grid -> 12
            KeypadDesign.OneHandLeft, KeypadDesign.OneHandRight -> 32
            KeypadDesign.Rounded, KeypadDesign.Ring -> 50
        }
    }
    val keyHeight = when (lab.keySize) {
        DialPadKeySize.COMPACT -> 38.dp
        DialPadKeySize.STANDARD -> 44.dp
        DialPadKeySize.LARGE -> 50.dp
    }

    Card(
        shape = previewShape,
        colors = CardDefaults.cardColors(
            containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surface
        ),
        border = if (isGlass) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isGlass) Modifier.glass(previewShape) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE KEYPAD PREVIEW",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${design.name} · ${lab.keySize.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "+880 1711-000123",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )

            val sampleRow = listOf("1" to "", "2" to "ABC", "3" to "DEF")
            val alignment = when (design) {
                KeypadDesign.OneHandLeft -> Alignment.Start
                KeypadDesign.OneHandRight -> Alignment.End
                else -> Alignment.CenterHorizontally
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = alignment
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(
                        if (design == KeypadDesign.OneHandLeft || design == KeypadDesign.OneHandRight) 0.78f else 0.92f
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    sampleRow.forEach { (d, sub) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(keyHeight)
                                .clip(RoundedCornerShape(percent = keyCorner))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f))
                                .then(
                                    if (design == KeypadDesign.Ring) {
                                        Modifier.border(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                            RoundedCornerShape(percent = keyCorner)
                                        )
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (lab.showSpeedDialBadge && d == "2") {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 8.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = d,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (lab.showSubLetters && sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val callButtonWidth = when (lab.callButtonStyle) {
                DialPadCallButtonStyle.WIDE_BAR -> 220.dp
                DialPadCallButtonStyle.COMPACT_CIRCLE -> 52.dp
                DialPadCallButtonStyle.CLASSIC -> 128.dp
            }
            Box(
                modifier = Modifier
                    .width(callButtonWidth)
                    .height(46.dp)
                    .clip(CircleShape)
                    .background(ForestGreen),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    if (lab.callButtonStyle == DialPadCallButtonStyle.WIDE_BAR) {
                        Text(
                            text = "Call",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LabSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
internal fun LabCard(
    isGlass: Boolean,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surface
        ),
        border = if (isGlass) null else BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isGlass) Modifier.glass(shape) else Modifier)
    ) {
        content()
    }
}

@Composable
internal fun LabChoiceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f) else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            androidx.compose.material3.RadioButton(selected = selected, onClick = null)
        }
    }
}

@Composable
internal fun LabToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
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
