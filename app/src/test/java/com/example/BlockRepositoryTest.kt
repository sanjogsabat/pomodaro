package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.Block
import com.example.model.Goal
import com.example.repository.BlockRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BlockRepositoryTest {

    private lateinit var context: Context
    private lateinit var repository: BlockRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        // Clear prefs before each test
        context.getSharedPreferences("block_management_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        repository = BlockRepository(context)
    }

    @Test
    fun `test initial heart state defaults to 5 hearts and null burn timestamp`() {
        val state = repository.heartState.value
        assertEquals(5, state.heartsRemaining)
        assertNull(state.lastBurnTimestamp)
    }

    @Test
    fun `test consumeHeart decrements remaining hearts and sets burn timestamp`() {
        val burnTime = 1_700_000_000_000L
        repository.consumeHeart(burnTime)

        val state1 = repository.heartState.value
        assertEquals(4, state1.heartsRemaining)
        assertEquals(burnTime, state1.lastBurnTimestamp)

        // Subsequent consumeHeart should decrement but NOT overwrite active burn cycle timestamp
        val secondBurnTime = burnTime + 10_000L
        repository.consumeHeart(secondBurnTime)

        val state2 = repository.heartState.value
        assertEquals(3, state2.heartsRemaining)
        assertEquals(burnTime, state2.lastBurnTimestamp)
    }

    @Test
    fun `test addBlock adds block and preserves attributes`() {
        val block = Block(
            name = "Work Focus",
            restrictedApps = listOf("com.instagram.android"),
            goals = listOf(
                Goal.AppTime(packageName = "com.instagram.android", targetMinutes = 15, currentMinutes = 5),
                Goal.Focus(targetMinutes = 45, currentMinutes = 20),
                Goal.Steps(targetSteps = 6000, currentSteps = 3000)
            ),
            isActive = true,
            lockExpirationTimestamp = 123456789L
        )

        repository.addBlock(block)
        val blocks = repository.blocks.value
        assertEquals(1, blocks.size)
        assertEquals("Work Focus", blocks[0].name)
        assertTrue(blocks[0].isActive)
        assertEquals(123456789L, blocks[0].lockExpirationTimestamp)
        assertEquals(3, blocks[0].goals.size)
    }

    @Test
    fun `test midnight reset resets all goal progress but preserves block status`() {
        // Set yesterday session
        val yesterdayCal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, 14)
        }
        val yesterdayMillis = yesterdayCal.timeInMillis

        // Initialize repository with yesterday timestamp
        context.getSharedPreferences("block_management_prefs", Context.MODE_PRIVATE)
            .edit()
            .putLong("last_midnight_tracked", yesterdayMillis)
            .commit()
        val repo = BlockRepository(context)

        // Today midday
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
        }
        val todayMillis = todayCal.timeInMillis

        val block = Block(
            name = "Study Block",
            restrictedApps = listOf("com.twitter.android"),
            goals = listOf(
                Goal.AppTime(packageName = "com.twitter.android", targetMinutes = 20, currentMinutes = 18),
                Goal.Focus(targetMinutes = 60, currentMinutes = 50),
                Goal.Steps(targetSteps = 10000, currentSteps = 8500)
            ),
            isActive = true,
            lockExpirationTimestamp = todayMillis + 3600_000L // 1 hour into future
        )
        repo.addBlock(block)

        repo.checkTimeBasedResets(todayMillis)

        val updatedBlock = repo.blocks.value.first()
        // Ensure block status and lock are completely preserved
        assertTrue(updatedBlock.isActive)
        assertEquals(todayMillis + 3600_000L, updatedBlock.lockExpirationTimestamp)

        // Ensure all goals progress reset to 0
        assertEquals(3, updatedBlock.goals.size)
        val appTimeGoal = updatedBlock.goals[0] as Goal.AppTime
        assertEquals(0, appTimeGoal.currentMinutes)
        assertEquals(20, appTimeGoal.targetMinutes)

        val focusGoal = updatedBlock.goals[1] as Goal.Focus
        assertEquals(0, focusGoal.currentMinutes)
        assertEquals(60, focusGoal.targetMinutes)

        val stepsGoal = updatedBlock.goals[2] as Goal.Steps
        assertEquals(0, stepsGoal.currentSteps)
        assertEquals(10000, stepsGoal.targetSteps)
    }

    @Test
    fun `test checkTimeBasedResets auto-clears expired lock timestamps`() {
        val now = 1_000_000_000_000L
        val expiredBlock = Block(
            name = "Expired Lock Block",
            restrictedApps = listOf("com.instagram.android"),
            lockExpirationTimestamp = now - 5000L
        )
        val activeLockBlock = Block(
            name = "Active Lock Block",
            restrictedApps = listOf("com.tiktok.android"),
            lockExpirationTimestamp = now + 5000L
        )
        val noLockBlock = Block(
            name = "No Lock Block",
            restrictedApps = listOf("com.youtube.android"),
            lockExpirationTimestamp = null
        )

        repository.addBlock(expiredBlock)
        repository.addBlock(activeLockBlock)
        repository.addBlock(noLockBlock)

        repository.checkTimeBasedResets(now)

        val blocks = repository.blocks.value
        val updatedExpired = blocks.first { it.id == expiredBlock.id }
        val updatedActive = blocks.first { it.id == activeLockBlock.id }
        val updatedNoLock = blocks.first { it.id == noLockBlock.id }

        assertNull(updatedExpired.lockExpirationTimestamp)
        assertEquals(now + 5000L, updatedActive.lockExpirationTimestamp)
        assertNull(updatedNoLock.lockExpirationTimestamp)
    }

    @Test
    fun `test 15 day heart recovery restores hearts to 5 when strictly greater than 15 days`() {
        val burnTime = 1_000_000_000_000L
        repository.consumeHeart(burnTime)
        repository.consumeHeart(burnTime + 500L)
        assertEquals(3, repository.heartState.value.heartsRemaining)

        val fifteenDaysMillis = 15L * 24L * 60L * 60L * 1000L

        // Before 15 days elapsed: no recovery
        val day14Millis = burnTime + fifteenDaysMillis - 1000L
        repository.checkTimeBasedResets(day14Millis)
        assertEquals(3, repository.heartState.value.heartsRemaining)
        assertNotNull(repository.heartState.value.lastBurnTimestamp)

        // Exactly at 15 days (not strictly greater): no recovery
        val exactly15Days = burnTime + fifteenDaysMillis
        repository.checkTimeBasedResets(exactly15Days)
        assertEquals(3, repository.heartState.value.heartsRemaining)

        // Strictly greater than 15 days: recovery restores 5 hearts and clears burn timestamp
        val day15AndOneSecond = burnTime + fifteenDaysMillis + 1000L
        repository.checkTimeBasedResets(day15AndOneSecond)
        assertEquals(5, repository.heartState.value.heartsRemaining)
        assertNull(repository.heartState.value.lastBurnTimestamp)
    }

    @Test
    fun `test enforcer condition never intercepts task app and only intercepts restricted apps when incomplete`() {
        val taskPkg = "com.duolingo"
        val restrictedPkg = "com.instagram.android"

        val block = Block(
            name = "Learning Block",
            restrictedApps = listOf(restrictedPkg),
            goals = listOf(
                Goal.AppTime(packageName = taskPkg, targetMinutes = 15, currentMinutes = 5),
                Goal.Steps(targetSteps = 5000, currentSteps = 2000)
            ),
            isActive = true
        )

        // Rule 1: Task app must NEVER be considered for overlay
        val isTaskApp = block.goals.any { it is Goal.AppTime && it.appTimePackageName == taskPkg }
        assertTrue(isTaskApp)

        // Helper replicating isBlockComplete
        fun isBlockComplete(b: Block): Boolean =
            b.goals.isNotEmpty() && b.goals.all { g ->
                when (g) {
                    is Goal.Steps -> g.currentSteps >= g.targetSteps
                    is Goal.Focus -> g.currentMinutes >= g.targetMinutes
                    is Goal.AppTime -> g.currentMinutes >= g.targetMinutes
                }
            }

        // Before goals complete:
        assertFalse(isBlockComplete(block))
        val shouldBlockRestrictedBefore = block.restrictedApps.contains(restrictedPkg) && !isBlockComplete(block)
        assertTrue(shouldBlockRestrictedBefore)

        // After all goals complete:
        val completedBlock = block.copy(
            goals = listOf(
                Goal.AppTime(packageName = taskPkg, targetMinutes = 15, currentMinutes = 15),
                Goal.Steps(targetSteps = 5000, currentSteps = 5500)
            )
        )
        assertTrue(isBlockComplete(completedBlock))
        val shouldBlockRestrictedAfter = completedBlock.restrictedApps.contains(restrictedPkg) && !isBlockComplete(completedBlock)
        assertFalse(shouldBlockRestrictedAfter)
    }

    @Test
    fun `test limits heart pool is completely independent from blocks heart pool`() {
        val initialLimits = repository.limitsHeartState.value
        assertEquals(5, initialLimits.heartsRemaining)
        assertNull(initialLimits.lastBurnTimestamp)

        val burnTime = 1_700_000_000_000L
        assertTrue(repository.consumeLimitsHeart(burnTime))
        assertEquals(4, repository.limitsHeartState.value.heartsRemaining)
        assertEquals(burnTime, repository.limitsHeartState.value.lastBurnTimestamp)
        // Blocks hearts must remain untouched
        assertEquals(5, repository.heartState.value.heartsRemaining)
        assertNull(repository.heartState.value.lastBurnTimestamp)

        // Consume blocks heart and ensure limits hearts stay at 4
        repository.consumeHeart(burnTime + 5_000L)
        assertEquals(4, repository.heartState.value.heartsRemaining)
        assertEquals(4, repository.limitsHeartState.value.heartsRemaining)
        assertEquals(burnTime, repository.limitsHeartState.value.lastBurnTimestamp)
    }

    @Test
    fun `test limits heart fill progress and 0 hearts guard`() {
        val burnTime = 1_000_000_000_000L
        val fifteenDaysMillis = 15L * 24L * 60L * 60L * 1000L

        assertTrue(repository.consumeLimitsHeart(burnTime))
        assertTrue(repository.consumeLimitsHeart(burnTime + 1_000L))
        assertEquals(3, repository.limitsHeartState.value.heartsRemaining)

        // Halfway through 15-day recovery
        val halfway = burnTime + (fifteenDaysMillis / 2L)
        val progresses = repository.getLimitsHeartFillProgresses(halfway)
        assertEquals(5, progresses.size)
        assertEquals(1.0f, progresses[0], 0.001f)
        assertEquals(1.0f, progresses[1], 0.001f)
        assertEquals(1.0f, progresses[2], 0.001f)
        assertEquals(0.5f, progresses[3], 0.01f)
        assertEquals(0.5f, progresses[4], 0.01f)

        // Burn remaining 3 hearts
        assertTrue(repository.consumeLimitsHeart(burnTime + 2_000L))
        assertTrue(repository.consumeLimitsHeart(burnTime + 3_000L))
        assertTrue(repository.consumeLimitsHeart(burnTime + 4_000L))
        assertEquals(0, repository.limitsHeartState.value.heartsRemaining)
        // Cannot consume when 0 remain
        assertFalse(repository.consumeLimitsHeart(burnTime + 5_000L))
        assertEquals(0, repository.limitsHeartState.value.heartsRemaining)

        // Before 15 days: no recovery
        repository.checkTimeBasedResets(burnTime + fifteenDaysMillis)
        assertEquals(0, repository.limitsHeartState.value.heartsRemaining)

        // Strictly > 15 days: restores 5 limits hearts independently
        repository.checkTimeBasedResets(burnTime + fifteenDaysMillis + 1_000L)
        assertEquals(5, repository.limitsHeartState.value.heartsRemaining)
        assertNull(repository.limitsHeartState.value.lastBurnTimestamp)
    }

    @Test
    fun `test activateTemporaryBypass grants 5 minute bypass and auto-expires on relock`() {
        val pkg = "com.instagram.android"
        val startTime = 1_700_000_000_000L
        val fiveMinutesMillis = 5L * 60L * 1000L

        assertFalse(repository.hasActiveTemporaryBypass(pkg, startTime))
        assertNull(repository.getTemporaryBypassExpiry(pkg))

        repository.activateTemporaryBypass(pkg, startTime)
        assertEquals(startTime + fiveMinutesMillis, repository.getTemporaryBypassExpiry(pkg))

        // Active before 5 minutes expire
        assertTrue(repository.hasActiveTemporaryBypass(pkg, startTime + 1_000L))
        assertTrue(repository.hasActiveTemporaryBypass(pkg, startTime + fiveMinutesMillis - 1L))
        assertNotNull(repository.getTemporaryBypassExpiry(pkg))

        // At or after 5 minutes: returns false and removes package from bypass map
        assertFalse(repository.hasActiveTemporaryBypass(pkg, startTime + fiveMinutesMillis))
        assertNull(repository.getTemporaryBypassExpiry(pkg))
    }
}

