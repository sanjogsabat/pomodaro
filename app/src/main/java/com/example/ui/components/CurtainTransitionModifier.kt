package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CURTAIN_STAGGER_STEP_MS = 38L
private const val CURTAIN_MAX_STAGGER_INDEX = 6
private const val CURTAIN_DURATION_MS = 360
private const val CURTAIN_WAVE_WINDOW_MS = 320L
private const val CURTAIN_SCALE_X_START = 0.985f

private val CurtainDecelerateEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * Snapshot of a directional curtain cascade transition for a Window 2 tab.
 *
 * @param direction `+1` when moving left-to-right across tabs (sweeps in from right to left),
 *   `-1` when moving right-to-left across tabs (sweeps in from left to right).
 * @param generation Monotonically increasing trigger counter; `0` means initial mount (render at rest).
 * @param triggeredAtUptimeMs `SystemClock.uptimeMillis()` when this transition began, used to prevent
 *   off-screen lazy list items from replaying the wave when scrolled into view later.
 */
data class CurtainTransitionConfig(
    val direction: Int = 1,
    val generation: Int = 0,
    val triggeredAtUptimeMs: Long = 0L
)

/**
 * Tracks directional curtain transition state across the 3 Execution tabs (`0 = Goals`, `1 = Blocks`,
 * `2 = Limits`) with per-tab snapshots so outgoing tabs stay settled during `AnimatedContent` exits.
 */
class TabCurtainController(initialTabIndex: Int) {
    private var lastTabIndex: Int = initialTabIndex
    private var lastKnownHeartsConfig: CurtainTransitionConfig = CurtainTransitionConfig()

    var activeDirection: Int = 1
        private set
    var activeGeneration: Int = 0
        private set

    private val perTabConfigs = Array(3) { CurtainTransitionConfig() }

    fun updateForTab(newTabIndex: Int) {
        if (newTabIndex == lastTabIndex) return
        val dir = if (newTabIndex > lastTabIndex) 1 else -1
        val nowMs = SystemClock.uptimeMillis()
        lastTabIndex = newTabIndex
        activeDirection = dir
        activeGeneration += 1
        val nextConfig = CurtainTransitionConfig(
            direction = dir,
            generation = activeGeneration,
            triggeredAtUptimeMs = nowMs
        )
        if (newTabIndex in perTabConfigs.indices) {
            perTabConfigs[newTabIndex] = nextConfig
        }
        if (newTabIndex == 1 || newTabIndex == 2) {
            lastKnownHeartsConfig = nextConfig
        }
    }

    fun configForTab(tabIndex: Int): CurtainTransitionConfig {
        return perTabConfigs.getOrElse(tabIndex) { CurtainTransitionConfig() }
    }

    val heartsConfig: CurtainTransitionConfig
        get() = lastKnownHeartsConfig
}

/**
 * Zero-recomposition, GPU-layer directional curtain cascade modifier.
 *
 * Updates `translationX`, `alpha`, and `scaleX` strictly inside `placeWithLayer` (with `clip = false`)
 * so card glows, drop shadows, and `Ios26LiquidGlassSwitch` halos are never clipped.
 */
fun Modifier.curtainCascadeItem(
    index: Int,
    config: CurtainTransitionConfig,
    travelDistance: Dp = 56.dp
): Modifier = curtainCascadeItem(
    index = index,
    direction = config.direction,
    generation = config.generation,
    triggeredAtUptimeMs = config.triggeredAtUptimeMs,
    travelDistance = travelDistance
)

/**
 * Zero-recomposition, GPU-layer directional curtain cascade modifier.
 */
fun Modifier.curtainCascadeItem(
    index: Int,
    direction: Int,
    generation: Int,
    triggeredAtUptimeMs: Long = 0L,
    travelDistance: Dp = 56.dp
): Modifier = this.then(
    CurtainCascadeElement(
        index = index,
        direction = direction,
        generation = generation,
        triggeredAtUptimeMs = triggeredAtUptimeMs,
        travelDistance = travelDistance
    )
)

