package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

data class AppColors(
    val isLight: Boolean,
    val canvasColor: Color,
    val surfaceColor: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val primaryActionBg: Color,
    val primaryActionContent: Color,
    val cardBorder: Color,
    val sliderTrackInactive: Color,
    val splitFlapTopHalf: Color,
    val splitFlapBottomHalf: Color,
    val splitFlapCrease: Color,
    val splitFlapBorder: Color,
    val dockSliderBg: Color,
    val progressBarTrack: Color,
    val selectedPillBg: Color,
    val focusAccent: Color,
    val shortBreakAccent: Color,
    val longBreakAccent: Color,
    val intervalAccent: Color,
    val autoAdvanceAccent: Color,
    val usageGreen: Color,
    val usageYellow: Color,
    val usageOrange: Color,
    val usageRed: Color,
    val elevatedSurfaceColor: Color = Color(0xFF18181B),
    val recessedTrackColor: Color = Color(0xFF1C1C20),
    val secondaryBodyText: Color = Color(0xFFD1D1D6),
    val hairlineDividerColor: Color = Color.White.copy(alpha = 0.06f),
    val mutedTickColor: Color = Color(0xFF2C2C2E),
    val glassBorderTopColor: Color = Color.White.copy(alpha = 0.14f),
    val glassBorderBottomColor: Color = Color.White.copy(alpha = 0.06f),
    val accentAmber: Color = Color(0xFFF2A365),
    val accentAmberDeep: Color = Color(0xFFC9824C),
    val accentCoral: Color = Color(0xFFE86F51),
    val dockActiveRimColor: Color = Color.White.copy(alpha = 0.12f),
    val dockInactiveIconColor: Color = Color(0xFF7C7C82),
    val switchTrackOffColor: Color = Color(0xFF26262A),
    val switchThumbOffColor: Color = Color(0xFF8E8E93),
    val switchThumbOnColor: Color = Color(0xFF000000),
    val widgetTrayBgColor: Color = Color(0xFF0B0B0D),
    val widgetTrayBorderColor: Color = Color.White.copy(alpha = 0.08f)
) {
    val background: Color get() = canvasColor
    val surface: Color get() = surfaceColor
    val cardBackground: Color get() = surfaceColor
    val textPrimary: Color get() = primaryText
    val textSecondary: Color get() = secondaryText
    val textMuted: Color get() = secondaryText
    val iconTint: Color get() = primaryText
    val topBarButtonBg: Color get() = if (isLight) Color(0xFFF2F2F5) else Color(0xFF141417)
    val topBarButtonBorder: Color get() = cardBorder
    val controlPillBg: Color get() = if (isLight) Color(0xFFF2F2F5) else Color(0xFF141417)
    val controlPillBorder: Color get() = cardBorder
    val dockCapsuleBg: Color get() = if (isLight) Color(0xFFF5F5F8).copy(alpha = 0.94f) else Color(0xFF141417).copy(alpha = 0.92f)
    val dockIconUnselected: Color get() = dockInactiveIconColor
    val dockIconSelected: Color get() = primaryText
    val clockDigit: Color get() = primaryText
    val clockDigitDimmed: Color get() = secondaryText
    val doneButtonBg: Color get() = primaryActionBg
    val doneButtonText: Color get() = primaryActionContent
    val dividerColor: Color get() = hairlineDividerColor
    val iconBadgeBg: Color get() = if (isLight) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.06f)
}

// Restrained Refined Matte Glass warm amber-to-coral accent palette
val ChronoAccentAmber = Color(0xFFF2A365)
val ChronoAccentCoral = Color(0xFFE86F51)

// Semantic progress & screen-time palette
val SemanticGreen = Color(0xFF34C759)
val SemanticAmber = Color(0xFFF5A623)
val SemanticYellow = Color(0xFFF5C438)
val SemanticOrange = Color(0xFFFF8A34)
val SemanticRed = Color(0xFFE5534B)

/**
 * Smoothly interpolates Goal quota progress from Red (0%) -> Amber (50%) -> Green (100%).
 */
fun goalProgressColor(progress: Float): Color {
    val p = progress.coerceIn(0f, 1f)
    return if (p <= 0.5f) {
        androidx.compose.ui.graphics.lerp(SemanticRed, SemanticAmber, p * 2f)
    } else {
        androidx.compose.ui.graphics.lerp(SemanticAmber, SemanticGreen, (p - 0.5f) * 2f)
    }
}

/**
 * Smoothly interpolates screen-on time from Green -> Yellow -> Orange -> Red
 * aligned with Light (<15m), 15m+, 45m+, 90m+.
 */
