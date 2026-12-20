package com.nikhil.speed

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo

object Store {
    private fun p(c: Context) = c.getSharedPreferences("focus", 0)

    fun allowed(c: Context): Set<String>? = p(c).getStringSet("apps", null)
    fun setAllowed(c: Context, s: Set<String>) = p(c).edit().putStringSet("apps", HashSet(s)).apply()

    fun blockOthers(c: Context) = p(c).getBoolean("block", true)
    fun setBlockOthers(c: Context, v: Boolean) = p(c).edit().putBoolean("block", v).apply()

    fun killOnScreenOff(c: Context) = p(c).getBoolean("kill", true)
    fun setKillOnScreenOff(c: Context, v: Boolean) = p(c).edit().putBoolean("kill", v).apply()

    /** Closes background processes of every user app that is not on the home list. */
    fun killOthers(c: Context) {
        val keep = allowed(c) ?: return
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        for (a in c.packageManager.getInstalledApplications(0)) {
            val system = (a.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val updated = (a.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (system && !updated) continue
            if (a.packageName == c.packageName || a.packageName in keep) continue
            try { am.killBackgroundProcesses(a.packageName) } catch (_: Exception) {}
        }
    }
}
