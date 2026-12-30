package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

/**
 * High-contrast architectural Didone display numerals matching the exact
 * reference specimen, with width thinned slightly (factor 0.82) for the
 * Condensed Editorial theme.
 */
@Composable
fun EditorialDidoneDigit(
    digit: Char,
    textColor: Color,
    heightDp: Dp,
    modifier: Modifier = Modifier,
    isThin: Boolean = true
) {
    val (drawableRes, aspectRatio) = if (isThin) {
        // Moderately thinned width (0.82x) to maintain perfect proportions
        when (digit) {
            '0' -> Pair(R.drawable.editorial_thin_num_0, (119f * 0.82f) / 352f)
            '1' -> Pair(R.drawable.editorial_thin_num_1, (65f * 0.82f) / 352f)
            '2' -> Pair(R.drawable.editorial_thin_num_2, (115f * 0.82f) / 352f)
            '3' -> Pair(R.drawable.editorial_thin_num_3, (116f * 0.82f) / 352f)
            '4' -> Pair(R.drawable.editorial_thin_num_4, (119f * 0.82f) / 352f)
            '5' -> Pair(R.drawable.editorial_thin_num_5, (119f * 0.82f) / 352f)
            '6' -> Pair(R.drawable.editorial_thin_num_6, (120f * 0.82f) / 352f)
            '7' -> Pair(R.drawable.editorial_thin_num_7, (122f * 0.82f) / 352f)
            '8' -> Pair(R.drawable.editorial_thin_num_8, (120f * 0.82f) / 352f)
            '9' -> Pair(R.drawable.editorial_thin_num_9, (120f * 0.82f) / 352f)
            ':' -> Pair(R.drawable.editorial_thin_num_colon, (40f * 0.82f) / 352f)
            else -> Pair(null, (100f * 0.82f) / 352f)
        }
    } else {
        when (digit) {
            '0' -> Pair(R.drawable.editorial_num_0, 119f / 352f)
            '1' -> Pair(R.drawable.editorial_num_1, 65f / 352f)
            '2' -> Pair(R.drawable.editorial_num_2, 115f / 352f)
            '3' -> Pair(R.drawable.editorial_num_3, 116f / 352f)
            '4' -> Pair(R.drawable.editorial_num_4, 119f / 352f)
            '5' -> Pair(R.drawable.editorial_num_5, 119f / 352f)
            '6' -> Pair(R.drawable.editorial_num_6, 120f / 352f)
            '7' -> Pair(R.drawable.editorial_num_7, 122f / 352f)
            '8' -> Pair(R.drawable.editorial_num_8, 120f / 352f)
            '9' -> Pair(R.drawable.editorial_num_9, 120f / 352f)
            ':' -> Pair(R.drawable.editorial_num_colon, 40f / 352f)
            else -> Pair(null, 100f / 352f)
        }
    }

    if (drawableRes != null) {
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = digit.toString(),
            colorFilter = ColorFilter.tint(textColor),
            contentScale = ContentScale.FillBounds,
            modifier = modifier
                .height(heightDp)
                .aspectRatio(aspectRatio)
        )
    } else {
        Spacer(modifier = modifier.width((heightDp.value * 0.12f).dp))
    }
}

/**
 * Renders a row of Didone digits (e.g. "25", "00", "25:00") centered and
 * scaled to the specified [heightDp].
 */
@Composable
fun EditorialDidoneRow(
    text: String,
    textColor: Color,
    heightDp: Dp,
    modifier: Modifier = Modifier,
    spacingDp: Dp = (heightDp.value * 0.055f).coerceIn(4f, 18f).dp,
    colonSpacing: Dp = 0.dp,
    isThin: Boolean = true
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacingDp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (ch in text) {
            if (ch == ' ') {
                Spacer(modifier = Modifier.width(spacingDp * 1.5f))
            } else if (ch == ':') {
                if (colonSpacing > 0.dp) {
                    Spacer(modifier = Modifier.width(colonSpacing))
                }
                EditorialDidoneDigit(
                    digit = ch,
                    textColor = textColor,
                    heightDp = heightDp,
                    isThin = isThin
                )
                if (colonSpacing > 0.dp) {
                    Spacer(modifier = Modifier.width(colonSpacing))
                }
            } else {
                EditorialDidoneDigit(
                    digit = ch,
                    textColor = textColor,
                    heightDp = heightDp,
                    isThin = isThin
                )
            }
        }
    }
}