fun screenTimeUsageColor(minutes: Int, isLight: Boolean = false, forText: Boolean = false): Color {
    val m = minutes.coerceAtLeast(0).toFloat()
    val rawColor = when {
        m < 15f -> SemanticGreen
        m < 45f -> androidx.compose.ui.graphics.lerp(SemanticGreen, SemanticYellow, (m - 15f) / 30f)
        m < 90f -> androidx.compose.ui.graphics.lerp(SemanticYellow, SemanticOrange, (m - 45f) / 45f)
        else -> {
            val t = ((m - 90f) / 60f).coerceIn(0f, 1f)
            androidx.compose.ui.graphics.lerp(SemanticOrange, SemanticRed, 0.35f + 0.65f * t)
        }
    }
    return if (isLight && forText) {
        androidx.compose.ui.graphics.lerp(rawColor, Color(0xFF111111), 0.22f)
    } else {
        rawColor
    }
}

val DarkAppColors = AppColors(
    isLight = false,
    canvasColor = Color(0xFF000000),
    surfaceColor = Color(0xFF121214),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFF8E8E93),
    primaryActionBg = Color(0xFFFFFFFF),
    primaryActionContent = Color(0xFF000000),
    cardBorder = Color.White.copy(alpha = 0.10f),
    sliderTrackInactive = Color(0xFF1C1C20),
    splitFlapTopHalf = Color(0xFF1F1F25),
    splitFlapBottomHalf = Color(0xFF19191D),
    splitFlapCrease = Color(0xFF000000),
    splitFlapBorder = Color(0x14FFFFFF),
    dockSliderBg = Color(0xFF242429),
    progressBarTrack = Color.White.copy(alpha = 0.09f),
    selectedPillBg = Color(0xFF26262A),
    focusAccent = SemanticRed,
    shortBreakAccent = ShortBreakSkyBlue,
    longBreakAccent = SemanticGreen,
    intervalAccent = IntervalPurple,
    autoAdvanceAccent = Color(0xFFFFFFFF),
    usageGreen = SemanticGreen,
    usageYellow = SemanticYellow,
    usageOrange = SemanticOrange,
    usageRed = SemanticRed,
    elevatedSurfaceColor = Color(0xFF18181B),
    recessedTrackColor = Color(0xFF1C1C20),
    secondaryBodyText = Color(0xFFD1D1D6),
    hairlineDividerColor = Color.White.copy(alpha = 0.06f),
    mutedTickColor = Color(0xFF2C2C2E),
    glassBorderTopColor = Color.White.copy(alpha = 0.14f),
    glassBorderBottomColor = Color.White.copy(alpha = 0.06f),
    accentAmber = ChronoAccentAmber,
    accentAmberDeep = Color(0xFFC9824C),
    accentCoral = ChronoAccentCoral,
    dockActiveRimColor = Color.White.copy(alpha = 0.12f),
    dockInactiveIconColor = Color(0xFF7C7C82),
    switchTrackOffColor = Color(0xFF26262A),
    switchThumbOffColor = Color(0xFF8E8E93),
    switchThumbOnColor = Color(0xFF000000),
    widgetTrayBgColor = Color(0xFF0B0B0D),
    widgetTrayBorderColor = Color.White.copy(alpha = 0.08f)
)

val LightAppColors = AppColors(
    isLight = true,
    canvasColor = Color(0xFFFFFFFF),
    surfaceColor = Color(0xFFF4F4F6),
    primaryText = Color(0xFF111111),
    secondaryText = Color(0xFF5A5A60),
    primaryActionBg = Color(0xFF111111),
    primaryActionContent = Color(0xFFFFFFFF),
    cardBorder = Color.Black.copy(alpha = 0.08f),
    sliderTrackInactive = Color(0xFFE4E4E9),
    splitFlapTopHalf = Color(0xFFDADAE0),
    splitFlapBottomHalf = Color(0xFFD2D2D9),
    splitFlapCrease = Color(0xFFB4B4BE),
    splitFlapBorder = Color(0xFFC2C2CC),
    dockSliderBg = Color.White,
    progressBarTrack = Color.Black.copy(alpha = 0.08f),
    selectedPillBg = Color.White,
    focusAccent = Color(0xFFD93F37),
    shortBreakAccent = Color(0xFF0284C7),
    longBreakAccent = Color(0xFF1F9D45),
    intervalAccent = Color(0xFF7E22CE),
    autoAdvanceAccent = Color(0xFF111111),
    usageGreen = SemanticGreen,
    usageYellow = SemanticYellow,
    usageOrange = SemanticOrange,
    usageRed = SemanticRed,
    elevatedSurfaceColor = Color(0xFFFFFFFF),
    recessedTrackColor = Color(0xFFE6E6EC),
    secondaryBodyText = Color(0xFF3A3A40),
    hairlineDividerColor = Color.Black.copy(alpha = 0.07f),
    mutedTickColor = Color(0xFFCFCFD6),
    glassBorderTopColor = Color.Black.copy(alpha = 0.11f),
    glassBorderBottomColor = Color.Black.copy(alpha = 0.05f),
    accentAmber = Color(0xFFD97736),
    accentAmberDeep = Color(0xFFB45F28),
    accentCoral = Color(0xFFC94E32),
    dockActiveRimColor = Color.Black.copy(alpha = 0.08f),
    dockInactiveIconColor = Color(0xFF76767E),
    switchTrackOffColor = Color(0xFFDDDDE3),
    switchThumbOffColor = Color(0xFFFFFFFF),
    switchThumbOnColor = Color(0xFFFFFFFF),
    widgetTrayBgColor = Color(0xFFEAEAEF),
    widgetTrayBorderColor = Color.Black.copy(alpha = 0.07f)
)

