package com.example.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.haptics.TactileHaptics
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

@Immutable
data class PendingUndoAction(
    val id: Long = System.nanoTime(),
    val message: String,
    val onUndo: () -> Unit,
    val shortContext: String? = null
)

/**
 * Liquid-Gooey Metaball Split & Merge FAB <-> Centered Undo Pill with full rubbery
 * Window 1 / Page 1 jelly physics both during morphing AND while resting/pressed/dragged.
 *
 * 1. SPLIT (~680ms): `splitProgress` springs 0f -> ~1.07f -> 1f with syrupy viscosity,
 *    continuous bell-curve squash-and-stretch, pillowy landing cushion (`undoJellyScaleX`/`Y`),
 *    and gentle rightward recoil (+5.dp -> 0.dp) + mass loss (`56.dp -> 46.dp`) on the `+` orb.
 * 2. HOLD (3.0s, started after split settles, pausable while finger holds the Undo pill):
 *    Seamless pixel-exact handoff from the metaball shader to real matte-glass capsules driven by
 *    `liquidPressBloom` + `rememberLiquidJellyPhysics` so pressing & dragging stretches the actual
 *    glass pill and `+` orb with unclipped 36.dp amber-coral glow and 3-layer cast shadow.
 * 3. MERGE (~660ms): Soft 110ms elastic wind-up (`1f -> 1.045f`), viscous spring return via the
 *    concave liquid bridge, and unhurried mass-absorption jelly ripple (`0.91f x 1.13f -> 1f`)
 *    on the `+` orb as it recovers back to `56.dp`.
 */
