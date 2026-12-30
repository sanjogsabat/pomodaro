package com.example.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.model.PomodoroPhase
import com.example.repository.PomodoroRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var repository: PomodoroRepository
    private val scope = CoroutineScope(Dispatchers.Main)
    private var observeJob: Job? = null

    private var overlayView: View? = null
    private var params: WindowManager.LayoutParams? = null

    // UI elements
    private var fullPillLayout: LinearLayout? = null
    private var dockedTabLayout: LinearLayout? = null
    private var phaseDot: View? = null
    private var dockedPhaseDot: View? = null
    private var timerText: TextView? = null
    private var playPauseButton: ImageView? = null
    private var closeButton: ImageView? = null
    private var dockArrowText: TextView? = null

    private var isDocked = false
    private var dockedOnLeft = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = PomodoroRepository.getInstance(this)
        createFloatingView()
        observeTimer()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createFloatingView() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenWidth * 0.25).toInt()
            y = (screenHeight * 0.35).toInt()
            com.example.util.DisplayRefreshRateManager.applyToLayoutParams(this, this@OverlayService)
        }

        // Root container
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        // Full Pill Container (#1C1C20 at 95% opacity, subtle white border, 24dp corner)
        val pillBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(24f)
            setColor(Color.argb(242, 28, 28, 32)) // #1C1C20 @ 95%
            setStroke(dpToPx(1f).toInt(), Color.argb(25, 255, 255, 255)) // border-white/10
        }

        fullPillLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillBg
            setPadding(dpToPx(14f).toInt(), dpToPx(8f).toInt(), dpToPx(10f).toInt(), dpToPx(8f).toInt())
        }

        // Phase indicator dot
        phaseDot = View(this).apply {
            val dotBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#EF4444"))
            }
            background = dotBg
            layoutParams = LinearLayout.LayoutParams(dpToPx(8f).toInt(), dpToPx(8f).toInt()).apply {
                marginEnd = dpToPx(8f).toInt()
            }
        }
        fullPillLayout?.addView(phaseDot)

        // Timer text
        timerText = TextView(this).apply {
            text = "25:00"
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = android.graphics.Typeface.MONOSPACE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dpToPx(10f).toInt()
            }
        }
        fullPillLayout?.addView(timerText)

        // Play/Pause button
        playPauseButton = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_media_pause)
            setColorFilter(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(dpToPx(24f).toInt(), dpToPx(24f).toInt()).apply {
                marginEnd = dpToPx(6f).toInt()
            }
            setOnClickListener {
                repository.togglePlayPause()
            }
        }
        fullPillLayout?.addView(playPauseButton)

        // Close button (X)
        closeButton = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(Color.argb(180, 255, 255, 255))
            layoutParams = LinearLayout.LayoutParams(dpToPx(22f).toInt(), dpToPx(22f).toInt())
            setOnClickListener {
                repository.end()
                stopSelf()
            }
        }
        fullPillLayout?.addView(closeButton)

        // Docked Slim Tab Container (hide at side of screen)
        val tabBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(16f)
            setColor(Color.argb(235, 28, 28, 32))
            setStroke(dpToPx(1f).toInt(), Color.argb(38, 255, 255, 255))
        }

        dockedTabLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = tabBg
            visibility = View.GONE
            setPadding(dpToPx(8f).toInt(), dpToPx(8f).toInt(), dpToPx(8f).toInt(), dpToPx(8f).toInt())
        }

        dockArrowText = TextView(this).apply {
            text = ">"
            setTextColor(Color.WHITE)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dpToPx(4f).toInt()
            }
        }
        dockedTabLayout?.addView(dockArrowText)

        dockedPhaseDot = View(this).apply {
            val dotBg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#EF4444"))
            }
            background = dotBg
            layoutParams = LinearLayout.LayoutParams(dpToPx(7f).toInt(), dpToPx(7f).toInt())
        }
        dockedTabLayout?.addView(dockedPhaseDot)

        root.addView(fullPillLayout)
        root.addView(dockedTabLayout)

        setupPillTouchListeners()
        overlayView = root

        try {
            windowManager.addView(overlayView, params)
        } catch (_: Exception) {
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupPillTouchListeners() {
        // Drag listener for full floating pill: moves throughout the screen & docks at edges
        fullPillLayout?.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f
            private var touchDownTime = 0L
            private var isDragging = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val p = params ?: return false
                val displayMetrics = resources.displayMetrics
                val screenWidth = displayMetrics.widthPixels
                val screenHeight = displayMetrics.heightPixels

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = p.x
                        initialY = p.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        touchDownTime = System.currentTimeMillis()
                        isDragging = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - initialTouchX).toInt()
                        val dy = (event.rawY - initialTouchY).toInt()

                        if (!isDragging && (abs(dx) > 8 || abs(dy) > 8)) {
                            isDragging = true
                        }

                        if (isDragging) {
                            p.x = initialX + dx
                            p.y = (initialY + dy).coerceIn(0, (screenHeight - dpToPx(60f)).toInt())
                            try {
                                windowManager.updateViewLayout(overlayView, p)
                            } catch (_: Exception) {}
                            return true
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        val clickDuration = System.currentTimeMillis() - touchDownTime
                        val totalMoveX = abs(event.rawX - initialTouchX)
                        val totalMoveY = abs(event.rawY - initialTouchY)

                        if (!isDragging && clickDuration < 350 && totalMoveX < 15 && totalMoveY < 15) {
                            // Tapped on pill body -> open app
                            openAppAndDismissOverlay()
                            return true
                        }

                        if (isDragging) {
                            // Dock/hide at side of screen if released near left or right edge
                            val leftThreshold = dpToPx(75f)
                            val rightThreshold = screenWidth - dpToPx(140f)

                            if (p.x < leftThreshold) {
                                dockPill(onLeft = true)
                            } else if (p.x > rightThreshold) {
                                dockPill(onLeft = false)
                            }
                            return true
                        }
                    }
                }
                return false
            }
        })

        // Touch listener for docked slim tab: drags vertically along side edge or tap/pulls to undock
        dockedTabLayout?.setOnTouchListener(object : View.OnTouchListener {
            private var initialY = 0
            private var initialTouchY = 0f
            private var initialTouchX = 0f
            private var touchDownTime = 0L
            private var isDragging = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val p = params ?: return false
                val displayMetrics = resources.displayMetrics
                val screenHeight = displayMetrics.heightPixels

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialY = p.y
                        initialTouchY = event.rawY
                        initialTouchX = event.rawX
                        touchDownTime = System.currentTimeMillis()
                        isDragging = false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dy = (event.rawY - initialTouchY).toInt()
                        val dx = event.rawX - initialTouchX

                        if (!isDragging && (abs(dy) > 8 || abs(dx) > 8)) {
                            isDragging = true
                        }

                        if (isDragging) {
                            // Move vertically along side edge
                            p.y = (initialY + dy).coerceIn(0, (screenHeight - dpToPx(60f)).toInt())

                            // Pulling tab away from screen edge expands/undocks it
                            if (dockedOnLeft && dx > dpToPx(35f)) {
                                undockPill()
                                return true
                            } else if (!dockedOnLeft && dx < -dpToPx(35f)) {
                                undockPill()
                                return true
                            }

                            try {
                                windowManager.updateViewLayout(overlayView, p)
                            } catch (_: Exception) {}
                            return true
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        val clickDuration = System.currentTimeMillis() - touchDownTime
                        val totalMoveX = abs(event.rawX - initialTouchX)
                        val totalMoveY = abs(event.rawY - initialTouchY)

                        // Tapping on docked tab undocks/expands it
                        if (!isDragging || (clickDuration < 350 && totalMoveX < 15 && totalMoveY < 15)) {
                            undockPill()
                            return true
                        }
                        return true
                    }
                }
                return false
            }
        })
    }

    private fun dockPill(onLeft: Boolean) {
        isDocked = true
        dockedOnLeft = onLeft
        fullPillLayout?.visibility = View.GONE
        dockedTabLayout?.visibility = View.VISIBLE
        dockArrowText?.text = if (onLeft) ">" else "<"

        params?.let { p ->
            val screenWidth = resources.displayMetrics.widthPixels
            p.x = if (onLeft) 0 else (screenWidth - dpToPx(42f)).toInt()
            try {
                windowManager.updateViewLayout(overlayView, p)
            } catch (_: Exception) {}
        }
    }

    private fun undockPill() {
        isDocked = false
        dockedTabLayout?.visibility = View.GONE
        fullPillLayout?.visibility = View.VISIBLE

        params?.let { p ->
            val screenWidth = resources.displayMetrics.widthPixels
            p.x = if (dockedOnLeft) dpToPx(16f).toInt() else (screenWidth - dpToPx(190f)).toInt()
            try {
                windowManager.updateViewLayout(overlayView, p)
            } catch (_: Exception) {}
        }
    }

    private fun observeTimer() {
        observeJob?.cancel()
        observeJob = scope.launch {
            repository.timerState.collectLatest { state ->
                val minutes = state.remainingSeconds / 60
                val seconds = state.remainingSeconds % 60
                val timeStr = String.format("%02d:%02d", minutes, seconds)
                timerText?.text = timeStr

                val phaseColor = when (state.phase) {
                    PomodoroPhase.FOCUS -> Color.parseColor("#EF4444")
                    PomodoroPhase.SHORT_BREAK -> Color.parseColor("#38BDF8")
                    PomodoroPhase.LONG_BREAK -> Color.parseColor("#10B981")
                }
                timerText?.setTextColor(phaseColor)

                (phaseDot?.background as? GradientDrawable)?.setColor(phaseColor)
                (dockedPhaseDot?.background as? GradientDrawable)?.setColor(phaseColor)

                playPauseButton?.setImageResource(
                    if (state.isRunning) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
                )
            }
        }
    }

    private fun openAppAndDismissOverlay() {
        val appIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        startActivity(appIntent)
        stopSelf()
    }

    private fun dpToPx(dp: Float): Float {
        return dp * resources.displayMetrics.density
    }

    override fun onDestroy() {
        observeJob?.cancel()
        scope.cancel()
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {}
        }
        overlayView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        fun start(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)) {
                val intent = Intent(context, OverlayService::class.java)
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            context.stopService(intent)
        }
    }
}
