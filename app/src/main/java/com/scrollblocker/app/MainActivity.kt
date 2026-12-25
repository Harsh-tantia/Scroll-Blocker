package com.scrollblocker.app

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val KEY_NIGHT = "night_mode"
private const val KEY_ONBOARDED = "onboarded"
private const val ADGUARD_HOST = "dns.adguard-dns.com"

private class AppItem(val pkg: String, val name: String, val icon: Drawable)

class MainActivity : Activity() {

    private val prefs by lazy { getSharedPreferences(ScrollBlockerService.PREFS, Context.MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())
    private val refresher = object : Runnable {
        override fun run() {
            refresh()
            ui.postDelayed(this, 1000)
        }
    }

    private var binding = false
    private var currentPage = 0
    private var onTimerTab = false

    // pages
    private lateinit var homePage: View
    private lateinit var autoPage: View
    private lateinit var appsPage: View
    private lateinit var appsList: LinearLayout
    private var allApps: List<AppItem> = emptyList()
    private var pageIdx = 0
    private lateinit var pageLabel: TextView
    private lateinit var searchBox: EditText
    private var shownApps: List<AppItem> = emptyList()
    private var perPage = 6
    private var appsLoaded = false
    private lateinit var guardSwitch: Switch
    private lateinit var guardStatus: TextView
    private lateinit var alwaysRow: LinearLayout
    private lateinit var alwaysSwitch: Switch
    private lateinit var adSwitch: Switch
    private lateinit var adStatus: TextView
    private val navIcons = mutableListOf<IconView>()
    private val navLabels = mutableListOf<TextView>()
    private val navLines = mutableListOf<View>()

    // home
    private lateinit var ring: RingView
    private lateinit var blockingInLabel: TextView
    private lateinit var blockingInValue: TextView
    private lateinit var useValue: TextView
    private lateinit var container: FrameLayout
    private var intro: View? = null

    // auto block / timer
    private lateinit var tabAuto: TextView
    private lateinit var tabTimer: TextView
    private lateinit var autoPanel: LinearLayout
    private lateinit var timerPanel: LinearLayout
    private lateinit var setupDesc: TextView
    private lateinit var limitValue: TextView
    private lateinit var igSwitch: Switch
    private lateinit var timerStatus: TextView
    private lateinit var startTimerBtn: TextView
    private val chips = mutableListOf<Pair<Int, TextView>>()
    private var pendingLimitMin = 240
    private var timerMin = 60

    // ---- Small helpers ---------------------------------------------------------------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun tv(t: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = t
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun column(vararg views: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        views.forEach { addView(it) }
    }

    private fun cardBox(color: Int = CARD): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(color, 22)
        setPadding(dp(14), dp(14), dp(14), dp(14))
    }

