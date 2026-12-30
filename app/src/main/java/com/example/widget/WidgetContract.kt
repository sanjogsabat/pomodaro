package com.example.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.MainActivity

/**
 * Shared contract for widget deep-links and internal widget broadcast actions.
 */
object WidgetContract {
    const val TAB_GOALS = "goals"
    const val TAB_BLOCKS = "blocks"
    const val TAB_LIMITS = "limits"

    const val TYPE_GOAL = "goal"
    const val TYPE_BLOCK = "block"
    const val TYPE_LIMIT = "limit"

    // MainActivity deep-link extras
    const val EXTRA_TARGET_TAB = "EXTRA_TARGET_TAB"
    const val EXTRA_EDIT_TYPE = "EXTRA_EDIT_TYPE"
    const val EXTRA_EDIT_ID = "EXTRA_EDIT_ID"
    const val EXTRA_UNLOCK_TYPE = "EXTRA_UNLOCK_TYPE"
    const val EXTRA_UNLOCK_ID = "EXTRA_UNLOCK_ID"

    // Internal widget broadcast extras
    const val EXTRA_APP_WIDGET_ID = "com.example.widget.EXTRA_APP_WIDGET_ID"
    const val EXTRA_ITEM_ID = "com.example.widget.EXTRA_ITEM_ID"
    const val EXTRA_GOAL_STATUS = "com.example.widget.EXTRA_GOAL_STATUS"
    const val EXTRA_TIMER_DELTA_MINUTES = "com.example.widget.EXTRA_TIMER_DELTA_MINUTES"
    const val EXTRA_TIMER_PRESET_MINUTES = "com.example.widget.EXTRA_TIMER_PRESET_MINUTES"

    // Broadcast actions
    const val ACTION_GOAL_TOGGLE_STATUS = "com.example.widget.ACTION_GOAL_TOGGLE_STATUS"
    const val ACTION_BLOCK_TOGGLE_ACTIVE = "com.example.widget.ACTION_BLOCK_TOGGLE_ACTIVE"
    const val ACTION_LIMIT_TOGGLE_ACTIVE = "com.example.widget.ACTION_LIMIT_TOGGLE_ACTIVE"
    const val ACTION_MIDNIGHT_REFRESH = "com.example.widget.ACTION_MIDNIGHT_REFRESH"

    const val ACTION_TIMER_TOGGLE = "com.example.widget.ACTION_TIMER_TOGGLE"
    const val ACTION_TIMER_RESET = "com.example.widget.ACTION_TIMER_RESET"
    const val ACTION_TIMER_ADJUST = "com.example.widget.ACTION_TIMER_ADJUST"
    const val ACTION_TIMER_SET_PRESET = "com.example.widget.ACTION_TIMER_SET_PRESET"
    const val ACTION_TIMER_COMPLETE = "com.example.widget.ACTION_TIMER_COMPLETE"

    fun createDeepLinkPendingIntent(
        context: Context,
        requestCode: Int,
        targetTab: String? = null,
        editType: String? = null,
        editId: String? = null,
        unlockType: String? = null,
        unlockId: String? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            targetTab?.let { putExtra(EXTRA_TARGET_TAB, it) }
            editType?.let { putExtra(EXTRA_EDIT_TYPE, it) }
            editId?.let { putExtra(EXTRA_EDIT_ID, it) }
            unlockType?.let { putExtra(EXTRA_UNLOCK_TYPE, it) }
            unlockId?.let { putExtra(EXTRA_UNLOCK_ID, it) }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun createConfigurePendingIntent(
        context: Context,
        requestCode: Int,
        configActivityClass: Class<*>,
        appWidgetId: Int
    ): PendingIntent {
        val intent = Intent(context, configActivityClass).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Represents a parsed deep-link request coming from a Home Screen Widget.
 */
data class WidgetDeepLink(
    val id: Long = System.nanoTime(),
    val targetTab: String? = null,
    val editType: String? = null,
    val editId: String? = null,
    val unlockType: String? = null,
    val unlockId: String? = null
) {
    fun resolvedTab(): String {
        return when {
            !targetTab.isNullOrBlank() -> targetTab
            editType == WidgetContract.TYPE_GOAL -> WidgetContract.TAB_GOALS
            editType == WidgetContract.TYPE_BLOCK || unlockType == WidgetContract.TYPE_BLOCK -> WidgetContract.TAB_BLOCKS
            editType == WidgetContract.TYPE_LIMIT || unlockType == WidgetContract.TYPE_LIMIT -> WidgetContract.TAB_LIMITS
            else -> WidgetContract.TAB_GOALS
        }
    }

    companion object {
        fun fromIntent(intent: Intent?): WidgetDeepLink? {
            if (intent == null) return null
            val targetTab = intent.getStringExtra(WidgetContract.EXTRA_TARGET_TAB)
            val editType = intent.getStringExtra(WidgetContract.EXTRA_EDIT_TYPE)
            val editId = intent.getStringExtra(WidgetContract.EXTRA_EDIT_ID)
            val unlockType = intent.getStringExtra(WidgetContract.EXTRA_UNLOCK_TYPE)
            val unlockId = intent.getStringExtra(WidgetContract.EXTRA_UNLOCK_ID)

            val hasPayload = !targetTab.isNullOrBlank() ||
                (!editType.isNullOrBlank() && !editId.isNullOrBlank()) ||
                (!unlockType.isNullOrBlank() && !unlockId.isNullOrBlank())

            return if (hasPayload) {
                WidgetDeepLink(
                    targetTab = targetTab,
                    editType = editType,
                    editId = editId,
                    unlockType = unlockType,
                    unlockId = unlockId
                )
            } else {
                null
            }
        }
    }
}
