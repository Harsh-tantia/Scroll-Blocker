package com.scrollblocker.app

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var count: TextView
    private lateinit var masterSwitch: Switch
    private lateinit var homeSwitch: Switch

    private val prefs by lazy { getSharedPreferences(ScrollBlockerService.PREFS, Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (24 * resources.displayMetrics.density).toInt()

        val title = TextView(this).apply {
            text = "Scroll Blocker"
            textSize = 28f
            setTypeface(typeface, Typeface.BOLD)
        }
        status = TextView(this).apply { textSize = 18f; setPadding(0, pad, 0, 0) }
        count = TextView(this).apply { textSize = 15f; setPadding(0, pad / 2, 0, pad) }

        masterSwitch = Switch(this).apply {
            text = "Blocking ON / OFF"
            textSize = 18f
            setPadding(0, pad / 3, 0, pad / 3)
            isChecked = prefs.getBoolean(ScrollBlockerService.KEY_ENABLED, true)
            setOnCheckedChangeListener { _, on ->
                prefs.edit().putBoolean(ScrollBlockerService.KEY_ENABLED, on).apply()
                updateStatus()
            }
        }
        homeSwitch = Switch(this).apply {
            text = "Also block Instagram Home & Search pages"
            textSize = 16f
            setPadding(0, pad / 3, 0, pad / 3)
            isChecked = prefs.getBoolean(ScrollBlockerService.KEY_BLOCK_HOME, true)
            setOnCheckedChangeListener { _, on ->
                prefs.edit().putBoolean(ScrollBlockerService.KEY_BLOCK_HOME, on).apply()
            }
        }

        val info = TextView(this).apply {
            text = "Blocks Instagram Reels and YouTube Shorts. With the second switch on, Instagram " +
                "Home and Search also send you straight to Messages. " +
                "Turn the top switch OFF to pause everything, no need to go to Accessibility settings."
            textSize = 15f
            setPadding(0, pad / 2, 0, pad)
        }
        val button = Button(this).apply {
            text = "Open Accessibility settings"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(title)
            addView(status)
            addView(count)
            addView(masterSwitch)
            addView(homeSwitch)
            addView(info)
            addView(button)
        })
    }

    override fun onResume() {
        super.onResume()
        masterSwitch.isChecked = prefs.getBoolean(ScrollBlockerService.KEY_ENABLED, true)
        homeSwitch.isChecked = prefs.getBoolean(ScrollBlockerService.KEY_BLOCK_HOME, true)
        updateStatus()
        val n = prefs.getInt(ScrollBlockerService.KEY_COUNT, 0)
        count.text = "Blocked so far: $n"
    }

    private fun updateStatus() {
        val service = isServiceEnabled()
        val enabled = prefs.getBoolean(ScrollBlockerService.KEY_ENABLED, true)
        status.text = when {
            !service -> "Status: OFF. Turn on Scroll Blocker in Accessibility settings (one time)"
            !enabled -> "Status: PAUSED (top switch is OFF)"
            else -> "Status: ON"
        }
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val me = ComponentName(this, ScrollBlockerService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(me, ignoreCase = true) }
    }
}
