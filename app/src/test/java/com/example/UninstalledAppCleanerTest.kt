package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppLimitDao
import com.example.data.AppLimitEntity
import com.example.model.Block
import com.example.model.Goal
import com.example.receiver.PackageChangeReceiver
import com.example.repository.BlockRepository
import com.example.repository.PomodoroRepository
import com.example.util.UninstalledAppCleaner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UninstalledAppCleanerTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var dao: AppLimitDao
    private lateinit var pomodoroRepository: PomodoroRepository
    private lateinit var blockRepository: BlockRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("block_management_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.appLimitDao()
        pomodoroRepository = PomodoroRepository(context, dao)
        blockRepository = BlockRepository(context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `uninstalling one app from multi-app block removes only that app and persists across reload`() = runBlocking {
        val futureLock = System.currentTimeMillis() + 60_000L
        val block = Block(
            name = "Social Detox",
            restrictedApps = listOf("com.instagram.android", "com.tiktok.android", "com.reddit.frontpage"),
            goals = listOf(Goal.Focus(targetMinutes = 30, currentMinutes = 10)),
            isActive = true,
            lockExpirationTimestamp = futureLock
        )
        blockRepository.addBlock(block)
        blockRepository.activateTemporaryBypass("com.instagram.android")
        blockRepository.activateTemporaryBypass("com.tiktok.android")

        UninstalledAppCleaner.handlePackageUninstalled(
            packageName = "com.instagram.android",
            blockRepository = blockRepository,
            pomodoroRepository = pomodoroRepository,
            persistSync = true
        )

        val updated = blockRepository.blocks.value.single()
        assertEquals(listOf("com.tiktok.android", "com.reddit.frontpage"), updated.restrictedApps)
        assertEquals(futureLock, updated.lockExpirationTimestamp)
        assertTrue(updated.isActive)
        assertNull(blockRepository.getTemporaryBypassExpiry("com.instagram.android"))
        assertNotNull(blockRepository.getTemporaryBypassExpiry("com.tiktok.android"))

        // Reload from SharedPreferences to verify removal persists (won't re-apply on reinstall)
        val reloadedRepo = BlockRepository(context)
        val reloaded = reloadedRepo.blocks.value.single()
        assertEquals(listOf("com.tiktok.android", "com.reddit.frontpage"), reloaded.restrictedApps)
    }

    @Test
    fun `uninstalling app deletes its saved limit even if locked and preserves other limits`() = runBlocking {
        val futureLock = System.currentTimeMillis() + 3_600_000L
        val instagramLimit = AppLimitEntity(
            packageName = "com.instagram.android",
            appName = "Instagram",
            limitDurationMillis = 20 * 60 * 1000L,
            lockExpirationTimestamp = futureLock,
            isActive = true
        )
        val youtubeLimit = AppLimitEntity(
            packageName = "com.google.android.youtube",
            appName = "YouTube",
            limitDurationMillis = 45 * 60 * 1000L,
            isActive = true
        )
        pomodoroRepository.saveAppLimit(instagramLimit)
        pomodoroRepository.saveAppLimit(youtubeLimit)

        UninstalledAppCleaner.handlePackageUninstalled(
            packageName = "com.instagram.android",
            blockRepository = blockRepository,
            pomodoroRepository = pomodoroRepository,
            persistSync = true
        )

        assertNull(pomodoroRepository.getAppLimitByPackage("com.instagram.android"))
        val remaining = pomodoroRepository.allAppLimits.first()
        assertEquals(1, remaining.size)
        assertEquals("com.google.android.youtube", remaining.first().packageName)
    }

    @Test
    fun `pruneUninstalledApps removes uninstalled apps from both blocks and limits`() = runBlocking {
        blockRepository.addBlock(
            Block(
                name = "Mixed Block",
                restrictedApps = listOf("com.installed.one", "com.removed.one")
            )
        )
        blockRepository.addBlock(
            Block(
                name = "Single App Block",
                restrictedApps = listOf("com.removed.two")
            )
        )
        pomodoroRepository.saveAppLimit(
            AppLimitEntity("com.installed.one", "Installed One", 30 * 60 * 1000L)
        )
        pomodoroRepository.saveAppLimit(
            AppLimitEntity("com.removed.one", "Removed One", 15 * 60 * 1000L)
        )
        pomodoroRepository.saveAppLimit(
            AppLimitEntity("com.removed.three", "Removed Three", 10 * 60 * 1000L)
        )

        val installedSet = setOf("com.installed.one")
        val removedCount = UninstalledAppCleaner.pruneUninstalledApps(
            blockRepository = blockRepository,
            pomodoroRepository = pomodoroRepository,
            isInstalled = { it in installedSet },
            persistSync = true
        )

        assertEquals(3, removedCount)
        assertEquals(
            listOf("com.installed.one"),
            blockRepository.blocks.value.first { it.name == "Mixed Block" }.restrictedApps
        )
        assertNull(
            blockRepository.blocks.value.firstOrNull { it.name == "Single App Block" }
        )
        val reloadedRepo = BlockRepository(context)
        assertNull(
            reloadedRepo.blocks.value.firstOrNull { it.name == "Single App Block" }
        )
        assertEquals(
            listOf("com.installed.one"),
            reloadedRepo.blocks.value.first { it.name == "Mixed Block" }.restrictedApps
        )
        val remainingLimits = pomodoroRepository.getAllAppLimitsSnapshot()
        assertEquals(listOf("com.installed.one"), remainingLimits.map { it.packageName })
    }

    @Test
    fun `mergeProgressUpdates does not resurrect a concurrently removed restricted app`() {
        val block = Block(
            name = "Focus Block",
            restrictedApps = listOf("com.instagram.android", "com.tiktok.android"),
            goals = listOf(Goal.Focus(targetMinutes = 30, currentMinutes = 5)),
            stepBaseline = null
        )
        blockRepository.addBlock(block)

        // Simulate uninstall occurring while a live-progress cycle is running
        assertTrue(blockRepository.removePackageFromBlocks("com.instagram.android"))

        // Apply progress update computed from the older snapshot
        blockRepository.mergeProgressUpdates(
            mapOf(
                block.id to (listOf(Goal.Focus(targetMinutes = 30, currentMinutes = 15)) to 1200)
            )
        )

        val result = blockRepository.blocks.value.single()
        assertEquals(listOf("com.tiktok.android"), result.restrictedApps)
        assertEquals(15, (result.goals.single() as Goal.Focus).currentMinutes)
        assertEquals(1200, result.stepBaseline)
    }

    @Test
    fun `PackageChangeReceiver distinguishes real uninstalls from app updates`() {
        val uninstallRemovedIntent = Intent(Intent.ACTION_PACKAGE_REMOVED).apply {
            data = Uri.parse("package:com.instagram.android")
            putExtra(Intent.EXTRA_REPLACING, false)
        }
        val updateReplacingIntent = Intent(Intent.ACTION_PACKAGE_REMOVED).apply {
            data = Uri.parse("package:com.instagram.android")
            putExtra(Intent.EXTRA_REPLACING, true)
        }
        val fullyRemovedIntent = Intent(Intent.ACTION_PACKAGE_FULLY_REMOVED).apply {
            data = Uri.parse("package:com.instagram.android")
        }
        val addedIntent = Intent(Intent.ACTION_PACKAGE_ADDED).apply {
            data = Uri.parse("package:com.instagram.android")
        }

        assertTrue(PackageChangeReceiver.isUninstallIntent(uninstallRemovedIntent))
        assertFalse(PackageChangeReceiver.isUninstallIntent(updateReplacingIntent))
        assertTrue(PackageChangeReceiver.isUninstallIntent(fullyRemovedIntent))
        assertFalse(PackageChangeReceiver.isUninstallIntent(addedIntent))
        assertFalse(PackageChangeReceiver.isUninstallIntent(null))

        // Verify zero-arg constructor exists for manifest instantiation
        val receiver = PackageChangeReceiver::class.java.getDeclaredConstructor().newInstance()
        assertNotNull(receiver)
    }
}