val LocalAppColors = staticCompositionLocalOf { DarkAppColors }

object AppTheme {
    val colors: AppColors
        @Composable
        get() = LocalAppColors.current

    val isLight: Boolean
        @Composable
        get() = LocalAppColors.current.isLight

    val isDarkTheme: Boolean
        @Composable
        get() = !LocalAppColors.current.isLight

    val fontFamily: FontFamily
        @Composable
        get() = UiFontFamily

    val dividerColor: Color
        @Composable
        get() = LocalAppColors.current.dividerColor

    val iconBadgeBg: Color
        @Composable
        get() = LocalAppColors.current.iconBadgeBg

    @Composable
    fun adaptiveWeight(
        darkWeight: FontWeight,
        bumpNormal: Boolean = false
    ): FontWeight {
        if (!LocalAppColors.current.isLight) return darkWeight
        return when (darkWeight) {
            FontWeight.Thin, FontWeight.ExtraLight -> FontWeight.Normal
            FontWeight.Light -> FontWeight.Normal
            FontWeight.Normal -> if (bumpNormal) FontWeight.Normal else FontWeight.Normal
            else -> darkWeight
        }
    }

    @Composable
    fun adaptiveTextAlpha(darkAlpha: Float): Float {
        if (!LocalAppColors.current.isLight) return darkAlpha
        return darkAlpha.coerceAtLeast(0.85f)
    }

    val canvasColor: Color
        @Composable
        get() = LocalAppColors.current.canvasColor

    val surfaceColor: Color
        @Composable
        get() = LocalAppColors.current.surfaceColor

    val primaryText: Color
        @Composable
        get() = LocalAppColors.current.primaryText

    val secondaryText: Color
        @Composable
        get() = LocalAppColors.current.secondaryText

    val primaryActionBg: Color
        @Composable
        get() = LocalAppColors.current.primaryActionBg

    val primaryActionContent: Color
        @Composable
        get() = LocalAppColors.current.primaryActionContent

    val background: Color
        @Composable
        get() = LocalAppColors.current.canvasColor

    val cardBackground: Color
        @Composable
        get() = LocalAppColors.current.surfaceColor

    val cardBorder: Color
        @Composable
        get() = LocalAppColors.current.cardBorder

    val textPrimary: Color
        @Composable
        get() = LocalAppColors.current.primaryText

    val textSecondary: Color
        @Composable
        get() = LocalAppColors.current.secondaryText

    val textMuted: Color
        @Composable
        get() = LocalAppColors.current.secondaryText

    val topBarButtonBg: Color
        @Composable
        get() = LocalAppColors.current.topBarButtonBg

    val topBarButtonBorder: Color
        @Composable
        get() = LocalAppColors.current.topBarButtonBorder

    val iconTint: Color
        @Composable
        get() = LocalAppColors.current.iconTint

    val controlPillBg: Color
        @Composable
        get() = LocalAppColors.current.controlPillBg

    val controlPillBorder: Color
        @Composable
        get() = LocalAppColors.current.controlPillBorder

    val dockCapsuleBg: Color
        @Composable
        get() = LocalAppColors.current.dockCapsuleBg

    val dockSliderBg: Color
        @Composable
        get() = LocalAppColors.current.dockSliderBg

    val dockIconUnselected: Color
        @Composable
        get() = LocalAppColors.current.dockIconUnselected

    val dockIconSelected: Color
        @Composable
        get() = LocalAppColors.current.dockIconSelected

    val clockDigit: Color
        @Composable
        get() = LocalAppColors.current.clockDigit

    val clockDigitDimmed: Color
        @Composable
        get() = LocalAppColors.current.clockDigitDimmed

    val splitFlapTopHalf: Color
        @Composable
        get() = LocalAppColors.current.splitFlapTopHalf

