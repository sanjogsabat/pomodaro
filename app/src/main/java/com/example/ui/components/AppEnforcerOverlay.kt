package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.haptics.TactileHaptics
import com.example.model.Block
import com.example.model.Goal

/**
 * Full-screen pure pitch black enforcer overlay shown when a user launches a restricted app.
 * Intercepts touches and Back button presses with an authoritative editorial hero statement,
 * remaining goal metrics, a frosted-glass 'Back to Focus' action, and an emergency heart bypass option.
 */
@Composable
fun AppEnforcerOverlay(
    block: Block,
    heartsRemaining: Int,
    onBackToFocus: () -> Unit,
    onEmergencyUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val context = LocalContext.current

    // Intercept Back button: exit cleanly to home screen or back to focus
    BackHandler(enabled = true) {
        TactileHaptics.lightTick(view)
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            context.startActivity(homeIntent)
        } catch (_: Exception) {}
        onBackToFocus()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = true
            ) { /* Intercept all touches */ }
            .testTag("app_enforcer_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(32.dp)
                .fillMaxWidth()
        ) {
            // 1. The Hero Quote
            Text(
                text = "Finish what you started!",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                letterSpacing = (-0.8).sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                lineHeight = 38.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 2. Remaining Goal Summary
            val summaryText = remember(block) {
                val list = mutableListOf<String>()
                for (goal in block.goals) {
                    when (goal) {
                        is Goal.Focus -> {
                            val remaining = (goal.targetMinutes - goal.currentMinutes).coerceAtLeast(0)
                            if (remaining > 0) list.add("$remaining min Focus")
                        }
                        is Goal.Steps -> {
                            val remaining = (goal.targetSteps - goal.currentSteps).coerceAtLeast(0)
                            if (remaining > 0) list.add("$remaining steps")
                        }
                        is Goal.AppTime -> {
                            if (goal.currentMinutes >= goal.targetMinutes) {
                                list.add("${goal.targetMinutes}m quota reached")
                            } else {
                                val remaining = goal.targetMinutes - goal.currentMinutes
                                list.add("$remaining min allowed")
                            }
                        }
                    }
                }
                if (list.isEmpty()) {
                    "\"${block.name}\" restriction active"
                } else {
                    "\"${block.name}\" • " + list.joinToString(", ")
                }
            }

            Text(
                text = summaryText,
                color = Color(0xFF8E8E93),
                fontSize = 14.sp,
                fontFamily = FontFamily.SansSerif,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(48.dp))

            // 3. Primary Action Button ("Back to Focus")
            var isFocusPressed by remember { mutableStateOf(false) }
            val focusScale by animateFloatAsState(
                targetValue = if (isFocusPressed) 0.94f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "focusScale"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .graphicsLayer {
                        scaleX = focusScale
                        scaleY = focusScale
                        transformOrigin = TransformOrigin.Center
                    }
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.12f),
                                Color.White.copy(alpha = 0.05f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        RoundedCornerShape(50)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        TactileHaptics.click(view)
                        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        try {
                            context.startActivity(homeIntent)
                        } catch (_: Exception) {}
                        onBackToFocus()
                    }
                    .testTag("enforcer_back_to_focus"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Back to Focus",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.SansSerif
                )
            }

            // 4. Emergency Heart Bypass ("Burn 1 Heart • 15m Unlock")
            if (heartsRemaining > 0 && !block.isLocked) {
                Spacer(modifier = Modifier.height(16.dp))

                var isBypassPressed by remember { mutableStateOf(false) }
                val bypassScale by animateFloatAsState(
                    targetValue = if (isBypassPressed) 0.94f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "bypassScale"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .graphicsLayer {
                            scaleX = bypassScale
                            scaleY = bypassScale
                            transformOrigin = TransformOrigin.Center
                        }
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFE53935).copy(alpha = 0.15f),
                                    Color(0xFFE53935).copy(alpha = 0.05f)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFE53935).copy(alpha = 0.45f),
                                    Color(0xFFE53935).copy(alpha = 0.15f)
                                )
                            ),
                            RoundedCornerShape(50)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            TactileHaptics.doubleTick(view)
                            onEmergencyUnlock()
                        }
                        .testTag("enforcer_emergency_bypass"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Burn 1 Heart • 15m Unlock",
                        color = Color(0xFFFF6B6B),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.SansSerif
                    )
                }
            }
        }
    }
}
