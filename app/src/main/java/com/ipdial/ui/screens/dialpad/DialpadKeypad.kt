package com.ipdial.ui.screens.dialpad

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.scale
import com.ipdial.data.model.AppearanceLabPolicy
import com.ipdial.data.model.DialPadKeyShape
import com.ipdial.data.model.DialPadLabSettings
import com.ipdial.data.model.DialPadPressEffect
import com.ipdial.data.model.KeypadDesign
import com.ipdial.ui.theme.ForestGreen
import com.ipdial.ui.theme.GlassBlurredButtonBackdrop
import com.ipdial.ui.theme.GlassColoredButtonBackdrop
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode

fun KeypadDesign.isOneHanded(): Boolean =
    this == KeypadDesign.OneHandLeft || this == KeypadDesign.OneHandRight

fun oneHandKeypadWidth(availableWidth: Dp, isWide: Boolean, inSidePane: Boolean = false): Dp {
    if (inSidePane) {
        return minOf(availableWidth * 0.88f, 260.dp).coerceAtLeast(minOf(availableWidth, 180.dp))
    }
    val cap = if (isWide) 320.dp else 284.dp
    return minOf(availableWidth * 0.78f, cap)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialpadKeypad(
    keys: List<Triple<String, String, Nothing?>>,
    design: KeypadDesign,
    onKeyPress: (Char) -> Unit,
    onZeroLongPress: () -> Unit,
    onCallClick: (() -> Unit)? = null,
    fitWithinWidth: Dp? = null,
    vibrateOnPress: Boolean = true,
    showDigits: Boolean = true,
    speedDialDigits: Set<Int> = emptySet(),
    onSpeedDialLongPress: ((Int) -> Unit)? = null,
    dialPadLab: DialPadLabSettings = DialPadLabSettings(),
) {
    val haptic = LocalHapticFeedback.current
    val glassMode = LocalGlassMode.current
    val isGlass = glassMode != GlassMode.None
    val configuration = LocalConfiguration.current
    val isWide = configuration.screenWidthDp > 600
    val isLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val horizontalPadding = if (isWide && !isLandscape) (configuration.screenWidthDp * 0.2f).dp else 64.dp
    val baseKeySizeDp = if (isWide) 80f else if (isLandscape) 52f else 68f
    val baseGridHeightDp = if (isWide) 64f else if (isLandscape) 40f else 52f
    val baseKeySize = AppearanceLabPolicy.clampedKeySize(baseKeySizeDp, dialPadLab.keySize, 42f, 88f).dp
    val baseGridHeight = AppearanceLabPolicy.clampedKeySize(baseGridHeightDp, dialPadLab.keySize, 38f, 76f).dp
    val baseRowSpacing = if (isWide) 16.dp else if (isLandscape) 6.dp else 10.dp

    // When placed in a side pane (landscape two-pane), scale sizing down so the
    // keypad always fits the available width and height on any device.
    val paneWidth = fitWithinWidth
    val rowSpacing = if (paneWidth != null) 10.dp else baseRowSpacing
    val keySize = if (paneWidth != null) {
        maxOf(44.dp, minOf(52.dp, (paneWidth - 48.dp - rowSpacing * 2) / 3f))
    } else baseKeySize
    val gridHeight = if (paneWidth != null) 52.dp else baseGridHeight

    val resolvedRoundedShape = when (dialPadLab.keyShape) {
        DialPadKeyShape.MODEL_DEFAULT, DialPadKeyShape.CIRCLE -> CircleShape
        DialPadKeyShape.SQUIRCLE -> RoundedCornerShape(18.dp)
        DialPadKeyShape.PILL -> RoundedCornerShape(26.dp)
    }
    val resolvedOneHandShape = when (dialPadLab.keyShape) {
        DialPadKeyShape.MODEL_DEFAULT -> RoundedCornerShape(18.dp)
        DialPadKeyShape.CIRCLE -> CircleShape
        DialPadKeyShape.SQUIRCLE -> RoundedCornerShape(14.dp)
        DialPadKeyShape.PILL -> RoundedCornerShape(26.dp)
    }

    if (design == KeypadDesign.Rounded) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (paneWidth != null) 24.dp else if (isLandscape) 24.dp else horizontalPadding),
            verticalArrangement = Arrangement.spacedBy(rowSpacing)
        ) {
            keys.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(rowSpacing)
                ) {
                    row.forEach { (digit, sub, _) ->
                        val digitInt = digit.toIntOrNull()
                        val isSpeedDigit = digitInt != null && digitInt in 1..9
                        val hasSpeedDial = isSpeedDigit && digitInt in speedDialDigits
                        val keyLongClick: (() -> Unit)? = when {
                            digit == "0" -> {
                                {
                                    if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onZeroLongPress()
                                }
                            }
                            isSpeedDigit && onSpeedDialLongPress != null -> {
                                {
                                    if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSpeedDialLongPress(digitInt!!)
                                }
                            }
                            else -> null
                        }
                        DialKeyRounded(
                            digit = digit,
                            subLabel = if (dialPadLab.showSubLetters) sub else "",
                            keySize = keySize,
                            shape = resolvedRoundedShape,
                            pressEffect = dialPadLab.pressEffect,
                            showDigit = showDigits,
                            hasSpeedDial = hasSpeedDial && dialPadLab.showSpeedDialBadge,
                            onClick = {
                                if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onKeyPress(digit[0])
                            },
                            onLongClick = keyLongClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    } else if (design == KeypadDesign.Ring) {
        // Rotary dial: 0 at bottom, with * and # flanking it.
        val angularPos = mapOf(
            "1" to 150f, "2" to 180f, "3" to 210f, "4" to 240f,
            "5" to 270f, "6" to 300f, "7" to 330f, "8" to 0f, "9" to 30f,
            "#" to 60f, "0" to 90f, "*" to 120f
        )
        val rotarySizePx = if (paneWidth != null) {
            maxOf(210f, minOf(270f, paneWidth.value - 8f))
        } else if (isWide) 360f else if (isLandscape) 270f else 310f
        val rotarySize = rotarySizePx.dp
        val keyRadius = if (paneWidth != null) rotarySize * 0.18f else if (isWide) 58.dp else if (isLandscape) 46.dp else 56.dp
        val centerSize = if (paneWidth != null) rotarySize * 0.32f else if (isWide) 100.dp else 92.dp
        val ringPadding = (if (isLandscape) 14f else 16f).dp
        val orbitRadius = (rotarySizePx / 2f - keyRadius.value / 2f - ringPadding.value).dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(rotarySize),
            contentAlignment = Alignment.Center
        ) {
            keys.forEachIndexed { index, (digit, sub, _) ->
                val angleDeg = angularPos[digit] ?: (index * (360f / keys.size))
                val radians = Math.toRadians(angleDeg.toDouble())
                val dx = (kotlin.math.cos(radians) * orbitRadius.value).toFloat().dp
                val dy = (kotlin.math.sin(radians) * orbitRadius.value).toFloat().dp
                val digitInt = digit.toIntOrNull()
                val isSpeedDigit = digitInt != null && digitInt in 1..9
                val hasSpeedDial = isSpeedDigit && digitInt in speedDialDigits
                val keyLongClick: (() -> Unit)? = when {
                    digit == "0" -> {
                        {
                            if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onZeroLongPress()
                        }
                    }
                    isSpeedDigit && onSpeedDialLongPress != null -> {
                        {
                            if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSpeedDialLongPress(digitInt!!)
                        }
                    }
                    else -> null
                }

                RotaryKey(
                    digit = digit,
                    subLabel = if (dialPadLab.showSubLetters) sub else "",
                    keySize = keyRadius,
                    showDigit = showDigits,
                    hasSpeedDial = hasSpeedDial && dialPadLab.showSpeedDialBadge,
                    onClick = {
                        if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onKeyPress(digit[0])
                    },
                    onLongClick = keyLongClick,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = dx, y = dy)
                )
            }

            // Central green call button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(centerSize)
            ) {
                if (isGlass) {
                    GlassColoredButtonBackdrop(
                        color = ForestGreen,
                        shape = CircleShape,
                        modifier = Modifier.matchParentSize()
                    )
                }
                Surface(
                    onClick = { onCallClick?.invoke() },
                    shape = CircleShape,
                    color = if (isGlass) Color.Transparent else ForestGreen,
                    modifier = Modifier
                        .matchParentSize()
                        .then(if (isGlass) Modifier else Modifier.shadow(elevation = 12.dp, shape = CircleShape))
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Call",
                            tint = Color.White,
                            modifier = Modifier.size(centerSize * 0.42f)
                        )
                    }
                }
            }
        }
    } else if (design.isOneHanded()) {
        val isLeft = design == KeypadDesign.OneHandLeft
        val outerMargin = if (paneWidth != null) 4.dp else 14.dp
        val keyGap = if (paneWidth != null) 6.dp else 8.dp
        val oneHandHeight = if (paneWidth != null) 48.dp else if (isLandscape) 48.dp else 56.dp

        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth()
        ) {
            val availWidth = paneWidth ?: maxWidth
            val blockWidth = oneHandKeypadWidth(
                availableWidth = availWidth,
                isWide = isWide,
                inSidePane = paneWidth != null
            )
            val blockAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd

            Column(
                modifier = Modifier
                    .align(blockAlignment)
                    .padding(
                        start = if (isLeft) outerMargin else 0.dp,
                        end = if (!isLeft) outerMargin else 0.dp
                    )
                    .width(blockWidth),
                verticalArrangement = Arrangement.spacedBy(keyGap)
            ) {
                keys.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(keyGap)
                    ) {
                        row.forEach { (digit, sub, _) ->
                            val digitInt = digit.toIntOrNull()
                            val isSpeedDigit = digitInt != null && digitInt in 1..9
                            val hasSpeedDial = isSpeedDigit && digitInt in speedDialDigits
                            val keyLongClick: (() -> Unit)? = when {
                                digit == "0" -> {
                                    {
                                        if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onZeroLongPress()
                                    }
                                }
                                isSpeedDigit && onSpeedDialLongPress != null -> {
                                    {
                                        if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSpeedDialLongPress(digitInt!!)
                                    }
                                }
                                else -> null
                            }
                            val scaledOneHandHeight = AppearanceLabPolicy.clampedKeySize(
                                oneHandHeight.value,
                                dialPadLab.keySize,
                                40f,
                                68f
                            ).dp
                            DialKeyOneHand(
                                digit = digit,
                                subLabel = if (dialPadLab.showSubLetters) sub else "",
                                height = scaledOneHandHeight,
                                shape = resolvedOneHandShape,
                                pressEffect = dialPadLab.pressEffect,
                                showDigit = showDigits,
                                hasSpeedDial = hasSpeedDial && dialPadLab.showSpeedDialBadge,
                                onClick = {
                                    if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onKeyPress(digit[0])
                                },
                                onLongClick = keyLongClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    } else {
        val gridDividerThickness = if (isGlass) 0.5.dp else 1.dp
        val gridDividerColor = when (glassMode) {
            GlassMode.Quartz -> Color(0xFF0F172A).copy(alpha = 0.09f)
            GlassMode.Obsidian -> Color.White.copy(alpha = 0.12f)
            GlassMode.None -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 0.dp)
                .background(if (isGlass) Color.Transparent else MaterialTheme.colorScheme.surface)
        ) {
            HorizontalDivider(thickness = gridDividerThickness, color = gridDividerColor)
            keys.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(gridHeight)
                ) {
                    row.forEachIndexed { colIndex, (digit, sub, _) ->
                        val digitInt = digit.toIntOrNull()
                        val isSpeedDigit = digitInt != null && digitInt in 1..9
                        val hasSpeedDial = isSpeedDigit && digitInt in speedDialDigits
                        val keyLongClick: (() -> Unit)? = when {
                            digit == "0" -> {
                                {
                                    if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onZeroLongPress()
                                }
                            }
                            isSpeedDigit && onSpeedDialLongPress != null -> {
                                {
                                    if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSpeedDialLongPress(digitInt!!)
                                }
                            }
                            else -> null
                        }
                        DialKey(
                            digit = digit,
                            subLabel = if (dialPadLab.showSubLetters) sub else "",
                            height = gridHeight,
                            pressEffect = dialPadLab.pressEffect,
                            showDigit = showDigits,
                            hasSpeedDial = hasSpeedDial && dialPadLab.showSpeedDialBadge,
                            onClick = {
                                if (vibrateOnPress) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onKeyPress(digit[0])
                            },
                            onLongClick = keyLongClick,
                            modifier = Modifier.weight(1f)
                        )
                        if (colIndex < 2) {
                            VerticalDivider(
                                thickness = gridDividerThickness,
                                color = gridDividerColor,
                                modifier = Modifier.fillMaxHeight()
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = gridDividerThickness, color = gridDividerColor)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialKeyRounded(
    digit: String,
    subLabel: String,
    keySize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    showDigit: Boolean = true,
    hasSpeedDial: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    pressEffect: DialPadPressEffect = DialPadPressEffect.BOUNCE,
    modifier: Modifier = Modifier
) {
    val isGlass = LocalGlassMode.current != GlassMode.None
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && pressEffect == DialPadPressEffect.BOUNCE) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "key_bounce"
    )
    val glowHighlight = pressed && pressEffect == DialPadPressEffect.GLOW

    Box(
        modifier = modifier
            .height(keySize)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(keySize)
        ) {
            if (isGlass) {
                GlassBlurredButtonBackdrop(
                    shape = shape,
                    modifier = Modifier.matchParentSize(),
                    fillBlurRadius = 10.dp,
                    edgeBlurRadius = 14.dp,
                    rimBlurRadius = 3.dp
                )
            }
            Surface(
                shape = shape,
                color = when {
                    glowHighlight -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    isGlass -> Color.Transparent
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                },
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(),
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
            ) {
            Box(contentAlignment = Alignment.Center) {
                if (hasSpeedDial) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 10.dp)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (showDigit) {
                        Text(
                            text = digit,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontWeight = FontWeight.Normal,
                                fontSize = if (keySize > 70.dp) 38.sp else 32.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = if (keySize > 70.dp) 38.sp else 32.sp
                        )
                    }
                    if (subLabel.isNotBlank() && digit.any { it.isDigit() }) {
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                            fontSize = if (keySize > 70.dp) 14.sp else 12.sp,
                            lineHeight = if (keySize > 70.dp) 14.sp else 12.sp
                        )
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RotaryKey(
    digit: String,
    subLabel: String,
    keySize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    showDigit: Boolean = true,
    hasSpeedDial: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isGlass = LocalGlassMode.current != GlassMode.None
    val ringColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    Box(
        modifier = modifier.size(keySize),
        contentAlignment = Alignment.Center
    ) {
        if (isGlass) {
            GlassBlurredButtonBackdrop(
                shape = CircleShape,
                modifier = Modifier.matchParentSize(),
                fillBlurRadius = 9.dp,
                edgeBlurRadius = 13.dp,
                rimBlurRadius = 3.dp
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .then(
                    if (isGlass) {
                        Modifier
                    } else {
                        Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), CircleShape)
                            .border(2.dp, ringColor, CircleShape)
                    }
                )
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            contentAlignment = Alignment.Center
        ) {
            if (hasSpeedDial) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (showDigit) {
                    Text(
                        text = digit,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (keySize > 45.dp) 24.sp else 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = if (keySize > 45.dp) 24.sp else 20.sp
                    )
                }
                if (subLabel.isNotBlank() && digit.any { it.isDigit() }) {
                    Text(
                        text = subLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        fontSize = if (keySize > 45.dp) 10.sp else 9.sp,
                        lineHeight = if (keySize > 45.dp) 10.sp else 9.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialKey(
    digit: String,
    subLabel: String,
    height: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    showDigit: Boolean = true,
    hasSpeedDial: Boolean = false,
    pressEffect: DialPadPressEffect = DialPadPressEffect.BOUNCE,
    modifier: Modifier = Modifier
) {
    val glassMode = LocalGlassMode.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && pressEffect == DialPadPressEffect.BOUNCE) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 600f),
        label = "grid_key_bounce"
    )
    val glassCellFill = when {
        pressed && pressEffect == DialPadPressEffect.GLOW -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        glassMode == GlassMode.Quartz -> Color.White.copy(alpha = 0.16f)
        glassMode == GlassMode.Obsidian -> Color.White.copy(alpha = 0.04f)
        else -> Color.Transparent
    }
    Box(
        modifier = modifier
            .height(height)
            .scale(scale)
            .background(glassCellFill)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (hasSpeedDial) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 12.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (showDigit) {
                Text(
                    text = digit,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = if (height > 60.dp) 28.sp else 24.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (subLabel.isNotBlank()) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    fontSize = if (height > 60.dp) 12.sp else 10.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialKeyOneHand(
    digit: String,
    subLabel: String,
    height: Dp,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    showDigit: Boolean = true,
    hasSpeedDial: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(18.dp),
    pressEffect: DialPadPressEffect = DialPadPressEffect.BOUNCE,
    modifier: Modifier = Modifier
) {
    val isGlass = LocalGlassMode.current != GlassMode.None
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && pressEffect == DialPadPressEffect.BOUNCE) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "one_hand_key_bounce"
    )
    Box(
        modifier = modifier
            .height(height)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        if (isGlass) {
            GlassBlurredButtonBackdrop(
                shape = shape,
                modifier = Modifier.matchParentSize(),
                fillBlurRadius = 10.dp,
                edgeBlurRadius = 14.dp,
                rimBlurRadius = 3.dp
            )
        }
        Surface(
            shape = shape,
            color = when {
                pressed && pressEffect == DialPadPressEffect.GLOW -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                isGlass -> Color.Transparent
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
            },
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick,
                    onLongClick = onLongClick
                )
        ) {
        Box(contentAlignment = Alignment.Center) {
            if (hasSpeedDial) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 8.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (showDigit) {
                    Text(
                        text = digit,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = if (height >= 54.dp) 26.sp else 22.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = if (height >= 54.dp) 26.sp else 22.sp
                    )
                }
                if (subLabel.isNotBlank() && digit.any { it.isDigit() }) {
                    Text(
                        text = subLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        fontSize = if (height >= 54.dp) 11.sp else 10.sp,
                        lineHeight = if (height >= 54.dp) 11.sp else 10.sp
                    )
                }
            }
        }
        }
    }
}
