package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.haptics.TactileHaptics
import com.example.ui.theme.AppTheme

/**
 * Refined monochrome switch palette shared across Settings, Blocks, and Limits.
 * - Dark Mode ON: crisp white pill track with dark thumb.
 * - Dark Mode OFF: muted grey thumb on #1E1E22 track with subtle hairline border.
 * - Light Mode ON: pure #111111 track with white thumb.
 * - Light Mode OFF: soft grey track with subtle hairline border.
 */
@Composable
fun monochromeSwitchColors(): SwitchColors {
    val isLight = AppTheme.isLight
    return SwitchDefaults.colors(
        checkedThumbColor = if (isLight) Color(0xFFFFFFFF) else Color(0xFF121214),
        checkedTrackColor = if (isLight) Color(0xFF111111) else Color(0xFFFFFFFF),
        checkedBorderColor = Color.Transparent,
        uncheckedThumbColor = if (isLight) Color(0xFFFFFFFF) else Color(0xFF8E8E93),
        uncheckedTrackColor = if (isLight) Color(0xFFE0E0E5) else Color(0xFF1E1E22),
        uncheckedBorderColor = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f)
    )
}

/**
 * Reusable matte surface modifier that applies:
 * - Base fill matching AppTheme.cardBackground
 * - 1.dp hairline border matching AppTheme.cardBorder
 */
@Composable
fun MatteGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    borderColor: Color = AppTheme.cardBorder,
    backgroundColor: Color = AppTheme.cardBackground,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(1.dp, borderColor, shape)
    ) {
        content()
    }
}

/**
 * Circular Matte Button for Top-Bar icons.
 * Reserves a minimum 48.dp touch target when needed while sizing the visual circle cleanly.
 */
@Composable
fun MatteGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = AppTheme.iconTint,
    borderColor: Color = AppTheme.topBarButtonBorder,
    backgroundColor: Color = AppTheme.topBarButtonBg,
    size: Dp = 44.dp,
    touchTargetSize: Dp = size.coerceAtLeast(48.dp),
    iconSize: Dp = 20.dp,
    triggerHaptic: Boolean = true,
    testTag: String = ""
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 1.06f else 1.0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "glass_button_scale"
    )

    Box(
        modifier = modifier
            .size(touchTargetSize)
            .testTag(if (testTag.isNotEmpty()) testTag else contentDescription)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (triggerHaptic) {
                        TactileHaptics.lightTick(view)
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .scale(scale)
                .clip(CircleShape)
                .background(backgroundColor)
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun MatteGlassPillButton(
    icon: ImageVector,
    label: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = AppTheme.iconTint,
    textColor: Color = AppTheme.textPrimary,
    borderColor: Color = AppTheme.controlPillBorder,
    backgroundColor: Color = AppTheme.controlPillBg,
    contentDescription: String? = null,
    triggerHaptic: Boolean = true,
    testTag: String = ""
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 1.06f else 1.0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "pill_button_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .testTag(if (testTag.isNotEmpty()) testTag else (label ?: contentDescription ?: ""))
            .clip(CircleShape)
            .background(backgroundColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (triggerHaptic) {
                        TactileHaptics.lightTick(view)
                    }
                    onClick()
                }
            )
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!label.isNullOrEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription ?: label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 14.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
