package com.example.insights

import android.content.Context
import com.example.data.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import java.util.TimeZone

/**
 * Read-only reactive repository combining the 3 isolated Room insight tables
 * and computing [PersonalInsightsSnapshot] strictly on [Dispatchers.Default].
 */
class PersonalInsightsRepository(
    context: Context,
    private val dao: PersonalInsightsDao = AppDatabase.getDatabase(context).personalInsightsDao(),
    private val engine: PersonalInsightsEngine = PersonalInsightsEngine(TimeZone.getDefault()),
    private val timeZone: TimeZone = TimeZone.getDefault()
) {
    fun observeSnapshot(
        todayDateKeyProvider: () -> String = { InsightDateUtils.todayDateKey(timeZone) }
    ): Flow<PersonalInsightsSnapshot> {
        val initialTodayKey = todayDateKeyProvider()
        val cutoffDateKey = InsightDateUtils.minusDays(initialTodayKey, InsightDateUtils.RETENTION_DAYS)

        return combine(
            dao.observeFocusSessionsSince(cutoffDateKey),
            dao.observeImpulseEventsSince(cutoffDateKey),
            dao.observeDailySnapshotsSince(cutoffDateKey)
        ) { sessions, impulses, snapshots ->
            engine.computeSnapshot(
                todayDateKey = todayDateKeyProvider(),
                sessions = sessions,
                impulses = impulses,
                dailySnapshots = snapshots
            )
        }.flowOn(Dispatchers.Default)
    }

    companion object {
        @Volatile
        private var INSTANCE: PersonalInsightsRepository? = null

        fun getInstance(context: Context): PersonalInsightsRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PersonalInsightsRepository(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }
}
