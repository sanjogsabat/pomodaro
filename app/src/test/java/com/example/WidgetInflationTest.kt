package com.example

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Color
import android.os.Parcel
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.AppLimitEntity
import com.example.model.Block
import com.example.model.Goal
import com.example.repository.BlockRepository
import com.example.widget.BlockWidgetProvider
import com.example.widget.GoalHeatmapWidgetProvider
import com.example.widget.LimitWidgetProvider
import com.example.widget.TimerWidgetProvider
import com.example.widget.WidgetBitmapRenderer
import com.example.widget.WidgetPrefs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetInflationTest {

    @Test
    fun allActiveWidgetLayoutsInflateWithRemoteViews() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val parent = FrameLayout(context)
        val layouts = listOf(
            "widget_block_2x2" to R.layout.widget_block_2x2,
            "widget_block_3x2" to R.layout.widget_block_3x2,
            "widget_block_4x2" to R.layout.widget_block_4x2,
            "widget_limit_2x2" to R.layout.widget_limit_2x2,
            "widget_limit_3x2" to R.layout.widget_limit_3x2,
            "widget_limit_4x2" to R.layout.widget_limit_4x2,
            "widget_goal_2x2" to R.layout.widget_goal_2x2,
            "widget_goal_3x2" to R.layout.widget_goal_3x2,
            "widget_goal_4x2" to R.layout.widget_goal_4x2,
            "widget_timer_2x2" to R.layout.widget_timer_2x2,
            "widget_timer_3x2" to R.layout.widget_timer_3x2,
            "widget_timer_4x2" to R.layout.widget_timer_4x2
        )

        val failures = mutableListOf<String>()
        for ((name, resId) in layouts) {
            try {
                val rv = RemoteViews(context.packageName, resId)
                rv.apply(context, parent)
                assertParcelSizeSafe(rv, name)
            } catch (t: Throwable) {
                failures.add("$name -> ${t::class.java.simpleName}: ${t.message} (cause: ${t.cause?.message})")
            }
        }
        if (failures.isNotEmpty()) {
            fail("RemoteViews inflation failures:\n" + failures.joinToString("\n"))
        }
    }

    @Test
    fun bitmapRenderersEnforceBinderSafeCaps() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Icons <= 96x96
        val cube = WidgetBitmapRenderer.renderBlockAppCube(context, listOf("com.android.chrome"), 38f)
        val appIcon = WidgetBitmapRenderer.renderAppIconBadge(context, "com.android.chrome", 38f)
        val tintedLock = WidgetBitmapRenderer.renderTintedVectorIconBitmap(
            context,
            R.drawable.ic_widget_lock,
            Color.parseColor("#E5534B"),
            sizePx = 48
        )
        assertTrue("cube width=${cube.width}", cube.width <= 96 && cube.height <= 96)
        assertTrue("appIcon width=${appIcon.width}", appIcon.width <= 96 && appIcon.height <= 96)
        assertNotNull("tintedLock should render", tintedLock)
        assertTrue("tintedLock size=${tintedLock!!.width}", tintedLock.width <= 96 && tintedLock.height <= 96)

        // Toggle pills <= 140x70
        for (pillState in WidgetBitmapRenderer.TogglePillState.values()) {
            val pill = WidgetBitmapRenderer.renderTogglePillBitmap(context, pillState, widthDp = 56f, heightDp = 28f)
            assertTrue("pill $pillState ${pill.width}x${pill.height}", pill.width <= 140 && pill.height <= 70)
        }

        // Progress bars <= 560x12
        val gradientBar = WidgetBitmapRenderer.renderHorizontalGradientBar(
            context,
            0.55f,
            intArrayOf(Color.parseColor("#E5534B"), Color.parseColor("#F5A623"), Color.parseColor("#34C759")),
            widthDp = 256f,
            heightDp = 4f
        )
        assertTrue("gradientBar ${gradientBar.width}x${gradientBar.height}", gradientBar.width <= 560 && gradientBar.height <= 12)

        val timerBar = WidgetBitmapRenderer.renderHorizontalProgressBar(
            context,
            0.65f,
            Color.WHITE,
            widthDp = 256f,
            heightDp = 3.5f
        )
        assertTrue("timerBar ${timerBar.width}x${timerBar.height}", timerBar.width <= 560 && timerBar.height <= 12)

        // Heatmap <= 900x360
        val today = System.currentTimeMillis() / 86_400_000L
        val heatmap = WidgetBitmapRenderer.renderGoalHeatmapEdgeToEdge(
            context = context,
            goalColorInt = Color.parseColor("#E5534B"),
            logsByDay = emptyMap(),
            createdEpochDay = today - 120,
            todayEpochDay = today,
            innerWidthDp = 256f,
            innerHeightDp = 76f,
            showMonthDividers = true,
            showMonthLabels = true,
            minWeeks = 17,
            maxWeeks = 24,
            maxPixelsBudget = 50_000
        )
        assertTrue("heatmap ${heatmap.width}x${heatmap.height}", heatmap.width <= 900 && heatmap.height <= 360)

        // Timer ring
        val ring = WidgetBitmapRenderer.renderTimerRing(context, 0.72f, isComplete = false, sizeDp = 82f)
        assertTrue("ring ${ring.width}x${ring.height}", ring.width in 136..220 && ring.height in 136..220)
    }

    @Test
    fun blockWidgetAllStatesApplyAndStayUnderBinderLimit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AppWidgetManager.getInstance(context)
        val widgetId = 101

        val repo = BlockRepository.getInstance(context)
        val block = Block(
            id = "test_block_1",
            name = "Deep Work",
            goals = listOf(Goal.Focus(targetMinutes = 30, currentMinutes = 12)),
            restrictedApps = listOf("com.android.chrome"),
            isActive = true,
            lockExpirationTimestamp = null
        )
        repo.updateAllBlocks(listOf(block))
        WidgetPrefs.setBlockId(context, widgetId, block.id)

        val states = listOf(
            block.copy(isActive = true, lockExpirationTimestamp = null) to WidgetBitmapRenderer.TogglePillState.ON,
            block.copy(isActive = false, lockExpirationTimestamp = null) to WidgetBitmapRenderer.TogglePillState.OFF,
            block.copy(isActive = true, lockExpirationTimestamp = System.currentTimeMillis() + 3_600_000L) to WidgetBitmapRenderer.TogglePillState.LOCKED
        )
        val parent = FrameLayout(context)
        for ((state, pillState) in states) {
            repo.updateAllBlocks(listOf(state))
            BlockWidgetProvider.updateWidgets(context, manager, intArrayOf(widgetId))

            val cube = WidgetBitmapRenderer.renderBlockAppCube(context, state.restrictedApps, 38f)
            val pill = WidgetBitmapRenderer.renderTogglePillBitmap(context, pillState, widthDp = 56f, heightDp = 28f)
            val lockIcon = WidgetBitmapRenderer.renderTintedVectorIconBitmap(
                context,
                if (pillState == WidgetBitmapRenderer.TogglePillState.LOCKED) R.drawable.ic_widget_lock else R.drawable.ic_widget_unlock,
                if (pillState == WidgetBitmapRenderer.TogglePillState.LOCKED) Color.parseColor("#E5534B") else Color.parseColor("#9A9AA2"),
                sizePx = 44
            )
            val bar = WidgetBitmapRenderer.renderHorizontalGradientBar(
                context,
                0.4f,
                intArrayOf(Color.parseColor("#E5534B"), Color.parseColor("#F5A623"), Color.parseColor("#34C759")),
                widthDp = 252f,
                heightDp = 4f
            )
            for (layout in listOf(R.layout.widget_block_2x2, R.layout.widget_block_3x2, R.layout.widget_block_4x2)) {
                val views = RemoteViews(context.packageName, layout).apply {
                    setViewVisibility(R.id.widget_block_content, View.VISIBLE)
                    setViewVisibility(R.id.widget_block_empty, View.GONE)
                    setImageViewBitmap(R.id.widget_block_cube, cube)
                    setImageViewBitmap(R.id.widget_block_toggle_pill, pill)
                    setImageViewBitmap(R.id.widget_block_progress_bar, bar)
                    if (layout != R.layout.widget_block_2x2 && lockIcon != null) {
                        setImageViewBitmap(R.id.widget_block_lock_btn_icon, lockIcon)
                    }
                }
                views.apply(context, parent)
                assertParcelSizeSafe(views, "block_${layout}_$pillState")
            }
        }
    }

    @Test
    fun limitWidgetAllStatesApplyAndStayUnderBinderLimit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AppWidgetManager.getInstance(context)
        val widgetId = 202

        val dao = AppDatabase.getDatabase(context).appLimitDao()
        val limit = AppLimitEntity(
            packageName = "com.android.chrome",
            appName = "Chrome",
            limitDurationMillis = 3_600_000L,
            isActive = true,
            lockExpirationTimestamp = null
        )
        dao.insertLimit(limit)
        WidgetPrefs.setLimitPackage(context, widgetId, limit.packageName)

        val states = listOf(
            limit.copy(isActive = true, lockExpirationTimestamp = null) to WidgetBitmapRenderer.TogglePillState.ON,
            limit.copy(isActive = false, lockExpirationTimestamp = null) to WidgetBitmapRenderer.TogglePillState.OFF,
            limit.copy(isActive = true, lockExpirationTimestamp = System.currentTimeMillis() + 3_600_000L) to WidgetBitmapRenderer.TogglePillState.LOCKED
        )
        val parent = FrameLayout(context)
        for ((state, pillState) in states) {
            dao.insertLimit(state)
            LimitWidgetProvider.updateWidgets(context, manager, intArrayOf(widgetId))

            val icon = WidgetBitmapRenderer.renderAppIconBadge(context, state.packageName, 38f)
            val pill = WidgetBitmapRenderer.renderTogglePillBitmap(context, pillState, widthDp = 56f, heightDp = 28f)
            val lockIcon = WidgetBitmapRenderer.renderTintedVectorIconBitmap(
                context,
                if (pillState == WidgetBitmapRenderer.TogglePillState.LOCKED) R.drawable.ic_widget_lock else R.drawable.ic_widget_unlock,
                if (pillState == WidgetBitmapRenderer.TogglePillState.LOCKED) Color.parseColor("#E5534B") else Color.parseColor("#9A9AA2"),
                sizePx = 44
            )
            val bar = WidgetBitmapRenderer.renderHorizontalGradientBar(
                context,
                0.7f,
                intArrayOf(Color.parseColor("#34C759"), Color.parseColor("#F5A623"), Color.parseColor("#E5534B")),
                widthDp = 252f,
                heightDp = 4f
            )
            for (layout in listOf(R.layout.widget_limit_2x2, R.layout.widget_limit_3x2, R.layout.widget_limit_4x2)) {
                val views = RemoteViews(context.packageName, layout).apply {
                    setViewVisibility(R.id.widget_limit_content, View.VISIBLE)
                    setViewVisibility(R.id.widget_limit_empty, View.GONE)
                    if (layout == R.layout.widget_limit_2x2) {
                        setImageViewBitmap(R.id.widget_limit_icon, icon)
                        setImageViewBitmap(R.id.widget_limit_status_pill, pill)
                        setImageViewBitmap(R.id.widget_limit_progress_bar, bar)
                    } else {
                        setImageViewBitmap(R.id.widget_limit_icon_1, icon)
                        setTextViewText(R.id.widget_limit_title_1, state.appName)
                        setViewVisibility(R.id.widget_limit_row_1, View.VISIBLE)
                        setImageViewBitmap(R.id.widget_limit_bars_panel, bar)
                        if (lockIcon != null) {
                            setImageViewBitmap(R.id.widget_limit_icon_2, lockIcon)
                        }
                    }
                }
                views.apply(context, parent)
                assertParcelSizeSafe(views, "limit_${layout}_$pillState")
            }
        }
    }

    @Test
    fun goalAndTimerWidgetsApplyAndStayUnderBinderLimit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = AppWidgetManager.getInstance(context)
        val parent = FrameLayout(context)

        // Goal Heatmap provider update + direct apply
        GoalHeatmapWidgetProvider.updateWidgets(context, manager, intArrayOf(303))
        val today = System.currentTimeMillis() / 86_400_000L
        val flame = WidgetBitmapRenderer.renderTintedVectorIconBitmap(
            context,
            R.drawable.ic_widget_flame,
            Color.parseColor("#E5534B"),
            sizePx = 36
        )
        for (layout in listOf(R.layout.widget_goal_2x2, R.layout.widget_goal_3x2, R.layout.widget_goal_4x2)) {
            val widthDp = when (layout) {
                R.layout.widget_goal_2x2 -> 116f
                R.layout.widget_goal_3x2 -> 184f
                else -> 256f
            }
            val map = WidgetBitmapRenderer.renderGoalHeatmapEdgeToEdge(
                context = context,
                goalColorInt = Color.parseColor("#E5534B"),
                logsByDay = emptyMap(),
                createdEpochDay = today - 90,
                todayEpochDay = today,
                innerWidthDp = widthDp,
                innerHeightDp = 72f,
                showMonthDividers = layout != R.layout.widget_goal_2x2,
                showMonthLabels = layout == R.layout.widget_goal_4x2,
                minWeeks = 7,
                maxWeeks = 24,
                maxPixelsBudget = 50_000
            )
            val views = RemoteViews(context.packageName, layout).apply {
                setViewVisibility(R.id.widget_goal_content, View.VISIBLE)
                setViewVisibility(R.id.widget_goal_empty, View.GONE)
                setImageViewBitmap(R.id.widget_goal_heatmap_image, map)
                if (flame != null) {
                    setImageViewBitmap(R.id.widget_goal_streak_icon, flame)
                }
            }
            views.apply(context, parent)
            assertParcelSizeSafe(views, "goal_$layout")
        }

        // Independent Timer provider update + direct apply
        TimerWidgetProvider.updateWidgets(context, manager, intArrayOf(404))
        val ring = WidgetBitmapRenderer.renderTimerRing(context, 0.8f, isComplete = false, sizeDp = 82f)
        val bar = WidgetBitmapRenderer.renderHorizontalProgressBar(context, 0.8f, Color.WHITE, widthDp = 256f, heightDp = 3.5f)
        for (layout in listOf(R.layout.widget_timer_2x2, R.layout.widget_timer_3x2, R.layout.widget_timer_4x2)) {
            val views = RemoteViews(context.packageName, layout).apply {
                if (layout == R.layout.widget_timer_2x2) {
                    setImageViewBitmap(R.id.widget_timer_ring, ring)
                } else {
                    setImageViewBitmap(R.id.widget_timer_progress_bar, bar)
                }
            }
            views.apply(context, parent)
            assertParcelSizeSafe(views, "timer_$layout")
        }
    }

    private fun assertParcelSizeSafe(views: RemoteViews, label: String) {
        val parcel = Parcel.obtain()
        try {
            views.writeToParcel(parcel, 0)
            val bytes = parcel.dataSize()
            assertTrue("$label parcel too large: $bytes bytes", bytes < 300_000)
        } finally {
            parcel.recycle()
        }
    }
}
