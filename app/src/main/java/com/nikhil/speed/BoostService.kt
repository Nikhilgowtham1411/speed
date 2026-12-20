package com.nikhil.speed

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class BoostService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            val m = Booster.memInfo(this@BoostService)
            if (m.availMem * 100 / m.totalMem < 30) {
                Thread { Booster.killBackground(this@BoostService) }.start()
            }
            update()
            handler.postDelayed(this, 60_000)
        }
    }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            Thread { Booster.killBackground(c) }.start()
        }
    }
    private var registered = false

    private fun update() {
        val m = Booster.memInfo(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(1, build("Free RAM: ${Booster.mb(m.availMem)} MB of ${Booster.mb(m.totalMem)} MB"))
    }

    private fun build(text: String): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, "boost")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle("Auto boost ON")
            .setContentText(text)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("boost", "Auto boost", NotificationManager.IMPORTANCE_LOW)
        )
        startForeground(1, build("Watching RAM..."))
        if (!registered) {
            registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
            registered = true
        }
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        if (registered) unregisterReceiver(screenOff)
        super.onDestroy()
    }

    override fun onBind(i: Intent?): IBinder? = null
}
