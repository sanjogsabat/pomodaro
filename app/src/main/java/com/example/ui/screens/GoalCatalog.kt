package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DirectionsBike
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.LocalBar
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NoDrinks
import androidx.compose.material.icons.outlined.NoFood
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneDisabled
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SmokeFree
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TvOff
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.border
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class GoalIconOption(
    val key: String,
    val label: String,
    val vector: ImageVector
)

data class GoalColorOption(
    val name: String,
    val argb: Long
) {
    val color: Color get() = Color(argb)
}

object GoalCatalog {
    val quickVectorIcons: List<GoalIconOption> = listOf(
        GoalIconOption("block", "No / Block", Icons.Outlined.Block),
        GoalIconOption("smoke_free", "No Smoking", Icons.Outlined.SmokeFree),
        GoalIconOption("fitness", "Fitness", Icons.Outlined.FitnessCenter),
        GoalIconOption("book", "Read", Icons.Outlined.MenuBook),
        GoalIconOption("meditation", "Meditate", Icons.Outlined.SelfImprovement),
        GoalIconOption("water", "Hydrate", Icons.Outlined.WaterDrop)
    )

    val allVectorIcons: List<GoalIconOption> = quickVectorIcons + listOf(
        GoalIconOption("no_drinks", "No Alcohol", Icons.Outlined.NoDrinks),
        GoalIconOption("no_food", "No Junk Food", Icons.Outlined.NoFood),
        GoalIconOption("phone_off", "Phone Free", Icons.Outlined.PhoneDisabled),
        GoalIconOption("tv_off", "No Screen", Icons.Outlined.TvOff),
        GoalIconOption("run", "Run", Icons.Outlined.DirectionsRun),
        GoalIconOption("walk", "Walk", Icons.Outlined.DirectionsWalk),
        GoalIconOption("bike", "Cycle", Icons.Outlined.DirectionsBike),
        GoalIconOption("heart", "Health", Icons.Outlined.FavoriteBorder),
        GoalIconOption("sleep", "Sleep", Icons.Outlined.Bedtime),
        GoalIconOption("sun", "Morning", Icons.Outlined.WbSunny),
        GoalIconOption("alarm", "Wake Early", Icons.Outlined.Alarm),
        GoalIconOption("timer", "Focus", Icons.Outlined.Timer),
        GoalIconOption("journal", "Journal", Icons.Outlined.EditNote),
        GoalIconOption("study", "Study", Icons.Outlined.School),
        GoalIconOption("code", "Code", Icons.Outlined.Code),
        GoalIconOption("work", "Deep Work", Icons.Outlined.WorkOutline),
        GoalIconOption("savings", "Save Money", Icons.Outlined.Savings),
        GoalIconOption("palette", "Create", Icons.Outlined.Palette),
        GoalIconOption("music", "Music", Icons.Outlined.MusicNote),
        GoalIconOption("headphones", "Podcast", Icons.Outlined.Headphones),
        GoalIconOption("cafe", "No Caffeine", Icons.Outlined.LocalCafe),
        GoalIconOption("spa", "Mindfulness", Icons.Outlined.Spa),
        GoalIconOption("flame", "Streak", Icons.Outlined.LocalFireDepartment),
        GoalIconOption("star", "Milestone", Icons.Outlined.StarOutline)
    )

    val quickEmojis: List<String> = listOf(
        "🚭", "🚫", "📚", "🧘", "🏃", "💧"
    )

    val allEmojis: List<String> = quickEmojis + listOf(
        "🍺", "📵", "🍬", "☕", "💤", "🌅",
        "💪", "🚴", "🚶", "🥗", "🍎", "🧠",
        "✍️", "🎯", "💻", "🎨", "🎵", "🎧",
        "💰", "📈", "🧹", "🌿", "❤️", "🔥",
        "⏰", "📖", "🎓", "⭐", "✨", "🛡️"
    )

    val colorSwatches: List<GoalColorOption> = listOf(
        GoalColorOption("Coral", 0xFFF07178L),
        GoalColorOption("Peach", 0xFFF79D65L),
        GoalColorOption("Amber Gold", 0xFFF5B749L),
        GoalColorOption("Terracotta", 0xFFD47A5AL),
        GoalColorOption("Rose Pink", 0xFFE886A8L),
        GoalColorOption("Salmon", 0xFFFF8B7BL),
        GoalColorOption("Violet", 0xFFC78BFFL),
        GoalColorOption("Periwinkle", 0xFF9D8DF1L),
        GoalColorOption("Indigo", 0xFF6E7CE8L),
        GoalColorOption("Sky Blue", 0xFF6CA8FFL),
        GoalColorOption("Cyan", 0xFF63E2E2L),
        GoalColorOption("Teal", 0xFF4FB3A9L),
        GoalColorOption("Emerald", 0xFF6EE7A0L),
        GoalColorOption("Sage", 0xFF9DB88FL)
    )

    val builtInCategories: List<String> = listOf(
        "Art", "Finances", "Fitness", "Health", "Nutrition", "Social",
        "Study", "Work", "Morning", "Day", "Evening", "Other"
    )

    fun vectorForKey(key: String): ImageVector {
        return allVectorIcons.firstOrNull { it.key == key }?.vector ?: Icons.Outlined.Block
    }

    fun categoryIcon(category: String): ImageVector {
        return when (category.trim().lowercase()) {
            "art" -> Icons.Outlined.Palette
            "finances" -> Icons.Outlined.AttachMoney
            "fitness" -> Icons.Outlined.FitnessCenter
            "health" -> Icons.Outlined.FavoriteBorder
            "nutrition" -> Icons.Outlined.Restaurant
            "social" -> Icons.Outlined.Groups
            "study" -> Icons.Outlined.School
            "work" -> Icons.Outlined.WorkOutline
            "morning" -> Icons.Outlined.WbSunny
            "day" -> Icons.Outlined.WbTwilight
            "evening" -> Icons.Outlined.Bedtime
            "other" -> Icons.Outlined.MoreHoriz
            else -> Icons.Outlined.AutoAwesome
        }
    }

    fun contrastingContentColor(background: Color): Color {
        return if (background.luminance() > 0.35f) Color(0xFF0A0A0C) else Color.White
    }
}

/**
 * Circular goal icon badge with a soft radial glow in [goalColor] (alpha ~0.25f).
 * Used at 44.dp on Goal cards and 84.dp on Stage 1 of the Goal wizard.
 */
@Composable
fun GoalBadgeIcon(
    iconKey: String,
    isEmoji: Boolean,
    goalColor: Color,
    containerSize: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    borderWidth: Dp = 0.dp,
    borderColor: Color = Color.Transparent,
    shape: Shape = CircleShape,
    showRim: Boolean = true,
    backgroundAlpha: Float = 0.22f,
    auraAlpha: Float = 0.28f
) {
    val glowRadiusMultiplier = 1.42f
    Box(
        modifier = modifier
            .size(containerSize)
            .drawBehind {
                val r = (size.minDimension / 2f) * glowRadiusMultiplier
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            goalColor.copy(alpha = auraAlpha),
                            goalColor.copy(alpha = auraAlpha * 0.48f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
            }
            .background(goalColor.copy(alpha = backgroundAlpha), shape)
            .then(
                if (showRim && borderWidth > 0.dp && borderColor.alpha > 0f) {
                    Modifier.border(borderWidth, borderColor, shape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isEmoji) {
            Text(
                text = iconKey,
                fontSize = (iconSize.value * 0.92f).sp
            )
        } else {
            Icon(
                imageVector = GoalCatalog.vectorForKey(iconKey),
                contentDescription = null,
                tint = goalColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
