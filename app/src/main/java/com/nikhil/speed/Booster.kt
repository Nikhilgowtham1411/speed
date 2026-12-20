package com.nikhil.speed

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Environment
import android.os.StatFs

object Booster {
    fun memInfo(ctx: Context): ActivityManager.MemoryInfo {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    }

    fun freeStorage(): Pair<Long, Long> {
        val s = StatFs(Environment.getDataDirectory().path)
        return Pair(s.availableBytes, s.totalBytes)
    }

    /** Kills background processes of all user-installed apps. Returns number of apps asked to stop. */
    fun killBackground(ctx: Context, skip: Set<String> = emptySet()): Int {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val prot = protectedSet(ctx)
        var n = 0
        for (a in ctx.packageManager.getInstalledApplications(0)) {
            val system = (a.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val updated = (a.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (system && !updated) continue
            if (a.packageName == ctx.packageName || a.packageName in skip || a.packageName in prot) continue
            try { am.killBackgroundProcesses(a.packageName); n++ } catch (_: Exception) {}
        }
        return n
    }

    private val defaults = setOf(
        "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.telegram.messenger.web",
        "com.google.android.gm", "com.truecaller", "com.instagram.android", "com.google.android.apps.messaging",
        "com.google.android.dialer", "com.google.android.apps.authenticator2"
    )

    fun protectedSet(ctx: Context): Set<String> =
        ctx.getSharedPreferences("p", 0).getStringSet("prot", null) ?: defaults

    fun mb(b: Long) = b / (1024 * 1024)
}
