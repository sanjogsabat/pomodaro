package com.example.util

import android.app.AppOpsManager
import android.app.KeyguardManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.os.Process

/**
 * Checks whether the application has PACKAGE_USAGE_STATS permission granted via AppOpsManager.
 */
fun hasUsageStatsPermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

/**
 * Checks whether the application has Settings.canDrawOverlays permission granted.
 */
fun hasOverlayPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        android.provider.Settings.canDrawOverlays(context)
    } else {
        true
    }
}

/**
 * Opens system settings for SYSTEM_ALERT_WINDOW (overlay permission).
 */
fun openOverlayPermissionSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        try {
            val intent = android.content.Intent(
                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            val intent = android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}

/**
 * Opens system settings for PACKAGE_USAGE_STATS permission.
 */
fun openUsageAccessSettings(context: Context) {
    try {
        val intent = android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}

/**
 * Returns exact foreground usage per package name between startTime and endTime
 * matching Android / Samsung Digital Wellbeing raw usage events, keyguard state, and screen-on state.
 */
fun getExactUsageMap(context: Context, startTime: Long, endTime: Long): Map<String, Long> {
    val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()

    // 1. Lookback Window for Cross-Midnight & Initial Screen State:
    // Query events starting 2 hours before startTime up to endTime to establish whether
    // screen is interactive and which app/activity is in the foreground at startTime.
    val queryStart = startTime - (2 * 60 * 60 * 1000L)
    val events = try {
        usm.queryEvents(queryStart, endTime) ?: return emptyMap()
    } catch (_: Exception) {
        return emptyMap()
    }

    val event = UsageEvents.Event()
    val totalTimeMap = mutableMapOf<String, Long>()

    // Track both package and activity class to prevent intra-app transitions from dropping sessions
    var isScreenInteractive = true
    var isKeyguardLocked = false
    var currentForegroundPkg: String? = null
    var currentForegroundClass: String? = null
    var sessionStartTime: Long = 0L

    fun closeCurrentSession(timestamp: Long) {
        val pkg = currentForegroundPkg
        if (pkg != null && isScreenInteractive && !isKeyguardLocked) {
            // Strictly clamp accumulated duration to [maxOf(sessionStartTime, startTime), minOf(timestamp, endTime)]
            // This guarantees zero milliseconds before startTime are counted.
            val effectiveStart = maxOf(sessionStartTime, startTime)
            val effectiveEnd = minOf(timestamp, endTime)
            if (effectiveEnd > effectiveStart) {
                val duration = effectiveEnd - effectiveStart
                totalTimeMap[pkg] = (totalTimeMap[pkg] ?: 0L) + duration
            }
        }
        sessionStartTime = timestamp
    }

    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        val timestamp = event.timeStamp
        if (timestamp < queryStart) continue
        if (timestamp > endTime) break

        when (event.eventType) {
            // App activity resumed (moved to foreground)
            UsageEvents.Event.ACTIVITY_RESUMED -> {
                val pkg = event.packageName
                if (pkg != null) {
                    if (pkg != currentForegroundPkg) {
                        closeCurrentSession(timestamp)
                        currentForegroundPkg = pkg
                        currentForegroundClass = event.className
                        sessionStartTime = timestamp
                    } else {
                        // Same app switching activities (e.g. ActivityA -> ActivityB):
                        // Keep session running and update the foreground class.
                        currentForegroundClass = event.className
                    }
                }
            }

            // App activity paused: Only close if it matches currentForegroundPkg and currentForegroundClass.
            // Ignore ACTIVITY_STOPPED so delayed stops from previously transitioned activities don't drop sessions.
            UsageEvents.Event.ACTIVITY_PAUSED -> {
                val pausedPkg = event.packageName
                if (pausedPkg == currentForegroundPkg &&
                    (currentForegroundClass == null || event.className == currentForegroundClass)
                ) {
                    closeCurrentSession(timestamp)
                    currentForegroundPkg = null
                    currentForegroundClass = null
                }
            }

            // Screen non-interactive, Keyguard shown, or Device shutdown:
            // Close active session and mark screen as non-interactive / locked.
            UsageEvents.Event.SCREEN_NON_INTERACTIVE,
            UsageEvents.Event.KEYGUARD_SHOWN,
            UsageEvents.Event.DEVICE_SHUTDOWN -> {
                closeCurrentSession(timestamp)
                when (event.eventType) {
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> isScreenInteractive = false
                    UsageEvents.Event.KEYGUARD_SHOWN -> isKeyguardLocked = true
                    else -> {
                        isScreenInteractive = false
                        isKeyguardLocked = true
                    }
                }
            }

            // Screen interactive: Screen turned on
            UsageEvents.Event.SCREEN_INTERACTIVE -> {
                isScreenInteractive = true
                if (!isKeyguardLocked && currentForegroundPkg != null) {
                    sessionStartTime = timestamp
                }
            }

            // Keyguard hidden: Screen unlocked
            UsageEvents.Event.KEYGUARD_HIDDEN -> {
                isKeyguardLocked = false
                if (isScreenInteractive && currentForegroundPkg != null) {
                    sessionStartTime = timestamp
                }
            }
        }
    }

    // For the final still-open session at endTime:
    // For live queries (endTime near now), verify screen is interactive and unlocked right now.
    // For historical windows (endTime in the past), rely on the event stream's interactive/keyguard state.
    val isLiveWindow = kotlin.math.abs(System.currentTimeMillis() - endTime) <= 5_000L
    val canCloseLive = if (isLiveWindow) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isInteractiveNow = powerManager?.isInteractive == true
        val isUnlockedNow = keyguardManager?.isKeyguardLocked != true
        isInteractiveNow && isUnlockedNow
    } else {
        true
    }

    if (canCloseLive && isScreenInteractive && !isKeyguardLocked && currentForegroundPkg != null) {
        val effectiveStart = maxOf(sessionStartTime, startTime)
        val effectiveEnd = endTime
        if (effectiveEnd > effectiveStart) {
            val duration = effectiveEnd - effectiveStart
            val pkg = currentForegroundPkg!!
            totalTimeMap[pkg] = (totalTimeMap[pkg] ?: 0L) + duration
        }
    }

    return totalTimeMap
}

