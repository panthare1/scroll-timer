package com.scrolltimer

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.util.TypedValue
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Setup screen: grant the two permissions, then the timer runs on its own. */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var usageBtn: Button
    private lateinit var overlayBtn: Button
    private lateinit var toggleBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = resources.displayMetrics.density
        val pad = (24 * dp).toInt()

        val title = TextView(this).apply {
            text = "Scroll Timer"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            setTextColor(Color.BLACK)
        }
        val info = TextView(this).apply {
            text = "When TikTok or Instagram is open, a timer floats on screen showing " +
                "how long you've spent in them today. Drag it wherever you like."
            setPadding(0, pad / 2, 0, pad)
        }
        status = TextView(this).apply { setPadding(0, 0, 0, pad / 2) }

        usageBtn = Button(this).apply {
            text = "1. Allow usage access"
            setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        }
        overlayBtn = Button(this).apply {
            text = "2. Allow display over other apps"
            setOnClickListener {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            }
        }
        toggleBtn = Button(this).apply { setOnClickListener { toggle() } }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(Color.WHITE)
            addView(title); addView(info); addView(status)
            addView(usageBtn); addView(overlayBtn); addView(toggleBtn)
        })

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        // Start automatically once both permissions are granted (unless the user turned it off).
        if (allGranted(this) && prefs.getBoolean("enabled", true)) TimerService.start(this)
        refresh()
    }

    private fun toggle() {
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val enabled = !prefs.getBoolean("enabled", true)
        prefs.edit().putBoolean("enabled", enabled).apply()
        if (enabled && allGranted(this)) TimerService.start(this) else TimerService.stop(this)
        refresh()
    }

    private fun refresh() {
        val usage = hasUsageAccess(this)
        val overlay = Settings.canDrawOverlays(this)
        val enabled = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("enabled", true)
        usageBtn.text = (if (usage) "✓ " else "") + "1. Allow usage access"
        overlayBtn.text = (if (overlay) "✓ " else "") + "2. Allow display over other apps"
        usageBtn.isEnabled = !usage
        overlayBtn.isEnabled = !overlay
        toggleBtn.isEnabled = usage && overlay
        toggleBtn.text = if (enabled) "Turn timer off" else "Turn timer on"
        status.text = when {
            !usage || !overlay -> "Grant both permissions below to start."
            enabled -> "✅ Running. Open TikTok or Instagram to see it."
            else -> "Timer is off."
        }
    }

    companion object {
        fun allGranted(ctx: Context) = hasUsageAccess(ctx) && Settings.canDrawOverlays(ctx)

        fun hasUsageAccess(ctx: Context): Boolean {
            val ops = ctx.getSystemService(APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= 29) {
                ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
            } else {
                @Suppress("DEPRECATION")
                ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
            }
            return mode == AppOpsManager.MODE_ALLOWED
        }
    }
}
