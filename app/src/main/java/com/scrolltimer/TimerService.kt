package com.scrolltimer

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import java.util.Calendar
import kotlin.math.abs

/**
 * Watches which app is in the foreground (via usage events) and, while a tracked app
 * (TikTok / Instagram) is open, floats a live timer over it showing today's total
 * time spent in all tracked apps combined.
 */
class TimerService : Service() {

    companion object {
        /** Apps that are counted. Time in all of them is added into one daily total. */
        val TRACKED_PACKAGES = setOf(
            "com.zhiliaoapp.musically",   // TikTok
            "com.ss.android.ugc.trill",   // TikTok (some regions)
            "com.instagram.android",      // Instagram
        )

        /** Timer turns orange after this many minutes today, red after the second. */
        const val WARN_MINUTES = 30
        const val ALARM_MINUTES = 60

        private const val CHANNEL_ID = "timer"
        private const val NOTIFICATION_ID = 1
        private const val TICK_MS = 1000L
        private const val PREFS = "overlay"

        fun start(context: Context) {
            context.startForegroundService(Intent(context, TimerService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TimerService::class.java))
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var usageStats: UsageStatsManager
    private lateinit var windowManager: WindowManager

    private var overlay: TextView? = null
    private var overlayParams: WindowManager.LayoutParams? = null

    // Time-tracking state for the current day.
    private var dayStart = 0L
    private var lastEventTime = 0L        // newest usage event already processed
    private var accumulatedMs = 0L        // finished sessions in tracked apps today
    private var foregroundPkg: String? = null
    private var foregroundSince = 0L
    private var ticking = false

    private val tick = object : Runnable {
        override fun run() {
            update()
            handler.postDelayed(this, TICK_MS)
        }
    }

    // Stop polling while the screen is off to save battery.
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> stopTicking()
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> startTicking()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        usageStats = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        goForeground()
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        })
        startTicking()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        stopTicking()
        unregisterReceiver(screenReceiver)
        overlay?.let { runCatching { windowManager.removeView(it) } }
        overlay = null
        super.onDestroy()
    }

    private fun startTicking() {
        if (ticking) return
        ticking = true
        handler.post(tick)
    }

    private fun stopTicking() {
        ticking = false
        handler.removeCallbacks(tick)
        hideOverlay()
    }

    // ---------------------------------------------------------------- tracking

    private fun update() {
        val now = System.currentTimeMillis()
        val today = startOfDay(now)
        if (today != dayStart) newDay(today)

        // Read every usage event since the last one we handled.
        val events = usageStats.queryEvents(lastEventTime + 1, now)
        val e = UsageEvents.Event()
        while (events.getNextEvent(e)) {
            handleEvent(e)
            if (e.timeStamp > lastEventTime) lastEventTime = e.timeStamp
        }

        val pkg = foregroundPkg
        if (pkg != null && pkg in TRACKED_PACKAGES) {
            val total = accumulatedMs + (now - maxOf(foregroundSince, dayStart)).coerceAtLeast(0)
            showOverlay(total)
        } else {
            hideOverlay()
        }
    }

    private fun handleEvent(e: UsageEvents.Event) {
        val t = e.timeStamp
        when (e.eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED -> {
                if (e.packageName != foregroundPkg) {
                    endSession(t)
                    foregroundPkg = e.packageName
                    foregroundSince = t
                }
            }
            UsageEvents.Event.ACTIVITY_PAUSED, 23 /* ACTIVITY_STOPPED */ -> {
                if (e.packageName == foregroundPkg) endSession(t)
            }
            16 /* SCREEN_NON_INTERACTIVE */, 18 /* KEYGUARD_SHOWN */, 26 /* DEVICE_SHUTDOWN */ ->
                endSession(t)
        }
    }

    /** Closes the current foreground session, adding it to today's total if it was a tracked app. */
    private fun endSession(t: Long) {
        val pkg = foregroundPkg ?: return
        if (pkg in TRACKED_PACKAGES) {
            accumulatedMs += (t - maxOf(foregroundSince, dayStart)).coerceAtLeast(0)
        }
        foregroundPkg = null
    }

    private fun newDay(today: Long) {
        val firstRun = dayStart == 0L
        dayStart = today
        accumulatedMs = 0
        if (firstRun) {
            // Replay everything since midnight to get the time already spent today.
            lastEventTime = today - 1
            foregroundPkg = null
        }
        // Otherwise midnight just passed: keep the open session, it now counts from 00:00.
    }

    private fun startOfDay(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // ----------------------------------------------------------------- overlay

    private fun showOverlay(totalMs: Long) {
        val view = overlay ?: createOverlay() ?: return
        val minutes = totalMs / 60_000
        view.text = "⏱ ${format(totalMs)} today"
        val color = when {
            minutes >= ALARM_MINUTES -> Color.argb(230, 211, 47, 47)
            minutes >= WARN_MINUTES -> Color.argb(230, 239, 108, 0)
            else -> Color.argb(200, 20, 20, 20)
        }
        (view.background as GradientDrawable).setColor(color)
        view.visibility = View.VISIBLE
    }

    private fun hideOverlay() {
        overlay?.visibility = View.GONE
    }

    private fun format(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlay(): TextView? {
        if (!android.provider.Settings.canDrawOverlays(this)) return null
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val dp = resources.displayMetrics.density

        val view = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding((14 * dp).toInt(), (8 * dp).toInt(), (14 * dp).toInt(), (8 * dp).toInt())
            background = GradientDrawable().apply { cornerRadius = 50 * dp }
            elevation = 6 * dp
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("x", (16 * dp).toInt())
            y = prefs.getInt("y", (80 * dp).toInt())
        }

        // Drag the timer anywhere; position is remembered.
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0
        view.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY; startX = params.x; startY = params.y
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (ev.rawX - downX).toInt()
                    params.y = startY + (ev.rawY - downY).toInt()
                    windowManager.updateViewLayout(v, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(ev.rawX - downX) > 5 || abs(ev.rawY - downY) > 5) {
                        prefs.edit().putInt("x", params.x).putInt("y", params.y).apply()
                    }
                    true
                }
                else -> false
            }
        }

        return runCatching {
            windowManager.addView(view, params)
            overlay = view
            overlayParams = params
            view
        }.getOrNull()
    }

    // ------------------------------------------------------------ notification

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Scroll timer", NotificationManager.IMPORTANCE_MIN)
        )
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setContentTitle("Scroll timer is watching")
            .setContentText("Shows your time on TikTok & Instagram")
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }
}
