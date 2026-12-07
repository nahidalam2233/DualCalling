package com.ipdial.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.ipdial.NavDest
import com.ipdial.data.model.AppLanguage
import com.ipdial.data.model.CallSession
import com.ipdial.data.model.CallState
import com.ipdial.data.model.UiLabSettings
import com.ipdial.data.model.UiNavBarStyle
import com.ipdial.ui.theme.GlassBlurredButtonBackdrop
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode
import kotlinx.coroutines.launch
import kotlin.math.abs

data class PillNavItem(
    val title: String,
    val icon: ImageVector,
    val route: String
)

@Composable
fun FloatingPillNavBar(
    navController: NavController,
    pagerState: PagerState,
    currentRoute: String,
    callSession: CallSession?,
    showFullIncomingScreen: Boolean,
    onOpenMenu: () -> Unit,
    uiLab: UiLabSettings = UiLabSettings(),
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val isMainScreen = currentRoute == NavDest.Home.route ||
            currentRoute == NavDest.Keypad.route ||
            currentRoute == NavDest.Contacts.route ||
            currentRoute == NavDest.Balance.route

    if (!isMainScreen) return

    val isBengali = uiLab.language == AppLanguage.BENGALI
    val items = remember(isBengali) {
        listOf(
            PillNavItem(if (isBengali) "সাম্প্রতিক" else "Recents", Icons.Default.Home, NavDest.Home.route),
            PillNavItem(if (isBengali) "কীপ্যাড" else "Keypad", Icons.Default.Dialpad, NavDest.Keypad.route),
            PillNavItem(if (isBengali) "কন্টাক্ট" else "Contacts", Icons.Default.Contacts, NavDest.Contacts.route),
            PillNavItem(if (isBengali) "ব্যালেন্স" else "Balance", Icons.Default.AccountBalanceWallet, NavDest.Balance.route)
        )
    }

    val glassMode = LocalGlassMode.current
    val isGlass = glassMode != GlassMode.None
    val isQuartz = glassMode == GlassMode.Quartz

    if (uiLab.navBarStyle == UiNavBarStyle.DOCKED_BAR) {
        NavigationBar(
            windowInsets = WindowInsets.navigationBars,
            containerColor = if (isGlass) MaterialTheme.colorScheme.surface.copy(alpha = 0.88f) else MaterialTheme.colorScheme.surface,
            modifier = modifier.fillMaxWidth()
        ) {
            items.forEachIndexed { index, item ->
                val selected = pagerState.currentPage == index
                NavigationBarItem(
                    selected = selected,
                    onClick = {
                        coroutineScope.launch { pagerState.animateScrollToPage(index) }
                    },
                    icon = { Icon(item.icon, contentDescription = item.title) },
                    label = if (uiLab.showNavLabels || uiLab.navBarStyle == UiNavBarStyle.DOCKED_BAR) {
                        { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    } else null,
                    alwaysShowLabel = uiLab.showNavLabels,
                    modifier = Modifier.testTag("nav_tab_${item.route}")
                )
            }
            NavigationBarItem(
                selected = false,
                onClick = onOpenMenu,
                icon = { Icon(Icons.Default.MoreHoriz, contentDescription = "Menu") },
                label = if (uiLab.showNavLabels || uiLab.navBarStyle == UiNavBarStyle.DOCKED_BAR) {
                    { Text(if (isBengali) "মেনু" else "Menu", maxLines = 1) }
                } else null,
                alwaysShowLabel = uiLab.showNavLabels,
                modifier = Modifier.testTag("nav_menu_button")
            )
        }
        return
    }

    val isCompactDock = uiLab.navBarStyle == UiNavBarStyle.COMPACT_DOCK
    val showLabels = uiLab.showNavLabels && !isCompactDock
    val pillWidth = when {
        isCompactDock -> 186.dp
        showLabels -> 252.dp
        else -> 216.dp
    }
    val pillHeight = when {
        isCompactDock -> 44.dp
        showLabels -> 56.dp
        else -> 50.dp
    }

    val containerShape = RoundedCornerShape(28.dp)
    val containerBgColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)

    val activeIndicatorBg = when {
        isQuartz -> Color.White.copy(alpha = 0.95f)
        isGlass -> Color.White.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    }

    val activeContentColor = when {
        isQuartz -> Color(0xFF007AFF)
        isGlass -> Color.White
        else -> MaterialTheme.colorScheme.primary
    }

    val inactiveContentColor = when {
        isQuartz -> Color.Black.copy(alpha = 0.50f)
        isGlass -> Color.White.copy(alpha = 0.60f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    // Continuous page position for sliding animations
    val scrollPosition = if (isMainScreen) {
        (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 3f)
    } else {
        when (currentRoute) {
            NavDest.Home.route -> 0f
            NavDest.Keypad.route -> 1f
            NavDest.Contacts.route -> 2f
            NavDest.Balance.route -> 3f
            else -> 0f
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Compact Main Navigation Pill with Sliding Background Indicator
        Box(
            modifier = Modifier
                .width(pillWidth)
                .height(pillHeight)
        ) {
            if (isGlass) {
                GlassBlurredButtonBackdrop(
                    shape = containerShape,
                    modifier = Modifier.matchParentSize(),
                    alpha = 0.72f,
                    fillBlurRadius = 11.dp,
                    edgeBlurRadius = 15.dp,
                    rimBlurRadius = 3.dp
                )
            }
            Surface(
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        if (isGlass) {
                            Modifier
                        } else {
                            Modifier
                                .shadow(
                                    elevation = 10.dp,
                                    shape = containerShape,
                                    ambientColor = Color.Black.copy(alpha = 0.12f),
                                    spotColor = Color.Black.copy(alpha = 0.18f)
                                )
                                .clip(containerShape)
                                .background(containerBgColor)
                                .border(1.dp, borderColor, containerShape)
                        }
                    ),
                shape = containerShape,
                color = Color.Transparent,
                tonalElevation = 0.dp
            ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
                val tabWidth = maxWidth / 4f

                // Sliding Indicator Capsule
                Box(
                    modifier = Modifier
                        .offset(x = tabWidth * scrollPosition)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(22.dp))
                        .background(activeIndicatorBg)
                        .then(
                            if (isQuartz) Modifier.border(0.5.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
                            else if (isGlass) Modifier.border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                            else Modifier
                        )
                )

                // 3 Nav Icon Items (No text)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val distance = abs(scrollPosition - index.toFloat()).coerceIn(0f, 1f)
                        val progress = 1f - distance

                        val contentColor = lerp(inactiveContentColor, activeContentColor, progress)
                        val iconSize = (20f + 3f * progress).dp

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("nav_tab_${item.route}")
                                .clip(RoundedCornerShape(22.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true, radius = 24.dp)
                                ) {
                                    if (isMainScreen) {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(index)
                                        }
                                    } else {
                                        navController.popBackStack(
                                            route = navController.graph.findStartDestination().route ?: NavDest.Home.route,
                                            inclusive = false
                                        )
                                        coroutineScope.launch {
                                            pagerState.scrollToPage(index)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = contentColor,
                                    modifier = Modifier.size(if (showLabels) (18f + 2f * progress).dp else iconSize)
                                )
                                if (showLabels) {
                                    Text(
                                        text = item.title,
                                        fontSize = 9.sp,
                                        lineHeight = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (progress > 0.5f) FontWeight.SemiBold else FontWeight.Normal,
                                        color = contentColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // 2. Separate Rounded 3-Dot Button Beside the Navigation Pill
        Box(
            modifier = Modifier.size(pillHeight),
            contentAlignment = Alignment.Center
        ) {
            if (isGlass) {
                GlassBlurredButtonBackdrop(
                    shape = CircleShape,
                    modifier = Modifier.matchParentSize(),
                    alpha = 0.72f,
                    fillBlurRadius = 11.dp,
                    edgeBlurRadius = 15.dp,
                    rimBlurRadius = 3.dp
                )
            }
            Surface(
                onClick = onOpenMenu,
                modifier = Modifier
                    .matchParentSize()
                    .testTag("nav_menu_button")
                    .then(
                        if (isGlass) {
                            Modifier
                        } else {
                            Modifier
                                .shadow(
                                    elevation = 10.dp,
                                    shape = CircleShape,
                                    ambientColor = Color.Black.copy(alpha = 0.12f),
                                    spotColor = Color.Black.copy(alpha = 0.18f)
                                )
                                .clip(CircleShape)
                                .background(containerBgColor)
                                .border(1.dp, borderColor, CircleShape)
                        }
                    ),
                shape = CircleShape,
                color = Color.Transparent,
                tonalElevation = 0.dp
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = "Menu",
                        tint = inactiveContentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

