package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.haptics.TactileHaptics
import com.example.insights.BestFocusTimeData
import com.example.insights.DistractionPeakData
import com.example.insights.FocusPaceData
import com.example.insights.InsightResult
import com.example.insights.PaceStatus
import com.example.insights.PersonalInsightNote
import com.example.insights.PersonalInsightsSnapshot
import com.example.ui.theme.AppTheme
import kotlin.math.abs

private val PersonalCardShape = RoundedCornerShape(22.dp)
private val NoteStripShape = RoundedCornerShape(18.dp)

/**
 * Window 3 ("Insights") Personal Patterns section.
 * Purely reads pre-computed [PersonalInsightsSnapshot] with zero calculation logic
 * in Composables, reusing the exact matte-glass surface and rubber-light press animation.
 */
@Composable
fun PersonalPatternsSection(
    snapshot: PersonalInsightsSnapshot,
    modifier: Modifier = Modifier,
    tilePrefix: String = "personal"
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("personal_patterns_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "PERSONAL PATTERNS",
            color = AppTheme.secondaryText,
            style = TextStyle(
                fontFamily = AppTheme.fontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp
            ),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = 4.dp)
        )

        // Row 1: Two equal-height side-by-side matte insight cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BestFocusTimeCard(
                result = snapshot.bestFocusTime,
                tileId = "${tilePrefix}_best_focus",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            DistractionPeakCard(
                result = snapshot.distractionPeak,
                tileId = "${tilePrefix}_distraction_peak",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Row 2: Full-width compact Focus Pace card
        FocusPaceCard(
            result = snapshot.focusPace,
            tileId = "${tilePrefix}_focus_pace",
            modifier = Modifier.fillMaxWidth()
        )

        // Row 3: Slim tappable rotating note strip (only when notes exist)
        if (snapshot.personalNotes.isNotEmpty()) {
            PersonalNoteStrip(
                notes = snapshot.personalNotes,
                tileId = "${tilePrefix}_note_strip",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun BestFocusTimeCard(
    result: InsightResult<BestFocusTimeData>,
    tileId: String,
    modifier: Modifier = Modifier
) {
    val isLight = AppTheme.isLight
    val activeDotColor = AppTheme.accentAmber
    val mutedDotColor = if (isLight) Color(0xFFC7C7CC) else Color(0xFF3A3A40)
    val learningHeadlineColor = if (isLight) Color(0xFF3A3A3C) else Color(0xFFD1D1D6)
    val isReady = result is InsightResult.Ready

    PersonalInsightCardShell(
        tileId = tileId,
        testTag = "personal_best_focus_card",
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BEST FOCUS TIME",
                color = AppTheme.secondaryText,
                style = TextStyle(
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isReady) activeDotColor else mutedDotColor)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (result) {
            is InsightResult.Ready -> {
                Text(
                    text = result.data.formattedRange,
                    color = AppTheme.primaryText,
                    style = TextStyle(
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-0.3).sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Longest unbroken streak",
                    color = AppTheme.secondaryText,
                    style = TextStyle(
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            is InsightResult.Learning -> {
                LearningMetricBody(
                    daysCollected = result.daysCollected,
                    requiredDays = result.requiredDays,
                    headlineColor = learningHeadlineColor,
                    fillColor = activeDotColor
                )
            }
        }
    }
}

@Composable
private fun DistractionPeakCard(
    result: InsightResult<DistractionPeakData>,
    tileId: String,
    modifier: Modifier = Modifier
) {
    val isLight = AppTheme.isLight
    val activeDotColor = AppTheme.accentCoral
    val mutedDotColor = if (isLight) Color(0xFFC7C7CC) else Color(0xFF3A3A40)
    val learningHeadlineColor = if (isLight) Color(0xFF3A3A3C) else Color(0xFFD1D1D6)
    val isReady = result is InsightResult.Ready

    PersonalInsightCardShell(
        tileId = tileId,
        testTag = "personal_distraction_peak_card",
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DISTRACTION PEAK",
                color = AppTheme.secondaryText,
                style = TextStyle(
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .padding(start = 6.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isReady) activeDotColor else mutedDotColor)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (result) {
            is InsightResult.Ready -> {
                Text(
                    text = result.data.formattedRange,
                    color = AppTheme.primaryText,
                    style = TextStyle(
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-0.3).sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Most urges hit here",
                    color = AppTheme.secondaryText,
                    style = TextStyle(
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            is InsightResult.Learning -> {
                LearningMetricBody(
                    daysCollected = result.daysCollected,
                    requiredDays = result.requiredDays,
                    headlineColor = learningHeadlineColor,
                    fillColor = activeDotColor
                )
            }
        }
    }
}

@Composable
private fun LearningMetricBody(
    daysCollected: Int,
    requiredDays: Int,
    headlineColor: Color,
    fillColor: Color
) {
    val safeRequired = requiredDays.coerceAtLeast(1)
    val progress = (daysCollected.toFloat() / safeRequired.toFloat()).coerceIn(0f, 1f)

    Text(
        text = "Learning\u2026",
        color = headlineColor,
        style = TextStyle(
            fontFamily = AppTheme.fontFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = "$daysCollected of $requiredDays days logged",
        color = AppTheme.secondaryText,
        style = TextStyle(
            fontFamily = AppTheme.fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            fontFeatureSettings = "tnum"
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(modifier = Modifier.height(8.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .clip(CircleShape)
            .background(AppTheme.progressBarTrack)
    ) {
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(fillColor.copy(alpha = 0.78f))
            )
        }
    }
}

@Composable
private fun FocusPaceCard(
    result: InsightResult<FocusPaceData>,
    tileId: String,
    modifier: Modifier = Modifier
) {
    val isLight = AppTheme.isLight
    val learningHeadlineColor = if (isLight) Color(0xFF3A3A3C) else Color(0xFFD1D1D6)

    PersonalInsightCardShell(
        tileId = tileId,
        testTag = "personal_focus_pace_card",
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = if (result is InsightResult.Ready) 12.dp else 0.dp)
            ) {
                Text(
                    text = "THIS WEEK",
                    color = AppTheme.secondaryText,
                    style = TextStyle(
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(6.dp))

                when (result) {
                    is InsightResult.Ready -> {
                        val absDeltaText = formatInsightDuration(abs(result.data.deltaMin))
                        val headline = when (result.data.status) {
                            PaceStatus.AHEAD -> "+$absDeltaText more focus"
                            PaceStatus.ON_TRACK -> "On track with usual"
                            PaceStatus.BEHIND -> "$absDeltaText behind usual"
                        }
                        Text(
                            text = headline,
                            color = AppTheme.primaryText,
                            style = TextStyle(
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                letterSpacing = (-0.3).sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = typicalWeekRangeLabel(result.data.elapsedDaysInWeek),
                            color = AppTheme.secondaryText,
                            style = TextStyle(
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    is InsightResult.Learning -> {
                        Text(
                            text = "Learning your pace\u2026",
                            color = learningHeadlineColor,
                            style = TextStyle(
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Ready after ${result.requiredDays} days (${result.daysCollected}/${result.requiredDays})",
                            color = AppTheme.secondaryText,
                            style = TextStyle(
                                fontFamily = AppTheme.fontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (result is InsightResult.Ready) {
                PaceStatusPill(status = result.data.status)
            }
        }
    }
}

@Composable
private fun PaceStatusPill(status: PaceStatus) {
    val isLight = AppTheme.isLight
    val label: String
    val bgColor: Color
    val borderColor: Color
    val textColor: Color

    when (status) {
        PaceStatus.AHEAD -> {
            label = "Ahead"
            bgColor = if (isLight) Color(0x1EE0853E) else Color(0x22F2A365)
            borderColor = if (isLight) Color(0x55E0853E) else Color(0x66F2A365)
            textColor = AppTheme.accentAmber
        }

        PaceStatus.ON_TRACK -> {
            label = "On track"
            bgColor = if (isLight) Color(0x10000000) else Color(0x1AFFFFFF)
            borderColor = if (isLight) Color(0x1E000000) else Color(0x26FFFFFF)
            textColor = if (isLight) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)
        }

        PaceStatus.BEHIND -> {
            label = "Behind"
            bgColor = if (isLight) Color(0x1AD95838) else Color(0x1CE86F51)
            borderColor = if (isLight) Color(0x45D95838) else Color(0x4DE86F51)
            textColor = if (isLight) Color(0xFFC84D2E) else Color(0xFFE88B73)
        }
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            style = TextStyle(
                fontFamily = AppTheme.fontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PersonalNoteStrip(
    notes: List<PersonalInsightNote>,
    tileId: String,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    var noteIndex by rememberSaveable { mutableIntStateOf(0) }
    val safeIndex = if (notes.isNotEmpty()) noteIndex % notes.size else 0
    val currentNote = notes[safeIndex]
    val canCycle = notes.size > 1

    val noteTextColor = if (isLight) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
    val counterColor = if (isLight) Color(0xFF8E8E93) else Color(0xFF6E6E75)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .insightsRubberLightTile(
                tileId = tileId,
                cornerRadius = 18.dp,
                expandAmount = 0.03f,
                onClick = {
                    if (canCycle) {
                        TactileHaptics.lightTick(view)
                        noteIndex = (safeIndex + 1) % notes.size
                    }
                }
            )
            .clip(NoteStripShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, NoteStripShape)
            .padding(horizontal = 14.dp, vertical = 11.dp)
            .semantics {
                if (canCycle) {
                    role = Role.Button
                    contentDescription = "${currentNote.title}. Tap for next note."
                } else {
                    contentDescription = currentNote.title
                }
            }
            .testTag("personal_note_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Lightbulb,
            contentDescription = "Personal note",
            tint = AppTheme.accentAmber,
            modifier = Modifier.size(14.dp)
        )

        AnimatedContent(
            targetState = currentNote,
            transitionSpec = {
                (fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                    slideInVertically(tween(180, easing = FastOutSlowInEasing)) { it / 4 }) togetherWith
                    fadeOut(tween(140, easing = FastOutSlowInEasing))
            },
            label = "personal_note_cycle",
            modifier = Modifier.weight(1f)
        ) { note ->
            Text(
                text = note.message,
                color = noteTextColor,
                style = TextStyle(
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 16.sp,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (canCycle) {
            Text(
                text = "${safeIndex + 1}/${notes.size}",
                color = counterColor,
                style = TextStyle(
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PersonalInsightCardShell(
    tileId: String,
    testTag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .insightsRubberLightTile(
                tileId = tileId,
                cornerRadius = 22.dp,
                expandAmount = 0.03f
            )
            .clip(PersonalCardShape)
            .background(AppTheme.surfaceColor)
            .border(1.dp, AppTheme.cardBorder, PersonalCardShape)
            .padding(16.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        content()
    }
}

private fun typicalWeekRangeLabel(elapsedDaysInWeek: Int): String = when (elapsedDaysInWeek.coerceIn(1, 7)) {
    1 -> "vs your typical Mon"
    2 -> "vs your typical Mon\u2013Tue"
    3 -> "vs your typical Mon\u2013Wed"
    4 -> "vs your typical Mon\u2013Thu"
    5 -> "vs your typical Mon\u2013Fri"
    6 -> "vs your typical Mon\u2013Sat"
    else -> "vs your typical week"
}
