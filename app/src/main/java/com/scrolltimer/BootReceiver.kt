package com.scrolltimer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the timer after the phone reboots or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val enabled = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getBoolean("enabled", true)
        if (enabled && MainActivity.allGranted(context)) TimerService.start(context)
    }
}
