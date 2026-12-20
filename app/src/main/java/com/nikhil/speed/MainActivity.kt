package com.nikhil.speed

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val bg = Color.parseColor("#0B1220")
    private val card = Color.parseColor("#141E33")
    private val accent = Color.parseColor("#22E3A5")
    private lateinit var root: LinearLayout
    private lateinit var ramText: TextView
    private lateinit var ramBar: ProgressBar
    private lateinit var stoText: TextView
    private lateinit var stoBar: ProgressBar
    private lateinit var boostBtn: Button
    private val ui = Handler(Looper.getMainLooper())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun bgShape(c: Int, r: Int = 16) = GradientDrawable().apply {
        setColor(c); cornerRadius = dp(r).toFloat()
    }

    private fun section(title: String): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bgShape(card)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        box.addView(TextView(this).apply {
            text = title; setTextColor(accent); textSize = 15f
            setPadding(0, 0, 0, dp(8))
        })
        root.addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        return box
    }

    private fun btn(parent: LinearLayout, label: String, click: () -> Unit): Button {
        val b = Button(this).apply {
            text = label; isAllCaps = false; setTextColor(Color.WHITE)
            background = bgShape(Color.parseColor("#1F2D4D"), 12)
            setOnClickListener { click() }
        }
        parent.addView(b, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(6) })
        return b
    }

    private fun note(parent: LinearLayout, t: String) {
        parent.addView(TextView(this).apply {
            text = t; setTextColor(Color.parseColor("#9FB0D0")); textSize = 13f
        })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        val sv = ScrollView(this).apply { setBackgroundColor(bg) }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(32))
        }
        sv.addView(root)
        setContentView(sv)

        root.addView(TextView(this).apply {
            text = "⚡ Speed Booster"; setTextColor(Color.WHITE); textSize = 26f
        })

        // Status
        val st = section("Status")
        ramText = TextView(this).apply { setTextColor(Color.WHITE) }
        ramBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        stoText = TextView(this).apply { setTextColor(Color.WHITE); setPadding(0, dp(10), 0, 0) }
        stoBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        st.addView(ramText); st.addView(ramBar); st.addView(stoText); st.addView(stoBar)

        boostBtn = Button(this).apply {
            text = "BOOST NOW"; setTextColor(bg); textSize = 18f
            background = bgShape(accent, 28)
            setOnClickListener { boost() }
        }
        root.addView(boostBtn, LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(14) })

        // Auto boost
        val ab = section("Auto boost")
        val sw = Switch(this).apply {
            text = "Keep RAM free automatically"; setTextColor(Color.WHITE)
            isChecked = getSharedPreferences("p", 0).getBoolean("auto", true)
            setOnCheckedChangeListener { _, on ->
                getSharedPreferences("p", 0).edit().putBoolean("auto", on).apply()
                if (on) startAuto() else stopService(Intent(this@MainActivity, BoostService::class.java))
            }
        }
        ab.addView(sw)
        note(ab, "Always ON (also after restart). Every minute it checks RAM and closes background apps if free RAM is under 30%. Also cleans when screen turns off. Helps white/loading screen on low RAM phones.")
        btn(ab, "Allow unrestricted battery (keeps it alive)") {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }

        // Protected
        val pr = section("Protected apps (never closed)")
        note(pr, "These apps are skipped by Boost, so WhatsApp/Telegram etc. notifications keep coming. Boost only closes background processes; push notifications still wake apps normally.")
        btn(pr, "Choose protected apps") { pickProtected() }

        // Game
        val gm = section("Game boost (lag fix)")
        note(gm, "Closes all background apps, then opens your game with max free RAM.")
        btn(gm, "Pick game & launch") { pickGame() }
        val last = getSharedPreferences("p", 0).getString("game", null)
        if (last != null) btn(gm, "Launch last game: ${labelOf(last)}") { gameLaunch(last) }

        // Animations
        val an = section("Smooth touch & animations")
        note(an, "Lower animation scale makes the phone feel much faster and touch more responsive.")
        btn(an, "Animations OFF (fastest)") { setAnim(0f) }
        btn(an, "Animations 0.5x (recommended)") { setAnim(0.5f) }
        btn(an, "Animations 1x (default)") { setAnim(1f) }

        // Quick fixes
        val qf = section("Quick fixes")
        btn(qf, "Developer options (Background process limit)") {
            openFirst(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_DEVICE_INFO_SETTINGS)
        }
        btn(qf, "Free up storage") { openFirst(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, Settings.ACTION_SETTINGS) }
        btn(qf, "Clear app cache (pick slow app)") { openFirst(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS, Settings.ACTION_SETTINGS) }
        btn(qf, "Battery optimization list") { openFirst(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, Settings.ACTION_SETTINGS) }

        val un = section("Unused apps (free storage)")
        note(un, "Shows apps you have not opened in 30+ days. Tap one to uninstall.")
        btn(un, "Find unused apps") { findUnused() }

        val tips = section("If apps open slow / white screen")
        note(tips, "1. Keep at least 3 GB free storage; low storage is the #1 cause.\n" +
            "2. Turn Auto boost ON.\n" +
            "3. Uninstall apps you never use; disable auto-start of heavy apps.\n" +
            "4. Set Developer options > Background process limit = At most 3 or 4.\n" +
            "5. Touch lag/ghost touch: remove thick screen guard, clean the screen, restart, and reset 'Pointer speed' to the middle. If it still happens, it can be a hardware touch issue.")

        refresh()
        if (getSharedPreferences("p", 0).getBoolean("auto", true)) startAuto()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() { super.onResume(); refresh() }

    private fun startAuto() {
        val i = Intent(this, BoostService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }

    private fun refresh() {
        val m = Booster.memInfo(this)
        val usedPct = (100 - m.availMem * 100 / m.totalMem).toInt()
        ramText.text = "RAM: ${Booster.mb(m.availMem)} MB free of ${Booster.mb(m.totalMem)} MB ($usedPct% used)"
        ramBar.progress = usedPct
        val (free, total) = Booster.freeStorage()
        val sp = (100 - free * 100 / total).toInt()
        stoText.text = "Storage: %.1f GB free of %.1f GB ($sp%% used)".format(free / 1e9, total / 1e9)
        stoBar.progress = sp
    }

    private fun boost() {
        boostBtn.isEnabled = false
        boostBtn.text = "Boosting..."
        val before = Booster.memInfo(this).availMem
        Thread {
            val n = Booster.killBackground(this)
            Thread.sleep(1200)
            val after = Booster.memInfo(this).availMem
            ui.post {
                boostBtn.isEnabled = true
                boostBtn.text = "BOOST NOW"
                refresh()
                val freed = maxOf(0L, Booster.mb(after - before))
                Toast.makeText(this, "Closed $n apps, freed ~$freed MB", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    private fun launchables(): List<Pair<String, String>> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(i, 0)
            .map { Pair(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            .filter { it.second != packageName }
            .sortedBy { it.first.lowercase() }
    }

    private fun labelOf(pkg: String) = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }

    private fun pickGame() {
        val apps = launchables()
        AlertDialog.Builder(this).setTitle("Pick game")
            .setItems(apps.map { it.first }.toTypedArray()) { _, w ->
                val pkg = apps[w].second
                getSharedPreferences("p", 0).edit().putString("game", pkg).apply()
                gameLaunch(pkg)
            }.show()
    }

    private fun gameLaunch(pkg: String) {
        Thread {
            Booster.killBackground(this, setOf(pkg))
            Thread.sleep(800)
            ui.post {
                refresh()
                val li = packageManager.getLaunchIntentForPackage(pkg)
                if (li != null) startActivity(li) else Toast.makeText(this, "Can't open app", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun setAnim(v: Float) {
        try {
            Settings.Global.putFloat(contentResolver, Settings.Global.WINDOW_ANIMATION_SCALE, v)
            Settings.Global.putFloat(contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, v)
            Settings.Global.putFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, v)
            Toast.makeText(this, "Animation scale set to ${v}x", Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            val cmd = "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
            AlertDialog.Builder(this).setTitle("One-time permission needed")
                .setMessage("Android needs a one-time permission for this. Run on a PC with USB debugging:\n\n$cmd\n\n" +
                    "Or set it manually: Developer options > Window / Transition / Animator animation scale = ${v}x.")
                .setPositiveButton("Open Developer options") { _, _ ->
                    openFirst(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_DEVICE_INFO_SETTINGS)
                }
                .setNeutralButton("Copy command") { _, _ ->
                    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("cmd", cmd))
                }
                .setNegativeButton("Close", null).show()
        }
    }

    private fun pickProtected() {
        val apps = launchables()
        val cur = Booster.protectedSet(this).toMutableSet()
        val checked = BooleanArray(apps.size) { apps[it].second in cur }
        AlertDialog.Builder(this).setTitle("Protected apps")
            .setMultiChoiceItems(apps.map { it.first }.toTypedArray(), checked) { _, w, on ->
                if (on) cur.add(apps[w].second) else cur.remove(apps[w].second)
            }
            .setPositiveButton("Save") { _, _ ->
                getSharedPreferences("p", 0).edit().putStringSet("prot", HashSet(cur)).apply()
                Toast.makeText(this, "Saved ${cur.size} protected apps", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun hasUsageAccess(): Boolean {
        val ao = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val m = ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
        return m == AppOpsManager.MODE_ALLOWED
    }

    private fun findUnused() {
        if (!hasUsageAccess()) {
            AlertDialog.Builder(this).setTitle("Usage access needed")
                .setMessage("Turn on usage access for Speed Booster so it can see which apps you do not use.")
                .setPositiveButton("Open settings") { _, _ ->
                    openFirst(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                }.setNegativeButton("Cancel", null).show()
            return
        }
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val stats = usm.queryAndAggregateUsageStats(now - 90L * 86400000, now)
        val cutoff = now - 30L * 86400000
        val prot = Booster.protectedSet(this)
        val list = launchables().filter { (_, pkg) ->
            val ai = try { packageManager.getApplicationInfo(pkg, 0) } catch (e: Exception) { return@filter false }
            val system = (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            !system && pkg !in prot && (stats[pkg]?.lastTimeUsed ?: 0L) < cutoff
        }
        if (list.isEmpty()) {
            Toast.makeText(this, "No unused apps found", Toast.LENGTH_LONG).show(); return
        }
        AlertDialog.Builder(this).setTitle("Unused 30+ days (tap to uninstall)")
            .setItems(list.map { it.first }.toTypedArray()) { _, w ->
                startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${list[w].second}")))
            }.setNegativeButton("Close", null).show()
    }

    private fun openFirst(vararg actions: String) {
        for (a in actions) {
            try { startActivity(Intent(a)); return } catch (_: Exception) {}
        }
        Toast.makeText(this, "Not available on this phone", Toast.LENGTH_SHORT).show()
    }
}
