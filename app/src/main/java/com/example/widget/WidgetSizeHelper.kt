package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews

/**
 * Strict 3-bucket responsive layout sizing shared across all 4 Home Screen Widgets.
 * Supports 2x2, 3x2, and 4x2 ONLY (no scaling taller than 2 rows or wider than 4 columns).
 */
enum class WidgetSizeBucket {
    SIZE_2X2,
    SIZE_3X2,
    SIZE_4X2
}

data class WidgetBounds(
    val widthDp: Float,
    val heightDp: Float,
    val bucket: WidgetSizeBucket
)

/**
 * Maps live launcher widget bounds (portrait and landscape) into 2x2 / 3x2 / 4x2 buckets
 * and builds API 31+ multi-size [RemoteViews] maps for zero-flash resizing.
 */
object WidgetSizeHelper {
    const val SIZE_2X2_MAX_WIDTH_DP = 175f
    const val SIZE_3X2_MAX_WIDTH_DP = 245f

    val SIZE_F_2X2 = SizeF(140f, 140f)
    val SIZE_F_3X2 = SizeF(212f, 140f)
    val SIZE_F_4X2 = SizeF(284f, 140f)

    fun bucketForWidth(widthDp: Float): WidgetSizeBucket {
        return when {
            widthDp < SIZE_2X2_MAX_WIDTH_DP -> WidgetSizeBucket.SIZE_2X2
            widthDp <= SIZE_3X2_MAX_WIDTH_DP -> WidgetSizeBucket.SIZE_3X2
            else -> WidgetSizeBucket.SIZE_4X2
        }
    }

    fun measure(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        fallbackWidthDp: Float = 284f,
        fallbackHeightDp: Float = 140f,
        overrideOptions: Bundle? = null
    ): WidgetBounds {
        val options = try {
            if (overrideOptions != null && !overrideOptions.isEmpty) {
                overrideOptions
            } else {
                appWidgetManager.getAppWidgetOptions(appWidgetId)
            }
        } catch (_: Exception) {
            Bundle.EMPTY
        }

        val isLandscape =
            context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)

        // Portrait launchers report portrait width in MIN_WIDTH; landscape width is in MAX_WIDTH.
        val resolvedWidth = if (isLandscape) {
            if (maxWidth > 0) maxWidth else minWidth
        } else {
            if (minWidth > 0) minWidth else maxWidth
        }
        val resolvedHeight = if (isLandscape) {
            if (minHeight > 0) minHeight else maxHeight
        } else {
            if (maxHeight > 0) maxHeight else minHeight
        }

        val widthDp = (if (resolvedWidth > 0) resolvedWidth.toFloat() else fallbackWidthDp)
            .coerceIn(110f, 320f)
        val heightDp = (if (resolvedHeight > 0) resolvedHeight.toFloat() else fallbackHeightDp)
            .coerceIn(110f, 155f)

        return WidgetBounds(
            widthDp = widthDp,
            heightDp = heightDp,
            bucket = bucketForWidth(widthDp)
        )
    }

    /**
     * On API 31+, returns a multi-size [RemoteViews] map containing dedicated 2x2, 3x2, and 4x2
     * layouts so the launcher switches smoothly across sizes and orientations.
     * On API < 31, builds only the single matching bucket layout.
     */
    fun buildResponsiveRemoteViews(
        currentBucket: WidgetSizeBucket,
        build2x2: () -> RemoteViews,
        build3x2: () -> RemoteViews,
        build4x2: () -> RemoteViews
    ): RemoteViews {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RemoteViews(
                mapOf(
                    SIZE_F_2X2 to build2x2(),
                    SIZE_F_3X2 to build3x2(),
                    SIZE_F_4X2 to build4x2()
                )
            )
        } else {
            when (currentBucket) {
                WidgetSizeBucket.SIZE_2X2 -> build2x2()
                WidgetSizeBucket.SIZE_3X2 -> build3x2()
                WidgetSizeBucket.SIZE_4X2 -> build4x2()
            }
        }
    }
}
