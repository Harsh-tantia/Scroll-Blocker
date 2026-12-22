package com.scrollblocker.app

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScrollBlockerService : AccessibilityService() {

    private var lastActionAt = 0L
    private var lastScanAt = 0L
    private var lastLockActionAt = 0L
    private var lastPaymentAt = 0L
    private var receiverRegistered = false

    // Cached settings (updated when you change them in the app)
    private var mode = MODE_ALL_EXCEPT
    private var chosen: Set<String> = emptySet()
    private var chosenAlways = false

    private val handler = Handler(Looper.getMainLooper())

    private val prefs: SharedPreferences
        get() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            KEY_ENABLED, KEY_LIMIT_ENABLED, KEY_LOCK_UNTIL -> applyState()
            KEY_MODE, KEY_CHOSEN, KEY_CHOSEN_ALWAYS -> loadSettings()
        }
    }

    private fun loadSettings() {
        val p = prefs
        mode = p.getInt(KEY_MODE, MODE_ALL_EXCEPT)
        chosen = HashSet(p.getStringSet(KEY_CHOSEN, emptySet()) ?: emptySet())
        chosenAlways = p.getBoolean(KEY_CHOSEN_ALWAYS, false)
    }

    // ---- Screen-on time tracking -----------------------------------------------------

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> {
                    startSession()
                    startTicker()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    endSession()
                    stopTicker()
                }
            }
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            checkUsage()
            handler.postDelayed(this, TICK_MS)
        }
    }

    private fun screenIsOn(): Boolean =
        (getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive

    private fun startSession() {
        rollDay(prefs)
        if (prefs.getLong(KEY_SESSION_START, 0L) == 0L) {
            prefs.edit().putLong(KEY_SESSION_START, System.currentTimeMillis()).apply()
        }
    }

    private fun endSession() {
        rollDay(prefs)
        val start = prefs.getLong(KEY_SESSION_START, 0L)
        if (start > 0L) {
            val total = prefs.getLong(KEY_USAGE_MS, 0L) + (System.currentTimeMillis() - start)
            prefs.edit().putLong(KEY_USAGE_MS, total).putLong(KEY_SESSION_START, 0L).apply()
        }
    }

    private fun startTicker() {
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private fun stopTicker() {
        handler.removeCallbacks(ticker)
    }

    /** True while a lock is running. When a limit-lock ends, usage starts again from zero. */
    private fun isLocked(): Boolean {
        val until = prefs.getLong(KEY_LOCK_UNTIL, 0L)
        if (until == 0L) return false
        if (System.currentTimeMillis() < until) return true
        val fromLimit = prefs.getBoolean(KEY_LOCK_FROM_LIMIT, false)
        val ed = prefs.edit().putLong(KEY_LOCK_UNTIL, 0L).putBoolean(KEY_LOCK_FROM_LIMIT, false)
        if (fromLimit) {
            ed.putLong(KEY_USAGE_MS, 0L)
                .putLong(KEY_SESSION_START, if (screenIsOn()) System.currentTimeMillis() else 0L)
        }
        ed.apply()
        return false
    }

    private fun checkUsage() {
        if (isLocked()) return
        if (!prefs.getBoolean(KEY_LIMIT_ENABLED, true)) return
        if (usageTodayMs(prefs) >= limitMs(prefs)) {
            prefs.edit()
                .putLong(KEY_LOCK_UNTIL, System.currentTimeMillis() + LOCK_MS)
                .putBoolean(KEY_LOCK_FROM_LIMIT, true)
                .apply()
            Toast.makeText(
                this,
                "Screen-time limit reached. Blocking is on for 24 hours.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // ---- Blocking rules --------------------------------------------------------------

    private fun shouldBlock(pkg: String, locked: Boolean): Boolean {
        return if (mode == MODE_ONLY_CHOSEN) {
            // Only the apps you ticked: during a lock, or all the time if that switch is on
            pkg in chosen && (locked || chosenAlways)
        } else {
            // Everything except the allowed apps (built-in list + the ones you ticked), during a lock
            locked && !isAllowedApp(pkg)
        }
    }

    private fun enforceBlock(pkg: String, locked: Boolean) {
        val now = System.currentTimeMillis()
        if (now - lastLockActionAt < LOCK_ACTION_COOLDOWN_MS) return
        lastLockActionAt = now
        prefs.edit().putString(KEY_LAST_BLOCKED, pkg).apply()
        val message = if (locked) {
            val until = prefs.getLong(KEY_LOCK_UNTIL, 0L)
            "Blocked until " + SimpleDateFormat("EEE h:mm a", Locale.getDefault()).format(Date(until))
        } else {
            "This app is blocked"
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun isPaymentApp(pkg: String): Boolean {
        if (pkg in PAYMENT_EXACT) return true
        return PAYMENT_KEYWORDS.any { pkg.contains(it) }
    }

    /** Never blocked during a lock: your allowed apps, payment/banking apps and the system parts the phone needs. */
    private fun isAllowedApp(pkg: String): Boolean {
        if (pkg == packageName) return true
        if (pkg in chosen) return true
        if (pkg in ALLOWED_EXACT) return true
        if (isPaymentApp(pkg)) return true
        if (pkg.startsWith("com.android.providers")) return true
        if (pkg.endsWith(".home")) return true
        // Bank pages (3-D Secure / OTP) often open in a browser: allow browsers for a few
        // minutes after a payment or banking app was used.
        if (pkg in BROWSERS && System.currentTimeMillis() - lastPaymentAt < PAYMENT_GRACE_MS) return true
        return ALLOWED_KEYWORDS.any { pkg.contains(it) }
    }

    // ---- Service lifecycle -----------------------------------------------------------

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        loadSettings()

        // A session left over from before a restart/reboot can't be trusted: start clean.
        prefs.edit().putLong(KEY_SESSION_START, 0L).apply()

        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(screenReceiver, filter)
            }
            receiverRegistered = true
        }
        if (screenIsOn()) {
            startSession()
            startTicker()
        }
        applyState()
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        stopTicker()
        if (receiverRegistered) {
            runCatching { unregisterReceiver(screenReceiver) }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    private fun applyState() {
        val active = prefs.getBoolean(KEY_ENABLED, true) ||
            prefs.getBoolean(KEY_LIMIT_ENABLED, true) ||
            prefs.getLong(KEY_LOCK_UNTIL, 0L) > System.currentTimeMillis()
        serviceInfo?.let { info ->
            info.eventTypes = if (active) EVENT_TYPES else 0
            serviceInfo = info
        }
    }

    // ---- Events ----------------------------------------------------------------------

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return

        if (isPaymentApp(pkg)) lastPaymentAt = System.currentTimeMillis()

        // App blocking (lock / chosen apps). Works even when the main switch is OFF.
        val locked = isLocked()
        if (pkg != packageName && shouldBlock(pkg, locked)) {
            enforceBlock(pkg, locked)
            return
        }

        if (!prefs.getBoolean(KEY_ENABLED, true)) return
        val blockHomeSearch = prefs.getBoolean(KEY_BLOCK_HOME, true)

        if (pkg != INSTAGRAM && pkg != YOUTUBE && pkg != SNAPCHAT) return

        if (pkg == SNAPCHAT && event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            val src = event.source
            if (src != null && labelHas(src, "spotlight", 3)) {
                rootInActiveWindow?.let { leaveSpotlight(it) }
                return
            }
        }

        val now = System.currentTimeMillis()
        if (now - lastScanAt < SCAN_INTERVAL_MS) return
        lastScanAt = now

        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return

        when (pkg) {
            INSTAGRAM -> {
                if (selectedBottomTab(root, "reels")) {
                    goToMessages(root)
                } else if (anyBigVisible(root, INSTAGRAM_REELS_IDS)) {
                    goBack()
                } else if (blockHomeSearch &&
                    (selectedBottomTab(root, "home") || selectedBottomTab(root, "search"))
                ) {
                    goToMessages(root)
                }
            }
            YOUTUBE -> {
                if (anyBigVisible(root, YOUTUBE_SHORTS_IDS) || selectedBottomTab(root, "shorts")) {
                    tapHome(root, pkg)
                }
            }
            SNAPCHAT -> {
                if (selectedBottomTab(root, "spotlight", loose = true)) leaveSpotlight(root)
            }
        }
    }

    override fun onInterrupt() {}

    // ---- Detection -------------------------------------------------------------------

    private fun anyBigVisible(root: AccessibilityNodeInfo, ids: List<String>): Boolean {
        val h = resources.displayMetrics.heightPixels
        for (id in ids) {
            for (n in root.findAccessibilityNodeInfosByViewId(id)) {
                if (!n.isVisibleToUser) continue
                val r = Rect()
                n.getBoundsInScreen(r)
                if (r.height() > h * 0.5) return true
            }
        }
        return false
    }

    private fun selectedBottomTab(
        node: AccessibilityNodeInfo?, name: String, depth: Int = 0, loose: Boolean = false
    ): Boolean {
        if (node == null || depth > MAX_DEPTH) return false

        if (node.isSelected || (loose && node.isChecked)) {
            val label = (node.contentDescription ?: node.text)?.toString()?.trim()?.lowercase()
            val match = label != null &&
                (label == name || label.startsWith("$name,") || label.startsWith("$name tab") ||
                    label.startsWith("$name ") || (loose && label.contains(name)))
            if (match) {
                val r = Rect()
                node.getBoundsInScreen(r)
                if (r.centerY() > resources.displayMetrics.heightPixels * 0.75) return true
            }
        }
        for (i in 0 until node.childCount) {
            if (selectedBottomTab(node.getChild(i), name, depth + 1, loose)) return true
        }
        return false
    }

    private fun labelHas(node: AccessibilityNodeInfo?, word: String, levels: Int): Boolean {
        if (node == null) return false
        val label = (node.contentDescription ?: node.text)?.toString()?.lowercase()
        if (label != null && label.contains(word)) return true
        if (levels <= 0) return false
        for (i in 0 until node.childCount) {
            if (labelHas(node.getChild(i), word, levels - 1)) return true
        }
        return false
    }

    // ---- Actions ---------------------------------------------------------------------

    private fun count() {
        val p = prefs
        p.edit().putInt(KEY_COUNT, p.getInt(KEY_COUNT, 0) + 1).apply()
    }

    private fun tapHome(root: AccessibilityNodeInfo, pkg: String) {
        if (System.currentTimeMillis() - lastActionAt < COOLDOWN_MS) return
        val home = findBottomTab(root, "Home", if (pkg == INSTAGRAM) "$INSTAGRAM:id/feed_tab" else null) ?: return
        lastActionAt = System.currentTimeMillis()
        if (clickNode(home)) count()
    }

    private fun goToMessages(root: AccessibilityNodeInfo) {
        if (System.currentTimeMillis() - lastActionAt < REDIRECT_COOLDOWN_MS) return
        val h = resources.displayMetrics.heightPixels
        val target =
            findBottomTab(root, "Messages", "$INSTAGRAM:id/direct_tab")
                ?: root.findAccessibilityNodeInfosByViewId("$INSTAGRAM:id/action_bar_inbox_button").firstOrNull()
                ?: root.findAccessibilityNodeInfosByText("Message").firstOrNull { n ->
                    val r = Rect()
                    n.getBoundsInScreen(r)
                    r.centerY() < h * 0.25
                }
                ?: return
        lastActionAt = System.currentTimeMillis()
        if (clickNode(target)) count()
    }

    private fun goBack() {
        if (System.currentTimeMillis() - lastActionAt < COOLDOWN_MS) return
        lastActionAt = System.currentTimeMillis()
        if (performGlobalAction(GLOBAL_ACTION_BACK)) count()
    }

    private fun leaveSpotlight(root: AccessibilityNodeInfo) {
        if (System.currentTimeMillis() - lastActionAt < COOLDOWN_MS) return
        lastActionAt = System.currentTimeMillis()
        val chat = findBottomTab(root, "Chat", null)
        if (chat != null && clickNode(chat)) count()
        else if (performGlobalAction(GLOBAL_ACTION_BACK)) count()
    }

    private fun findBottomTab(root: AccessibilityNodeInfo, label: String, viewId: String?): AccessibilityNodeInfo? {
        if (viewId != null) {
            root.findAccessibilityNodeInfosByViewId(viewId).firstOrNull()?.let { return it }
        }
        val h = resources.displayMetrics.heightPixels
        return root.findAccessibilityNodeInfosByText(label).firstOrNull { n ->
            val r = Rect()
            n.getBoundsInScreen(r)
            r.centerY() > h * 0.75
        }
    }

    private fun clickNode(start: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = start
        var hops = 0
        while (n != null && hops < 6) {
            if (n.isClickable) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            n = n.parent
            hops++
        }
        return false
    }

    companion object {
        const val PREFS = "scroll_blocker"
        const val KEY_COUNT = "blocked_count"
        const val KEY_ENABLED = "blocking_enabled"
        const val KEY_BLOCK_HOME = "block_instagram_home"
        const val KEY_LIMIT_ENABLED = "daily_limit_enabled"
        const val KEY_LIMIT_MIN = "daily_limit_minutes"
        const val KEY_USAGE_MS = "usage_today_ms"
        const val KEY_USAGE_DAY = "usage_day"
        const val KEY_SESSION_START = "usage_session_start"
        const val KEY_LOCK_UNTIL = "entertainment_lock_until"
        const val KEY_LOCK_FROM_LIMIT = "lock_from_limit"
        const val KEY_LAST_BLOCKED = "last_blocked_app"
        const val KEY_MODE = "block_mode"
        const val KEY_CHOSEN = "chosen_apps"
        const val KEY_CHOSEN_ALWAYS = "chosen_always"
        const val KEY_ADBLOCK = "adblock_on"

        const val MODE_ALL_EXCEPT = 0   // block everything except allowed + ticked apps
        const val MODE_ONLY_CHOSEN = 1  // block only the ticked apps

        const val LOCK_MS = 24L * 60 * 60 * 1000      // limit-lock lasts 24 hours

        private const val INSTAGRAM = "com.instagram.android"
        private const val YOUTUBE = "com.google.android.youtube"
        private const val SNAPCHAT = "com.snapchat.android"

        /** Payment and banking apps are never blocked during a lock. */
        private val PAYMENT_EXACT = setOf(
            "in.org.npci.upiapp",                          // BHIM
            "com.google.android.apps.nbu.paisa.user",      // Google Pay
            "com.phonepe.app",
            "net.one97.paytm",
            "com.dreamplug.androidapp",                    // CRED
            "com.mobikwik_new",
            "com.freecharge.android",
            "com.google.android.apps.walletnfc",
        )

        private val PAYMENT_KEYWORDS = listOf(
            "paisa", "phonepe", "paytm", "bhim", "npci", "upi", "paypal", "wallet",
            "razorpay", "payu", "juspay", "freecharge", "mobikwik", "dreamplug",
            "bank", "sbi", "hdfc", "icici", "axis", "kotak", "idfc", "pnb", "indusind",
            "federal", "unionbank", "canara", "bobworld", "aubank", "yesbank",
        )

        /** Browsers are allowed for a short time after a payment app, for bank / OTP pages. */
        private val BROWSERS = setOf(
            "com.android.chrome",
            "com.chrome.beta",
            "org.mozilla.firefox",
            "com.sec.android.app.sbrowser",
            "com.brave.browser",
            "com.microsoft.emmx",
            "com.opera.browser",
            "com.mi.globalbrowser",
            "com.android.browser",
            "com.google.android.apps.chrome",
        )

        private const val PAYMENT_GRACE_MS = 5L * 60 * 1000

        /** Your allowed apps (exact package names) plus system parts the phone needs. */
        private val ALLOWED_EXACT = setOf(
            "com.instagram.android",
            "com.whatsapp",
            "com.whatsapp.w4b",
            "com.openai.chatgpt",
            "com.rapido.passenger",
            "com.whereismytrain.android",
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "com.google.android.gm",
            "com.google.android.apps.meetings",
            "com.canva.editor",
            "com.google.android.apps.maps",
            "com.google.android.apps.adm",
            "com.google.android.keep",
            "android",
            "com.android.systemui",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.android.phone",
            "com.android.bluetooth",
            "com.android.nfc",
            "com.google.android.webview",
            "com.android.webview",
        )

        /**
         * Phone, Messages, Contacts, Camera, Gallery/Photos, Settings, Calculator, Clock, Calendar,
         * Notes have different package names on every brand, so they are matched by keyword.
         */
        private val ALLOWED_KEYWORDS = listOf(
            "dialer", "incallui", "telecom", "contacts", "mms", "messaging",
            "camera", "gallery", "photos", "settings", "calculator", "clock",
            "calendar", "note",
            "launcher", "quickstep", "inputmethod", "keyboard", "systemui",
            "permissioncontroller", "packageinstaller", "documentsui", "intentresolver",
            "lbe.security", "securitycenter",
        )

        private const val EVENT_TYPES = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
            AccessibilityEvent.TYPE_VIEW_SCROLLED or
            AccessibilityEvent.TYPE_VIEW_CLICKED

        private const val COOLDOWN_MS = 1200L
        private const val REDIRECT_COOLDOWN_MS = 500L
        private const val LOCK_ACTION_COOLDOWN_MS = 800L
        private const val SCAN_INTERVAL_MS = 30L
        private const val TICK_MS = 30_000L
        private const val MAX_DEPTH = 25

        private val INSTAGRAM_REELS_IDS = listOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_viewer_fragment_container",
            "com.instagram.android:id/root_clips_layout",
        )

        private val YOUTUBE_SHORTS_IDS = listOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_fragment_root",
        )

        // ---- Helpers shared with the app screen ----

        private fun today(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

        fun limitMs(p: SharedPreferences): Long = p.getInt(KEY_LIMIT_MIN, 240) * 60_000L

        fun rollDay(p: SharedPreferences) {
            val t = today()
            if (p.getString(KEY_USAGE_DAY, "") != t) {
                val ed = p.edit().putString(KEY_USAGE_DAY, t).putLong(KEY_USAGE_MS, 0L)
                if (p.getLong(KEY_SESSION_START, 0L) > 0L) {
                    ed.putLong(KEY_SESSION_START, System.currentTimeMillis())
                }
                ed.apply()
            }
        }

        fun usageTodayMs(p: SharedPreferences): Long {
            rollDay(p)
            val start = p.getLong(KEY_SESSION_START, 0L)
            return p.getLong(KEY_USAGE_MS, 0L) + if (start > 0L) System.currentTimeMillis() - start else 0L
        }

        /** Time the lock ends, or 0 if not locked. */
        fun lockUntilMs(p: SharedPreferences): Long {
            val until = p.getLong(KEY_LOCK_UNTIL, 0L)
            return if (until > System.currentTimeMillis()) until else 0L
        }
    }
}
