package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppTheme
import com.example.ui.theme.OutfitFontFamily

// Exact proportional geometry ratios for crisp fit & 90% immersive scaling
private const val FLAP_CARD_ASPECT = 3f / 4.4f // width / height per card
private const val FLAP_CARD_GAP_RATIO = 0.12f // relative to cardWidth
private const val FLAP_ROW_GAP_RATIO = 0.12f // relative to cardWidth (portrait)
private const val FLAP_SEP_WIDTH_RATIO = 0.36f // dot + horizontal padding relative to cardWidth

/**
 * Exact width / height ratio of the entire Retro Split-Flap clock.
 */
fun retroSplitFlapAspectRatio(isLandscape: Boolean): Float {
    return if (isLandscape) {
        val totalWInCardW = 4f + 2f * FLAP_CARD_GAP_RATIO + FLAP_SEP_WIDTH_RATIO
        totalWInCardW * FLAP_CARD_ASPECT
    } else {
        val rowWInCardW = 2f + FLAP_CARD_GAP_RATIO
        val totalHInCardH = 2f + FLAP_ROW_GAP_RATIO * FLAP_CARD_ASPECT
        (rowWInCardW * FLAP_CARD_ASPECT) / totalHInCardH
    }
}

@Composable
fun RetroSplitFlapClock(
    remainingSeconds: Int,
    isLandscape: Boolean,
    isDimmed: Boolean,
    powerSaveEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val displaySeconds = if (isDimmed && powerSaveEnabled) {
        remainingSeconds - (remainingSeconds % 2)
    } else {
        remainingSeconds
    }

    val minutes = displaySeconds / 60
    val seconds = displaySeconds % 60
    val minStr = String.format("%02d", minutes)
    val secStr = String.format("%02d", seconds)

    val textColor by animateColorAsState(
        targetValue = if (isDimmed) AppTheme.clockDigitDimmed else AppTheme.clockDigit,
        animationSpec = tween(durationMillis = 600),
        label = "split_flap_text_color"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag(if (isLandscape) "retro_clock_landscape" else "retro_clock_portrait"),
        contentAlignment = Alignment.Center
    ) {
        if (isLandscape) {
            // Exact proportional fit inside the parent bounding box (no hardcoded clamps that break small phones)
            val totalWInCardW = 4f + 2f * FLAP_CARD_GAP_RATIO + FLAP_SEP_WIDTH_RATIO
            val cardWFromHeight = maxHeight * FLAP_CARD_ASPECT
            val cardWFromWidth = maxWidth / totalWInCardW
            val finalCardWidth = minOf(cardWFromHeight, cardWFromWidth).coerceAtLeast(24.dp)
            val finalCardHeight = finalCardWidth / FLAP_CARD_ASPECT
            val cardGap = finalCardWidth * FLAP_CARD_GAP_RATIO
            val dotSize = (finalCardHeight * 0.068f).coerceAtLeast(3.dp)
            val dotSpacing = (finalCardHeight * 0.16f).coerceAtLeast(6.dp)
            val sepPaddingH = (finalCardWidth * ((FLAP_SEP_WIDTH_RATIO - 0.08f) / 2f)).coerceAtLeast(2.dp)

            Row(
                modifier = Modifier
                    .height(finalCardHeight)
                    .testTag("retro_landscape_row"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SplitFlapCard(digit = minStr[0], textColor = textColor, cardWidth = finalCardWidth)
                Spacer(modifier = Modifier.width(cardGap))
                SplitFlapCard(digit = minStr[1], textColor = textColor, cardWidth = finalCardWidth)

                Box(
                    modifier = Modifier.padding(horizontal = sepPaddingH),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(dotSpacing),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(textColor)
                        )
                        Box(
                            modifier = Modifier
                                .size(dotSize)
                                .clip(CircleShape)
                                .background(textColor)
                        )
                    }
                }

                SplitFlapCard(digit = secStr[0], textColor = textColor, cardWidth = finalCardWidth)
                Spacer(modifier = Modifier.width(cardGap))
                SplitFlapCard(digit = secStr[1], textColor = textColor, cardWidth = finalCardWidth)
            }
        } else {
            val rowWInCardW = 2f + FLAP_CARD_GAP_RATIO
            val totalHInCardH = 2f + FLAP_ROW_GAP_RATIO * FLAP_CARD_ASPECT
            val cardWFromWidth = maxWidth / rowWInCardW
            val cardWFromHeight = (maxHeight / totalHInCardH) * FLAP_CARD_ASPECT
            val cardWidth = minOf(cardWFromWidth, cardWFromHeight).coerceAtLeast(28.dp)
            val cardGap = cardWidth * FLAP_CARD_GAP_RATIO
            val rowGap = cardWidth * FLAP_ROW_GAP_RATIO

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(rowGap)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(cardGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SplitFlapCard(digit = minStr[0], textColor = textColor, cardWidth = cardWidth)
                    SplitFlapCard(digit = minStr[1], textColor = textColor, cardWidth = cardWidth)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(cardGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SplitFlapCard(digit = secStr[0], textColor = textColor, cardWidth = cardWidth)
                    SplitFlapCard(digit = secStr[1], textColor = textColor, cardWidth = cardWidth)
                }
            }
        }
    }
}

/**
 * Individual rounded matte-glass split-flap card scaled strictly proportionally to [cardWidth].
 */
@Composable
fun SplitFlapCard(
    digit: Char,
    textColor: Color,
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    val cornerShape = RoundedCornerShape((cardWidth * 0.16f).coerceIn(6.dp, 26.dp))

    Box(
        modifier = modifier
            .width(cardWidth)
            .aspectRatio(FLAP_CARD_ASPECT)
            .shadow(
                elevation = (cardWidth * 0.12f).coerceIn(3.dp, 18.dp),
                shape = cornerShape,
                ambientColor = if (AppTheme.isLight) Color(0x14000000) else Color.Black,
                spotColor = if (AppTheme.isLight) Color(0x14000000) else Color.Black
            )
            .clip(cornerShape)
            .border(1.dp, AppTheme.splitFlapBorder, cornerShape)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(AppTheme.splitFlapTopHalf)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                if (AppTheme.isLight) Color(0x1AFFFFFF) else Color(0x0DFFFFFF),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((cardWidth * 0.015f).coerceIn(1.dp, 2.5.dp))
                    .background(AppTheme.splitFlapCrease)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(AppTheme.splitFlapBottomHalf)
            )
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val fontSize = (maxHeight.value * 0.74f).sp
            Text(
                text = digit.toString(),
                color = textColor,
                fontSize = fontSize,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraLight,
                textAlign = TextAlign.Center,
                letterSpacing = (-(maxHeight.value * 0.015f)).sp,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                modifier = Modifier.graphicsLayer {
                    scaleY = 1.12f
                }
            )
        }
    }
}
