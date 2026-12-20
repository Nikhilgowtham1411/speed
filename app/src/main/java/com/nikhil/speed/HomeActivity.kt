package com.nikhil.speed

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast

class HomeActivity : Activity() {
    private val bg = Color.parseColor("#0B1220")
    private val accent = Color.parseColor("#22E3A5")
    private lateinit var grid: GridView
    private lateinit var banner: TextView
    private var items: List<Pair<String, String>> = emptyList()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun launchables(): List<Pair<String, String>> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(i, 0)
            .map { Pair(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            .filter { it.second != packageName }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = bg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(16), dp(40), dp(16), dp(12))
        }
        root.addView(TextClock(this).apply {
            format12Hour = "hh:mm"; format24Hour = "HH:mm"
            setTextColor(Color.WHITE); textSize = 56f; gravity = Gravity.CENTER
        })
        root.addView(TextClock(this).apply {
            format12Hour = "EEEE, d MMMM"; format24Hour = "EEEE, d MMMM"
            setTextColor(Color.parseColor("#9FB0D0")); textSize = 15f; gravity = Gravity.CENTER
        })
        banner = TextView(this).apply {
            setTextColor(bg); textSize = 13f; gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply { setColor(Color.parseColor("#FFC857")); cornerRadius = dp(12).toFloat() }
            text = "Tap here: turn ON notification access so other apps get blocked"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        root.addView(banner, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })

        grid = GridView(this).apply {
            numColumns = 4
            verticalSpacing = dp(18)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            setPadding(0, dp(24), 0, 0)
            selector = GradientDrawable().apply { setColor(Color.TRANSPARENT) }
        }
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun b(t: String, c: () -> Unit) = Button(this).apply {
            text = t; isAllCaps = false; setTextColor(Color.WHITE)
            background = GradientDrawable().apply { setColor(Color.parseColor("#1F2D4D")); cornerRadius = dp(14).toFloat() }
            setOnClickListener { c() }
        }
        bar.addView(b("All apps") { allApps() }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(8) })
        bar.addView(b("Settings") { settings() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)

        grid.setOnItemClickListener { _, _, pos, _ -> launch(items[pos].second) }
        grid.setOnItemLongClickListener { _, _, pos, _ ->
            AlertDialog.Builder(this).setTitle(items[pos].first)
                .setItems(arrayOf("Remove from home")) { _, _ ->
                    Store.setAllowed(this, (Store.allowed(this) ?: emptySet()) - items[pos].second)
                    reload()
                }.show()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        reload()
        banner.visibility = if (hasNotifAccess()) View.GONE else View.VISIBLE
        if (Store.allowed(this) == null) pickApps()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { /* stay on home */ }

    private fun hasNotifAccess(): Boolean {
        val s = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return s.contains(packageName)
    }

    private fun reload() {
        val allowed = Store.allowed(this) ?: emptySet()
        items = launchables().filter { it.second in allowed }
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = items.size
            override fun getItem(p: Int) = items[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, v: View?, parent: ViewGroup?): View {
                val box = LinearLayout(this@HomeActivity).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                }
                val icon = ImageView(this@HomeActivity).apply {
                    setImageDrawable(packageManager.getApplicationIcon(items[p].second))
                }
                box.addView(icon, LinearLayout.LayoutParams(dp(56), dp(56)))
                box.addView(TextView(this@HomeActivity).apply {
                    text = items[p].first; setTextColor(Color.WHITE); textSize = 12f
                    maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER
                    setPadding(dp(2), dp(6), dp(2), 0)
                })
                return box
            }
        }
    }

    private fun launch(pkg: String) {
        val li = packageManager.getLaunchIntentForPackage(pkg)
        if (li != null) startActivity(li) else Toast.makeText(this, "Can't open", Toast.LENGTH_SHORT).show()
    }

    private fun allApps() {
        val apps = launchables()
        AlertDialog.Builder(this).setTitle("All apps")
            .setItems(apps.map { it.first }.toTypedArray()) { _, w -> launch(apps[w].second) }
            .setNegativeButton("Close", null).show()
    }

    private fun pickApps() {
        val apps = launchables()
        val cur = (Store.allowed(this) ?: emptySet()).toMutableSet()
        val checked = BooleanArray(apps.size) { apps[it].second in cur }
        AlertDialog.Builder(this).setTitle("Choose home apps")
            .setMultiChoiceItems(apps.map { it.first }.toTypedArray(), checked) { _, w, on ->
                if (on) cur.add(apps[w].second) else cur.remove(apps[w].second)
            }
            .setPositiveButton("Save") { _, _ -> Store.setAllowed(this, cur); reload() }
            .setCancelable(false).show()
    }

    private fun exitHome() {
        val homes = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
        ).filter { it.activityInfo.packageName != packageName }
        if (homes.isEmpty()) {
            Toast.makeText(this, "No other launcher found", Toast.LENGTH_LONG).show(); return
        }
        AlertDialog.Builder(this).setTitle("Open which launcher?")
            .setItems(homes.map { it.loadLabel(packageManager).toString() }.toTypedArray()) { _, w ->
                val ai = homes[w].activityInfo
                val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .setClassName(ai.packageName, ai.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                Toast.makeText(this, "To switch for good: Settings > Default home app", Toast.LENGTH_LONG).show()
            }
            .setNeutralButton("Change default home") { _, _ ->
                try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } catch (_: Exception) {}
            }
            .setNegativeButton("Cancel", null).show()
    }

    private fun settings() {
        val blk = Store.blockOthers(this)
        val kill = Store.killOnScreenOff(this)
        val labels = arrayOf(
            "Choose home apps",
            "Notification access (needed to block)",
            "Block notifications from other apps: " + if (blk) "ON" else "OFF",
            "Close other apps when screen off: " + if (kill) "ON" else "OFF",
            "Make Focus Home the default home",
            "Exit Focus Home (open normal launcher)"
        )
        AlertDialog.Builder(this).setTitle("Settings").setItems(labels) { _, w ->
            when (w) {
                0 -> pickApps()
                1 -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                2 -> Store.setBlockOthers(this, !blk)
                3 -> Store.setKillOnScreenOff(this, !kill)
                5 -> exitHome()
                4 -> try { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) } catch (_: Exception) {
                    Toast.makeText(this, "Press Home button and choose Focus Home > Always", Toast.LENGTH_LONG).show()
                }
            }
        }.show()
    }
}
