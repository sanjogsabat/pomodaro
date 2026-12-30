package com.example.util

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.util.Log
import android.view.Display
import android.view.Window
import android.view.WindowManager

/**
 * Display Refresh Rate Manager
 * Unlocks and forces the entire UI to run at 120Hz (or the highest display mode supported).
 * Configures:
 * 1. preferredDisplayModeId targeting ~120Hz display mode (API 23+)
 * 2. preferredRefreshRate = 120f on WindowManager.LayoutParams (API 23+)
 * 3. window.isFrameRatePowerSavingsBalanced = false (Android 15 / API 35+)
 * 4. window.setFrameRateBoostOnTouchEnabled(true) (Android 15 / API 35+)
 * 5. decorView.setRequestedFrameRate(120f) (Android 15 / API 35+)
 */
object DisplayRefreshRateManager {
    private const val TAG = "DisplayRefreshRate"
    const val TARGET_FPS = 120f

    fun enforce120Hz(window: Window) {
        try {
            val params = window.attributes

            // 1. Inspect supported display modes and find mode supporting ~120Hz (or highest supported)
            val mode120 = selectBest120HzMode(resolveDisplay(window.context))

            if (mode120 != null) {
                params.preferredDisplayModeId = mode120.modeId
                Log.d(TAG, "Selected 120Hz display mode: ${mode120.modeId} with ${mode120.refreshRate}Hz")
            }

            // 2. Set preferredRefreshRate (API 23+)
            @Suppress("DEPRECATION")
            params.preferredRefreshRate = TARGET_FPS

            window.attributes = params

            // 3. Android 15+ (API 35+) Adaptive Refresh Rate controls & View requested frame rate
            if (Build.VERSION.SDK_INT >= 35) {
                try {
                    window.isFrameRatePowerSavingsBalanced = false
                    window.setFrameRateBoostOnTouchEnabled(true)
                    window.decorView.setRequestedFrameRate(TARGET_FPS)
                } catch (e: Throwable) {
                    Log.w(TAG, "ARR API check: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply 120Hz refresh rate to Window", e)
        }
    }

    fun applyToLayoutParams(params: WindowManager.LayoutParams, context: Context? = null) {
        try {
            @Suppress("DEPRECATION")
            params.preferredRefreshRate = TARGET_FPS

            if (context != null) {
                val mode120 = selectBest120HzMode(resolveDisplay(context))
                if (mode120 != null) {
                    params.preferredDisplayModeId = mode120.modeId
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply 120Hz to WindowManager.LayoutParams", e)
        }
    }

    private fun resolveDisplay(context: Context): Display? {
        return context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
    }

    private fun selectBest120HzMode(display: Display?): Display.Mode? {
        val modes = display?.supportedModes ?: return null
        return modes.filter { it.refreshRate in 118f..122f }
            .maxByOrNull { it.physicalWidth * it.physicalHeight }
            ?: modes.filter { it.refreshRate >= 118f }
                .minByOrNull { it.refreshRate }
            ?: modes.maxByOrNull { it.refreshRate }
    }
}
