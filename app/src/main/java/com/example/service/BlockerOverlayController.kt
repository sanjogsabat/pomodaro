package com.example.service

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.R
import com.example.insights.InsightImpulseEventEntity
import com.example.insights.PersonalInsightsRecorder
import com.example.repository.InsightsRepository
import com.example.service.BlockerRestrictionEvaluator.RestrictionMatch
import com.example.ui.screens.AppBlockerActivity
import com.example.util.DisplayRefreshRateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Singleton controller managing the full-screen pitch-black TYPE_APPLICATION_OVERLAY
 * Thought Screen above normal apps, split-screen panes, and floating pop-up/freeform windows.
 */
object BlockerOverlayController {

    private const val TRIGGER_COOLDOWN_MS = 1_500L
    private const val ENTER_ANIM_DURATION_MS = 220L
    private const val KILL_DELAY_FIRST_MS = 250L
    private const val KILL_DELAY_SECOND_MS = 700L
    private const val DISMISS_KILL_DELAY_MS = 200L
    private const val DISMISS_VERIFY_DELAY_MS = 350L

    private val mainHandler = Handler(Looper.getMainLooper())
    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var overlayRootView: ThoughtOverlayView? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var overlayWindowManager: WindowManager? = null

    @Volatile
    private var isOverlayShowing: Boolean = false

    @Volatile
    private var isWaitingForUserDismiss: Boolean = false

    @Volatile
    private var activeBlockedPackage: String? = null

    @Volatile
    private var activeMatch: RestrictionMatch? = null

    private var lastTriggerTimeMs: Long = 0L
    private var lastTriggeredPackage: String? = null

    private var killJob: Job? = null
    private var dismissVerifyJob: Job? = null

    fun isOverlayVisible(): Boolean = isOverlayShowing

    fun isWaitingForDismiss(): Boolean = isWaitingForUserDismiss

    fun enforceBlock(context: Context, match: RestrictionMatch) {
        val appContext = context.applicationContext
        if (Looper.myLooper() == Looper.getMainLooper()) {
            enforceBlockOnMain(appContext, match)
        } else {
            mainHandler.post { enforceBlockOnMain(appContext, match) }
        }
    }

