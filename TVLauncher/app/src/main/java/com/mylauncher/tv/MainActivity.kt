package com.mylauncher.tv

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class MainActivity : Activity() {

    // Palette
    private val ink = Color.parseColor("#0E1116")
    private val inkDeep = Color.parseColor("#080A0E")
    private val surface = Color.parseColor("#171C24")
    private val surfaceLit = Color.parseColor("#262F3D")
    private val accent = Color.parseColor("#AEBBFF")
    private val textMain = Color.parseColor("#ECEFF6")
    private val textMuted = Color.parseColor("#7F889A")

    // Apps pinned on first run (only those actually installed get pinned)
    private val defaultFavs = listOf(
        "com.google.android.youtube.tv", "com.google.android.youtube",
        "com.netflix.ninja", "com.netflix.mediaclient",
        "in.startv.hotstar", "com.graymatrix.did", "com.tv.v18.viola",
        "com.mxtech.videoplayer.ad"
    )

    private val prefs by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }
    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this)
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR, intArrayOf(ink, inkDeep)
        )
        scroll = ScrollView(this).apply { isVerticalScrollBarEnabled = false }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(56), dp(40), dp(56), dp(48))
        }
        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onBackPressed() {
        // Home screen: ignore Back
    }

    private fun render() {
        content.removeAllViews()
        content.addView(header())

        val apps = loadApps()
        if (!prefs.getBoolean("fav_init", false)) {
            val installed = apps.map { it.pkg }.toSet()
            prefs.edit()
                .putStringSet("fav", defaultFavs.filter { it in installed }.toSet())
                .putBoolean("fav_init", true).apply()
        }
        val favs = prefs.getStringSet("fav", emptySet()) ?: emptySet()

        val favApps = apps.filter { it.pkg in favs }
        if (favApps.isNotEmpty()) {
            content.addView(sectionTitle("Pinned"))
            content.addView(grid(favApps.map { appTile(it) }))
        }

        content.addView(sectionTitle("Quick settings"))
        content.addView(grid(toolTiles()))

        content.addView(sectionTitle("All apps"))
        content.addView(grid(apps.map { appTile(it) }))

        content.addView(TextView(this).apply {
            text = "Hold OK on any app to pin or unpin it."
            setTextColor(textMuted)
            setTextSize(14f)
            setPadding(0, dp(24), 0, 0)
        })

        content.post { content.findFocus() ?: firstFocusable(content)?.requestFocus() }
    }

    private fun firstFocusable(v: View): View? {
        if (v.isFocusable && v.visibility == View.VISIBLE && v !is ScrollView) return v
        if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) firstFocusable(v.getChildAt(i))?.let { return it }
        }
        return null
    }

    // ---------- Header ----------

    private fun header(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(16))
        }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greeting = when {
            hour < 5 -> "Still up?"
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            hour < 22 -> "Good evening"
            else -> "Good night"
        }
        box.addView(TextClock(this).apply {
            format12Hour = "h:mm"
            format24Hour = "HH:mm"
            setTextColor(textMain)
            setTextSize(72f)
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        })
        box.addView(TextClock(this).apply {
            format12Hour = "EEEE, d MMMM"
            format24Hour = "EEEE, d MMMM"
            setTextColor(accent)
            setTextSize(20f)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        })
        box.addView(TextView(this).apply {
            text = greeting
            setTextColor(textMuted)
            setTextSize(16f)
            setPadding(0, dp(4), 0, 0)
        })
        return box
    }

    private fun sectionTitle(t: String) = TextView(this).apply {
        text = t
        setTextColor(textMuted)
        setTextSize(18f)
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(8), dp(28), 0, dp(6))
    }

    // ---------- Data ----------

    private data class AppItem(val label: String, val pkg: String, val comp: ComponentName, val icon: Drawable)

    private fun loadApps(): List<AppItem> {
        val pm = packageManager
        val main = Intent(Intent.ACTION_MAIN)
        val found = LinkedHashMap<String, AppItem>()
        for (cat in listOf(Intent.CATEGORY_LAUNCHER, "android.intent.category.LEANBACK_LAUNCHER")) {
            val list = pm.queryIntentActivities(Intent(main).addCategory(cat), 0)
            for (ri in list) {
                val pkg = ri.activityInfo.packageName
                if (pkg == packageName || found.containsKey(pkg)) continue
                found[pkg] = AppItem(
                    ri.loadLabel(pm).toString(), pkg,
                    ComponentName(pkg, ri.activityInfo.name), ri.loadIcon(pm)
                )
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    // ---------- Tiles ----------

    private fun grid(tiles: List<View>): GridLayout {
        val widthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
        val cols = maxOf(3, ((widthDp - 112) / 156).toInt())
        return GridLayout(this).apply {
            columnCount = cols
            tiles.forEach { addView(it) }
        }
    }

    private fun rounded(fill: Int, strokePx: Int = 0, stroke: Int = 0) = GradientDrawable().apply {
        cornerRadius = dp(22).toFloat()
        setColor(fill)
        if (strokePx > 0) setStroke(strokePx, stroke)
    }

    private fun tile(label: String, icon: Drawable, onClick: () -> Unit, onLong: (() -> Unit)? = null): View {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(14), dp(10), dp(10))
            isFocusable = true
            isClickable = true
            background = rounded(surface)
            layoutParams = GridLayout.LayoutParams().apply {
                width = dp(140); height = dp(140)
                setMargins(dp(8), dp(8), dp(8), dp(8))
            }
        }
        t.addView(ImageView(this).apply {
            setImageDrawable(icon)
            layoutParams = LinearLayout.LayoutParams(dp(68), dp(68))
        })
        t.addView(TextView(this).apply {
            text = label
            setTextColor(textMain)
            setTextSize(14f)
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        })
        t.setOnFocusChangeListener { v, focused ->
            v.animate().scaleX(if (focused) 1.09f else 1f).scaleY(if (focused) 1.09f else 1f)
                .setDuration(140).start()
            v.translationZ = if (focused) dp(12).toFloat() else 0f
            v.background = if (focused) rounded(surfaceLit, dp(2), accent) else rounded(surface)
        }
        t.setOnClickListener { onClick() }
        if (onLong != null) t.setOnLongClickListener { onLong(); true }
        return t
    }

    private fun appTile(a: AppItem): View = tile(
        a.label, a.icon,
        onClick = {
            try {
                startActivity(Intent(Intent.ACTION_MAIN).setComponent(a.comp)
                    .addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                Toast.makeText(this, "Couldn't open ${a.label}", Toast.LENGTH_SHORT).show()
            }
        },
        onLong = {
            val set = (prefs.getStringSet("fav", emptySet()) ?: emptySet()).toMutableSet()
            val pinned = set.add(a.pkg)
            if (!pinned) set.remove(a.pkg)
            prefs.edit().putStringSet("fav", set).apply()
            Toast.makeText(this, if (pinned) "Pinned ${a.label}" else "Unpinned ${a.label}", Toast.LENGTH_SHORT).show()
            render()
        }
    )

    private fun toolTile(label: String, iconRes: Int, action: String): View {
        val icon = resources.getDrawable(iconRes, theme).mutate().apply { setTint(accent) }
        return tile(label, icon, onClick = {
            try {
                startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, "$label isn't available on this TV", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Couldn't open $label", Toast.LENGTH_LONG).show()
            }
        })
    }

    private fun toolTiles(): List<View> = listOf(
        toolTile("Settings", android.R.drawable.ic_menu_preferences, Settings.ACTION_SETTINGS),
        toolTile("Wi-Fi", android.R.drawable.ic_menu_share, Settings.ACTION_WIFI_SETTINGS),
        toolTile("About TV", android.R.drawable.ic_menu_info_details, Settings.ACTION_DEVICE_INFO_SETTINGS),
        toolTile("Developer", android.R.drawable.ic_menu_manage, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
    )
}
