package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.haptics.TactileHaptics
import com.example.model.ClockTheme
import com.example.ui.components.EditorialDidoneRow
import com.example.ui.components.LdMonoRow
import com.example.ui.components.MatteGlassSurface
import com.example.ui.components.SevenSegmentRow
import com.example.ui.components.TtfClockRow
import com.example.ui.components.rememberWideTechnoMetrics
import com.example.ui.components.rememberWoodwardMetrics
import com.example.ui.theme.AppTheme
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.SplitFlapBottomHalf
import com.example.ui.theme.SplitFlapCrease
import com.example.ui.theme.SplitFlapTopBorder
import com.example.ui.theme.SplitFlapTopHalf
import com.example.ui.theme.TextPrimaryWhite

@Composable
fun ThemeSelectorModal(
    selectedTheme: ClockTheme,
    onSelectTheme: (ClockTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current

    BackHandler {
        TactileHaptics.lightTick(view)
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    TactileHaptics.lightTick(view)
                    onDismiss()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Modal Card
        MatteGlassSurface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(0.92f)
                .padding(vertical = 20.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* prevent click-through */ }
                )
                .testTag("theme_selector_modal"),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Clock Face Theme",
                        color = AppTheme.primaryText,
                        fontSize = 18.sp,
                        fontFamily = AppTheme.fontFamily,
                        fontWeight = FontWeight.Medium
                    )
                    IconButton(
                        onClick = {
                            TactileHaptics.lightTick(view)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("close_theme_modal")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(AppTheme.iconBadgeBg)
                                .border(1.dp, AppTheme.cardBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = AppTheme.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Scrollable Theme Options List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ClockTheme.entries.forEach { theme ->
                        ThemePreviewOption(
                            theme = theme,
                            isSelected = selectedTheme == theme,
                            onClick = {
                                TactileHaptics.click(view)
                                onSelectTheme(theme)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewOption(
    theme: ClockTheme,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (isSelected) AppTheme.primaryText.copy(alpha = 0.65f) else AppTheme.cardBorder
    val borderWidth = if (isSelected) 1.5.dp else 1.dp
    val shape = RoundedCornerShape(18.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (AppTheme.isLight) AppTheme.background else Color(0xFF17171B))
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("theme_option_${theme.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Visual Mini Preview Box reflecting font/segment style at consistent scale
            val density = LocalDensity.current
            fun fixedSp(dpSize: Float) = with(density) { dpSize.dp.toSp() }
            val noFontPadStyle = remember {
                PlatformTextStyle(includeFontPadding = false)
            }

            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
                    .border(1.dp, Color(0xFF262626), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                when (theme) {
                    ClockTheme.MINIMAL -> {
                        Text(
                            text = "25:00",
                            color = TextPrimaryWhite,
                            fontSize = fixedSp(26f),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.W100,
                            letterSpacing = fixedSp(-1.0f),
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(platformStyle = noFontPadStyle),
                            modifier = Modifier.graphicsLayer { scaleY = 1.16f }
                        )
                    }
                    ClockTheme.RETRO_SPLIT_FLAP -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniFlap(char = '2')
                            MiniFlap(char = '5')
                        }
                    }
                    ClockTheme.SEVEN_SEGMENT -> {
                        SevenSegmentRow(
                            digits = "25:00",
                            heightDp = 21f,
                            textColor = TextPrimaryWhite,
                            showColon = true
                        )
                    }
                    ClockTheme.LD_MONO -> {
                        LdMonoRow(
                            text = "25:00",
                            textColor = TextPrimaryWhite,
                            heightDp = 21.dp,
                            spacingDp = 1.6.dp,
                            colonSpacing = 0.5.dp
                        )
                    }
                    ClockTheme.CONDENSED_TALL -> {
                        EditorialDidoneRow(
                            text = "25:00",
                            textColor = TextPrimaryWhite,
                            heightDp = 25.dp,
                            spacingDp = 1.4.dp,
                            isThin = true,
                            modifier = Modifier.graphicsLayer {
                                scaleX = 1.10f
                                scaleY = 0.90f
                            }
                        )
                    }
                    ClockTheme.WOODWARD_GOTHIC -> {
                        val metrics = rememberWoodwardMetrics()
                        val fitH = minOf(26f, 64f / metrics.rowAspectRatio("25:00"))
                        TtfClockRow(
                            text = "25:00",
                            textColor = TextPrimaryWhite,
                            heightDp = fitH.dp,
                            metrics = metrics
                        )
                    }
                    ClockTheme.WIDE_TECHNO -> {
                        val metrics = rememberWideTechnoMetrics()
                        val fitH = minOf(22f, 66f / metrics.rowAspectRatio("25:00"))
                        TtfClockRow(
                            text = "25:00",
                            textColor = TextPrimaryWhite,
                            heightDp = fitH.dp,
                            metrics = metrics,
                            modifier = Modifier.graphicsLayer {
                                scaleX = 0.90f
                                scaleY = 1.44f
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Title & Subtitle
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = theme.title,
                    color = AppTheme.primaryText,
                    fontSize = 15.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = theme.subtitle,
                    color = AppTheme.secondaryText,
                    fontSize = 12.sp,
                    fontFamily = AppTheme.fontFamily,
                    fontWeight = FontWeight.Normal
                )
            }

            // Monochrome Checkmark if selected
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(AppTheme.primaryActionBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = AppTheme.primaryActionContent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniFlap(char: Char) {
    val density = LocalDensity.current
    val digitFontSize = with(density) { (29.33f * 0.74f).dp.toSp() }
    val digitLetterSpacing = with(density) { (-0.44f).dp.toSp() }
    val cornerShape = RoundedCornerShape(4.dp)

    Box(
        modifier = Modifier
            .width(20.dp)
            .aspectRatio(3f / 4.4f)
            .clip(cornerShape)
            .border(0.75.dp, SplitFlapTopBorder, cornerShape),
        contentAlignment = Alignment.Center
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(SplitFlapTopHalf)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x0DFFFFFF),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SplitFlapCrease)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(SplitFlapBottomHalf)
            )
        }
        Text(
            text = char.toString(),
            color = TextPrimaryWhite,
            fontSize = digitFontSize,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.ExtraLight,
            textAlign = TextAlign.Center,
            letterSpacing = digitLetterSpacing,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            modifier = Modifier.graphicsLayer {
                scaleY = 1.12f
            }
        )
    }
}