    fun hideOverlay(force: Boolean = false) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            hideOverlayOnMain(force)
        } else {
            mainHandler.post { hideOverlayOnMain(force) }
        }
    }

    private fun enforceBlockOnMain(appContext: Context, match: RestrictionMatch) {
        val now = System.currentTimeMillis()
        val wasShowing = isOverlayShowing
        val isCoolingDown =
            (now - lastTriggerTimeMs < TRIGGER_COOLDOWN_MS) && (lastTriggeredPackage == match.packageName)

        activeBlockedPackage = match.packageName
        activeMatch = match
        isWaitingForUserDismiss = true
        dismissVerifyJob?.cancel()

        // 1. Log temptation attempt once per cooldown window
        if (!isCoolingDown) {
            lastTriggerTimeMs = now
            lastTriggeredPackage = match.packageName
            logBlockedAttempt(appContext, match, now)
        }

        // 2. Show full-screen pitch-black Thought overlay immediately if overlay permission is granted
        val canDrawOverlays = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(appContext)
        if (canDrawOverlays) {
            showOrUpdateOverlayOnMain(appContext, match)
        } else if (!isCoolingDown) {
            launchFallbackActivity(appContext, match)
        }

        // 3. Immediately exit/collapse the restricted app and schedule background process kill
        if (!isCoolingDown || !wasShowing) {
            exitRestrictedOrHome(appContext, match.packageName)
            scheduleBackgroundKills(appContext, match.packageName)
        }
    }

    private fun showOrUpdateOverlayOnMain(appContext: Context, match: RestrictionMatch) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(appContext)) {
            return
        }

        val wm = overlayWindowManager
            ?: (appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.also {
                overlayWindowManager = it
            }
            ?: return

        val view = overlayRootView ?: ThoughtOverlayView(appContext) {
            handleUserDismissOnMain(appContext)
        }.also {
            overlayRootView = it
        }

        view.setQuoteText(match.quoteText)
        view.setSubtitleText(match.subtitleText)
        view.applyImmersiveMode()

        val attached = Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && view.isAttachedToWindow
        if (!isOverlayShowing && !attached) {
            val params = overlayParams ?: createOverlayParams(appContext).also {
                overlayParams = it
            }
            try {
                wm.addView(view, params)
                isOverlayShowing = true
                view.applyImmersiveMode()
                view.requestFocus()
                view.post {
                    val slideOffset = view.height.takeIf { it > 0 }?.toFloat()
                        ?: appContext.resources.displayMetrics.heightPixels.toFloat()
                    view.translationY = slideOffset
                    view.animate()
                        .translationY(0f)
                        .setDuration(ENTER_ANIM_DURATION_MS)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                    view.applyImmersiveMode()
                }
            } catch (_: Exception) {
                isOverlayShowing = false
            }
        }
    }

    private fun hideOverlayOnMain(force: Boolean) {
        if (!force && isWaitingForUserDismiss) return
        if (force) {
            isWaitingForUserDismiss = false
            activeBlockedPackage = null
            activeMatch = null
            dismissVerifyJob?.cancel()
            killJob?.cancel()
        }
        removeOverlayViewOnMain()
    }

    private fun removeOverlayViewOnMain() {
        val view = overlayRootView
        val wm = overlayWindowManager
        if (view != null) {
            try {
                view.animate().cancel()
                view.translationY = 0f
                val attached = Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && view.isAttachedToWindow
                if (isOverlayShowing || attached) {
                    wm?.removeView(view)
                }
            } catch (_: Exception) {}
        }
        isOverlayShowing = false
    }

    private fun handleUserDismissOnMain(appContext: Context) {
        if (!isOverlayShowing && !isWaitingForUserDismiss) return

        val dismissedPkg = activeBlockedPackage
        isWaitingForUserDismiss = false
        dismissVerifyJob?.cancel()

        // 1. Attempt pop-up close & Home exit immediately
        exitRestrictedOrHome(appContext, dismissedPkg.orEmpty())

        // 2. Hide overlay immediately for crisp feedback
        removeOverlayViewOnMain()

        // 3. Kill background process (+200ms) and verify restricted pop-up didn't survive (+350ms)
        if (!dismissedPkg.isNullOrBlank()) {
            dismissVerifyJob = controllerScope.launch {
                delay(DISMISS_KILL_DELAY_MS)
                killBackgroundProcessSafe(appContext, dismissedPkg)

                delay(DISMISS_VERIFY_DELAY_MS - DISMISS_KILL_DELAY_MS)
                val accessibilityService = AppBlockerAccessibilityService.instance ?: return@launch
                val stillVisible = try {
                    dismissedPkg in accessibilityService.getVisibleApplicationPackages()
                } catch (_: Exception) {
                    false
                }
                if (!stillVisible) return@launch

                val stillRestricted = BlockerRestrictionEvaluator.evaluateVisiblePackages(
                    context = appContext,
                    visiblePackages = setOf(dismissedPkg)
                ) ?: return@launch

                withContext(Dispatchers.Main) {
                    AppBlockerAccessibilityService.exitRestrictedApp(dismissedPkg)
                    activeBlockedPackage = stillRestricted.packageName
                    activeMatch = stillRestricted
                    isWaitingForUserDismiss = true
                    showOrUpdateOverlayOnMain(appContext, stillRestricted)
                }
            }
        }
    }

    private fun createOverlayParams(appContext: Context): WindowManager.LayoutParams {
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        // Deliberately DO NOT set FLAG_NOT_FOCUSABLE so the overlay steals input focus from
        // split-screen panes and floating pop-up windows and intercepts KEYCODE_BACK cleanly.
        @Suppress("DEPRECATION")
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            flags,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        DisplayRefreshRateManager.applyToLayoutParams(params, appContext)
        return params
    }

    private fun exitRestrictedOrHome(appContext: Context, targetPackage: String) {
        val accessibilityService = AppBlockerAccessibilityService.instance
        if (accessibilityService != null) {
            AppBlockerAccessibilityService.exitRestrictedApp(targetPackage)
        } else {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            try {
                appContext.startActivity(homeIntent)
            } catch (_: Exception) {}
        }
    }

    private fun scheduleBackgroundKills(appContext: Context, targetPackage: String) {
        if (targetPackage.isBlank()) return
        killJob?.cancel()
        killJob = controllerScope.launch {
            delay(KILL_DELAY_FIRST_MS)
            killBackgroundProcessSafe(appContext, targetPackage)
            delay(KILL_DELAY_SECOND_MS - KILL_DELAY_FIRST_MS)
            killBackgroundProcessSafe(appContext, targetPackage)
        }
    }

    private fun killBackgroundProcessSafe(appContext: Context, targetPackage: String) {
        if (targetPackage.isBlank()) return
        try {
            val activityManager =
                appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            activityManager?.killBackgroundProcesses(targetPackage)
        } catch (_: Exception) {}
    }

    private fun logBlockedAttempt(appContext: Context, match: RestrictionMatch, now: Long) {
        try {
            PersonalInsightsRecorder.getInstance(appContext).recordImpulseEvent(
                eventType = InsightImpulseEventEntity.TYPE_BLOCKED_OPEN,
                packageName = match.packageName,
                timestampMs = now
            )
        } catch (_: Exception) {}

        controllerScope.launch {
            try {
                InsightsRepository.getInstance(appContext).logAttemptDebounced(
                    eventType = match.eventType,
                    packageName = match.packageName,
                    sourceName = match.sourceName,
                    timestampMillis = now
                )
            } catch (_: Exception) {}
        }
    }

    private fun launchFallbackActivity(appContext: Context, match: RestrictionMatch) {
        val blockerIntent = Intent(appContext, AppBlockerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TASK or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            putExtra(AppBlockerActivity.EXTRA_APP_NAME, match.appName)
            putExtra(AppBlockerActivity.EXTRA_PACKAGE_NAME, match.packageName)
            putExtra(AppBlockerActivity.EXTRA_QUOTE_TEXT, match.quoteText)
            putExtra(AppBlockerActivity.EXTRA_SUBTITLE_TEXT, match.subtitleText)
        }
        val options = ActivityOptions.makeCustomAnimation(
            appContext,
            R.anim.slide_in_bottom,
            android.R.anim.fade_out
        )
        try {
            appContext.startActivity(blockerIntent, options.toBundle())
        } catch (_: Exception) {}
    }
}

