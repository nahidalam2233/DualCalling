package com.ipdial.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ipdial.R
import com.ipdial.data.model.AppLanguage
import com.ipdial.ui.SipViewModel
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode
import com.ipdial.ui.theme.glass

@Composable
fun AppearanceLanguageScreen(
    vm: SipViewModel,
    onBack: () -> Unit,
    onNavigateToDialPadLab: () -> Unit,
    onNavigateToCallingScreenLab: () -> Unit,
    onNavigateToUiLab: () -> Unit,
    onNavigateToDynamicIsland: () -> Unit,
) {
    val context = LocalContext.current
    val uiLab by vm.uiLabSettings.collectAsState()
    val appIconAlias by vm.appIconAlias.collectAsState()
    val dynamicIsland by vm.dynamicIslandSettings.collectAsState()
    val isGlass = LocalGlassMode.current != GlassMode.None
    val isBengali = uiLab.language == AppLanguage.BENGALI

    var showAppIconDialog by remember { mutableStateOf(false) }
    var showRestartDialog by remember { mutableStateOf(false) }

    if (showAppIconDialog) {
        AlertDialog(
            onDismissRequest = { showAppIconDialog = false },
            title = { Text(if (isBengali) "অ্যাপ আইকন বাছুন" else "Choose App Icon") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val icons = listOf(
                        "Default" to R.drawable.dialduo_icon_fg,
                        "Green" to R.drawable.ic_phone_green,
                        "Blue" to R.drawable.ic_phone_blue,
                        "Red" to R.drawable.ic_phone_red
                    )
                    icons.chunked(2).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { (alias, resId) ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (appIconAlias == alias) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        )
                                        .clickable {
                                            vm.setAppIcon(context, alias)
                                            com.ipdial.util.AppIconHelper.setAppIcon(context, alias)
                                            showAppIconDialog = false
                                            showRestartDialog = true
                                        }
                                        .padding(12.dp)
                                ) {
                                    Image(
                                        painter = painterResource(resId),
                                        contentDescription = alias,
                                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = alias,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (appIconAlias == alias) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppIconDialog = false }) {
                    Text(if (isBengali) "বন্ধ করুন" else "Close")
                }
            }
        )
    }

    if (showRestartDialog) {
        AlertDialog(
            onDismissRequest = { showRestartDialog = false },
            title = { Text(if (isBengali) "অ্যাপ আইকন আপডেট হয়েছে" else "App Icon Updated") },
            text = {
                Text(
                    if (isBengali) "নতুন আইকনটি আপনার ফোনের লঞ্চারে দেখা যেতে কয়েক সেকেন্ড সময় লাগতে পারে।"
                    else "Your home screen launcher may take a few seconds to refresh the new icon."
                )
            },
            confirmButton = {
                TextButton(onClick = { showRestartDialog = false }) { Text("OK") }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isGlass) Color.Transparent else MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Back pill matching the clean "← Settings" top link
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 4.dp, vertical = 8.dp)
                    .testTag("appearance_language_back"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Settings",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isBengali) "সেটিংস" else "Settings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = if (isBengali) "অ্যাপিয়ারেন্স ও ভাষা" else "Appearance & Language",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(Modifier.height(2.dp))

            Text(
                text = if (isBengali) "ল্যাবস" else "LABS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            val cardShape = RoundedCornerShape(22.dp)
            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surface
                ),
                border = if (isGlass) null else BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isGlass) 0.dp else 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isGlass) Modifier.glass(cardShape) else Modifier)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AppearanceLabHubRow(
                        title = if (isBengali) "ডায়াল প্যাড ল্যাব" else "Dial Pad Lab",
                        subtitle = if (isBengali) "মডেল · কী · বাটন · ইফেক্ট" else "Model · keys · buttons · effects",
                        badgeColor = Color(0xFF8B42D8),
                        testTag = "hub_dial_pad_lab",
                        onClick = onNavigateToDialPadLab,
                        badgeContent = {
                            Icon(
                                imageVector = Icons.Default.Dialpad,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )

                    AppearanceLabHubRow(
                        title = if (isBengali) "কলিং স্ক্রিন ল্যাব" else "Calling Screen Lab",
                        subtitle = if (isBengali) "কল স্ক্রিন · টাইমার · বর্ডার" else "Call screens · timer · border",
                        badgeColor = Color(0xFF109954),
                        testTag = "hub_calling_screen_lab",
                        onClick = onNavigateToCallingScreenLab,
                        badgeContent = {
                            Icon(
                                imageVector = Icons.Default.GridView,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )

                    AppearanceLabHubRow(
                        title = if (isBengali) "ইউআই ল্যাব" else "UI Lab",
                        subtitle = if (isBengali) "থিম · ফন্ট · সাইজ · নেভিগেশন" else "Theme · font · size · navigation",
                        badgeColor = Color(0xFF186CEB),
                        testTag = "hub_ui_lab",
                        onClick = onNavigateToUiLab,
                        badgeContent = {
                            Text(
                                text = "Aa",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                    )
                }
            }

            // ── Language Section ──
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isBengali) "অ্যাপের ভাষা" else "LANGUAGE",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surface
                ),
                border = if (isGlass) null else BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isGlass) Modifier.glass(cardShape) else Modifier)
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    AppLanguage.entries.forEachIndexed { idx, lang ->
                        val selected = uiLab.language == lang
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable { vm.updateUiLabSettings { it.copy(language = lang) } }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("language_option_${lang.code}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lang.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = lang.nativeSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        if (idx < AppLanguage.entries.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
                            )
                        }
                    }
                }
            }

            // ── Quick Extras: App Icon & Dynamic Island ──
            Text(
                text = if (isBengali) "অতিরিক্ত কাস্টমাইজেশন" else "IDENTITY & OVERLAY",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Card(
                shape = cardShape,
                colors = CardDefaults.cardColors(
                    containerColor = if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surface
                ),
                border = if (isGlass) null else BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isGlass) Modifier.glass(cardShape) else Modifier)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AppearanceLabHubRow(
                        title = if (isBengali) "অ্যাপ আইকন" else "App Icon",
                        subtitle = appIconAlias,
                        badgeColor = Color(0xFFEA580C),
                        testTag = "hub_app_icon",
                        onClick = { showAppIconDialog = true },
                        badgeContent = {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    AppearanceLabHubRow(
                        title = "Dynamic Island",
                        subtitle = if (dynamicIsland.enabled) "${dynamicIsland.style.label} • ${dynamicIsland.size.label}" else "Floating call capsule over apps",
                        badgeColor = Color(0xFF0891B2),
                        testTag = "hub_dynamic_island",
                        onClick = onNavigateToDynamicIsland,
                        badgeContent = {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun AppearanceLabHubRow(
    title: String,
    subtitle: String,
    badgeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    badgeContent: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                badgeContent()
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
