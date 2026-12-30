package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppLimitDao
import com.example.data.AppLimitEntity
import com.example.repository.PomodoroRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLimitDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: AppLimitDao
    private lateinit var repository: PomodoroRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.appLimitDao()
        repository = PomodoroRepository(context, dao)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `insert replace query and delete app limit`() = runBlocking {
        val instagram = AppLimitEntity(
            packageName = "com.instagram.android",
            appName = "Instagram",
            limitDurationMillis = 30 * 60 * 1000L
        )
        repository.saveAppLimit(instagram)

        val fetched = dao.getLimitByPackage("com.instagram.android")
        assertEquals(instagram, fetched)

        val updated = instagram.copy(limitDurationMillis = 45 * 60 * 1000L)
        repository.saveAppLimit(updated)

        val allLimits = repository.allAppLimits.first()
        assertEquals(1, allLimits.size)
        assertEquals(45 * 60 * 1000L, allLimits.first().limitDurationMillis)

        repository.deleteAppLimit(updated)
        assertNull(dao.getLimitByPackage("com.instagram.android"))
        assertEquals(0, repository.allAppLimits.first().size)
    }

    @Test
    fun `app limit defaults unlocked and unlocking clears lock without deleting limit`() = runBlocking {
        val youtube = AppLimitEntity(
            packageName = "com.google.android.youtube",
            appName = "YouTube",
            limitDurationMillis = 60 * 60 * 1000L
        )
        repository.saveAppLimit(youtube)

        val initial = dao.getLimitByPackage("com.google.android.youtube")
        assertEquals(null, initial?.lockExpirationTimestamp)
        assertEquals(false, initial?.isLockedNow(1_000_000L))

        val futureExp = 2_000_000L
        repository.updateAppLimitLock("com.google.android.youtube", futureExp)
        val locked = dao.getLimitByPackage("com.google.android.youtube")
        assertEquals(futureExp, locked?.lockExpirationTimestamp)
        assertEquals(true, locked?.isLockedNow(1_000_000L))

        // Unlocking sets lockExpirationTimestamp back to null while preserving the limit itself
        repository.updateAppLimitLock("com.google.android.youtube", null)
        val unlocked = dao.getLimitByPackage("com.google.android.youtube")
        assertEquals("YouTube", unlocked?.appName)
        assertEquals(60 * 60 * 1000L, unlocked?.limitDurationMillis)
        assertEquals(null, unlocked?.lockExpirationTimestamp)
        assertEquals(1, repository.allAppLimits.first().size)

        // Expired lock is cleared while limit remains
        repository.updateAppLimitLock("com.google.android.youtube", 500_000L)
        repository.clearExpiredAppLimitLocks(1_000_000L)
        val afterExpiry = dao.getLimitByPackage("com.google.android.youtube")
        assertEquals(null, afterExpiry?.lockExpirationTimestamp)
        assertEquals(true, afterExpiry?.isActive)
        assertEquals(1, repository.allAppLimits.first().size)

        // Toggle active off and back on
        repository.updateAppLimitActive("com.google.android.youtube", false)
        assertEquals(false, dao.getLimitByPackage("com.google.android.youtube")?.isActive)
        repository.updateAppLimitActive("com.google.android.youtube", true)
        assertEquals(true, dao.getLimitByPackage("com.google.android.youtube")?.isActive)
    }
}