/**
 * Pure pitch-black full-screen Thought Screen overlay matching AppBlockerActivity visually:
 * 1. Centered italic serif white quote (28sp, scaleX = 0.95f, scaleY = 1.18f).
 * 2. 16dp below, muted #8E8E93 14sp sans-serif subtitle.
 * Dismisses immediately on tap or Back key press.
 */
@SuppressLint("ViewConstructor")
private class ThoughtOverlayView(
    context: Context,
    private val onDismissToHome: () -> Unit
) : FrameLayout(context) {

    private val quoteTextView: TextView
    private val subtitleTextView: TextView

    init {
        setBackgroundColor(Color.BLACK)
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = true
        applyImmersiveMode()

        val density = context.resources.displayMetrics.density

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                val horizontalPadding = (32 * density).toInt()
                setPadding(horizontalPadding, 0, horizontalPadding, 0)
            }
        }

        quoteTextView = TextView(context).apply {
            text = BlockerRestrictionEvaluator.DEFAULT_BLOCK_QUOTE
            setTextColor(Color.WHITE)
            textSize = 28f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            gravity = Gravity.CENTER
            scaleX = 0.95f
            scaleY = 1.18f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }

        subtitleTextView = TextView(context).apply {
            setTextColor(Color.parseColor("#8E8E93"))
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = (16 * density).toInt()
            }
        }

        container.addView(quoteTextView)
        container.addView(subtitleTextView)
        addView(container)
    }

    fun setQuoteText(quote: String) {
        quoteTextView.text = quote
    }

    fun setSubtitleText(subtitle: String) {
        subtitleTextView.text = subtitle
        subtitleTextView.visibility = if (subtitle.isBlank()) View.GONE else View.VISIBLE
    }

    fun applyImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                windowInsetsController?.apply {
                    systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsets.Type.systemBars())
                }
            } catch (_: Exception) {}
        }
        @Suppress("DEPRECATION")
        systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyImmersiveMode()
        requestFocus()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) {
            applyImmersiveMode()
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            onDismissToHome()
            return true
        }
        return event.action != MotionEvent.ACTION_OUTSIDE
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                return true
            }
            if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                onDismissToHome()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
