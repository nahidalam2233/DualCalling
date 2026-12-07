package com.ipdial.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Navigation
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipdial.data.model.AppLanguage
import com.ipdial.data.model.ThemeMode
import com.ipdial.data.model.UiCornerStyle
import com.ipdial.data.model.UiFontFamily
import com.ipdial.data.model.UiNavBarStyle
import com.ipdial.ui.SipViewModel
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode
import com.ipdial.ui.theme.glassTopBar
import com.ipdial.ui.theme.glassTopBarColors
import com.ipdial.ui.theme.themePreviewForMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UiLabScreen(
    vm: SipViewModel,
    onBack: () -> Unit,
    onNavigateToThemeGallery: () -> Unit
) {
    val context = LocalContext.current
    val uiLab by vm.uiLabSettings.collectAsState()
    val themeMode by vm.themeMode.collectAsState()
    val fontSizeMultiplier by vm.fontSizeMultiplier.collectAsState()
    val openDialpadAtLaunch by vm.openDialpadAtLaunch.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val isBengali = uiLab.language == AppLanguage.BENGALI
    val isGlass = LocalGlassMode.current != GlassMode.None

    Scaffold(
        containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (isBengali) "ইউআই ল্যাব" else "UI Lab") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ui_lab_back")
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
                // 1. Theme
                LabSectionTitle(if (isBengali) "থিম (THEME)" else "THEME")
                LabCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onNavigateToThemeGallery() }
                                .padding(vertical = 4.dp)
                                .testTag("ui_lab_open_theme_gallery"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.DisplaySettings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Theme Gallery",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Active: ${themeMode.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open Theme Gallery",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val enabled = if (mode == ThemeMode.Dynamic) Build.VERSION.SDK_INT >= 31 else true
                                val preview = themePreviewForMode(mode, systemDark)
                                FilterChip(
                                    selected = themeMode == mode,
                                    enabled = enabled,
                                    onClick = { vm.setThemeMode(context, mode) },
                                    label = { Text(preview.label) },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(preview.primary)
                                                .border(0.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                        )
                                    },
                                    modifier = Modifier.testTag("ui_lab_theme_${mode.name}")
                                )
                            }
                        }
                    }
                }

                // 2. Font
                LabSectionTitle(if (isBengali) "ফন্ট (FONT)" else "FONT")
                LabCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Font Specimen Card
                        Surface(
                            shape = RoundedCornerShape(uiLab.cornerStyle.baseCornerDp.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF186CEB)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Aa",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp
                                    )
                                }
                                Column {
                                    Text(
                                        text = "DualCalling 01711-000123",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${uiLab.fontFamily.label} • ${uiLab.fontFamily.sampleTag}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            UiFontFamily.entries.forEach { family ->
                                val previewFont = when (family) {
                                    UiFontFamily.SYSTEM -> FontFamily.Default
                                    UiFontFamily.MODERN_SANS -> FontFamily.SansSerif
                                    UiFontFamily.EDITORIAL_SERIF -> FontFamily.Serif
                                    UiFontFamily.TECHNICAL_MONO -> FontFamily.Monospace
                                }
                                FilterChip(
                                    selected = uiLab.fontFamily == family,
                                    onClick = { vm.updateUiLabSettings { it.copy(fontFamily = family) } },
                                    label = { Text(family.label, fontFamily = previewFont) },
                                    modifier = Modifier.testTag("ui_lab_font_${family.name}")
                                )
                            }
                        }
                    }
                }

                // 3. Size & Shape
                LabSectionTitle(if (isBengali) "সাইজ ও কর্নার (SIZE)" else "SIZE")
                LabCard(isGlass = isGlass) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Text Size",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val fontOptions = listOf(
                            "Small" to 0.85f,
                            "Normal" to 1.0f,
                            "Large" to 1.15f,
                            "Extra Large" to 1.25f
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            fontOptions.forEach { (label, mult) ->
                                val selected = kotlin.math.abs(fontSizeMultiplier - mult) < 0.04f
                                FilterChip(
                                    selected = selected,
                                    onClick = { vm.setFontSize(context, mult) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("ui_lab_size_$label")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                        Text(
                            text = "Card & Button Corners",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            UiCornerStyle.entries.forEach { corner ->
                                FilterChip(
                                    selected = uiLab.cornerStyle == corner,
                                    onClick = { vm.updateUiLabSettings { it.copy(cornerStyle = corner) } },
                                    label = { Text(corner.label) },
                                    modifier = Modifier.testTag("ui_lab_corner_${corner.name}")
                                )
                            }
                        }
                    }
                }

                // 4. Navigation
                LabSectionTitle(if (isBengali) "নেভিগেশন (NAVIGATION)" else "NAVIGATION")
                LabCard(isGlass = isGlass) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        UiNavBarStyle.entries.forEachIndexed { idx, navStyle ->
                            LabChoiceRow(
                                icon = Icons.Default.Navigation,
                                title = navStyle.label,
                                subtitle = navStyle.subtitle,
                                selected = uiLab.navBarStyle == navStyle,
                                testTag = "ui_lab_nav_${navStyle.name}",
                                onClick = { vm.updateUiLabSettings { it.copy(navBarStyle = navStyle) } }
                            )
                            if (idx < UiNavBarStyle.entries.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 60.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )

                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LabToggleRow(
                                title = "Show Tab Labels",
                                subtitle = "Show text labels alongside icons in the navigation bar",
                                checked = uiLab.showNavLabels || uiLab.navBarStyle == UiNavBarStyle.DOCKED_BAR,
                                testTag = "ui_lab_nav_labels",
                                onCheckedChange = { checked ->
                                    vm.updateUiLabSettings { it.copy(showNavLabels = checked) }
                                }
                            )
                            LabToggleRow(
                                title = "Open Dialpad at Launch",
                                subtitle = "Start directly on Keypad instead of Recents",
                                checked = openDialpadAtLaunch,
                                testTag = "ui_lab_open_dialpad_launch",
                                onCheckedChange = { vm.setOpenDialpadAtLaunch(it) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