private data class CurtainCascadeElement(
    val index: Int,
    val direction: Int,
    val generation: Int,
    val triggeredAtUptimeMs: Long,
    val travelDistance: Dp
) : ModifierNodeElement<CurtainCascadeNode>() {

    override fun create(): CurtainCascadeNode = CurtainCascadeNode(
        index = index,
        direction = direction,
        generation = generation,
        triggeredAtUptimeMs = triggeredAtUptimeMs,
        travelDistance = travelDistance
    )

    override fun update(node: CurtainCascadeNode) {
        node.update(
            newIndex = index,
            newDirection = direction,
            newGeneration = generation,
            newTriggeredAtUptimeMs = triggeredAtUptimeMs,
            newTravelDistance = travelDistance
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "curtainCascadeItem"
        properties["index"] = index
        properties["direction"] = direction
        properties["generation"] = generation
        properties["travelDistance"] = travelDistance
    }
}

private class CurtainCascadeNode(
    private var index: Int,
    private var direction: Int,
    private var generation: Int,
    private var triggeredAtUptimeMs: Long,
    private var travelDistance: Dp
) : Modifier.Node(), LayoutModifierNode, CompositionLocalConsumerModifierNode {

    private var progress = Animatable(1f)
    private var lastHandledGeneration: Int = -1
    private var activeJob: Job? = null

    override fun onAttach() {
        super.onAttach()
        lastHandledGeneration = generation
        if (shouldAnimateWave(generation, triggeredAtUptimeMs)) {
            progress = Animatable(0f)
            launchCascadeAnimation(progress, index)
        } else {
            progress = Animatable(1f)
        }
    }

    override fun onDetach() {
        activeJob?.cancel()
        activeJob = null
        super.onDetach()
    }

    fun update(
        newIndex: Int,
        newDirection: Int,
        newGeneration: Int,
        newTriggeredAtUptimeMs: Long,
        newTravelDistance: Dp
    ) {
        val genChanged = newGeneration != lastHandledGeneration
        val visualChanged = newDirection != direction || newTravelDistance != travelDistance

        index = newIndex
        direction = newDirection
        generation = newGeneration
        triggeredAtUptimeMs = newTriggeredAtUptimeMs
        travelDistance = newTravelDistance

        if (genChanged) {
            lastHandledGeneration = newGeneration
            activeJob?.cancel()
            activeJob = null
            if (isAttached && newGeneration > 0) {
                val fresh = Animatable(0f)
                progress = fresh
                invalidatePlacement()
                launchCascadeAnimation(fresh, newIndex)
            } else {
                progress = Animatable(1f)
                if (isAttached) invalidatePlacement()
            }
        } else if (visualChanged && isAttached) {
            invalidatePlacement()
        }
    }

    private fun launchCascadeAnimation(targetAnim: Animatable<Float, *>, itemIndex: Int) {
        val staggerDelayMs = itemIndex.coerceIn(0, CURTAIN_MAX_STAGGER_INDEX) * CURTAIN_STAGGER_STEP_MS
        activeJob = coroutineScope.launch {
            if (staggerDelayMs > 0L) {
                delay(staggerDelayMs)
            }
            targetAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = CURTAIN_DURATION_MS,
                    easing = CurtainDecelerateEasing
                )
            )
        }
    }

    private fun shouldAnimateWave(gen: Int, startedAtMs: Long): Boolean {
        if (gen <= 0) return false
        if (startedAtMs <= 0L) return true
        val elapsedMs = SystemClock.uptimeMillis() - startedAtMs
        return elapsedMs in 0L..CURTAIN_WAVE_WINDOW_MS
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        val travelPx = with(currentValueOf(LocalDensity)) { travelDistance.toPx() }
        val dirSign = if (direction >= 0) 1f else -1f

        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val p = progress.value.coerceIn(0f, 1f)
                val remaining = 1f - p
                translationX = dirSign * travelPx * remaining
                alpha = p
                scaleX = CURTAIN_SCALE_X_START + (1f - CURTAIN_SCALE_X_START) * p
            }
        }
    }
}