@Composable
fun MorphingFabUndoBar(
    activeTab: String,
    pendingUndo: PendingUndoAction?,
    onAddClick: () -> Unit,
    onClearUndo: () -> Unit,
    modifier: Modifier = Modifier,
    endMargin: Dp = 20.dp,
    bottomPadding: Dp = 18.dp
) {
    val view = LocalView.current
    val isLight = AppTheme.isLight
    val accentAmber = AppTheme.accentAmber
    val accentAmberDeep = AppTheme.accentAmberDeep
    val accentCoral = AppTheme.accentCoral
    val fabIconTint = if (isLight) accentAmberDeep else accentAmber
    val undoAccent = if (isLight) accentAmberDeep else accentAmber
    val secondaryText = AppTheme.secondaryText
    val latestOnClearUndo by rememberUpdatedState(onClearUndo)

    // Explicit Animatable state machine
    val splitProgress = remember { Animatable(0f) }
    val plusScale = remember { Animatable(1f) }
    val plusScaleX = remember { Animatable(1f) }
    val plusScaleY = remember { Animatable(1f) }
    val plusRecoilX = remember { Animatable(0f) }
    val undoJellyScaleX = remember { Animatable(1f) }
    val undoJellyScaleY = remember { Animatable(1f) }

    var activeUndo by remember { mutableStateOf<PendingUndoAction?>(null) }
    var isMerging by remember { mutableStateOf(false) }
    var handledUndoId by remember { mutableStateOf<Long?>(null) }
    val remainingFraction = remember { mutableFloatStateOf(1f) }
    val mergeSignal = remember { Channel<Unit>(Channel.CONFLATED) }

    // Shared Window 1 / Page 1 jelly physics instances
    val plusInteractionSource = remember { MutableInteractionSource() }
    val plusPhysics = rememberLiquidJellyPhysics()
    val undoInteractionSource = remember { MutableInteractionSource() }
    val undoPhysics = rememberLiquidJellyPhysics()
    val isUndoPressed by undoInteractionSource.collectIsPressedAsState()
    val latestIsUndoPressed by rememberUpdatedState(isUndoPressed)

    // Unhurried, syrupy, high-fluidity springs (~680ms split, ~660ms merge)
    val splitSpring = remember {
        spring<Float>(
            dampingRatio = 0.64f,
            stiffness = 72f,
            visibilityThreshold = 0.001f
        )
    }
    val splitScaleSpring = remember {
        spring<Float>(
            dampingRatio = 0.56f,
            stiffness = 82f,
            visibilityThreshold = 0.001f
        )
    }
    val undoJellySpring = remember {
        spring<Float>(
            dampingRatio = 0.48f,
            stiffness = 145f,
            visibilityThreshold = 0.001f
        )
    }
    val plusRecoilSpring = remember {
        spring<Float>(
            dampingRatio = 0.58f,
            stiffness = 95f,
            visibilityThreshold = 0.01f
        )
    }
    val mergeSpring = remember {
        spring<Float>(
            dampingRatio = 0.76f,
            stiffness = 78f,
            visibilityThreshold = 0.001f
        )
    }
    val absorbJiggleSpring = remember {
        spring<Float>(
            dampingRatio = 0.44f,
            stiffness = 135f,
            visibilityThreshold = 0.001f
        )
    }
    val absorbMassSpring = remember {
        spring<Float>(
            dampingRatio = 0.56f,
            stiffness = 82f,
            visibilityThreshold = 0.001f
        )
    }
    val windUpEasing = remember { CubicBezierEasing(0.35f, 0f, 0.25f, 1f) }

    suspend fun triggerPlusAbsorbJiggle() {
        coroutineScope {
            val sxJob = launch {
                plusScaleX.animateTo(0.91f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
                plusScaleX.animateTo(1.0f, animationSpec = absorbJiggleSpring)
            }
            val syJob = launch {
                plusScaleY.animateTo(1.13f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
                plusScaleY.animateTo(1.0f, animationSpec = absorbJiggleSpring)
            }
            val massJob = launch {
                plusScale.animateTo(1.0f, animationSpec = absorbMassSpring)
            }
            sxJob.join()
            syJob.join()
            massJob.join()
        }
    }

    suspend fun runMergeAndSettle() {
        isMerging = true
        // Soft, fluid 110ms elastic wind-up before accelerating back into the + orb
        coroutineScope {
            launch { undoJellyScaleX.animateTo(1.0f, tween(durationMillis = 110, easing = windUpEasing)) }
            launch { undoJellyScaleY.animateTo(1.0f, tween(durationMillis = 110, easing = windUpEasing)) }
            splitProgress.animateTo(
                targetValue = 1.045f,
                animationSpec = tween(durationMillis = 110, easing = windUpEasing)
            )
        }

        coroutineScope {
            var absorbTriggered = false
            val absorbJob = launch {
                if (splitProgress.value >= 0.36f) {
                    snapshotFlow { splitProgress.value }
                        .first { it < 0.36f }
                }
                absorbTriggered = true
                triggerPlusAbsorbJiggle()
            }
            splitProgress.animateTo(targetValue = 0f, animationSpec = mergeSpring)
            if (!absorbTriggered) {
                absorbJob.cancel()
                triggerPlusAbsorbJiggle()
            } else {
                absorbJob.join()
            }
        }

        splitProgress.snapTo(0f)
        plusScale.snapTo(1f)
        plusScaleX.snapTo(1f)
        plusScaleY.snapTo(1f)
        plusRecoilX.snapTo(0f)
        undoJellyScaleX.snapTo(1f)
        undoJellyScaleY.snapTo(1f)
        isMerging = false
        activeUndo = null
        latestOnClearUndo()
    }

    LaunchedEffect(pendingUndo?.id) {
        val incoming = pendingUndo
        while (mergeSignal.tryReceive().isSuccess) { /* drain stale signals */ }

        if (incoming != null) {
            val alreadyOpen = splitProgress.value >= 0.96f && !isMerging && activeUndo != null
            activeUndo = incoming
            isMerging = false
            handledUndoId = null

            // Reset any leftover absorption wobble cleanly
            plusScaleX.snapTo(1f)
            plusScaleY.snapTo(1f)

            // 1. SPLIT with elastic overshoot, landing squash-rebound, and + orb recoil
            if (!alreadyOpen) {
                coroutineScope {
                    val splitJob = launch {
                        splitProgress.animateTo(1f, animationSpec = splitSpring)
                    }
                    val scaleJob = launch {
                        plusScale.animateTo(0.82f, animationSpec = splitScaleSpring)
                    }
                    val recoilJob = launch {
                        // Gentle rightward recoil (+5.dp -> 0.dp) peaking around p = 0.55f
                        plusRecoilX.animateTo(5f, tween(durationMillis = 175, easing = windUpEasing))
                        plusRecoilX.animateTo(0f, animationSpec = plusRecoilSpring)
                    }
                    val landingJiggleJob = launch {
                        if (splitProgress.value < 0.85f) {
                            snapshotFlow { splitProgress.value }
                                .first { it >= 0.85f }
                        }
                        launch {
                            undoJellyScaleX.animateTo(0.95f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
                            undoJellyScaleX.animateTo(1f, animationSpec = undoJellySpring)
                        }
                        launch {
                            undoJellyScaleY.animateTo(1.06f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
                            undoJellyScaleY.animateTo(1f, animationSpec = undoJellySpring)
                        }
                    }
                    splitJob.join()
                    scaleJob.join()
                    recoilJob.join()
                    landingJiggleJob.join()
                }
            } else {
                // Soft jelly refresh pop if a second delete arrives while already split
                coroutineScope {
                    launch {
                        undoJellyScaleX.animateTo(0.96f, tween(durationMillis = 90, easing = FastOutSlowInEasing))
                        undoJellyScaleX.animateTo(1f, animationSpec = undoJellySpring)
                    }
                    launch {
                        undoJellyScaleY.animateTo(1.05f, tween(durationMillis = 90, easing = FastOutSlowInEasing))
                        undoJellyScaleY.animateTo(1f, animationSpec = undoJellySpring)
                    }
                    if (abs(plusScale.value - 0.82f) > 0.004f) {
                        launch { plusScale.animateTo(0.82f, animationSpec = splitScaleSpring) }
                    }
                }
            }

            // 2. HOLD (3.0s auto-dismiss, paused cleanly whenever finger holds/drags Undo pill)
            var remainingMs = 3000f
            remainingFraction.floatValue = 1f
            var lastFrameNs = 0L
            while (remainingMs > 0f) {
                if (mergeSignal.tryReceive().isSuccess) {
                    break
                }
                withFrameNanos { frameNs ->
                    val dtMs = if (lastFrameNs == 0L) {
                        16.6f
                    } else {
                        ((frameNs - lastFrameNs) / 1_000_000f).coerceIn(0f, 50f)
                    }
                    lastFrameNs = frameNs
                    val isHoldingUndo = (undoPhysics.isTracking && !undoPhysics.isDetached) || latestIsUndoPressed
                    if (!isHoldingUndo) {
                        remainingMs -= dtMs
                        remainingFraction.floatValue = (remainingMs / 3000f).coerceIn(0f, 1f)
                    }
                }
            }
            remainingFraction.floatValue = 0f
            // Drain any signal emitted on the final frame
            mergeSignal.tryReceive()

            // 3. MERGE + MASS-ABSORPTION JIGGLE -> clear ONLY after fully settled
            runMergeAndSettle()
        } else if (activeUndo != null || splitProgress.value > 0.001f) {
            runMergeAndSettle()
        }
    }

    // Preserve the resting 90-degree tab-switch rotation pulse on the `+` icon
    var fabTabPulseCount by remember { mutableIntStateOf(0) }
    var lastFabTab by remember { mutableStateOf(activeTab) }
    LaunchedEffect(activeTab) {
        if (activeTab != lastFabTab) {
            lastFabTab = activeTab
            fabTabPulseCount++
        }
    }
    val fabIconRotation by animateFloatAsState(
        targetValue = fabTabPulseCount * 90f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f),
        label = "fab_tab_rotation_pulse"
    )

    // API 33+ AGSL SDF Metaball Shader & Brush (reused across frames, 0 allocations)
    val sdfShader = remember {
        if (supportsLiquidGlassShader()) LiquidMetaballSdfShader() else null
    }
    // API < 33 geometric fallback reusable paths (0 per-frame allocations)
    val pillPath = remember { Path() }
    val orbPath = remember { Path() }
    val bridgePath = remember { Path() }
    val unifiedPath = remember { Path() }

    val p = splitProgress.value
    val pClamped = p.coerceIn(0f, 1f)
    val livePlusScale = plusScale.value
    val livePlusScaleX = plusScaleX.value
    val livePlusScaleY = plusScaleY.value
    val livePlusRecoilX = plusRecoilX.value
    val liveUndoScaleX = undoJellyScaleX.value
    val liveUndoScaleY = undoJellyScaleY.value

    // Exact settle flags (<= 0.004f tolerance) for invisible handoff to native liquidPressBloom capsules
    val isSettledMerged = activeUndo == null && !isMerging &&
        abs(p) <= 0.004f &&
        abs(livePlusScale - 1f) <= 0.004f &&
        abs(livePlusScaleX - 1f) <= 0.004f &&
        abs(livePlusScaleY - 1f) <= 0.004f &&
        abs(livePlusRecoilX) <= 0.04f

    val isSettledSplit = activeUndo != null && !isMerging &&
        abs(p - 1f) <= 0.004f &&
        abs(livePlusScale - 0.82f) <= 0.004f &&
        abs(liveUndoScaleX - 1f) <= 0.004f &&
        abs(liveUndoScaleY - 1f) <= 0.004f &&
        abs(livePlusScaleX - 1f) <= 0.004f &&
        abs(livePlusScaleY - 1f) <= 0.004f &&
        abs(livePlusRecoilX) <= 0.04f

    val showNativeSurfaces = isSettledMerged || isSettledSplit

    // Dynamic surface-tension viscosity: creamy 36.dp concave bridge tapering smoothly across p = 0.52..0.94
    val smoothKDp = computeDynamicSmoothK(pClamped)

    // Mid-stretch amber-coral liquid bloom peaking at sin(p * PI)
    val midPeak = sin(pClamped.toDouble() * PI).toFloat().coerceIn(0f, 1f)
    val rimAlpha = lerp(0.55f, 0.88f, midPeak)

    // Continuous bell-curve squash & stretch (zero kinks across split & merge travel)
    val travelStretch = midPeak.pow(1.25f) * 0.22f

    // Gradual optical blur-morph: reveal across 0.42..0.96 on split, reverse 0.92..0.35 on merge
    val contentAlpha = if (isMerging) {
        ((pClamped - 0.35f) / (0.92f - 0.35f)).coerceIn(0f, 1f)
    } else {
        ((pClamped - 0.42f) / (0.96f - 0.42f)).coerceIn(0f, 1f)
    }
    val contentBlur = 14.dp * (1f - contentAlpha)

    val isUndoInteractive = activeUndo != null && !isMerging && pClamped > 0.85f
    val isFabAtRest = activeUndo == null && pClamped <= 0.004f

    // Exact dimensions preserving the FAB centerline with generous unclipped headroom
    val fabBaseDiameter = 56.dp
    val barHeadroom = minOf(16.dp, bottomPadding)
    val barHeight = fabBaseDiameter + barHeadroom * 2f
    val targetPillHeight = 38.4.dp
    val adjustedBottomPadding = (bottomPadding - barHeadroom).coerceAtLeast(0.dp)
    val shaderCanvasHeight = 136.dp

    val shortContextLabel = remember(activeUndo?.id, activeUndo?.shortContext, activeUndo?.message) {
        activeUndo?.let { resolveShortContext(it) } ?: ""
    }

    // Smoked matte-glass body fill (Dark #16161BF2 / Light #FFFFFFF5) — pixel-exact across shader & native
    val fillColor = if (isLight) Color(0xF5FFFFFF) else Color(0xF216161B)
    val restRimColor = accentAmber.copy(alpha = 0.55f)
    val rimColor = accentAmber.copy(alpha = rimAlpha)
    val glowColor = lerpColor(accentAmber, accentCoral, midPeak * 0.55f)
    val topSheenColor = if (isLight) Color(0xF5FFFFFF) else Color(0xF227272C)
    val bottomSheenColor = if (isLight) Color(0xF5F3F3F8) else Color(0xF216161B)

    val triggerUndoAction: () -> Unit = {
        val action = activeUndo
        if (action != null && !isMerging && handledUndoId != action.id) {
            handledUndoId = action.id
            TactileHaptics.lightTick(view)
            action.onUndo()
            isMerging = true
            mergeSignal.trySend(Unit)
        }
    }

    // ONE persistent full-width container — ZERO .clip(...) so 36.dp jelly glow & shadow spill freely
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = adjustedBottomPadding)
            .height(barHeight)
            .zIndex(if (plusPhysics.isElevated || undoPhysics.isElevated || activeUndo != null || pClamped > 0.004f) 3f else 1f)
    ) {
        val centerY = maxHeight / 2f
        val basePlusCenterX = maxWidth - endMargin - (fabBaseDiameter / 2f)
        val plusCenterX = basePlusCenterX + livePlusRecoilX.dp
        val plusRadiusBase = (fabBaseDiameter / 2f) * livePlusScale
        val plusRadiusX = plusRadiusBase * livePlusScaleX
        val plusRadiusY = plusRadiusBase * livePlusScaleY
        val plusDiameter = plusRadiusBase * 2f

        // Guaranteed non-overlapping dead-center Undo pill target geometry
        val rightClearance = (maxWidth - (basePlusCenterX - 23.dp)) + 12.dp
        val targetPillWidth = ((maxWidth - rightClearance * 2f) * 0.8f).coerceIn(138.dp, 189.dp)
        val targetPillCenterX = maxWidth / 2f

        // Live asymmetric droplet emergence allowing slight elastic overshoot past center
        val widthT = ((pClamped - 0.05f) / 0.85f).coerceIn(0f, 1f)
        val startHalfExtent = plusRadiusBase * 0.85f
        val startLeft = basePlusCenterX - startHalfExtent
        val startRight = basePlusCenterX + startHalfExtent
        val targetLeft = targetPillCenterX - (targetPillWidth / 2f)
        val targetRight = targetPillCenterX + (targetPillWidth / 2f)

        val overshootDelta = if (p > 1f) (p - 1f) * 0.58f else 0f
        val leftT = if (p > 1f) {
            1f + overshootDelta
        } else {
            (1f - (1f - pClamped).toDouble().pow(1.85).toFloat()).coerceAtLeast(0f)
        }
        val rightT = if (p > 1f) {
            1f + overshootDelta
        } else {
            (1f - (1f - pClamped).toDouble().pow(1.45).toFloat()).coerceAtLeast(0f)
        }

        val liveLeft = lerpDp(startLeft, targetLeft, leftT)
        val liveRight = lerpDp(startRight, targetRight, rightT)
        val basePillHalfH = lerpDp(startHalfExtent, targetPillHeight / 2f, widthT)
        val basePillHalfW = ((liveRight - liveLeft) / 2f).coerceAtLeast(basePillHalfH)

        // Apply smooth bell-curve squash & stretch + soft landing jelly cushion
        val pillCenterX = (liveLeft + liveRight) / 2f
        val pillHalfH = (basePillHalfH * (1f - travelStretch * 0.48f) * liveUndoScaleY)
            .coerceIn(14.dp, 30.dp)
        val pillHalfW = (basePillHalfW * (1f + travelStretch) * liveUndoScaleX)
            .coerceAtLeast(pillHalfH)

        // 1. Unified Liquid-Gooey Metaball Surface Layer (hidden cleanly when settled into native jelly capsules)
        Canvas(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .requiredHeight(shaderCanvasHeight)
                .graphicsLayer { alpha = if (showNativeSurfaces) 0f else 1f }
        ) {
            if (showNativeSurfaces) return@Canvas

            val resW = size.width
            val resH = size.height
            val plusCxPx = plusCenterX.toPx()
            val cyPx = resH * 0.5f
            val plusRxPx = plusRadiusX.toPx()
            val plusRyPx = plusRadiusY.toPx()
            val pillCxPx = pillCenterX.toPx()
            val pillHWPx = pillHalfW.toPx()
            val pillHHPx = pillHalfH.toPx()
            val smoothKPx = smoothKDp.toPx()
            val rimWidthPx = 1.dp.toPx()
            val glowSpreadPx = lerpDp(12.dp, 26.dp, midPeak).toPx()
            val shadowBlurPx = 9.dp.toPx()
            val shadowOffYPx = 3.dp.toPx()
            val glowStrength = (if (isLight) 0.16f else 0.32f) * (0.28f + 0.72f * midPeak)

            if (sdfShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sdfShader.updateUniforms(
                    width = resW,
                    height = resH,
                    plusCx = plusCxPx,
                    plusCy = cyPx,
                    plusRx = plusRxPx,
                    plusRy = plusRyPx,
                    pillCx = pillCxPx,
                    pillCy = cyPx,
                    pillHalfW = pillHWPx,
                    pillHalfH = pillHHPx,
                    smoothK = smoothKPx,
                    rimWidth = rimWidthPx,
                    glowSpread = glowSpreadPx,
                    glowStrength = glowStrength,
                    shadowBlur = shadowBlurPx,
                    shadowOffsetY = shadowOffYPx,
                    fillColor = fillColor,
                    topSheenColor = topSheenColor,
                    bottomSheenColor = bottomSheenColor,
                    rimColor = rimColor,
                    glowColor = glowColor,
                    isLight = isLight
                )
                drawRect(brush = sdfShader.brush)
            } else {
                // Option B: API < 33 geometric concave Bezier metaball bridge fallback
                val borderStroke = Stroke(
                    width = rimWidthPx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                val pillLeftPx = pillCxPx - pillHWPx
                val pillRightPx = pillCxPx + pillHWPx
                val pillTopPx = cyPx - pillHHPx
                val pillBottomPx = cyPx + pillHHPx
                val orbLeftPx = plusCxPx - plusRxPx
                val orbRightPx = plusCxPx + plusRxPx
                val orbTopPx = cyPx - plusRyPx
                val orbBottomPx = cyPx + plusRyPx
                val edgeGapPx = orbLeftPx - pillRightPx
                val maxBridgeGapPx = 36.dp.toPx()
                val hasSplit = pClamped > 0.01f
                val bridgeFactor = if (hasSplit && edgeGapPx < maxBridgeGapPx) {
                    val gNorm = (edgeGapPx / maxBridgeGapPx).coerceIn(0f, 1f)
                    val pNorm = ((pClamped - 0.52f) / 0.42f).coerceIn(0f, 1f)
                    val pSmooth = pNorm * pNorm * (3f - 2f * pNorm)
                    (1f - gNorm * gNorm * (3f - 2f * gNorm)) * (1f - pSmooth)
                } else {
                    0f
                }

                val pillSheenBrush = Brush.verticalGradient(
                    colors = listOf(topSheenColor, bottomSheenColor),
                    startY = pillTopPx,
                    endY = pillBottomPx
                )
                val orbSheenBrush = Brush.verticalGradient(
                    colors = listOf(topSheenColor, bottomSheenColor),
                    startY = orbTopPx,
                    endY = orbBottomPx
                )
                val midGlowBrush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = glowStrength), Color.Transparent),
                    center = Offset((pillRightPx + orbLeftPx) * 0.5f, cyPx),
                    radius = (maxOf(pillHHPx, plusRyPx) + glowSpreadPx).coerceAtLeast(1f)
                )

                if (!hasSplit) {
                    orbPath.reset()
                    orbPath.addOval(Rect(orbLeftPx, orbTopPx, orbRightPx, orbBottomPx))
                    drawSignatureDockShadow(
                        left = orbLeftPx,
                        top = orbTopPx,
                        width = plusRxPx * 2f,
                        height = plusRyPx * 2f,
                        cornerRadius = min(plusRxPx, plusRyPx),
                        intensity = 0.30f,
                        isLight = isLight
                    )
                    drawPath(path = orbPath, brush = orbSheenBrush)
                    drawPath(
                        path = orbPath,
                        brush = Brush.radialGradient(
                            colors = listOf(accentAmber.copy(alpha = if (isLight) 0.10f else 0.14f), Color.Transparent),
                            center = Offset(plusCxPx, cyPx),
                            radius = maxOf(plusRxPx, plusRyPx) * 1.15f
                        )
                    )
                    drawPath(path = orbPath, color = rimColor, style = borderStroke)
                } else if (bridgeFactor > 0.05f) {
                    val c1x = pillRightPx - pillHHPx
                    pillPath.reset()
                    pillPath.addRoundRect(
                        RoundRect(
                            left = pillLeftPx,
                            top = pillTopPx,
                            right = pillRightPx,
                            bottom = pillBottomPx,
                            cornerRadius = CornerRadius(pillHHPx, pillHHPx)
                        )
                    )
                    orbPath.reset()
                    orbPath.addOval(Rect(orbLeftPx, orbTopPx, orbRightPx, orbBottomPx))

                    buildMetaballBridgePath(
                        path = bridgePath,
                        c1x = c1x,
                        r1 = pillHHPx,
                        c2x = plusCxPx,
                        r2 = plusRyPx,
                        cy = cyPx,
                        bridgeStrength = bridgeFactor
                    )

                    unifiedPath.reset()
                    unifiedPath.op(pillPath, orbPath, PathOperation.Union)
                    unifiedPath.op(unifiedPath, bridgePath, PathOperation.Union)

                    drawCircle(
                        brush = midGlowBrush,
                        radius = (maxOf(pillHHPx, plusRyPx) + glowSpreadPx).coerceAtLeast(1f),
                        center = Offset((pillRightPx + orbLeftPx) * 0.5f, cyPx)
                    )
                    drawSignatureDockShadow(
                        left = pillLeftPx,
                        top = min(pillTopPx, orbTopPx),
                        width = (orbRightPx - pillLeftPx).coerceAtLeast(plusRxPx * 2f),
                        height = maxOf(pillHHPx * 2f, plusRyPx * 2f),
                        cornerRadius = maxOf(pillHHPx, plusRyPx),
                        intensity = 0.30f,
                        isLight = isLight
                    )
                    drawPath(path = unifiedPath, brush = pillSheenBrush)
                    drawPath(
                        path = unifiedPath,
                        brush = Brush.radialGradient(
                            colors = listOf(accentAmber.copy(alpha = if (isLight) 0.10f else 0.14f), Color.Transparent),
                            center = Offset(plusCxPx, cyPx),
                            radius = maxOf(plusRxPx, plusRyPx) * 1.65f
                        )
                    )
                    drawPath(path = unifiedPath, color = rimColor, style = borderStroke)
                } else {
                    drawSignatureDockShadow(
                        left = pillLeftPx,
                        top = pillTopPx,
                        width = (pillRightPx - pillLeftPx).coerceAtLeast(pillHHPx * 2f),
                        height = pillHHPx * 2f,
                        cornerRadius = pillHHPx,
                        intensity = 0.30f,
                        isLight = isLight
                    )
                    drawSignatureDockShadow(
                        left = orbLeftPx,
                        top = orbTopPx,
                        width = plusRxPx * 2f,
                        height = plusRyPx * 2f,
                        cornerRadius = min(plusRxPx, plusRyPx),
                        intensity = 0.30f,
                        isLight = isLight
                    )
                    pillPath.reset()
                    pillPath.addRoundRect(
                        RoundRect(
                            left = pillLeftPx,
                            top = pillTopPx,
                            right = pillRightPx,
                            bottom = pillBottomPx,
                            cornerRadius = CornerRadius(pillHHPx, pillHHPx)
                        )
                    )
                    drawPath(path = pillPath, brush = pillSheenBrush)
                    drawPath(path = pillPath, color = rimColor, style = borderStroke)

                    orbPath.reset()
                    orbPath.addOval(Rect(orbLeftPx, orbTopPx, orbRightPx, orbBottomPx))
                    drawPath(path = orbPath, brush = orbSheenBrush)
                    drawPath(
                        path = orbPath,
                        brush = Brush.radialGradient(
                            colors = listOf(accentAmber.copy(alpha = if (isLight) 0.10f else 0.14f), Color.Transparent),
                            center = Offset(plusCxPx, cyPx),
                            radius = maxOf(plusRxPx, plusRyPx) * 1.15f
                        )
                    )
                    drawPath(path = orbPath, color = rimColor, style = borderStroke)
                }
            }
        }

        // 2. Centered Undo Pill (hands off seamlessly to native matte-glass capsule with Window 1 jelly physics)
        Box(
            modifier = Modifier
                .offset(
                    x = pillCenterX - targetPillWidth / 2f,
                    y = centerY - targetPillHeight / 2f
                )
                .requiredWidth(targetPillWidth)
                .height(targetPillHeight)
                .zIndex(if (undoPhysics.isElevated) 4f else 1.5f)
                .pointerInput(activeUndo?.id, isUndoInteractive) {
                    if (!isUndoInteractive) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial
                        )
                        val touchSlop = viewConfiguration.touchSlop
                        var maxDragDist = 0f
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            val dragDist = (change.position - down.position).getDistance()
                            if (dragDist > maxDragDist) maxDragDist = dragDist
                            if (!change.pressed) {
                                val marginPx = 10.dp.toPx()
                                val releasedInside = change.position.x in -marginPx..(size.width + marginPx) &&
                                    change.position.y in -marginPx..(size.height + marginPx)
                                // If drag exceeded touchSlop, clickable may have cancelled; fire undo on release inside
                                if (maxDragDist > touchSlop && releasedInside && !undoPhysics.isDetached) {
                                    triggerUndoAction()
                                }
                                break
                            }
                        }
                    }
                }
                .liquidPressBloom(
                    interactionSource = undoInteractionSource,
                    shape = CircleShape,
                    expandAmount = 0.085f,
                    primaryGlowColor = accentAmber,
                    secondaryGlowColor = accentCoral,
                    glowRange = SignatureGlowRange,
                    restingShadowIntensity = if (isSettledSplit) 0.30f else 0f,
                    enableStretch = true,
                    consumeDragInsideDetach = true,
                    enabled = isUndoInteractive,
                    externalPhysics = undoPhysics
                )
                .drawBehind {
                    if (!isSettledSplit) return@drawBehind
                    val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(topSheenColor, bottomSheenColor)
                        ),
                        cornerRadius = corner
                    )
                    val halfStroke = 0.5.dp.toPx()
                    drawRoundRect(
                        color = restRimColor,
                        topLeft = Offset(halfStroke, halfStroke),
                        size = androidx.compose.ui.geometry.Size(
                            width = (size.width - halfStroke * 2f).coerceAtLeast(0f),
                            height = (size.height - halfStroke * 2f).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius(
                            (size.height * 0.5f - halfStroke).coerceAtLeast(0f),
                            (size.height * 0.5f - halfStroke).coerceAtLeast(0f)
                        ),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                .clickable(
                    interactionSource = undoInteractionSource,
                    indication = null,
                    enabled = isUndoInteractive,
                    onClick = triggerUndoAction
                )
                .testTag("undo_action_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = contentAlpha
                        scaleX = lerp(0.84f, 1f, contentAlpha) * (if (isSettledSplit) 1f else liveUndoScaleX)
                        scaleY = lerp(0.84f, 1f, contentAlpha) * (if (isSettledSplit) 1f else liveUndoScaleY)
                    }
                    .safeLiquidBlur(radius = contentBlur)
                    .padding(horizontal = 13.dp)
                    .liquidPressContentTint(
                        interactionSource = undoInteractionSource,
                        activeColor = if (isLight) accentCoral else Color.White,
                        enabled = isUndoInteractive,
                        physics = undoPhysics
                    ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Undo",
                    tint = undoAccent,
                    modifier = Modifier.size(14.5.dp)
                )
                Spacer(modifier = Modifier.width(5.5.dp))
                Text(
                    text = "Undo",
                    color = undoAccent,
                    fontFamily = AppTheme.fontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                if (shortContextLabel.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "· $shortContextLabel",
                        color = secondaryText,
                        fontFamily = AppTheme.fontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Right `+` Orb (hands off seamlessly to native matte-glass capsule with Window 1 jelly physics)
        val orbTouchSize = maxOf(plusDiameter, 48.dp)
        val orbIconSize = 24.dp * livePlusScale
        Box(
            modifier = Modifier
                .offset(
                    x = plusCenterX - orbTouchSize / 2f,
                    y = centerY - orbTouchSize / 2f
                )
                .size(orbTouchSize)
                .zIndex(if (plusPhysics.isElevated) 5f else 2f)
                .clickable(
                    interactionSource = plusInteractionSource,
                    indication = null,
                    enabled = true
                ) {
                    TactileHaptics.click(view)
                    if (activeUndo != null && !isMerging) {
                        isMerging = true
                        mergeSignal.trySend(Unit)
                    }
                    onAddClick()
                }
                .testTag("tasks_add_fab"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(plusDiameter)
                    .liquidPressBloom(
                        interactionSource = plusInteractionSource,
                        shape = CircleShape,
                        expandAmount = 0.10f,
                        primaryGlowColor = accentAmber,
                        secondaryGlowColor = accentCoral,
                        glowRange = SignatureGlowRange,
                        restingShadowIntensity = if (showNativeSurfaces) 0.30f else 0f,
                        enableStretch = true,
                        consumeDragInsideDetach = true,
                        enabled = true,
                        externalPhysics = plusPhysics
                    )
                    .drawBehind {
                        if (!showNativeSurfaces) return@drawBehind
                        drawCircle(
                            brush = Brush.verticalGradient(
                                colors = listOf(topSheenColor, bottomSheenColor)
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    accentAmber.copy(alpha = if (isLight) 0.10f else 0.14f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = size.minDimension * 0.72f
                            )
                        )
                        val strokeW = 1.dp.toPx()
                        drawCircle(
                            color = restRimColor,
                            radius = (size.minDimension * 0.5f - strokeW * 0.5f).coerceAtLeast(0f),
                            style = Stroke(width = strokeW)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = when (activeTab) {
                        "goals" -> "Add Goal"
                        "blocks" -> "Add Block"
                        else -> "Add Limit"
                    },
                    tint = fabIconTint,
                    modifier = Modifier
                        .size(orbIconSize)
                        .graphicsLayer {
                            rotationZ = if (isFabAtRest) fabIconRotation else 0f
                            if (!showNativeSurfaces) {
                                scaleX = livePlusScaleX
                                scaleY = livePlusScaleY
                            }
                        }
                        .liquidPressContentTint(
                            interactionSource = plusInteractionSource,
                            activeColor = if (isLight) accentCoral else Color.White,
                            enabled = true,
                            physics = plusPhysics
                        )
                )
            }
        }
    }
}

/**
 * Dynamic SDF smooth-minimum radius `uSmoothK`:
 * - `0.dp` at rest (`p <= 0.01f`) so the resting `+` orb is razor sharp.
 * - Creamy `36.dp` viscosity across `p in 0.08f..0.52f` so the thick concave waist visibly stretches.
 * - Tapers via continuous smooth hermite curve (`smoothstep`) from `p = 0.52f` to `p = 0.94f` so the
 *   filament thins and pinches off smoothly on split, and seamlessly kisses & widens on merge.
 */
private fun computeDynamicSmoothK(p: Float): Dp {
    val peak = 36.dp
    return when {
        p <= 0.01f || p >= 0.94f -> 0.dp
        p < 0.08f -> {
            val t = ((p - 0.01f) / 0.07f).coerceIn(0f, 1f)
            peak * (t * t * (3f - 2f * t))
        }
        p <= 0.52f -> peak
        else -> {
            val t = ((p - 0.52f) / 0.42f).coerceIn(0f, 1f)
            peak * (1f - t * t * (3f - 2f * t))
        }
    }
}

private fun resolveShortContext(action: PendingUndoAction): String {
    action.shortContext?.takeIf { it.isNotBlank() }?.let { return it }
    val msg = action.message.trim()
    return when {
        msg.equals("Goal deleted", ignoreCase = true) -> "Goal"
        msg.equals("Block deleted", ignoreCase = true) -> "Block"
        msg.equals("Limit removed", ignoreCase = true) || msg.equals("Limit deleted", ignoreCase = true) -> "Limit"
        msg.equals("Task deleted", ignoreCase = true) -> "Task"
        else -> {
            val blockCount = Regex("""(\d+)\s+blocks?\s+deleted""", RegexOption.IGNORE_CASE).find(msg)
            val anyCount = Regex("""(\d+)\s+\w+""").find(msg)
            when {
                blockCount != null -> {
                    val n = blockCount.groupValues[1]
                    if (n == "1") "Block" else "$n items"
                }
                anyCount != null -> {
                    val n = anyCount.groupValues[1]
                    if (n == "1") "item" else "$n items"
                }
                else -> msg.removeSuffix(" deleted").removeSuffix(" removed").trim().ifEmpty { "item" }
            }
        }
    }
}

/**
 * Primary API 33+ AGSL Analytic 2D SDF Metaball Shader (`smin` smooth-minimum).
 * Supports elliptical `+` orb radii for true asymmetric squash-and-stretch jiggle during
 * mass loss and mass absorption, and matches the native settled Compose matte-glass capsules
 * pixel-for-pixel via shape-local vertical sheen and inner amber luminescence.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidMetaballSdfShader {
    private val shader = RuntimeShader(AGSL_SOURCE)
    val brush: ShaderBrush = ShaderBrush(shader)

    fun updateUniforms(
        width: Float,
        height: Float,
        plusCx: Float,
        plusCy: Float,
        plusRx: Float,
        plusRy: Float,
        pillCx: Float,
        pillCy: Float,
        pillHalfW: Float,
        pillHalfH: Float,
        smoothK: Float,
        rimWidth: Float,
        glowSpread: Float,
        glowStrength: Float,
        shadowBlur: Float,
        shadowOffsetY: Float,
        fillColor: Color,
        topSheenColor: Color,
        bottomSheenColor: Color,
        rimColor: Color,
        glowColor: Color,
        isLight: Boolean
    ) {
        shader.setFloatUniform("uResolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
        shader.setFloatUniform("uPlusCenter", plusCx, plusCy)
        shader.setFloatUniform("uPlusRadii", plusRx.coerceAtLeast(1f), plusRy.coerceAtLeast(1f))
        shader.setFloatUniform("uPillCenter", pillCx, pillCy)
        shader.setFloatUniform("uPillHalfSize", pillHalfW.coerceAtLeast(1f), pillHalfH.coerceAtLeast(1f))
        shader.setFloatUniform("uSmoothK", smoothK.coerceAtLeast(0f))
        shader.setFloatUniform("uRimWidth", rimWidth.coerceAtLeast(0.5f))
        shader.setFloatUniform("uGlowSpread", glowSpread.coerceAtLeast(1f))
        shader.setFloatUniform("uGlowStrength", glowStrength.coerceIn(0f, 1f))
        shader.setFloatUniform("uShadowBlur", shadowBlur.coerceAtLeast(1f))
        shader.setFloatUniform("uShadowOffsetY", shadowOffsetY)
        shader.setFloatUniform("uFillAlpha", fillColor.alpha)
        shader.setFloatUniform("uTopSheen", topSheenColor.red, topSheenColor.green, topSheenColor.blue)
        shader.setFloatUniform("uBottomSheen", bottomSheenColor.red, bottomSheenColor.green, bottomSheenColor.blue)
        shader.setFloatUniform("uRimColor", rimColor.red, rimColor.green, rimColor.blue, rimColor.alpha)
        shader.setFloatUniform("uGlowColor", glowColor.red, glowColor.green, glowColor.blue, glowColor.alpha)
        shader.setFloatUniform("uIsLight", if (isLight) 1.0f else 0.0f)
    }

    companion object {
        private const val AGSL_SOURCE = """
            uniform float2 uResolution;
            uniform float2 uPlusCenter;
            uniform float2 uPlusRadii;
            uniform float2 uPillCenter;
            uniform float2 uPillHalfSize;
            uniform float uSmoothK;
            uniform float uRimWidth;
            uniform float uGlowSpread;
            uniform float uGlowStrength;
            uniform float uShadowBlur;
            uniform float uShadowOffsetY;
            uniform float uFillAlpha;
            uniform float3 uTopSheen;
            uniform float3 uBottomSheen;
            uniform float4 uRimColor;
            uniform float4 uGlowColor;
            uniform float uIsLight;

            float sdEllipseApprox(float2 p, float2 r) {
                float2 safeR = max(r, float2(1.0));
                float k0 = length(p / safeR);
                float k1 = length(p / (safeR * safeR));
                return k0 * (k0 - 1.0) / max(k1, 0.0001);
            }

            float sdRoundedBox(float2 p, float2 b, float r) {
                float2 q = abs(p) - b + float2(r);
                return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
            }

            float smin(float a, float b, float k) {
                if (k <= 0.001) return min(a, b);
                float h = max(k - abs(a - b), 0.0) / k;
                return min(a, b) - h * h * k * 0.25;
            }

            float4 srcOver(float4 dst, float3 srcRgb, float srcA) {
                float a = clamp(srcA, 0.0, 1.0);
                float outA = a + dst.a * (1.0 - a);
                float3 outRgb = srcRgb * a + dst.rgb * (1.0 - a);
                return float4(outRgb, outA);
            }

            half4 main(float2 fragCoord) {
                float2 uv = fragCoord;

                float dPlus = sdEllipseApprox(uv - uPlusCenter, uPlusRadii);
                float dPill = sdRoundedBox(uv - uPillCenter, uPillHalfSize, uPillHalfSize.y);
                float d = smin(dPlus, dPill, uSmoothK);

                float4 outCol = float4(0.0);

                // 1. Subtle ambient drop shadow + warm amber-coral halo outside the unified surface
                float2 sOff = float2(0.0, uShadowOffsetY);
                float dShadowPlus = sdEllipseApprox(uv - (uPlusCenter + sOff), uPlusRadii);
                float dShadowPill = sdRoundedBox(uv - (uPillCenter + sOff), uPillHalfSize, uPillHalfSize.y);
                float dShadow = smin(dShadowPlus, dShadowPill, uSmoothK);
                float shadowMaxA = (uIsLight > 0.5) ? 0.13 : 0.40;
                float shadowMask = (1.0 - smoothstep(-1.0, uShadowBlur, dShadow)) * shadowMaxA;
                outCol = srcOver(outCol, float3(0.0), shadowMask);

                float haloFactor = exp(-max(d, 0.0) / uGlowSpread) * uGlowStrength;
                outCol = srcOver(outCol, uGlowColor.rgb, haloFactor * smoothstep(-1.5, 0.5, d));

                // 2. Continuous matte-glass body with shape-local vertical sheen matching native Compose capsules
                float fillMask = 1.0 - smoothstep(-0.6, 0.6, d);
                if (fillMask > 0.001) {
                    float localHalfH = (dPlus < dPill) ? max(uPlusRadii.y, 1.0) : max(uPillHalfSize.y, 1.0);
                    float localCy = (dPlus < dPill) ? uPlusCenter.y : uPillCenter.y;
                    float specT = clamp((uv.y - (localCy - localHalfH)) / (localHalfH * 2.0), 0.0, 1.0);
                    float3 bodyRgb = mix(uTopSheen, uBottomSheen, specT);

                    // Warm amber inner luminescence concentrated in the + orb
                    float orbWeight = clamp(1.0 - smoothstep(-uPlusRadii.y * 0.25, uPlusRadii.y * 0.55, dPlus), 0.0, 1.0);
                    float orbDist = length(uv - uPlusCenter);
                    float orbGrad = clamp(1.0 - orbDist / max(max(uPlusRadii.x, uPlusRadii.y) * 1.44, 1.0), 0.0, 1.0);
                    float orbGlow = orbGrad * orbWeight * (uIsLight > 0.5 ? 0.10 : 0.14);
                    bodyRgb = mix(bodyRgb, uRimColor.rgb, orbGlow);

                    outCol = srcOver(outCol, bodyRgb, fillMask * uFillAlpha);

                    // 3. Continuous 1.dp liquid rim flowing seamlessly across the concave bridge (1.2px AA edge)
                    float halfRim = uRimWidth * 0.5;
                    float rimLow = max(halfRim - 0.6, 0.0);
                    float rimHigh = max(halfRim + 0.6, rimLow + 0.001);
                    float rimMask = 1.0 - smoothstep(rimLow, rimHigh, abs(d + halfRim));
                    outCol = srcOver(outCol, uRimColor.rgb, rimMask * uRimColor.a);
                }

                float finalA = clamp(outCol.a, 0.0, 1.0);
                float3 finalRgb = clamp(outCol.rgb, float3(0.0), float3(finalA));
                return half4(finalRgb.r, finalRgb.g, finalRgb.b, finalA);
            }
        """
    }
}

/**
 * Geometric tangent-continuous concave hourglass meniscus bridge used only on API < 33 fallback.
 */
private fun buildMetaballBridgePath(
    path: Path,
    c1x: Float,
    r1: Float,
    c2x: Float,
    r2: Float,
    cy: Float,
    bridgeStrength: Float
) {
    path.reset()
    val angleRad = Math.toRadians(56.0 * (0.42 + 0.58 * bridgeStrength)).toFloat()
    val cosA = cos(angleRad)
    val sinA = sin(angleRad)

    val x1 = c1x + r1 * cosA
    val x2 = c2x - r2 * cosA
    val y1Top = cy - r1 * sinA
    val y1Bot = cy + r1 * sinA
    val y2Top = cy - r2 * sinA
    val y2Bot = cy + r2 * sinA

    val innerLeftX = c1x.coerceAtMost(x1 - 2f)
    val innerRightX = c2x.coerceAtLeast(x2 + 2f)

    if (x2 <= x1 + 1f) {
        val top1 = cy - r1 * 0.96f
        val bot1 = cy + r1 * 0.96f
        val top2 = cy - r2 * 0.96f
        val bot2 = cy + r2 * 0.96f
        path.moveTo(c1x, top1)
        path.lineTo(c2x, top2)
        path.lineTo(c2x, bot2)
        path.lineTo(c1x, bot1)
        path.close()
        return
    }

    val maxWaist = min(cy - y1Top, cy - y2Top).coerceAtLeast(0f)
    val waistHalfH = (min(r1, r2) * 0.88f * bridgeStrength).coerceIn(0f, maxWaist)
    val xMid = (x1 + x2) * 0.5f
    val yMidTop = cy - waistHalfH
    val yMidBot = cy + waistHalfH

    val spanLeft = (xMid - x1).coerceAtLeast(0f)
    val spanRight = (x2 - xMid).coerceAtLeast(0f)

    path.moveTo(innerLeftX, y1Top)
    path.lineTo(x1, y1Top)
    path.cubicTo(
        x1 + spanLeft * 0.42f, lerp(y1Top, yMidTop, 0.14f),
        xMid - spanLeft * 0.48f, yMidTop,
        xMid, yMidTop
    )
    path.cubicTo(
        xMid + spanRight * 0.48f, yMidTop,
        x2 - spanRight * 0.42f, lerp(y2Top, yMidTop, 0.14f),
        x2, y2Top
    )
    path.lineTo(innerRightX, y2Top)
    path.lineTo(innerRightX, y2Bot)
    path.lineTo(x2, y2Bot)
    path.cubicTo(
        x2 - spanRight * 0.42f, lerp(y2Bot, yMidBot, 0.14f),
        xMid + spanRight * 0.48f, yMidBot,
        xMid, yMidBot
    )
    path.cubicTo(
        xMid - spanLeft * 0.48f, yMidBot,
        x1 + spanLeft * 0.42f, lerp(y1Bot, yMidBot, 0.14f),
        x1, y1Bot
    )
    path.lineTo(innerLeftX, y1Bot)
    path.close()
}
