package com.example.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MyApplicationTheme

/**
 * Lightweight translucent overlay triggered when tapping the Independent Focus Timer widget's
 * time digits. Adjusts only the independent widget timer without touching Window 0 Pomodoro.
 */
class QuickTimerEditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialState = IndependentTimerStore.readState(applicationContext)
        val initialMinutes = (initialState.totalMs / 60_000L).toInt().coerceIn(1, 180)

        setContent {
            MyApplicationTheme(isLightMode = false) {
                var minutes by remember { mutableIntStateOf(initialMinutes) }
                val presets = listOf(10, 15, 25, 45, 60)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { finish() }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 340.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xE61A1C22),
                                        Color(0xEB111216),
                                        Color(0xEE0A0B0E)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "TIMER DURATION",
                            color = Color(0xFF9A9AA2),
                            fontFamily = AppTheme.fontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.2.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            IconButton(
                                onClick = { minutes = (minutes - 5).coerceAtLeast(1) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                    .testTag("quick_timer_minus_5")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Decrease 5 minutes",
                                    tint = Color(0xFFF5F5F7),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(18.dp))

                            Text(
                                text = "%02d:00".format(minutes),
                                color = Color(0xFFF5F5F7),
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Medium
                            )

                            Spacer(modifier = Modifier.width(18.dp))

                            IconButton(
                                onClick = { minutes = (minutes + 5).coerceAtMost(180) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                    .testTag("quick_timer_plus_5")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Increase 5 minutes",
                                    tint = Color(0xFFF5F5F7),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                        ) {
                            presets.forEach { p ->
                                val selected = minutes == p
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (selected) Color.White.copy(alpha = 0.22f)
                                            else Color.White.copy(alpha = 0.08f)
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (selected) Color.White.copy(alpha = 0.34f)
                                            else Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(999.dp)
                                        )
                                        .clickable { minutes = p }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("quick_timer_preset_$p"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${p}m",
                                        color = if (selected) Color(0xFFF5F5F7) else Color(0xFF9A9AA2),
                                        fontFamily = AppTheme.fontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { finish() },
                                modifier = Modifier.testTag("quick_timer_cancel")
                            ) {
                                Text(
                                    text = "Cancel",
                                    color = Color(0xFF9A9AA2),
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 14.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Button(
                                onClick = {
                                    IndependentTimerStore.setDurationMinutes(applicationContext, minutes)
                                    WidgetUpdateManager.updateAllTimerWidgets(applicationContext)
                                    finish()
                                },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF0A0A0C)
                                ),
                                modifier = Modifier.testTag("quick_timer_save")
                            ) {
                                Text(
                                    text = "Set Timer",
                                    fontFamily = AppTheme.fontFamily,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
