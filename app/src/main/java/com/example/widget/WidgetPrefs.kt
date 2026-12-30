package com.example.widget

import android.content.Context
import android.content.SharedPreferences

/**
 * Dedicated SharedPreferences storage ("widget_prefs") mapping appWidgetId -> bound item ID/package.
 * Uses synchronous commit() on writes so configure activities guarantee persistence before returning RESULT_OK.
 */
object WidgetPrefs {
    const val PREFS_NAME = "widget_prefs"

    private const val PREFIX_GOAL = "goal_widget_"
    private const val PREFIX_BLOCK = "block_widget_"
    private const val PREFIX_LIMIT = "limit_widget_"

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun setGoalId(context: Context, appWidgetId: Int, goalId: Long): Boolean {
        return prefs(context).edit().putLong("$PREFIX_GOAL$appWidgetId", goalId).commit()
    }

    fun getGoalId(context: Context, appWidgetId: Int): Long? {
        val key = "$PREFIX_GOAL$appWidgetId"
        val p = prefs(context)
        return if (p.contains(key)) {
            val id = p.getLong(key, -1L)
            if (id > 0L) id else null
        } else {
            null
        }
    }

    fun removeGoalBinding(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove("$PREFIX_GOAL$appWidgetId").apply()
    }

    fun setBlockId(context: Context, appWidgetId: Int, blockId: String): Boolean {
        return prefs(context).edit().putString("$PREFIX_BLOCK$appWidgetId", blockId).commit()
    }

    fun getBlockId(context: Context, appWidgetId: Int): String? {
        return prefs(context).getString("$PREFIX_BLOCK$appWidgetId", null)?.takeIf { it.isNotBlank() }
    }

    fun removeBlockBinding(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove("$PREFIX_BLOCK$appWidgetId").apply()
    }

    fun setLimitPackage(context: Context, appWidgetId: Int, packageName: String): Boolean {
        return prefs(context).edit().putString("$PREFIX_LIMIT$appWidgetId", packageName).commit()
    }

    fun getLimitPackage(context: Context, appWidgetId: Int): String? {
        return prefs(context).getString("$PREFIX_LIMIT$appWidgetId", null)?.takeIf { it.isNotBlank() }
    }

    fun removeLimitBinding(context: Context, appWidgetId: Int) {
        prefs(context).edit().remove("$PREFIX_LIMIT$appWidgetId").apply()
    }
}