    val splitFlapBottomHalf: Color
        @Composable
        get() = LocalAppColors.current.splitFlapBottomHalf

    val splitFlapCrease: Color
        @Composable
        get() = LocalAppColors.current.splitFlapCrease

    val splitFlapBorder: Color
        @Composable
        get() = LocalAppColors.current.splitFlapBorder

    val doneButtonBg: Color
        @Composable
        get() = LocalAppColors.current.doneButtonBg

    val doneButtonText: Color
        @Composable
        get() = LocalAppColors.current.doneButtonText

    val sliderTrackInactive: Color
        @Composable
        get() = LocalAppColors.current.sliderTrackInactive

    val progressBarTrack: Color
        @Composable
        get() = LocalAppColors.current.progressBarTrack

    val selectedPillBg: Color
        @Composable
        get() = LocalAppColors.current.selectedPillBg

    val focusAccent: Color
        @Composable
        get() = LocalAppColors.current.focusAccent

    val shortBreakAccent: Color
        @Composable
        get() = LocalAppColors.current.shortBreakAccent

    val longBreakAccent: Color
        @Composable
        get() = LocalAppColors.current.longBreakAccent

    val intervalAccent: Color
        @Composable
        get() = LocalAppColors.current.intervalAccent

    val autoAdvanceAccent: Color
        @Composable
        get() = LocalAppColors.current.autoAdvanceAccent

    val usageGreen: Color
        @Composable
        get() = LocalAppColors.current.usageGreen

    val usageYellow: Color
        @Composable
        get() = LocalAppColors.current.usageYellow

    val usageOrange: Color
        @Composable
        get() = LocalAppColors.current.usageOrange

    val usageRed: Color
        @Composable
        get() = LocalAppColors.current.usageRed

    val elevatedSurfaceColor: Color
        @Composable
        get() = LocalAppColors.current.elevatedSurfaceColor

    val recessedTrackColor: Color
        @Composable
        get() = LocalAppColors.current.recessedTrackColor

    val secondaryBodyText: Color
        @Composable
        get() = LocalAppColors.current.secondaryBodyText

    val hairlineDividerColor: Color
        @Composable
        get() = LocalAppColors.current.hairlineDividerColor

    val mutedTickColor: Color
        @Composable
        get() = LocalAppColors.current.mutedTickColor

    val glassBorderTopColor: Color
        @Composable
        get() = LocalAppColors.current.glassBorderTopColor

    val glassBorderBottomColor: Color
        @Composable
        get() = LocalAppColors.current.glassBorderBottomColor

    val accentAmber: Color
        @Composable
        get() = LocalAppColors.current.accentAmber

    val accentAmberDeep: Color
        @Composable
        get() = LocalAppColors.current.accentAmberDeep

    val accentCoral: Color
        @Composable
        get() = LocalAppColors.current.accentCoral

    val dockActiveRimColor: Color
        @Composable
        get() = LocalAppColors.current.dockActiveRimColor

    val dockInactiveIconColor: Color
        @Composable
        get() = LocalAppColors.current.dockInactiveIconColor

    val switchTrackOffColor: Color
        @Composable
        get() = LocalAppColors.current.switchTrackOffColor

    val switchThumbOffColor: Color
        @Composable
        get() = LocalAppColors.current.switchThumbOffColor

    val switchThumbOnColor: Color
        @Composable
        get() = LocalAppColors.current.switchThumbOnColor

    val widgetTrayBgColor: Color
        @Composable
        get() = LocalAppColors.current.widgetTrayBgColor

    val widgetTrayBorderColor: Color
        @Composable
        get() = LocalAppColors.current.widgetTrayBorderColor
}

private val DarkColorScheme = darkColorScheme(
    primary = FocusRed,
    onPrimary = Color.White,
    secondary = ShortBreakSkyBlue,
    onSecondary = Color.Black,
    tertiary = LongBreakEmerald,
    onTertiary = Color.Black,
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF18181C),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF24242A),
    onSurfaceVariant = Color(0xFFA1A1AA)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFFDC2626),
    onPrimary = Color.White,
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    tertiary = Color(0xFF047857),
    onTertiary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111111),
    surface = Color(0xFFF2F2F7),
    onSurface = Color(0xFF111111),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = Color(0xFF4A4A4F)
)

@Composable
fun MyApplicationTheme(
    isLightMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val currentColors = if (isLightMode) LightAppColors else DarkAppColors
    val currentScheme = if (isLightMode) LightColorScheme else DarkColorScheme
    val currentTypography = if (isLightMode) LightAppTypography else AppTypography

    CompositionLocalProvider(
        LocalAppColors provides currentColors
    ) {
        MaterialTheme(
            colorScheme = currentScheme,
            typography = currentTypography,
            content = content
        )
    }
}
