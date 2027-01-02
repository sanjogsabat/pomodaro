package com.example.model

import java.util.UUID

/**
 * Sealed class representing task/target goals assigned to a Block restriction.
 */
sealed class Goal {
    /**
     * Daily screen-time quota goal for a specific app package.
     */
    data class AppTime(
        val packageName: String,
        val targetMinutes: Int,
        var currentMinutes: Int = 0,
        val baselineAppTimeMillis: Long = 0L
    ) : Goal() {
        val appTimePackageName: String get() = packageName
    }

    /**
     * Dedicated focus timer duration goal.
     */
    data class Focus(
        val targetMinutes: Int,
        val currentMinutes: Int = 0
    ) : Goal()

    /**
     * Physical step count activity goal.
     */
    data class Steps(
        val targetSteps: Int,
        val currentSteps: Int = 0
    ) : Goal()
}

/**
 * Data class representing a user-created restriction block.
 *
 * @property id Unique identifier for the block (defaults to random UUID string).
 * @property name Display name of the block restriction.
 * @property goals List of prerequisite goals associated with this block.
 * @property restrictedApps List of package names of applications restricted by this block.
 * @property isActive Master toggle status determining whether the block is enforced.
 * @property lockExpirationTimestamp Epoch timestamp tracking the anti-procrastination lock expiry, or null if unlocked.
 */
data class Block(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val goals: List<Goal> = emptyList(),
    val restrictedApps: List<String> = emptyList(),
    val isActive: Boolean = true,
    val lockExpirationTimestamp: Long? = null,
    val stepBaseline: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val iconKey: String? = null,
    val isEmoji: Boolean = false,
    val colorHex: Long? = null
) {
    val isLocked: Boolean
        get() = lockExpirationTimestamp != null && lockExpirationTimestamp > System.currentTimeMillis()

    val appTimeGoal: Goal.AppTime?
        get() = goals.filterIsInstance<Goal.AppTime>().firstOrNull()
}

typealias AppTimeGoal = Goal.AppTime

/**
 * Data class representing the user's anti-procrastination heart system state.
 *
 * @property heartsRemaining Number of remaining hearts (default 5).
 * @property lastBurnTimestamp Epoch timestamp marking when a heart was consumed to calculate 15-day batch recovery.
 */
data class HeartState(
    val heartsRemaining: Int = 5,
    val lastBurnTimestamp: Long? = null
)