    private fun rowBox(color: Int = CARD): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = rounded(color, 22)
        setPadding(dp(14), dp(14), dp(14), dp(14))
    }

    private fun screenDp(): Float = resources.displayMetrics.heightPixels / resources.displayMetrics.density

    private fun lp(top: Int = 0) = LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(top) }

    /** Height shares so the screen is always filled (no scrolling). */
    private fun wlp(top: Int = 0, w: Float = 1f) =
        LinearLayout.LayoutParams(MATCH, 0, w).apply { topMargin = dp(top) }

    private fun weight(left: Int = 0, right: Int = 0) =
        LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(left); rightMargin = dp(right) }

    private fun size(w: Int, h: Int) = LinearLayout.LayoutParams(dp(w), dp(h))

    private fun greySwitch(): Switch = Switch(this).apply {
        val checked = intArrayOf(android.R.attr.state_checked)
        val none = intArrayOf()
        thumbTintList = ColorStateList(arrayOf(checked, none), intArrayOf(TEXT, LIGHT))
        trackTintList = ColorStateList(arrayOf(checked, none), intArrayOf(TRACK_ON, BTN))
    }

    private fun fmtMs(ms: Long): String {
        val m = ms / 60000
        return "${m / 60}h ${m % 60}m"
    }

    private fun fmtMin(min: Int): String = "${min / 60}h ${min % 60}m"

    private fun timeText(ms: Long): String =
        SimpleDateFormat("EEE h:mm a", Locale.getDefault()).format(Date(ms))

    private fun divider(): View = View(this).apply { setBackgroundColor(DIV) }

    private fun dialogTheme() =
        if (night) android.R.style.Theme_Material_Dialog_Alert else android.R.style.Theme_Material_Light_Dialog_Alert

    // ---- Build screens ---------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        night = prefs.getBoolean(KEY_NIGHT, false)
        // The limit is always on, there is no switch to turn it off
        prefs.edit().putBoolean(ScrollBlockerService.KEY_LIMIT_ENABLED, true).apply()
        currentPage = savedInstanceState?.getInt("page", 0) ?: 0
        onTimerTab = savedInstanceState?.getBoolean("timer", false) ?: false
        applySystemBars()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
        }
        root.addView(topBar(), LinearLayout.LayoutParams(MATCH, dp(56)))

        val content = FrameLayout(this)
        homePage = buildHome()
        autoPage = buildAuto()
        appsPage = buildApps()
        content.addView(homePage, FrameLayout.LayoutParams(MATCH, MATCH))
        content.addView(autoPage, FrameLayout.LayoutParams(MATCH, MATCH))
        content.addView(appsPage, FrameLayout.LayoutParams(MATCH, MATCH))
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        root.addView(bottomNav(), LinearLayout.LayoutParams(MATCH, WRAP))
        container = FrameLayout(this)
        container.addView(root, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(container)

        showPage(currentPage)
        showTab(onTimerTab)
        updateModeUi()

        if (!prefs.getBoolean(KEY_ONBOARDED, false)) showIntro()
    }

    /** The 4 intro slides. Shown once; tap the app title to see them again. */
    private fun showIntro() {
        if (intro != null) return
        val view = OnboardingView(this) {
            prefs.edit().putBoolean(KEY_ONBOARDED, true).apply()
            intro?.let { container.removeView(it) }
            intro = null
        }
        intro = view
        container.addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("page", currentPage)
        outState.putBoolean("timer", onTimerTab)
    }

    @Suppress("DEPRECATION")
    private fun applySystemBars() {
        window.statusBarColor = BG
        window.navigationBarColor = BG
        var flags = window.decorView.systemUiVisibility
        if (night) {
            flags = flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            if (Build.VERSION.SDK_INT >= 26) flags = flags and View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
        } else {
            flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
        window.decorView.systemUiVisibility = flags
    }

    private fun topBar(): View {
        val bar = FrameLayout(this)
        val titleView = tv("Scroll Blocker", 22f, TEXT, true)
        titleView.setPadding(dp(14), dp(8), dp(14), dp(8))
        titleView.setOnClickListener { showIntro() }
        bar.addView(titleView, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
        val mode = IconView(this, if (night) IconKind.SUN else IconKind.MOON, TEXT)
        mode.setOnClickListener {
            prefs.edit().putBoolean(KEY_NIGHT, !night).apply()
            recreate()
        }
        val modeParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.START or Gravity.CENTER_VERTICAL)
        modeParams.leftMargin = dp(20)
        bar.addView(mode, modeParams)

        val gear = IconView(this, IconKind.GEAR, TEXT)
        gear.setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        val gearParams = FrameLayout.LayoutParams(dp(28), dp(28), Gravity.END or Gravity.CENTER_VERTICAL)
        gearParams.rightMargin = dp(20)
        bar.addView(gear, gearParams)
        return bar
    }

    private fun buildHome(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(12))
        }

        ring = RingView(this)
        ring.setOnClickListener { onRingTap() }
        col.addView(ring, LinearLayout.LayoutParams(MATCH, 0, 3f).apply { topMargin = dp(4); bottomMargin = dp(12) })

        // stats card
        blockingInLabel = tv("Blocking in", 13f, GREY)
        blockingInValue = tv("4h 0m", 24f, TEXT, true)
        useValue = tv("0h 0m", 24f, TEXT, true)
        val stats = rowBox()
        stats.addView(IconView(this, IconKind.CLOCK, GREY), size(32, 32))
        stats.addView(column(blockingInLabel, blockingInValue), weight(left = 12))
        stats.addView(divider(), size(1, 48))
        stats.addView(IconView(this, IconKind.PHONE, GREY), size(28, 32).apply { leftMargin = dp(14) })
        stats.addView(column(tv("Phone use today", 13f, GREY), useValue), weight(left = 12))
        col.addView(stats, wlp(0, 1.1f))

        // Auto Block info
        val autoCard = rowBox()
        autoCard.addView(IconView(this, IconKind.SHIELD, GREY), size(38, 38))
        autoCard.addView(
            column(
                tv("Auto Block is always on", 19f, TEXT, true),
                tv("After the limit, the apps you chose are blocked for 24 hours. Once locked, there is no way back.", 13f, GREY)
            ),
            weight(left = 14)
        )
        col.addView(autoCard, wlp(10, 1f))

        // Ad blocker card
        adSwitch = greySwitch()
        adSwitch.setOnCheckedChangeListener { _, on ->
            if (!binding) {
                prefs.edit().putBoolean(ScrollBlockerService.KEY_ADBLOCK, on).apply()
                if (setPrivateDns(on)) {
                    Toast.makeText(this, if (on) "Ad blocker ON" else "Ad blocker OFF", Toast.LENGTH_SHORT).show()
                } else {
                    showManualAdBlock(on)
                }
                refresh()
            }
        }
        adStatus = tv("", 13f, GREY)
        adStatus.setOnClickListener {
            if (prefs.getBoolean(ScrollBlockerService.KEY_ADBLOCK, false) && !adBlockActive()) showManualAdBlock(true)
        }
        val adTag = tv("AD", 14f, GREY, true)
        adTag.gravity = Gravity.CENTER
        adTag.background = rounded(CARD2, 10)
        val adCard = rowBox()
        adCard.addView(adTag, size(38, 38))
        adCard.addView(column(tv("Ad blocker", 19f, TEXT, true), adStatus), weight(left = 14, right = 8))
        adCard.addView(adSwitch)
        col.addView(adCard, wlp(10, 1f))

        // Uninstall protection card
        guardSwitch = greySwitch()
        guardSwitch.setOnCheckedChangeListener { _, on ->
            if (!binding) onGuardToggle(on)
        }
        guardStatus = tv("", 13f, GREY)
        guardStatus.setOnClickListener {
            if (Guard.isArmed(prefs) && !Guard.isUnlocked(prefs)) {
                startActivity(Intent(this, QuizActivity::class.java))
            }
        }
        val guardCard = rowBox()
        guardCard.addView(IconView(this, IconKind.CHECK, GREY), size(38, 38))
        guardCard.addView(column(tv("Uninstall protection", 19f, TEXT, true), guardStatus), weight(left = 14, right = 8))
        guardCard.addView(guardSwitch)
        col.addView(guardCard, wlp(10, 1f))

        return col
    }

    private fun buildAuto(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(12))
        }

        // Timer | Auto Block tabs
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(TABBG, 26)
            setPadding(dp(5), dp(5), dp(5), dp(5))
        }
        tabTimer = tv("Timer", 17f, GREY, true)
        tabTimer.gravity = Gravity.CENTER
        tabTimer.setPadding(0, dp(14), 0, dp(14))
        tabTimer.setOnClickListener { showTab(true) }
        tabAuto = tv("Auto Block", 17f, TEXT, true)
        tabAuto.gravity = Gravity.CENTER
        tabAuto.setPadding(0, dp(14), 0, dp(14))
        tabAuto.setOnClickListener { showTab(false) }
        tabs.addView(tabTimer, LinearLayout.LayoutParams(0, WRAP, 1f))
        tabs.addView(tabAuto, LinearLayout.LayoutParams(0, WRAP, 1f))
        col.addView(tabs, lp())

        autoPanel = buildAutoPanel()
        timerPanel = buildTimerPanel()
        col.addView(autoPanel, LinearLayout.LayoutParams(MATCH, 0, 1f))
        col.addView(timerPanel, LinearLayout.LayoutParams(MATCH, 0, 1f))

        return col
    }

    private fun buildAutoPanel(): LinearLayout {
        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL

        setupDesc = tv("", 14f, GREY)
        val setup = rowBox()
        setup.addView(IconView(this, IconKind.BOLT, LIGHT), size(34, 34))
        setup.addView(column(tv("Auto Block Setup", 20f, TEXT, true), setupDesc), weight(left = 14))
        panel.addView(setup, wlp(12, 1f))

        limitValue = tv("4h 0m", 30f, TEXT, true)
        val limitRow = rowBox(CARD2)
        limitRow.setOnClickListener { showLimitDialog() }
        limitRow.addView(IconView(this, IconKind.CLOCK, GREY), size(36, 36))
        limitRow.addView(column(limitValue, tv("Set time limit", 14f, GREY)), weight(left = 14))
        limitRow.addView(IconView(this, IconKind.CHEVRON, GREY), size(24, 24))
        panel.addView(limitRow, wlp(10, 1f))


        igSwitch = greySwitch()
        igSwitch.setOnCheckedChangeListener { _, on ->
            if (!binding) prefs.edit().putBoolean(ScrollBlockerService.KEY_BLOCK_HOME, on).apply()
        }
        val igCard = rowBox()
        igCard.addView(
            column(
                tv("Block Instagram Home & Search", 17f, TEXT, true),
                tv("Sends you to Messages instead. Reels are always blocked.", 13f, GREY)
            ),
            weight(right = 10)
        )
        igCard.addView(igSwitch)
        panel.addView(igCard, wlp(10, 1f))

        val infoCard = rowBox()
        infoCard.addView(
            tv("Once the limit is reached, the apps you chose are blocked for 24 hours. It can't be paused or undone.", 13f, GREY)
        )
        panel.addView(infoCard, wlp(10, 1f))

        val save = tv("Save Settings", 18f, TEXT, true)
        save.gravity = Gravity.CENTER
        save.background = rounded(BTN, 30)
        save.setPadding(0, dp(18), 0, dp(18))
        save.setOnClickListener {
            if (ScrollBlockerService.lockUntilMs(prefs) > 0L) {
                Toast.makeText(this, "Locked. Settings can't be changed until it unlocks", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putInt(ScrollBlockerService.KEY_LIMIT_MIN, pendingLimitMin).apply()
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
            refresh()
        }
        panel.addView(save, wlp(14, 0.7f))

        return panel
    }

    private fun buildTimerPanel(): LinearLayout {
        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL

        val card = cardBox()
        card.gravity = Gravity.CENTER_VERTICAL
        card.addView(tv("Block now", 20f, TEXT, true))
        card.addView(
            tv("Blocks the apps you chose for the time you pick. It can't be cancelled.", 14f, GREY),
            lp(6)
        )
        val chipRow = LinearLayout(this)
        chipRow.orientation = LinearLayout.HORIZONTAL
        val options = listOf(30 to "30 min", 60 to "1 h", 120 to "2 h", 240 to "4 h")
        for ((min, label) in options) {
            val chip = tv(label, 15f, TEXT, true)
            chip.gravity = Gravity.CENTER
            chip.setPadding(0, dp(12), 0, dp(12))
            chip.setOnClickListener {
                timerMin = min
                updateChips()
            }
            chips.add(min to chip)
            chipRow.addView(chip, weight(right = 8))
        }
        card.addView(chipRow, lp(16))

        startTimerBtn = tv("Start blocking now", 18f, TEXT, true)
        startTimerBtn.gravity = Gravity.CENTER
        startTimerBtn.background = rounded(BTN, 30)
        startTimerBtn.setPadding(0, dp(18), 0, dp(18))
        startTimerBtn.setOnClickListener { confirmTimer() }
        card.addView(startTimerBtn, lp(18))

        timerStatus = tv("", 14f, GREY)
        timerStatus.gravity = Gravity.CENTER
        card.addView(timerStatus, lp(12))

        panel.addView(card, wlp(12, 1f))
        updateChips()
        return panel
    }

    private fun bottomNav(): View {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.setBackgroundColor(NAV)
        bar.setPadding(0, dp(8), 0, dp(10))
        addNavItem(bar, "Home", IconKind.HOME, 0)
        addNavItem(bar, "Auto Block", IconKind.SHIELD, 1)
        addNavItem(bar, "Apps", IconKind.GRID, 2)
        return bar
    }

    private fun addNavItem(bar: LinearLayout, label: String, kind: IconKind, page: Int) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.setOnClickListener { showPage(page) }

        val icon = IconView(this, kind, GREY)
        val text = tv(label, 14f, GREY, true)
        val line = View(this)
        line.setBackgroundColor(TEXT)

        box.addView(icon, size(28, 28))
        box.addView(text, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(2) })
        box.addView(line, size(56, 3).apply { topMargin = dp(6) })

        navIcons.add(icon)
        navLabels.add(text)
        navLines.add(line)
        bar.addView(box, LinearLayout.LayoutParams(0, WRAP, 1f))
    }

    // ---- Behaviour -------------------------------------------------------------------

    private fun showPage(i: Int) {
        currentPage = i
        homePage.visibility = if (i == 0) View.VISIBLE else View.GONE
        autoPage.visibility = if (i == 1) View.VISIBLE else View.GONE
        appsPage.visibility = if (i == 2) View.VISIBLE else View.GONE
        if (i == 2) loadApps()
        for (idx in navIcons.indices) {
            val sel = idx == i
            navIcons[idx].setTint(if (sel) TEXT else GREY)
            navLabels[idx].setTextColor(if (sel) TEXT else GREY)
            navLines[idx].visibility = if (sel) View.VISIBLE else View.INVISIBLE
        }
    }

    private fun showTab(timer: Boolean) {
        onTimerTab = timer
        autoPanel.visibility = if (timer) View.GONE else View.VISIBLE
        timerPanel.visibility = if (timer) View.VISIBLE else View.GONE
        tabTimer.background = if (timer) rounded(TABSEL, 22) else null
        tabAuto.background = if (!timer) rounded(TABSEL, 22) else null
        tabTimer.setTextColor(if (timer) TEXT else GREY)
        tabAuto.setTextColor(if (!timer) TEXT else GREY)
    }

    private fun updateChips() {
        for ((min, chip) in chips) {
            val sel = min == timerMin
            chip.background = rounded(if (sel) TEXT else CARD2, 18)
            chip.setTextColor(if (sel) BG else TEXT)
        }
    }

    private fun updateLimitText() {
        limitValue.text = fmtMin(pendingLimitMin)
        setupDesc.text = "After ${fmtMin(pendingLimitMin)} of screen time, the apps you chose (Apps tab) are blocked for 24 hours. It can't be undone."
    }

    private fun showLimitDialog() {
        if (ScrollBlockerService.lockUntilMs(prefs) > 0L) {
            Toast.makeText(this, "Locked. Settings can't be changed until it unlocks", Toast.LENGTH_SHORT).show()
            return
        }
        val options = intArrayOf(60, 120, 180, 240, 300, 360, 480)
        val labels = options.map { fmtMin(it) }.toTypedArray<CharSequence>()
        AlertDialog.Builder(this, dialogTheme())
            .setTitle("Set time limit")
            .setItems(labels) { _, i ->
                pendingLimitMin = options[i]
                updateLimitText()
            }
            .show()
    }

    private fun confirmTimer() {
        if (ScrollBlockerService.lockUntilMs(prefs) > 0L) {
            Toast.makeText(this, "A block is already running", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isServiceEnabled()) {
            Toast.makeText(this, "Turn on Scroll Blocker in Accessibility settings first", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        AlertDialog.Builder(this, dialogTheme())
            .setTitle("Start blocking?")
            .setMessage("The apps you chose will be blocked for ${fmtMin(timerMin)}. You can't cancel it.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Start") { _, _ ->
                prefs.edit()
                    .putLong(ScrollBlockerService.KEY_LOCK_UNTIL, System.currentTimeMillis() + timerMin * 60_000L)
                    .putBoolean(ScrollBlockerService.KEY_LOCK_FROM_LIMIT, false)
                    .apply()
                refresh()
            }
            .show()
    }

    private fun onRingTap() {
        if (ScrollBlockerService.lockUntilMs(prefs) > 0L) {
            Toast.makeText(this, "Locked. No way back until it unlocks", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isServiceEnabled()) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        val on = prefs.getBoolean(ScrollBlockerService.KEY_ENABLED, true)
        prefs.edit().putBoolean(ScrollBlockerService.KEY_ENABLED, !on).apply()
        refresh()
    }

    override fun onResume() {
        super.onResume()
        pendingLimitMin = prefs.getInt(ScrollBlockerService.KEY_LIMIT_MIN, 240)
        updateLimitText()
        updateModeUi()
        // Keep the ad blocker on if you turned it on (works silently when the extra permission is granted)
        if (prefs.getBoolean(ScrollBlockerService.KEY_ADBLOCK, false) && !adBlockActive()) {
            setPrivateDns(true)
        }
        ui.post(refresher)
    }

    override fun onPause() {
        ui.removeCallbacks(refresher)
        super.onPause()
    }

    private fun refresh() {
        val serviceOn = isServiceEnabled()
        val master = prefs.getBoolean(ScrollBlockerService.KEY_ENABLED, true)
        val limitOn = prefs.getBoolean(ScrollBlockerService.KEY_LIMIT_ENABLED, true)
        val limitMs = ScrollBlockerService.limitMs(prefs)
        val used = ScrollBlockerService.usageTodayMs(prefs)
        val lockUntil = ScrollBlockerService.lockUntilMs(prefs)
        val now = System.currentTimeMillis()

        // ring
        val fraction = if (limitMs > 0) used.toFloat() / limitMs.toFloat() else 0f
        if (lockUntil > 0L) {
            ring.update("LOCKED", "Apps are blocked", 1f)
        } else if (serviceOn && master) {
            ring.update("ON", "Tap to Stop", fraction)
        } else {
            ring.update("OFF", "Tap to Start", fraction)
        }

        // stats
        if (lockUntil > 0L) {
            blockingInLabel.text = "Unlocks in"
            blockingInValue.text = fmtMs(lockUntil - now)
        } else {
            blockingInLabel.text = "Blocking in"
            blockingInValue.text = if (limitOn) fmtMs(maxOf(0L, limitMs - used)) else "Off"
        }
        useValue.text = fmtMs(used)

        // switches (set without firing the listeners)
        binding = true
        igSwitch.isChecked = prefs.getBoolean(ScrollBlockerService.KEY_BLOCK_HOME, true)
        adSwitch.isChecked = prefs.getBoolean(ScrollBlockerService.KEY_ADBLOCK, false)
        guardSwitch.isChecked = Guard.isArmed(prefs)
        binding = false

        // uninstall protection status
        if (!Guard.isArmed(prefs)) {
            guardStatus.text = "Off. Anyone can uninstall the app"
        } else if (Guard.isUnlocked(prefs)) {
            guardStatus.text = "On. Unlocked for ${Guard.unlockLeftMs(prefs) / 60000 + 1} more min"
        } else {
            guardStatus.text = "On. Uninstalling needs your answer. Tap here to unlock"
        }

        // ad blocker status
        val adOn = prefs.getBoolean(ScrollBlockerService.KEY_ADBLOCK, false)
        adStatus.text = if (adOn && adBlockActive()) {
            "Active. Ads and trackers are blocked on this phone"
        } else if (adOn) {
            "Not active yet. Tap here to finish setup"
        } else {
            "Off"
        }

        // timer tab
        timerStatus.text = if (lockUntil > 0L) "Blocked until ${timeText(lockUntil)}" else ""
        startTimerBtn.alpha = if (lockUntil > 0L) 0.4f else 1f
    }

    // ---- Apps tab --------------------------------------------------------------------

    private fun lockBlocked(): Boolean {
        if (ScrollBlockerService.lockUntilMs(prefs) > 0L) {
            Toast.makeText(this, "Locked. This can't be changed until it unlocks", Toast.LENGTH_SHORT).show()
            return true
        }
        return false
    }

    private fun buildApps(): View {
        val col = SwipeLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(8), dp(16), dp(12))
        col.onSwipe = { dir -> changePage(dir) }

        col.addView(tv("Choose apps", 22f, TEXT, true), lp(4))

        searchBox = EditText(this)
        searchBox.hint = "Search apps"
        searchBox.setHintTextColor(GREY)
        searchBox.setTextColor(TEXT)
        searchBox.textSize = 16f
        searchBox.setSingleLine()
        searchBox.background = rounded(CARD2, 14)
        searchBox.setPadding(dp(14), dp(10), dp(14), dp(10))
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                applyFilter()
            }
        })
        col.addView(searchBox, lp(8))

        alwaysSwitch = greySwitch()
        alwaysSwitch.setOnCheckedChangeListener { _, on ->
            if (!binding) {
                if (lockBlocked()) {
                    binding = true
                    alwaysSwitch.isChecked = !on
                    binding = false
                } else {
                    prefs.edit().putBoolean(ScrollBlockerService.KEY_CHOSEN_ALWAYS, on).apply()
                }
            }
        }
        alwaysRow = rowBox()
        alwaysRow.setPadding(dp(14), dp(8), dp(14), dp(8))
        alwaysRow.addView(
            column(
                tv("Block ticked apps all the time", 16f, TEXT, true),
                tv("Off = only during a lock", 12f, GREY)
            ),
            weight(right = 10)
        )
        alwaysRow.addView(alwaysSwitch)
        col.addView(alwaysRow, lp(8))

        appsList = LinearLayout(this)
        appsList.orientation = LinearLayout.VERTICAL
        appsList.addView(tv("Loading apps...", 14f, GREY))
        // The list fills the space that is left. How many apps fit is worked out from its height.
        appsList.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            val h = bottom - top
            if (h > 0 && h != oldBottom - oldTop) {
                val n = (h / dp(62)).coerceIn(3, 12)
                if (n != perPage) {
                    perPage = n
                    appsList.post { renderPage() }
                }
            }
        }
        col.addView(appsList, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(8) })

        pageLabel = tv("", 13f, GREY)
        pageLabel.gravity = Gravity.CENTER
        col.addView(pageLabel, lp(6))

        return col
    }

    private fun applyFilter() {
        val q = searchBox.text.toString().trim().lowercase()
        shownApps = if (q.isEmpty()) allApps else allApps.filter { it.name.lowercase().contains(q) }
        pageIdx = 0
        renderPage()
    }

    private fun pageCount(): Int = maxOf(1, (shownApps.size + perPage - 1) / perPage)

    /** Swipe left = next page, swipe right = previous page. */
    private fun changePage(dir: Int) {
        val target = pageIdx + dir
        if (target >= 0 && target < pageCount()) {
            pageIdx = target
            renderPage()
        }
    }

    private fun updateModeUi() {
        binding = true
        alwaysSwitch.isChecked = prefs.getBoolean(ScrollBlockerService.KEY_CHOSEN_ALWAYS, false)
        binding = false
    }

    private fun loadApps() {
        if (appsLoaded) return
        appsLoaded = true
        Thread {
            val pm = packageManager
            val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val items = pm.queryIntentActivities(launch, 0)
                .map { AppItem(it.activityInfo.packageName, it.loadLabel(pm).toString(), it.loadIcon(pm)) }
                .filter { it.pkg != packageName }
                .distinctBy { it.pkg }
                .sortedBy { it.name.lowercase() }
            runOnUiThread { showApps(items) }
        }.start()
    }

    private fun showApps(items: List<AppItem>) {
        allApps = items
        shownApps = items
        pageIdx = 0
        renderPage()
    }

    private fun renderPage() {
        appsList.removeAllViews()
        val per = perPage
        val pages = pageCount()
        if (pageIdx >= pages) pageIdx = pages - 1
        val chosen = ScrollBlockerService.chosenApps(prefs)
        val from = pageIdx * per
        val to = minOf(shownApps.size, from + per)
        for (i in from until to) {
            val item = shownApps[i]
            val row = rowBox()
            row.setPadding(dp(14), dp(6), dp(14), dp(6))
            val icon = ImageView(this)
            icon.setImageDrawable(item.icon)
            row.addView(icon, size(38, 38))
            row.addView(tv(item.name, 16f, TEXT), weight(left = 14, right = 8))
            val cb = CheckBox(this)
            cb.buttonTintList = ColorStateList.valueOf(TEXT)
            cb.isChecked = chosen.contains(item.pkg)
            cb.setOnCheckedChangeListener { _, on ->
                if (!binding) {
                    if (lockBlocked()) {
                        binding = true
                        cb.isChecked = !on
                        binding = false
                    } else {
                        toggleChosen(item.pkg, on)
                    }
                }
            }
            row.setOnClickListener { cb.toggle() }
            row.addView(cb)
            appsList.addView(row, wlp(if (i == from) 0 else 6, 1f))
        }
        // empty slots keep the rows the same height on the last page
        for (k in (to - from) until per) {
            appsList.addView(View(this), wlp(if (k == 0) 0 else 6, 1f))
        }
        pageLabel.text = "Swipe left or right for more apps   ${pageIdx + 1} / $pages"
    }

    private fun toggleChosen(pkg: String, on: Boolean) {
        val set = HashSet(ScrollBlockerService.chosenApps(prefs))
        if (on) set.add(pkg) else set.remove(pkg)
        prefs.edit().putStringSet(ScrollBlockerService.KEY_CHOSEN, set).apply()
    }

    // ---- Uninstall protection --------------------------------------------------------

    private fun adminComponent() = ComponentName(this, AdminReceiver::class.java)

    private fun onGuardToggle(on: Boolean) {
        if (on) {
            askSecretAnswer()
        } else if (Guard.isUnlocked(prefs)) {
            prefs.edit().putBoolean(Guard.KEY_ON, false).apply()
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            if (dpm.isAdminActive(adminComponent())) dpm.removeActiveAdmin(adminComponent())
            Toast.makeText(this, "Uninstall protection is off", Toast.LENGTH_SHORT).show()
            refresh()
        } else {
            Toast.makeText(this, "Answer the quiz first, then switch it off", Toast.LENGTH_LONG).show()
            startActivity(Intent(this, QuizActivity::class.java))
            refresh()
        }
    }

    private fun askSecretAnswer() {
        val input = EditText(this)
        input.hint = "Your favourite app"
        input.setSingleLine()
        AlertDialog.Builder(this, dialogTheme())
            .setTitle("Set your secret answer")
            .setMessage("Question: ${Guard.QUESTION}\n\nYou will need this answer to uninstall or switch off Scroll Blocker. Remember it.")
            .setView(input)
            .setOnCancelListener { refresh() }
            .setNegativeButton("Cancel") { _, _ -> refresh() }
            .setPositiveButton("Save") { _, _ ->
                val answer = input.text.toString().trim()
                if (answer.isEmpty()) {
                    Toast.makeText(this, "Type an answer first", Toast.LENGTH_SHORT).show()
                } else {
                    prefs.edit()
                        .putString(Guard.KEY_HASH, Guard.hash(answer))
                        .putBoolean(Guard.KEY_ON, true)
                        // short free window so the Android pop-up that follows is not blocked
                        .putLong(Guard.KEY_UNLOCK_UNTIL, System.currentTimeMillis() + 2 * 60 * 1000L)
                        .apply()
                    requestAdmin()
                }
                refresh()
            }
            .show()
    }

    /** Makes Android itself refuse to uninstall the app while this is active. */
    private fun requestAdmin() {
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (!dpm.isAdminActive(adminComponent())) {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent())
            intent.putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "This stops the app from being removed without answering your question."
            )
            startActivity(intent)
        }
    }

    // ---- Ad blocker (system-wide, through Private DNS) -------------------------------

    private fun adBlockActive(): Boolean {
        val dnsMode = Settings.Global.getString(contentResolver, "private_dns_mode") ?: ""
        val host = Settings.Global.getString(contentResolver, "private_dns_specifier") ?: ""
        return dnsMode == "hostname" && host.contains("adguard")
    }

    /** Works by itself only if the one-time extra permission was granted; otherwise returns false. */
    private fun setPrivateDns(on: Boolean): Boolean {
        return try {
            if (on) {
                Settings.Global.putString(contentResolver, "private_dns_specifier", ADGUARD_HOST)
                Settings.Global.putString(contentResolver, "private_dns_mode", "hostname")
            } else {
                Settings.Global.putString(contentResolver, "private_dns_mode", "opportunistic")
            }
            true
        } catch (e: SecurityException) {
            false
        }
    }

    private fun showManualAdBlock(on: Boolean) {
        val message: String
        if (on) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("dns", ADGUARD_HOST))
            message = "The address $ADGUARD_HOST is copied.\n\n" +
                "1. Tap Open settings\n" +
                "2. Choose Private DNS provider hostname\n" +
                "3. Paste the address and Save"
        } else {
            message = "Tap Open settings and choose Off or Automatic under Private DNS."
        }
        AlertDialog.Builder(this, dialogTheme())
            .setTitle(if (on) "Turn on ad blocker" else "Turn off ad blocker")
            .setMessage(message)
            .setNegativeButton("Later", null)
            .setPositiveButton("Open settings") { _, _ -> openPrivateDns() }
            .show()
    }

    private fun openPrivateDns() {
        val actions = listOf("android.settings.PRIVATE_DNS_SETTINGS", Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS)
        for (a in actions) {
            try {
                startActivity(Intent(a))
                return
            } catch (e: Exception) {
                // try the next one
            }
        }
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val me = ComponentName(this, ScrollBlockerService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(me, ignoreCase = true) }
    }
}
