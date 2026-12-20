package com.nikhil.speed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (ctx.getSharedPreferences("p", 0).getBoolean("auto", true)) {
            try { ctx.startForegroundService(Intent(ctx, BoostService::class.java)) } catch (_: Exception) {}
        }
    }
}
