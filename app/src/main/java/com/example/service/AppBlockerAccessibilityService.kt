package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.util.ArrayDeque

/**
 * Multi-window AccessibilityService detecting restricted apps simultaneously across
 * normal full-screen, Split-Screen (either pane, focused or unfocused), and floating
 * Pop-Up / Freeform windows to enforce the full-screen Thought Screen instantaneously.
 */
class AppBlockerAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        BlockerRestrictionEvaluator.startObservingLimitsIfNeeded(this)
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    override fun onInterrupt() {
        // No ongoing speech/feedback to interrupt.
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) {
            return
        }

        val visible = getVisibleApplicationPackages().toMutableSet()
        val eventPkg = event.packageName?.toString()
        if (!eventPkg.isNullOrBlank()) {
            val isToastNoise = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                (event.className?.toString()?.contains("Toast", ignoreCase = true) == true ||
                    BlockerRestrictionEvaluator.isSystemOrLauncherPackage(this, eventPkg))
            if (!isToastNoise) {
                visible.add(eventPkg)
            }
        }

        if (visible.isEmpty()) return

        val match = BlockerRestrictionEvaluator.evaluateVisiblePackages(this, visible)
        if (match != null) {
            BlockerOverlayController.enforceBlock(this, match)
        }
    }

    /**
     * Returns all currently visible application window package names across full-screen,
     * both panes of Split-Screen, and floating Pop-Up / Freeform windows.
     */
    fun getVisibleApplicationPackages(): Set<String> {
        val packages = LinkedHashSet<String>()
        try {
            val currentWindows = windows
            if (!currentWindows.isNullOrEmpty()) {
                for (window in currentWindows) {
                    if (window.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                        val root = try {
                            window.root
                        } catch (_: Exception) {
                            null
                        }
                        if (root != null) {
                            val pkg = root.packageName?.toString()
                            if (!pkg.isNullOrBlank()) {
                                packages.add(pkg)
                            }
                            recycleSafely(root)
                        }
                    }
                }
            }
        } catch (_: Exception) {}

        try {
            val activeRoot = rootInActiveWindow
            if (activeRoot != null) {
                val activePkg = activeRoot.packageName?.toString()
                if (!activePkg.isNullOrBlank()) {
                    packages.add(activePkg)
                }
                recycleSafely(activeRoot)
            }
        } catch (_: Exception) {}

        return packages
    }

    private fun exitRestrictedAppInternal(targetPackage: String) {
        if (targetPackage.isNotBlank()) {
            tryClosePopUpWindow(targetPackage)
        }
        try {
            performGlobalAction(GLOBAL_ACTION_HOME)
        } catch (_: Exception) {}
    }

    /**
     * Detects if [targetPackage] is displayed inside a floating Pop-Up / Freeform window
     * (< 85% of display width or height) and clicks its close/dismiss caption button if found.
     */
    private fun tryClosePopUpWindow(targetPackage: String): Boolean {
        val (displayWidth, displayHeight) = getDisplaySize()
        if (displayWidth <= 0 || displayHeight <= 0) return false

        val widthThreshold = (displayWidth * POPUP_SIZE_RATIO_THRESHOLD).toInt()
        val heightThreshold = (displayHeight * POPUP_SIZE_RATIO_THRESHOLD).toInt()

        val allWindows = try {
            windows ?: return false
        } catch (_: Exception) {
            return false
        }

        val popUpBounds = mutableListOf<Rect>()
        val targetRoots = mutableListOf<AccessibilityNodeInfo>()

        for (window in allWindows) {
            if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val root = try {
                window.root
            } catch (_: Exception) {
                null
            } ?: continue

            val pkg = root.packageName?.toString()
            if (pkg == targetPackage) {
                val rect = Rect()
                window.getBoundsInScreen(rect)
                val isPopUp = rect.width() > 0 && rect.height() > 0 &&
                    (rect.width() < widthThreshold || rect.height() < heightThreshold)
                if (isPopUp) {
                    popUpBounds.add(rect)
                    targetRoots.add(root)
                } else {
                    recycleSafely(root)
                }
            } else {
                recycleSafely(root)
            }
        }

        if (popUpBounds.isEmpty()) return false

        var closed = false

        // First search inside the pop-up window itself
        for (root in targetRoots) {
            if (!closed && findAndClickCloseButton(root, restrictToRegion = null)) {
                closed = true
            }
            recycleSafely(root)
        }

        if (closed) return true

        // Fallback: search TYPE_SYSTEM caption/decor windows intersecting the top edge of the pop-up
        val topEdgeRegions = popUpBounds.map { rect ->
            Rect(
                rect.left - 48,
                rect.top - 120,
                rect.right + 48,
                rect.top + 140
            )
        }

        for (window in allWindows) {
            if (window.type != AccessibilityWindowInfo.TYPE_SYSTEM) continue
            val windowRect = Rect()
            window.getBoundsInScreen(windowRect)
            val matchingRegion = topEdgeRegions.firstOrNull { Rect.intersects(it, windowRect) }
                ?: continue
            val root = try {
                window.root
            } catch (_: Exception) {
                null
            } ?: continue
            if (findAndClickCloseButton(root, restrictToRegion = matchingRegion)) {
                closed = true
            }
            recycleSafely(root)
            if (closed) break
        }

        return closed
    }

    private fun findAndClickCloseButton(
        root: AccessibilityNodeInfo,
        restrictToRegion: Rect?
    ): Boolean {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_CLOSE_SEARCH_NODES) {
            val node = queue.removeFirst()
            visited++

            val isMatch = matchesCloseControl(node) &&
                (restrictToRegion == null || nodeIntersectsRegion(node, restrictToRegion))

            if (isMatch) {
                if (clickNodeOrParent(node)) {
                    drainAndRecycle(queue, root)
                    if (node !== root) recycleSafely(node)
                    return true
                }
            }

            val childCount = node.childCount
            for (i in 0 until childCount) {
                val child = try {
                    node.getChild(i)
                } catch (_: Exception) {
                    null
                }
                if (child != null) {
                    queue.add(child)
                }
            }

            if (node !== root) {
                recycleSafely(node)
            }
        }

        drainAndRecycle(queue, root)
        return false
    }

    private fun matchesCloseControl(node: AccessibilityNodeInfo): Boolean {
        val viewId = node.viewIdResourceName?.lowercase().orEmpty()
        val contentDesc = node.contentDescription?.toString()?.lowercase().orEmpty()
        return viewId.contains("close") ||
            contentDesc.contains("close") ||
            contentDesc.contains("dismiss")
    }

    private fun nodeIntersectsRegion(node: AccessibilityNodeInfo, region: Rect): Boolean {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        return !rect.isEmpty && Rect.intersects(region, rect)
    }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        if (node.isClickable) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }
        var currentParent = try {
            node.parent
        } catch (_: Exception) {
            null
        }
        var depth = 0
        while (currentParent != null && depth < 3) {
            depth++
            if (currentParent.isClickable) {
                val clicked = currentParent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                recycleSafely(currentParent)
                return clicked
            }
            val nextParent = try {
                currentParent.parent
            } catch (_: Exception) {
                null
            }
            recycleSafely(currentParent)
            currentParent = nextParent
        }
        if (currentParent != null) {
            recycleSafely(currentParent)
        }
        return false
    }

    private fun drainAndRecycle(queue: ArrayDeque<AccessibilityNodeInfo>, root: AccessibilityNodeInfo) {
        while (queue.isNotEmpty()) {
            val remaining = queue.removeFirst()
            if (remaining !== root) {
                recycleSafely(remaining)
            }
        }
    }

    private fun recycleSafely(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                @Suppress("DEPRECATION")
                node.recycle()
            } catch (_: Exception) {}
        }
    }

    private fun getDisplaySize(): Pair<Int, Int> {
        return try {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.currentWindowMetrics.bounds
                bounds.width() to bounds.height()
            } else {
                val dm = resources.displayMetrics
                dm.widthPixels to dm.heightPixels
            }
        } catch (_: Exception) {
            val dm = resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    companion object {
        private const val POPUP_SIZE_RATIO_THRESHOLD = 0.85f
        private const val MAX_CLOSE_SEARCH_NODES = 150

        private val mainHandler = Handler(Looper.getMainLooper())

        @Volatile
        var instance: AppBlockerAccessibilityService? = null
            private set

        fun exitRestrictedApp(targetPackage: String) {
            val service = instance ?: return
            if (Looper.myLooper() == Looper.getMainLooper()) {
                service.exitRestrictedAppInternal(targetPackage)
            } else {
                mainHandler.post {
                    instance?.exitRestrictedAppInternal(targetPackage)
                }
            }
        }

        fun isEnabled(context: Context): Boolean {
            val appContext = context.applicationContext
            val expectedClassName = AppBlockerAccessibilityService::class.java.name
            try {
                val am = appContext.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                val enabledServices = am?.getEnabledAccessibilityServiceList(
                    AccessibilityServiceInfo.FEEDBACK_ALL_MASK
                )
                if (enabledServices != null) {
                    val matched = enabledServices.any { info ->
                        val si = info.resolveInfo?.serviceInfo ?: return@any false
                        si.packageName == appContext.packageName && si.name == expectedClassName
                    }
                    if (matched) return true
                }
            } catch (_: Exception) {}

            return try {
                val enabled = Settings.Secure.getInt(
                    appContext.contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
                )
                if (enabled != 1) return false
                val settingValue = Settings.Secure.getString(
                    appContext.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: return false
                val component = ComponentName(appContext, AppBlockerAccessibilityService::class.java)
                val full = component.flattenToString()
                val short = component.flattenToShortString()
                settingValue.split(':').any { entry ->
                    entry.equals(full, ignoreCase = true) || entry.equals(short, ignoreCase = true)
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}
